package nl.kmc.chaos;

import nl.kmc.kmccore.fx.Impulse;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import nl.kmc.chaos.RulePicker.Pick;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.FakePlayerSpawner;
import nl.kmc.game.api.arcade.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

/**
 * Chaos Carousel: everybody stands on a turning floor and a wheel keeps changing the rules. One rule at a time, then two, then three,
 * and at the end the rules change so fast that somebody has to fall. This class runs the cycles, the pushes, the votes of those who
 * are out, and the score; {@link RuleEngine} makes the rules happen and {@link Stage} shows it all.
 */
public final class ChaosManager extends ArcadeGameManager implements RuleEngine.Game {

    private enum Step { CALM, SPIN, WARN, ACTIVE }

    private final ChaosPlugin plugin;
    private final Random rnd = new Random();
    private Stage stage;
    private Disc disc;
    private RuleEngine rules;
    private RulePicker picker;
    private BukkitTask pulse;
    /** The rides round it, when the arena is the fair. */
    private Fair fair;
    private Organ organ;
    /** How many turns in a row nobody fell; the wheel does not like that. */
    private int calmTurns, outAtStart;
    private boolean furious;

    private Step step;
    private int since, cycle, phase, activeTime;
    private boolean jackpotUsed;
    private List<Pick> next = List.of();
    private final List<Rule> wanted = new ArrayList<>();
    private List<Rule> options = List.of();
    private final Map<UUID, Integer> votes = new HashMap<>();

    private final Set<UUID> alive = new LinkedHashSet<>();
    /** Who went out together, the first group first. */
    private final List<List<UUID>> out = new ArrayList<>();
    private long lastOut = -1;
    private final Map<UUID, Integer> survived = new HashMap<>(), hitAt = new HashMap<>();
    private final Map<UUID, Rule> hitBy = new HashMap<>();
    private final Map<UUID, String> fate = new HashMap<>();
    private final Map<UUID, double[]> shoves = new HashMap<>();
    private final Map<UUID, Long> attackAt = new HashMap<>(), pushedAt = new HashMap<>();

    public ChaosManager(ChaosPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) { super(plugin, reg, stats, arena); this.plugin = plugin; }

    @Override protected String titleColored() { return "§d§lCHAOS CAROUSEL"; }
    @Override protected String introSubKey() { return "@chaos.intro-sub"; }
    @Override protected List<String> tutorialKeys() { return List.of("@chaos.tut.1", "@chaos.tut.2", "@chaos.tut.3", "@chaos.tut.4"); }
    @Override protected Combat combat() { return Combat.NONE; }
    @Override protected List<String> arenaProblems() { return plugin.problems(); }

    // ── The arena ─────────────────────────────────────────────────────────────

    record Place(World world, int x, int z, int floorY, double radius) { }

    Place place() {
        var r = arena.region("disc");
        World w = arena.world();
        if (r == null || w == null) return null;
        int half = (int) Math.round(Math.min(r.sizeX(), r.sizeZ()) - 1) / 2;
        return new Place(w, (int) Math.floor(r.minX()) + (int) Math.round(r.sizeX()) / 2, (int) Math.floor(r.minZ()) + (int) Math.round(r.sizeZ()) / 2, (int) Math.floor(r.minY()) - 1, Math.min(24, half));
    }

    Material look(String key, Material def) { Material m = Material.matchMaterial(gamePlugin.getConfig().getString("arena-look." + key, "")); return m != null && m.isSolid() ? m : def; }

    /** The floor as it looks when nobody plays. */
    void idleFloor() {
        Place p = place();
        if (p != null) Stage.idle(p.world, p.x + 0.5, p.z + 0.5, p.floorY, p.radius, look("even", Material.PINK_CONCRETE), look("odd", Material.WHITE_CONCRETE), look("hub", Material.YELLOW_CONCRETE));
    }

    @Override protected List<Location> spawnPoints() {
        Place p = place();
        if (p == null) return List.of();
        List<Location> l = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            double a = 2 * Math.PI * i / 32, r = p.radius * (i % 2 == 0 ? 0.72 : 0.5);
            l.add(new Location(p.world, p.x + 0.5 + Math.cos(a) * r, p.floorY + 1, p.z + 0.5 + Math.sin(a) * r));
        }
        return l;
    }

    @Override protected Location flyoverCenter() { Place p = place(); return p == null ? null : new Location(p.world, p.x + 0.5, p.floorY + 6, p.z + 0.5); }

    @Override protected Location respawnLocation(Player p) { double a = rnd.nextDouble() * Math.PI * 2; return faceCenter(stage.at(Math.cos(a) * 3, 0.1, Math.sin(a) * 3)); }

    @Override protected void prepareGame() {
        Impulse.works(log);
        Place p = place();
        disc = new Disc(p.radius);
        stage = new Stage(p.world, p.x + 0.5, p.z + 0.5, p.floorY, disc, look("even", Material.PINK_CONCRETE), look("odd", Material.WHITE_CONCRETE), look("hub", Material.YELLOW_CONCRETE));
        rules = new RuleEngine(stage, rnd, 2 * Math.PI / (20 * Math.max(10, gamePlugin.getConfig().getDouble("game.turn-seconds", 40))), this);
        picker = new RulePicker(rnd, plugin.enabledRules());
        alive.clear(); alive.addAll(players); returns.clear();
        out.clear(); survived.clear(); hitAt.clear(); hitBy.clear(); fate.clear(); shoves.clear(); attackAt.clear(); pushedAt.clear(); votes.clear(); wanted.clear(); choosers.clear(); cameBack.clear(); chosen = null;
        lastOut = -1; cycle = 0; phase = 1; jackpotUsed = false; next = List.of(); options = List.of();
        stage.show();
        stage.blocks();
        calmTurns = 0; furious = false;
        fair = arena.loc("fair") != null && gamePlugin.getConfig().getBoolean("effects.fair", true) ? new Fair(stage) : null;
        organ = gamePlugin.getConfig().getBoolean("effects.organ", true) ? new Organ() : null;
        if (arena.loc("fair") != null) for (UUID id : players) { Player q = Bukkit.getPlayer(id); if (q != null) dusk(q); }
        for (UUID id : players) { Player q = Bukkit.getPlayer(id); if (q != null) nl.kmc.game.api.GamePlayerUtil.safeTeleport(q, spawnLocationFor(id)); }
    }

    @Override protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !isParticipant(id)) { returns.left(id, ticks, returnTicks(), false); eliminate(id, false); continue; }
            p.getInventory().clear();
            dress(p);
            p.setGameMode(GameMode.ADVENTURE);
        }
        outlastBegin(alive.size());
        to(Step.CALM);
        pulse = Bukkit.getScheduler().runTaskTimer(plugin, this::pulse, 1, 1);
    }

    // ── Every tick ────────────────────────────────────────────────────────────

    /** The floor and the pushes need every tick; the base class counts per two. */
    private void pulse() {
        if (!live || paused()) return;
        try {
            disc.tick();
            stage.wheel += stage.wheelSpeed;
            since++;
            cycle();
            if (!live) return;
            rules.left = step == Step.ACTIVE ? activeTime - since : 999;
            rules.tick();
            stage.blocks();
            if (disc.now % Stage.STEP == 0) {
                stage.draw(Stage.STEP);
                rules.draw(Stage.STEP);
                stage.face.tick();
                stage.lamps(rules::threatens, disc.now);
                if (fair != null) fair.tick();
            }
            if (organ != null) organ.tick(stage.at(0, 6, 0), step == Step.ACTIVE ? next.size() + (phase == 4 ? 1 : 0) : 0);
            push();
        } catch (Throwable t) { log.severe("pulse failed: " + t); t.printStackTrace(); }
    }

    /** One message per player with everything that moves him this tick. */
    private void push() {
        for (Player p : alive()) {
            double[] d = rules.drift(p), s = shoves.remove(p.getUniqueId()), back = rules.reverse(p);
            if (bot(p)) {                                                       // a /kmcbot has no client that could move it
                double x = d[0] + (s == null ? 0 : s[0] * 3), z = d[1] + (s == null ? 0 : s[2] * 3);
                if (Math.hypot(x, z) > 0.01 && (s != null || p.isOnGround())) p.teleport(p.getLocation().add(x, 0, z));
                continue;
            }
            double f = p.isOnGround() ? stage.ice ? Steps.ICE : Steps.GROUND : Steps.AIR;
            double x = Steps.keep(d[0], f), y = 0, z = Steps.keep(d[1], f);
            if (s != null) { x += s[0]; y += s[1]; z += s[2]; }
            if (back != null) { x += back[0]; z += back[1]; }
            if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 0.0005) Impulse.send(p, x, y, z);
        }
        shoves.clear();
    }

    @Override protected void playTick() {
        for (UUID id : List.copyOf(alive)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && (!p.getWorld().equals(stage.world) || p.getLocation().getY() < stage.floorY - 5)) eliminate(id, true);
        }
        long max = seconds("game.max-seconds", 300);
        bar("§d§lCHAOS CAROUSEL §8| §f#" + Math.max(1, cycle) + " §8| §a" + alive.size(), step == Step.ACTIVE ? 1 - since / (double) activeTime : 1, phase < 2 ? BarColor.PINK : phase < 3 ? BarColor.PURPLE : BarColor.RED);
        if (over() || ticks >= max) end();
    }

    private int seconds(String key, double def) { return (int) (gamePlugin.getConfig().getDouble(key, def) * 20); }

    private boolean over() {
        if (alive.isEmpty()) return true;
        if (players.size() == 1) return false;                                  // practising alone: until you fall
        if (alive.size() == 1) return true;
        if (!gamePlugin.getConfig().getBoolean("game.end-when-one-team-left", true)) return false;
        Set<String> teams = new HashSet<>(), atStart = new HashSet<>();
        for (UUID id : alive) teams.add(teamId(id));
        for (UUID id : players) atStart.add(teamId(id));
        return teams.size() == 1 && atStart.size() > 1;
    }

    // ── The cycles ────────────────────────────────────────────────────────────

    private void to(Step s) { step = s; since = 0; }

    private void cycle() {
        switch (step) {
            case CALM -> { if (since >= 40) startSpin(); }
            case SPIN -> spinning();
            case WARN -> {
                if (since % 12 == 0) stage.world.playSound(stage.at(0, 4, 0), Sound.BLOCK_NOTE_BLOCK_PLING, 2f, 0.8f + since / 60f);
                if (since >= Math.max(20, seconds("game.warning-seconds", phase == 4 ? 1.5 : 2.5))) begin();
            }
            case ACTIVE -> {
                if (since % 20 == 0 && !votes.isEmpty() | since % 60 == 0) offerVote();
                if (since >= activeTime) endCycle();
            }
        }
    }

    private void startSpin() {
        cycle++;
        var c = gamePlugin.getConfig();
        int two = c.getInt("game.two-rules-from", 4), three = c.getInt("game.three-rules-from", 8), last = c.getInt("game.finale-from", 11);
        int now = cycle >= last ? 4 : cycle >= three ? 3 : cycle >= two ? 2 : 1;
        if (now > phase) {
            phase = now;
            if (phase >= 3) { disc.loseRing(); stage.world.playSound(stage.at(0, 2, 0), Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.6f); }
            for (Player p : audience()) title(p, tr(p, "chaos.phase." + phase + ".title"), tr(p, "chaos.phase." + phase + ".sub"), 1600);
        }
        List<Rule> first = new ArrayList<>(wanted);
        wanted.clear();
        Rule voted = winner();
        if (voted != null) first.add(voted);
        chosen = voted;
        choosers.clear();
        if (voted != null) votes.forEach((id, v) -> { if (options.get(v) == voted) choosers.add(id); });
        furious = calmTurns >= Math.max(1, c.getInt("game.angry-after", 2)) && phase < 3;
        if (furious) {                                                          // nobody falls: one rule more
            calmTurns = 0;
            for (Player p : audience()) title(p, tr(p, "chaos.angry.title"), tr(p, "chaos.angry.sub"), 1600);
            stage.world.playSound(stage.eye(), Sound.ENTITY_RAVAGER_ROAR, 4f, 0.5f);
            stage.world.playSound(stage.eye(), Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.5f);
        }
        outAtStart = out.stream().mapToInt(List::size).sum();
        next = picker.pick(Math.min(3, phase + (furious ? 1 : 0)), phase, first);
        votes.clear();
        options = List.of();
        String line = "chaos.taunt." + (1 + rnd.nextInt(8));
        if (!furious) for (Player p : audience()) actionBar(p, voted != null ? tr(p, "chaos.voted", tr(p, "chaos.rule." + voted.id() + ".name")) : tr(p, line));
        stage.wheelSpeed = 0.16;
        stage.face.mood(mood());
        stage.face.talk(44);
        to(Step.SPIN);
    }

    private Mask.Mood mood() { return furious || phase == 4 ? Mask.Mood.FURIOUS : phase == 1 ? Mask.Mood.HAPPY : phase == 2 ? Mask.Mood.SLY : Mask.Mood.CROSS; }

    private void spinning() {
        int length = phase == 4 ? 30 : 60;
        double f = since / (double) length;
        stage.wheelSpeed = 0.012 + 0.15 * Math.pow(1 - f, 2);
        int gap = f < 0.5 ? 3 : f < 0.8 ? 6 : 10;
        if (since % gap == 0 && since < length) {
            Rule[] all = Rule.values();
            List<Material> l = new ArrayList<>();
            for (int i = 0; i < Stage.PANELS; i++) l.add(icon(all[rnd.nextInt(all.length)]));
            stage.icons(l);
            stage.world.playSound(stage.at(0, 5, 0), Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 2f, (float) (1.8 - f));
        }
        if (phase >= 3 && since % 4 == 0) stage.world.spawnParticle(Particle.LARGE_SMOKE, stage.at(0, disc.radius * 0.5 + 3, 0), 12, 2, 0.8, 2, 0.02);
        if (since < length) return;
        List<Material> icons = new ArrayList<>();
        for (Pick p : next) icons.add(icon(p.secret() ? Rule.SECRET : p.rule()));
        stage.icons(icons);
        jackpot();
        rules.prepareLie();
        if (fair != null) fair.send(next.stream().map(k -> k.secret() ? Rule.SECRET : k.rule()).toList());
        stage.face.talk(20);
        if (furious) for (Player p : alive()) if (p.isOnGround()) { shove(p, null, 0, 0.36, 0); p.playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.5f); }      // it stamps: everybody hops
        stage.world.playSound(stage.at(0, 5, 0), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.5f);
        for (Player p : audience()) announce(p);
        to(Step.WARN);
    }

    private static Material icon(Rule r) { Material m = Material.matchMaterial(r.icon()); return m == null ? Material.NETHER_STAR : m; }

    private void announce(Player p) {
        StringBuilder names = new StringBuilder();
        for (Pick k : next) names.append(names.isEmpty() ? "" : " §8+ ").append(name(p, k));
        title(p, next.size() == 1 ? names.toString() : "", next.size() == 1 ? sub(p, next.get(0)) : names.toString(), phase == 4 ? 1300 : 2300);
        if (next.size() > 1) for (Pick k : next) p.sendMessage("§d» " + name(p, k) + " §8– " + sub(p, k));
    }

    private String name(Player p, Pick k) {
        if (k.secret()) return tr(p, "chaos.rule.secret.name");
        if (k.rule() == Rule.LIAR) return tr(p, "chaos.rule." + (rules.liesAboutJumping() ? "no-jump" : "keep-moving") + ".name") + tr(p, "chaos.lie");
        return tr(p, "chaos.rule." + k.rule().id() + ".name");
    }

    private String sub(Player p, Pick k) { return tr(p, "chaos.rule." + (k.secret() ? Rule.SECRET : k.rule()).id() + ".sub"); }

    private void begin() {
        activeTime = Math.max(60, seconds(phase == 4 ? "game.finale-rule-seconds" : "game.rule-seconds", phase == 4 ? 8 : 13));
        rules.left = activeTime;
        for (Pick p : next) rules.start(p.rule());
        stage.face.mood(mood());
        stage.world.playSound(stage.at(0, 4, 0), Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 2f, 0.8f);
        to(Step.ACTIVE);
        options = picker.options(3, Math.min(3, phase));
        offerVote();
    }

    private void endCycle() {
        rules.stopAll();
        if (fair != null) fair.calm();
        calmTurns = out.stream().mapToInt(List::size).sum() > outAtStart ? 0 : calmTurns + 1;
        boolean secret = next.stream().anyMatch(Pick::secret);
        for (UUID id : alive) {
            survived.merge(id, next.size(), Integer::sum);
            act("cycle:" + cycle + ":" + id, id, "spin");
            if (secret) act("secret:" + cycle + ":" + id, id, "secret");
            if (next.size() >= 3) act("three:" + cycle + ":" + id, id, "three");
            if (cycle >= cameBack.getOrDefault(id, 9999) + 2) act("back:" + id, id, "back");
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        }
        startSpin();
    }

    /** The rule that was voted in for this turn, and who chose it. */
    private Rule chosen;
    private final Set<UUID> choosers = new HashSet<>();
    /** The turn in which somebody came back by the jackpot. */
    private final Map<UUID, Integer> cameBack = new HashMap<>();

    // ── Those who are out ─────────────────────────────────────────────────────

    /** They choose one of the next rules with the number keys. */
    private void offerVote() {
        if (options.size() < 3) return;
        for (Player p : audience()) if (!alive.contains(p.getUniqueId())) {
            StringBuilder b = new StringBuilder(tr(p, "chaos.vote"));
            for (int i = 0; i < 3; i++) b.append(votes.getOrDefault(p.getUniqueId(), -1) == i ? " §a§l" : " §7").append(i + 1).append(": ").append(tr(p, "chaos.rule." + options.get(i).id() + ".name"));
            actionBar(p, b.toString());
        }
    }

    @EventHandler public void vote(PlayerItemHeldEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!live || step != Step.ACTIVE || options.size() < 3 || e.getNewSlot() > 2 || alive.contains(id) || !isParticipant(id)) return;
        votes.put(id, e.getNewSlot());
        offerVote();
    }

    private Rule winner() {
        if (votes.isEmpty() || options.size() < 3) return null;
        int[] n = new int[3];
        votes.values().forEach(v -> n[v]++);
        int most = Arrays.stream(n).max().orElse(0);
        List<Rule> best = new ArrayList<>();
        for (int i = 0; i < 3; i++) if (n[i] == most) best.add(options.get(i));
        return best.get(rnd.nextInt(best.size()));
    }

    /** Very rarely the wheel is kind: everybody who is out comes back, once a game and not in the end. */
    private void jackpot() {
        if (jackpotUsed || phase < 2 || phase > 3 || rnd.nextDouble() >= gamePlugin.getConfig().getDouble("game.jackpot-chance", 0.12)) return;
        List<Player> back = new ArrayList<>();
        for (List<UUID> g : out) for (UUID id : g) { Player p = Bukkit.getPlayer(id); if (p != null && isParticipant(id)) back.add(p); }
        if (back.size() < 2) return;
        jackpotUsed = true;
        for (Player p : back) {
            cameBack.put(p.getUniqueId(), cycle);
            backIn(p);
        }
        stage.world.playSound(stage.at(0, 5, 0), Sound.ITEM_TOTEM_USE, 2f, 1f);
        stage.world.spawnParticle(Particle.TOTEM_OF_UNDYING, stage.at(0, 5, 0), 200, 4, 2, 4, 0.5);
        for (Player p : audience()) p.sendMessage(tr(p, "chaos.jackpot", back.size()));
    }

    /** A fair is nicer at dusk. */
    private void dusk(Player p) { p.setPlayerTime(13200, false); }

    private void backIn(Player p) {
        if (arena.loc("fair") != null) dusk(p);
        UUID id = p.getUniqueId();
        out.forEach(g -> g.remove(id));
        out.removeIf(List::isEmpty);
        alive.add(id);
        fate.remove(id);
        hitBy.remove(id);
        respawnNow(p);
        dress(p);
    }

    private void eliminate(UUID id, boolean tell) {
        if (!alive.remove(id)) return;
        if (lastOut != ticks || out.isEmpty()) out.add(new ArrayList<>());
        lastOut = ticks;
        out.get(out.size() - 1).add(id);
        rules.left(id);
        shoves.remove(id);
        Player p = Bukkit.getPlayer(id);
        UUID pusher = recentAttacker(id, 4);
        Rule why = hitBy.get(id);
        if (why == null || disc.now - hitAt.getOrDefault(id, -1000) > 80) why = rules.rules().stream().findFirst().orElse(null);
        if (pusher != null && pusher.equals(id)) pusher = null;
        fate.put(id, pusher != null ? "@" + nameOf(pusher) : why == null ? "" : why.id());
        if (pusher != null && alive.contains(pusher)) act("push:" + cycle + ":" + id, pusher, "push");
        else if (why != null && why == chosen && step == Step.ACTIVE) for (UUID v : choosers) if (!alive.contains(v) && !v.equals(id)) act("ghost:" + cycle + ":" + v, v, "ghost");
        outlast("outlast", alive);
        if (tell) for (Player v : audience()) v.sendMessage(tr(v, "chaos.out", nameOf(id), cause(v, id), alive.size()));
        if (p == null) return;
        RuleEngine.clean(p);
        if (gone.contains(id)) return;
        p.teleport(faceCenter(stage.at(disc.radius * 0.7, 7, 0)));
        nl.kmc.core.Ghosts.apply(p);
        try { api.games().announceElimination(id, pusher, registration.getId()); } catch (Throwable ignored) { }
    }

    private String cause(Player viewer, UUID id) {
        String f = fate.getOrDefault(id, "");
        return f.startsWith("@") ? "§e" + f.substring(1) : f.isEmpty() ? tr(viewer, "chaos.edge") : tr(viewer, "chaos.rule." + f + ".name");
    }

    /** Who may come back after a lost connection. */
    private final nl.kmc.game.api.arcade.ReturnWindow returns = new nl.kmc.game.api.arcade.ReturnWindow();
    private long returnTicks() { return seconds("game.rejoin-seconds", 30); }

    @Override protected void onPlayerLeft(UUID id) {
        Player p = Bukkit.getPlayer(id);
        // falling, or just pushed or flung: then leaving does not save him
        boolean doomed = p == null || p.getLocation().getY() < stage.floorY + 0.9 || recentAttacker(id, 4) != null || disc.now - hitAt.getOrDefault(id, -1000) <= 80;
        if (alive.contains(id)) returns.left(id, ticks, returnTicks(), doomed);
        eliminate(id, true);
    }

    /** Back in time: near the middle, safe for a moment. Otherwise he watches and votes with the others who are out. */
    @Override protected boolean onPlayerReturn(Player p) {
        if (!returns.back(p.getUniqueId(), ticks)) return false;
        backIn(p);
        return true;
    }

    // ── Pushing each other ────────────────────────────────────────────────────

    @Override protected boolean onPlayerHit(Player a, Player v, EntityDamageByEntityEvent e) {
        e.setCancelled(true);
        UUID ai = a.getUniqueId(), vi = v.getUniqueId();
        if (!alive.contains(ai) || !alive.contains(vi) || ai.equals(vi) || isProtected(vi)) return true;
        if (teamId(ai).equals(teamId(vi)) && !rules.has(Rule.SAME_LOOK)) return true;
        if (ticks - attackAt.getOrDefault(ai, -100L) < 10 || ticks - pushedAt.getOrDefault(vi, -100L) < 10) return true;
        pushedAt.put(vi, ticks);
        attackAt.put(ai, ticks);
        noteAttack(ai, vi);
        double k = gamePlugin.getConfig().getDouble("game.push", 0.5) * (rules.has(Rule.DOUBLE_PUSH) ? 2 : 1), yaw = Math.toRadians(a.getLocation().getYaw());
        shove(v, null, -Math.sin(yaw) * k, v.isOnGround() ? 0.34 : 0, Math.cos(yaw) * k);          // nobody is kept up in the air by hitting him
        v.playHurtAnimation(0);
        stage.world.playSound(v.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 1f);
        return true;
    }

    /** A copy of a player: one hit and it is gone. */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOW) public void hitCopy(org.bukkit.event.entity.EntityDamageEvent e) {
        if (stage == null || e.getEntity() instanceof Player || !e.getEntity().getScoreboardTags().contains(Stage.TAG)) return;
        e.setCancelled(true);
        if (e instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player p && alive.contains(p.getUniqueId()) && live && rules.hitCopy(e.getEntity())) tell(p, "chaos.copy");
    }

    // ── What the rules ask ────────────────────────────────────────────────────

    @Override public List<Player> alive() {
        List<Player> l = new ArrayList<>();
        for (UUID id : alive) { Player p = Bukkit.getPlayer(id); if (p != null && p.getWorld() == stage.world) l.add(p); }
        return l;
    }

    @Override public boolean mates(Player a, Player b) { return teamId(a.getUniqueId()).equals(teamId(b.getUniqueId())); }
    @Override public boolean bot(Player p) { return FakePlayerSpawner.isBot(p); }
    @Override public Component label(Player p) {
        var team = p.getScoreboard().getEntityTeam(p);
        Component name = Component.text(p.getName());
        if (team == null) return name;
        try { return Component.empty().append(team.prefix()).append(name.color(team.color())); } catch (IllegalStateException noColour) { return Component.empty().append(team.prefix()).append(name); }
    }
    @Override public void strike(Player p, int pins) { title(p, tr(p, "chaos.strike"), tr(p, "chaos.strike-sub", pins), 1100); }
    @Override public void dress(Player p) { p.getInventory().setChestplate(null); giveTeamHelmet(p); }

    @Override public void shove(Player p, Rule why, double x, double y, double z) {
        UUID id = p.getUniqueId();
        if (why != null) { hitBy.put(id, why); hitAt.put(id, disc.now); }
        shoves.merge(id, new double[]{x, y, z}, (a, b) -> new double[]{a[0] + b[0], Math.max(a[1], b[1]), a[2] + b[2]});
    }

    @Override public void broke(Player p, Rule rule) {
        UUID id = p.getUniqueId();
        hitBy.put(id, rule);
        hitAt.put(id, disc.now);
        title(p, tr(p, "chaos.broke.title"), tr(p, "chaos.broke." + rule.id()), 900);
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0.7f);
        if (gamePlugin.getConfig().getString("game.forbidden", "fling").equalsIgnoreCase("out")) { eliminate(id, true); return; }
        double x = p.getLocation().getX() - stage.cx, z = p.getLocation().getZ() - stage.cz, d = Math.hypot(x, z);
        if (d < 0.1) { x = 1; d = 1; }
        stage.world.spawnParticle(Particle.GUST, p.getLocation().add(0, 0.5, 0), 1);
        shove(p, rule, x / d * 0.85, 0.45, z / d * 0.85);
    }

    @Override public void tell(Player p, String key, Object... args) { actionBar(p, tr(p, key, args)); }
    @Override public String tr(Player p, String key, Object... args) { return tr(p.getUniqueId(), key, args); }

    private List<Player> audience() {
        List<Player> l = new ArrayList<>();
        for (UUID id : players) { Player p = Bukkit.getPlayer(id); if (p != null && isParticipant(id)) l.add(p); }
        return l;
    }

    private static Component text(String s) { return LegacyComponentSerializer.legacySection().deserialize(s); }
    private static void title(Player p, String title, String sub, int stay) { p.showTitle(Title.title(text(title), text(sub), Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(stay), Duration.ofMillis(250)))); }

    /** For trying out: this rule comes next. @return what went wrong, or null */
    String force(Rule r) {
        if (!isRunning()) return "Start eerst een game.";
        wanted.add(r);
        return null;
    }

    // ── The end ───────────────────────────────────────────────────────────────

    @Override protected Result finishGame() {
        List<List<UUID>> groups = new ArrayList<>();
        if (!alive.isEmpty()) groups.add(new ArrayList<>(alive));
        for (int i = out.size() - 1; i >= 0; i--) if (!out.get(i).isEmpty()) groups.add(out.get(i));
        List<UUID> order = new ArrayList<>();
        Map<UUID, Integer> places = new LinkedHashMap<>();
        for (List<UUID> g : groups) {
            int place = order.size() + 1;
            for (UUID id : g) {
                places.put(id, place);
                if (alive.contains(id)) act("survive:" + id, id, "survivor");
            }
            order.addAll(g);
        }
        for (Player v : audience()) {
            v.sendMessage(tr(v, "chaos.results"));
            for (UUID id : order.subList(0, Math.min(8, order.size()))) v.sendMessage(tr(v, "chaos.result", places.get(id), nameOf(id), survived.getOrDefault(id, 0)));
            UUID id = v.getUniqueId();
            if (fate.containsKey(id)) v.sendMessage(tr(v, "chaos.your-fate", survived.getOrDefault(id, 0), cause(v, id)));
        }
        UUID best = order.isEmpty() ? null : order.get(0);
        return new Result(best == null ? "-" : nameOf(best), best, best == null ? null : nameOf(best), order);
    }

    @Override protected void cleanupGame() {
        if (pulse != null) { pulse.cancel(); pulse = null; }
        if (rules != null) rules.stopAll();
        for (UUID id : players) { Player p = Bukkit.getPlayer(id); if (p != null) { RuleEngine.clean(p); if (arena.loc("fair") != null) p.resetPlayerTime(); } }
        if (fair != null) fair.clear();
        fair = null;
        if (stage != null) stage.clear();
        stage = null;
        rules = null;
        shoves.clear();
    }

    @Override protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(tr(id, "chaos.sb.phase", tr(id, "chaos.phase." + phase + ".title")));
        l.add(tr(id, "chaos.sb.alive", alive.size(), players.size()));
        l.add(tr(id, "chaos.sb.survived", survived.getOrDefault(id, 0)));
        l.add("");
        if (rules != null && (step == Step.ACTIVE || step == Step.WARN)) for (Pick p : next) l.add("§8» " + name(viewer, p));
        return l;
    }
}
