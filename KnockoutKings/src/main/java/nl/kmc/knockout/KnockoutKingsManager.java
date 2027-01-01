package nl.kmc.knockout;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Knockout Kings: a stick that knocks, a platform that ends. Three rounds of 90 s; an elimination is a fall
 * from the platform, credited to the last valid attacker. Every score has a per-life key, so a fall is paid
 * once, and a farm limit stops the same pair from trading eliminations.
 */
public final class KnockoutKingsManager extends ArcadeGameManager {

    private enum Phase { ROUND, INTERMISSION }

    private static final class RoundStats { int kills, deaths, assists; }

    private final KnockoutKingsPlugin plugin;

    private Phase phase = Phase.INTERMISSION;
    private int round;
    private int totalRounds;
    private long phaseStartTick, phaseEndTick;
    private String modifier = "NONE";
    private Region basePlatform;
    private Region currentPlatform;
    private double killY;

    private final Map<UUID, RoundStats> stats = new HashMap<>();
    private final Map<UUID, Integer> life = new HashMap<>();
    private final Map<UUID, Long> lastHitTick = new HashMap<>();
    /** victim -> (attacker -> tick of last hit), for assists. */
    private final Map<UUID, Map<UUID, Long>> hitLog = new HashMap<>();
    /** "attacker>victim" -> ticks of paid eliminations (farm check). */
    private final Map<String, List<Long>> paidKills = new HashMap<>();
    private final Map<Location, BlockData> removedBlocks = new LinkedHashMap<>();
    private final Set<UUID> survive30Paid = new HashSet<>();
    private boolean survive30Done;
    private long nextVanishTick;
    private final Random rnd = new Random();

    // King of the hill: stand alone on the hill (the middle of the platform) for points every second
    private UUID hillHolder;
    private boolean hillContested;
    private long nextHillTick;
    private Region movedHill;                 // where the hill is now when it moves (hill.move-seconds), else null
    private long nextHillMoveTick;
    private final Map<UUID, Integer> hillPaid = new HashMap<>();

    // Power-ups lying on the platform (powerups.*): picked up by walking over them, active for a few seconds
    private static final class Pickup { FieldPowerups.Kind kind; Location at; org.bukkit.entity.Item item; }
    private final List<Pickup> pickups = new ArrayList<>();
    private final Map<UUID, Long> punchUntil = new HashMap<>();
    private final Map<UUID, Long> heavyUntil = new HashMap<>();
    private long nextPickupTick;

    public KnockoutKingsManager(KnockoutKingsPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§c§lKNOCKOUT KINGS"; }
    @Override protected String introSubKey() { return "@knockout.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@knockout.tut.1", "@knockout.tut.2", "@knockout.tut.3", "@knockout.tut.4", "@knockout.tut.5");
    }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld (/knockout world)");
        if (arena.region("platform") == null) p.add("geen platform (/knockout pos1 + pos2 + platform)");
        if (arena.locs("spawns").isEmpty()) p.add("geen startposities (/knockout spawn add)");
        return p;
    }

    @Override protected List<Location> spawnPoints() { return arena.locs("spawns"); }

    @Override
    protected Location flyoverCenter() {
        Region r = arena.region("platform");
        World w = arena.world();
        return r == null || w == null ? null : new Location(w, r.centerX(), r.maxY(), r.centerZ());
    }

    @Override protected Combat combat() { return Combat.NONE; }   // hits are handled by onPlayerHit
    @Override protected int respawnSeconds() {
        return suddenDeath() ? 100000 : gamePlugin.getConfig().getInt("combat.respawn-seconds", 3);
    }

    @Override
    protected Location respawnLocation(Player p) {
        List<Location> rs = arena.locs("respawns");
        if (rs.isEmpty()) rs = arena.locs("spawns");
        Location any = rs.get(rnd.nextInt(rs.size()));
        if (basePlatform == null || phase != Phase.ROUND || !live) return any;
        Location to = aiming.get(p.getUniqueId()), safe = to != null ? safeGround(to.getX(), to.getZ()) : safeGround(any.getX(), any.getZ());
        if (safe == null) safe = any.clone();
        aiming.remove(p.getUniqueId());
        if (cannons()) {
            Location mouth = show.mouth(safe);
            if (mouth != null) {
                Shot s = new Shot();
                s.to = safe; s.end = ticks + 36;
                inAir.put(p.getUniqueId(), s);
                show.fire(mouth);
                return mouth;
            }
        }
        safe.setYaw(any.getYaw());
        return safe;
    }

    @Override
    protected void prepareGame() {
        stats.clear();
        life.clear();
        lastHitTick.clear();
        hitLog.clear();
        paidKills.clear();
        removedBlocks.clear();
        survive30Paid.clear();
        basePlatform = arena.region("platform");
        currentPlatform = basePlatform;
        double def = basePlatform != null ? basePlatform.minY() - 8 : 0;
        double cfgKill = gamePlugin.getConfig().getDouble("arena.kill-y", -1000);
        killY = cfgKill > -999 ? cfgKill : def;
        totalRounds = Math.max(1, gamePlugin.getConfig().getInt("game.rounds", 3));
        round = 0;
        for (UUID id : players) { stats.put(id, new RoundStats()); life.put(id, 0); }
        holes.clear();
        percent.clear();
        eventBag.clear();
        weapons = Weapon.plan(gamePlugin.getConfig().getStringList("game.weapons"), totalRounds, rnd);
        List<String> mods = gamePlugin.getConfig().getStringList("game.modifiers").stream().map(s -> s.toUpperCase(Locale.ROOT)).filter(MODIFIERS::contains).toList();
        modifiers = KingMath.plan(mods.isEmpty() ? List.of("NONE") : mods, totalRounds, rnd);
    }

    private List<String> modifiers = List.of("NONE");

    @Override
    protected void beginPlay() {
        World w = arena.world();
        if (show != null) show.clear();
        show = new RingShow(gamePlugin, new Location(w, basePlatform.centerX(), basePlatform.maxY(), basePlatform.centerZ()), Math.min(basePlatform.sizeX(), basePlatform.sizeZ()) / 2,
                gamePlugin.getConfig().getBoolean("cannon.enabled", true), this::paused);
        nl.kmc.kmccore.fx.Impulse.works(log);
        if (pusher != null) pusher.cancel();
        pusher = Bukkit.getScheduler().runTaskTimer(gamePlugin, this::pushTick, 1, 1);
        startRound(1);
    }

    // ── Rounds ────────────────────────────────────────────────────────────────

    private void startRound(int n) {
        round = n;
        phase = Phase.ROUND;
        var cfg = gamePlugin.getConfig();
        phaseStartTick = ticks;
        phaseEndTick = ticks + cfg.getInt("game.round-seconds", 90) * 20L;
        survive30Done = false;
        survive30Paid.clear();
        hitLog.clear();
        lastHitTick.clear();
        hillPaid.clear();
        hillHolder = null;
        hillContested = false;
        nextHillTick = ticks + 40;
        movedHill = null;
        nextHillMoveTick = ticks + moveEveryTicks();
        clearPickups();
        nextPickupTick = ticks + powerupSpawnTicks();
        currentPlatform = basePlatform;
        quiet();
        percent.clear();
        nextEvent = ticks + cfg.getInt("events.first-seconds", 16) * 20L;
        modifier = modifiers.get((n - 1) % modifiers.size());
        weapon = weapons.get((n - 1) % weapons.size());
        nextVanishTick = ticks + cfg.getInt("game.vanishing.interval-seconds", 5) * 20L;

        List<Location> spawns = arena.locs("spawns");
        int i = 0;
        away.clear();
        away.addAll(gone);
        for (UUID id : players) {
            stats.put(id, new RoundStats());             // also for who is away: he may come back during this round
            life.merge(id, 1, Integer::sum);
            clearDown(id);
            if (!isParticipant(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            respawnNowQuiet(p, spawns.get(i++ % spawns.size()));
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            UUID id = p.getUniqueId();
            p.sendTitle(api.tr(id, "knockout.round.title", n, totalRounds),
                    api.tr(id, "knockout.mod." + modifier.toLowerCase(Locale.ROOT)) + " §8| " + api.tr(id, "knockout.weapon." + weapon.id()), 5, 50, 10);
            p.sendMessage(api.tr(id, "knockout.weapon-line", api.tr(id, "knockout.weapon." + weapon.id()), api.tr(id, "knockout.weapon-tip." + weapon.id())));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.4f);
        }
        applyModifierStart();
    }

    /** Puts a player on a start position with weapon and protection (no respawn bookkeeping). */
    private void respawnNowQuiet(Player p, Location at) {
        p.setGameMode(GameMode.ADVENTURE);
        GamePlayerUtil.safeTeleport(p, at);
        p.setHealth(20);
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
        giveWeapon(p);
        protect(p.getUniqueId(), gamePlugin.getConfig().getInt("combat.spawn-protection-seconds", 3));
        applyModifierTo(p);
        show.percent(p, percentOf(p.getUniqueId()));
    }

    /** Who was away during (a part of) this round: that is no flawless round. */
    private final Set<UUID> away = new HashSet<>();

    /** Leaving right after a hit is no way to escape it: it counts as going down. */
    @Override
    protected void onPlayerLeft(UUID id) {
        away.add(id);
        Player p = Bukkit.getPlayer(id);
        if (phase != Phase.ROUND || p == null || nl.kmc.core.Ghosts.isOut(p) || recentAttacker(id, 3) == null) return;
        eliminate(p);
        downWhileAway(id);
    }

    @Override
    protected void onRespawn(Player p) {
        giveWeapon(p);
        applyModifierTo(p);
        if (show == null) return;
        percent.put(p.getUniqueId(), 0);
        show.percent(p, 0);
        if (event.equals("DARK") && ticks - evStart > 20) dark(p);
    }

    private void endRound() {
        phase = Phase.INTERMISSION;
        var cfg = gamePlugin.getConfig();
        clearModifier();
        clearPickups();
        quiet();

        // round winner(s): most eliminations, then fewest deaths
        List<UUID> in = new ArrayList<>();
        for (UUID id : players) if (isParticipant(id)) in.add(id);
        int bestKills = -1, bestDeaths = Integer.MAX_VALUE;
        for (UUID id : in) {
            RoundStats s = stats.getOrDefault(id, new RoundStats());
            if (s.kills > bestKills || (s.kills == bestKills && s.deaths < bestDeaths)) {
                bestKills = s.kills;
                bestDeaths = s.deaths;
            }
        }
        List<UUID> winners = new ArrayList<>();
        for (UUID id : in) {
            RoundStats s = stats.getOrDefault(id, new RoundStats());
            if (s.kills == bestKills && s.deaths == bestDeaths && bestKills >= 0) winners.add(id);
        }
        for (UUID id : winners) act("rw:" + round + ":" + id, id, "win");
        // perfect round: played the whole round without going down
        for (UUID id : in) if (!away.contains(id) && stats.getOrDefault(id, new RoundStats()).deaths == 0) act("perfect:" + round + ":" + id, id, "perfect");

        // everybody back in the game for the next round / the end
        for (UUID id : players) clearDown(id);
        for (UUID id : in) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) { p.getInventory().clear(); respawnNow(p); }
        }

        String names = winners.isEmpty() ? "-" : String.join(", ", winners.stream().map(this::nameOf).toList());
        for (Player v : Bukkit.getOnlinePlayers())
            v.sendMessage(api.tr(v.getUniqueId(), "knockout.round.over", round, names, bestKills));

        if (round >= totalRounds) { end(); return; }
        phaseStartTick = ticks;
        phaseEndTick = ticks + cfg.getInt("game.intermission-seconds", 8) * 20L;
    }

    // ── Loop ──────────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        if (phase == Phase.INTERMISSION) {
            long left = Math.max(0, phaseEndTick - ticks) / 20;
            bar("§c§lKNOCKOUT KINGS §8| §7Ronde " + (round + 1) + " start over §e" + left + "s", 1, BarColor.YELLOW);
            if (ticks >= phaseEndTick) startRound(round + 1);
            return;
        }

        long left = Math.max(0, phaseEndTick - ticks);
        // shrink + vanish + survive bonus
        if ("SHRINKING_ARENA".equals(modifier)) updateShrink();
        if ("VANISHING_PLATFORMS".equals(modifier)) vanishStep();
        if ("SPLIT".equals(modifier)) splitStep();
        if ("RECORD_PLAYER".equals(modifier)) recordStep();
        flightStep();
        aimStep();
        eventStep();
        if (ticks % 20 == 0) crownStep();
        show.tick(activePlayers());
        hillStep();
        powerupStep();
        if (!survive30Done && left <= 30 * 20L) {
            survive30Done = true;
            for (UUID id : players) {
                RoundStats s = stats.get(id);
                if (isActive(id) && !away.contains(id) && s != null && s.deaths == 0)
                    act("s30:" + round + ":" + id, id, "late");
            }
        }

        // falls
        Region plat = currentPlatform;
        List<Player> out = new ArrayList<>();
        for (UUID id : players) {
            if (!isActive(id) || inAir.containsKey(id)) continue;
            Player p = Bukkit.getPlayer(id);
            Location l = p.getLocation();
            boolean outside = !basePlatform.containsXZ(l.getX(), l.getZ()) && (l.getY() < plat.maxY() - 1.5 || ((org.bukkit.entity.Entity) p).isOnGround());   // or standing on something beside it
            if (ticks - lastHitTick.getOrDefault(id, -1000L) < 40 && !plat.containsXZ(l.getX() + Math.signum(l.getX() - plat.centerX()), l.getZ() + Math.signum(l.getZ() - plat.centerZ()))) nearEdge.put(id, ticks);
            if (l.getY() < killY || (outside && !isProtected(id))) out.add(p);
        }
        for (Player p : out) eliminate(p);

        if (ticks % 10 == 0 && "SHRINKING_ARENA".equals(modifier)) drawBorder();
        long secs = left / 20;
        bar("§c§lKNOCKOUT KINGS §8| §7Ronde §f" + round + "/" + totalRounds + " §8| §e" + mmss(secs)
                        + " §8| §7" + api.tr(players.isEmpty() ? UUID.randomUUID() : players.get(0),
                        "knockout.mod." + modifier.toLowerCase(Locale.ROOT)),
                (double) left / Math.max(1, phaseEndTick - phaseStartTick), secs <= 15 ? BarColor.RED : BarColor.BLUE);
        if (ticks >= phaseEndTick) endRound();
    }

    public static final List<String> MODIFIERS = List.of("NONE", "LOW_GRAVITY", "POWER_KNOCKBACK", "VANISHING_PLATFORMS", "SHRINKING_ARENA", "RECORD_PLAYER", "SPLIT");

    /** The ring turns like a record: slowly at first, faster towards the end, and the other way round halfway. */
    private void recordStep() {
        long age = ticks - phaseStartTick, all = phaseEndTick - phaseStartTick;
        if (age < 40) return;
        if (spinSpeed == 0) show.record(true);
        double full = gamePlugin.getConfig().getDouble("game.record-speed", 0.011), t = age / (double) all;
        spinSpeed = (t < 0.5 ? 1 : -1) * full * (0.7 + 0.6 * t) * Math.min(1, Math.max(0.05, Math.abs(t - 0.5) * 12));
        if (ticks % 4 == 0) show.spin(spinSpeed * 4, 4);
    }

    /** Sets the modifier of the round that is running, right now (/knockout chaos <modifier>). @return a message for the admin */
    public String forceModifier(String name) {
        String m = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (!MODIFIERS.contains(m)) return "§cOnbekende modifier. Kies uit: " + String.join(", ", MODIFIERS).toLowerCase(Locale.ROOT);
        if (phase != Phase.ROUND || !live) return "§cEr is geen ronde bezig.";
        clearModifier();
        currentPlatform = basePlatform;
        spinSpeed = 0; split = false; movedHill = null;
        show.record(false);
        modifier = m;
        if (m.equals("SPLIT") || m.equals("RECORD_PLAYER")) { phaseEndTick = ticks + (phaseEndTick - phaseStartTick); phaseStartTick = ticks; }     // these two follow the clock of the round
        nextVanishTick = ticks + 20;
        applyModifierStart();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            applyModifierTo(p);
            p.sendTitle("", api.tr(p.getUniqueId(), "knockout.mod." + m.toLowerCase(Locale.ROOT)), 5, 40, 10);
        }
        return "§aModifier §e" + m + "§a staat aan voor de rest van deze ronde.";
    }

    private boolean suddenDeath() {
        if (!live || phase != Phase.ROUND) return false;
        int sd = gamePlugin.getConfig().getInt("game.sudden-death-seconds", 15);
        return sd > 0 && phaseEndTick - ticks <= sd * 20L;
    }

    /** When somebody last held the hill, last knocked somebody off, and was last hit to the very edge without falling. */
    private final Map<UUID, Long> lastHolding = new HashMap<>(), lastKnockout = new HashMap<>(), nearEdge = new HashMap<>();

    // ── Hits, eliminations ────────────────────────────────────────────────────

    @Override
    protected boolean onPlayerHit(Player attacker, Player victim, EntityDamageByEntityEvent e) {
        e.setCancelled(true);
        if (phase != Phase.ROUND || !live) return true;
        UUID a = attacker.getUniqueId(), v = victim.getUniqueId();
        if (!isActive(a) || !isActive(v) || isProtected(v) || a.equals(v)) return true;
        if (!friendlyFire() && teamId(a).equals(teamId(v))) return true;
        if (isProtected(a)) { /* attacking ends your own protection */ protect(a, 0); }

        hit(attacker, victim, false);
        return true;
    }

    private Weapon weapon = Weapon.STICK;
    private List<Weapon> weapons = List.of(Weapon.STICK);
    private final Map<UUID, Integer> percent = new HashMap<>();
    private final Map<UUID, Long> nextBlow = new HashMap<>(), fishUntil = new HashMap<>();

    private int percentOf(UUID id) { return percent.getOrDefault(id, 0); }

    private void addPercent(Player p, int more) {
        int n = Math.min(gamePlugin.getConfig().getInt("game.percent.max", 200), percentOf(p.getUniqueId()) + more);
        percent.put(p.getUniqueId(), n);
        if (show != null) show.percent(p, n);
    }

    /** A blow lands (or a hook pulls): the percentage goes up, and the higher it is, the further he flies. */
    private void hit(Player attacker, Player victim, boolean pull) {
        var cfg = gamePlugin.getConfig();
        UUID a = attacker.getUniqueId(), v = victim.getUniqueId();
        if (show == null || inAir.containsKey(v) || inAir.containsKey(a) || held.containsKey(v)) return;
        Weapon with = ticks < fishUntil.getOrDefault(a, 0L) ? Weapon.FISH : weapon;
        if (ticks < nextBlow.getOrDefault(a, 0L)) { attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_ATTACK_WEAK, 0.7f, 0.8f); return; }
        if (ticks - lastHitTick.getOrDefault(v, -1000L) < cfg.getInt("game.hit-cooldown-ticks", 8)) return;
        lastHitTick.put(v, ticks);
        nextBlow.put(a, ticks + with.wait);
        addPercent(victim, with.percent);

        double kb = cfg.getDouble("game.knockback", 1.15) * with.power * KingMath.far(percentOf(v), cfg.getDouble("game.percent.at-zero", 0.75), cfg.getDouble("game.percent.per-hundred", 0.8));
        if ("POWER_KNOCKBACK".equals(modifier)) kb *= cfg.getDouble("game.power-knockback-multiplier", 1.6);
        if (attacker.isSprinting()) kb *= 1.2;
        kb *= FieldPowerups.knockbackFactor(ticks < punchUntil.getOrDefault(a, 0L), ticks < heavyUntil.getOrDefault(v, 0L),
                cfg.getDouble("powerups.punch-multiplier", 1.6), cfg.getDouble("powerups.heavy-multiplier", 0.5));
        kb = Math.min(kb, 3.6);
        Vector dir = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
        if (dir.lengthSquared() < 1e-4) dir = attacker.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
        if (pull) dir.multiply(-1);
        dir.normalize().multiply(kb);
        dir.setY(cfg.getDouble("game.knockback-vertical", 0.42) * with.lift);

        World w = victim.getWorld();
        Location at = victim.getLocation();
        noteAttack(a, v);
        hitLog.computeIfAbsent(v, k -> new LinkedHashMap<>()).put(a, ticks);
        if (!pull) show.swing(attacker, victim, with);
        switch (with) {
            case PAN -> w.playSound(at, Sound.BLOCK_BELL_USE, 1.4f, 0.7f);
            case HAMMER -> w.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.3f, 0.9f);
            case PILLOW -> { w.playSound(at, Sound.BLOCK_WOOL_HIT, 1.6f, 0.8f); w.spawnParticle(Particle.ITEM, at.clone().add(0, 1.2, 0), 10, 0.3, 0.3, 0.3, 0.08, new ItemStack(Material.FEATHER)); }
            case FISH -> { w.playSound(at, Sound.ENTITY_SLIME_ATTACK, 1.6f, 1.3f); w.spawnParticle(Particle.SPLASH, at.clone().add(0, 1.2, 0), 25, 0.3, 0.3, 0.3, 0.1); }
            default -> { }
        }
        w.playSound(at, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.1f);
        w.spawnParticle(Particle.CRIT, at.clone().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.1);
        boolean heavy = kb >= cfg.getDouble("game.heavy-hit", 1.9);
        show.fx.shockwave(at, heavy ? 4.5 : 1.8, heavy ? 16 : 10, heavy ? Material.MAGMA_BLOCK : Material.POLISHED_DEEPSLATE);
        if (!heavy) { launch(victim, dir); return; }
        // everything stands still for a moment, then he goes
        held.put(v, new Held(dir, ticks + 6));
        victim.setVelocity(new Vector());
        attacker.setVelocity(new Vector());
        w.spawnParticle(Particle.FLASH, at.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
        w.playSound(at, Sound.ITEM_TRIDENT_THUNDER, 0.7f, 1.8f);
        show.fx.crack(at, 2.5, 30, Material.ORANGE_CONCRETE);
    }

    private record Held(Vector go, long until) { }
    private final Map<UUID, Held> held = new HashMap<>();
    /** Who is flying after a blow: his speed as we reckon it, and until when. */
    private static final class Flight { double x, z; long until, from; }
    private final Map<UUID, Flight> flying = new HashMap<>();

    private void launch(Player p, Vector go) {
        p.setVelocity(go);
        Flight f = new Flight();
        f.x = go.getX(); f.z = go.getZ(); f.from = ticks; f.until = ticks + 40;
        flying.put(p.getUniqueId(), f);
    }

    private final Map<UUID, Long> shoved = new HashMap<>();

    /** Something of the arena pushes somebody, at most once a second. */
    private void shove(Player p, Vector go) {
        UUID id = p.getUniqueId();
        if (!isActive(id) || isProtected(id) || inAir.containsKey(id) || held.containsKey(id) || ticks - shoved.getOrDefault(id, -1000L) < 20) return;
        shoved.put(id, ticks);
        launch(p, go);
        addPercent(p, 5);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.7f);
    }

    private void flightStep() {
        for (Iterator<Map.Entry<UUID, Held>> it = held.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !isActive(en.getKey())) { it.remove(); continue; }
            if (ticks < en.getValue().until()) { p.setVelocity(new Vector(0, 0.04, 0)); continue; }
            it.remove();
            launch(p, en.getValue().go());
        }
        for (Iterator<Map.Entry<UUID, Flight>> it = flying.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Flight f = en.getValue();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !isActive(en.getKey()) || ticks > f.until || ticks - f.from > 6 && ((org.bukkit.entity.Entity) p).isOnGround()) { it.remove(); continue; }
            Location l = p.getLocation();
            World w = l.getWorld();
            double speed = Math.hypot(f.x, f.z);
            if (speed > 0.25) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l.clone().add(0, 0.8, 0), 2, 0.12, 0.2, 0.12, 0.005);
            if (speed > 0.9) w.spawnParticle(Particle.FLAME, l.clone().add(0, 0.8, 0), 3, 0.15, 0.25, 0.15, 0.01);
            if (speed > 0.3) {
                double reach = 0.35 + Math.min(1.2, speed);
                boolean wx = wall(w, l, Math.signum(f.x) * reach * Math.abs(f.x) / speed, 0), wz = wall(w, l, 0, Math.signum(f.z) * reach * Math.abs(f.z) / speed), both = wall(w, l, f.x / speed * reach, f.z / speed * reach);
                if (wx || wz || both) {
                    double[] back = KingMath.bounce(f.x, f.z, wx, wz, 0.9);
                    double least = Math.max(0.55, Math.hypot(back[0], back[1])) / Math.hypot(back[0], back[1]);
                    f.x = back[0] * least; f.z = back[1] * least;
                    p.setVelocity(new Vector(f.x, 0.38, f.z));
                    w.playSound(l, Sound.BLOCK_SLIME_BLOCK_HIT, 2f, 0.6f);
                    show.fx.shockwave(l, 2.4, 10, Material.SLIME_BLOCK);
                    addPercent(p, 4);
                    continue;
                }
            }
            f.x *= 0.91 * 0.91; f.z *= 0.91 * 0.91;
        }
    }

    private static boolean wall(World w, Location l, double dx, double dz) {
        if (dx == 0 && dz == 0) return false;
        double x = l.getX() + dx, z = l.getZ() + dz;
        return !w.getBlockAt((int) Math.floor(x), (int) Math.floor(l.getY() + 0.6), (int) Math.floor(z)).isPassable() && !w.getBlockAt((int) Math.floor(x), (int) Math.floor(l.getY() + 1.4), (int) Math.floor(z)).isPassable();
    }

    /** The rod: whoever is on the hook comes towards you. */
    @EventHandler(ignoreCancelled = true)
    public void onHook(org.bukkit.event.player.PlayerFishEvent e) {
        if (!getState().isRunning() || !isParticipant(e.getPlayer().getUniqueId()) || e.getState() != org.bukkit.event.player.PlayerFishEvent.State.CAUGHT_ENTITY || !(e.getCaught() instanceof Player victim)) return;
        e.setCancelled(true);
        e.getHook().remove();
        Player p = e.getPlayer();
        UUID a = p.getUniqueId(), v = victim.getUniqueId();
        if (phase != Phase.ROUND || !live || !isActive(a) || !isActive(v) || isProtected(v) || a.equals(v) || !friendlyFire() && teamId(a).equals(teamId(v))) return;
        if (isProtected(a)) protect(a, 0);
        hit(p, victim, true);
        p.playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.8f);
    }

    // ── Back out of the cannon ────────────────────────────────────────────────

    private RingShow show;
    private org.bukkit.scheduler.BukkitTask pusher;
    /** Who is out and choosing where to land. */
    private final Map<UUID, Location> aiming = new HashMap<>();
    private static final class Shot { Location to; long end; }
    private final Map<UUID, Shot> inAir = new HashMap<>();

    private boolean cannons() { return gamePlugin.getConfig().getBoolean("cannon.enabled", true) && show != null && live && phase == Phase.ROUND; }

    /** The top of the platform at this spot, or null when there is no floor (any more). */
    private Location ground(double x, double z) {
        Region plat = currentPlatform != null ? currentPlatform : basePlatform;
        World w = arena.world();
        if (w == null || !plat.containsXZ(x, z)) return null;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), top = (int) Math.ceil(basePlatform.maxY()) - 1;
        if (!w.getBlockAt(bx, top, bz).isSolid() || !w.getBlockAt(bx, top + 1, bz).isPassable()) return null;
        return new Location(w, x, basePlatform.maxY(), z);
    }

    /** The nearest spot with floor around it to come back on. */
    private Location safeGround(double x, double z) {
        for (double far = 0; far < Math.max(basePlatform.sizeX(), basePlatform.sizeZ()); far += 1)
            for (int i = 0; i < (far == 0 ? 1 : 12); i++) {
                double a = i * Math.PI / 6, px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
                Location l = ground(px, pz);
                if (l != null && ground(px + 1, pz) != null && ground(px - 1, pz) != null && ground(px, pz + 1) != null && ground(px, pz - 1) != null) return l;
            }
        return null;
    }

    private void aimStep() {
        for (UUID id : List.copyOf(aiming.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !nl.kmc.core.Ghosts.isOut(p)) { if (p == null) aiming.remove(id); continue; }
            Location eye = p.getEyeLocation();
            Vector d = eye.getDirection();
            if (d.getY() < -0.05 && eye.getY() > basePlatform.maxY()) {
                double far = (basePlatform.maxY() - eye.getY()) / d.getY();
                Location to = safeGround(Math.max(basePlatform.minX() + 1.5, Math.min(basePlatform.maxX() - 1.5, eye.getX() + d.getX() * far)), Math.max(basePlatform.minZ() + 1.5, Math.min(basePlatform.maxZ() - 1.5, eye.getZ() + d.getZ() * far)));
                if (to != null) aiming.put(id, to);
            }
            Location to = aiming.get(id);
            if (ticks % 4 != 0) continue;
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI / 7 + ticks * 0.05;
                p.spawnParticle(Particle.DUST, to.getX() + Math.cos(a) * 1.3, to.getY() + 0.15, to.getZ() + Math.sin(a) * 1.3, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.LIME, 1.8f), true);
            }
            if (ticks % 20 == 0) actionBar(p, api.tr(id, "knockout.cannon.aim"));
        }
        for (Iterator<Map.Entry<UUID, Shot>> it = inAir.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Shot s = en.getValue();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || nl.kmc.core.Ghosts.isOut(p)) { it.remove(); continue; }
            Location l = p.getLocation();
            long left = s.end - ticks;
            if (left == 34 || left == 20 || left == 10) {                                  // where he is now decides the rest of the way
                double[] v = nl.kmc.kmccore.fx.FxMath.throwTo(s.to.getX() - l.getX(), s.to.getY() - l.getY(), s.to.getZ() - l.getZ(), (int) left);
                p.setVelocity(new Vector(v[0], v[1], v[2]));
            }
            l.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l.clone().add(0, 0.6, 0), 2, 0.1, 0.1, 0.1, 0.005);
            boolean lands = left < 14 && ((org.bukkit.entity.Entity) p).isOnGround();
            if (left > 0 && !lands) continue;
            it.remove();
            Location to = ground(s.to.getX(), s.to.getZ()) != null ? s.to : safeGround(s.to.getX(), s.to.getZ());
            if (to != null && (ground(l.getX(), l.getZ()) == null || l.distanceSquared(to) > 16)) { to = to.clone(); to.setYaw(l.getYaw()); to.setPitch(l.getPitch()); p.teleport(to); }
            p.setFallDistance(0);
            Location at = p.getLocation();
            show.fx.shockwave(at, 4, 14, Material.GOLD_BLOCK);
            at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.2f, 1f);
            protect(en.getKey(), 1);
        }
    }

    // ── What the arena does to you ────────────────────────────────────────────

    static final List<String> EVENTS = List.of("WIND", "TILT", "SHEEP", "DARK");
    private String event = "";
    private double evX, evZ;
    private long evStart, nextEvent;
    private RingShow.Act act;
    private final List<String> eventBag = new ArrayList<>();

    private void eventStep() {
        var cfg = gamePlugin.getConfig();
        if (event.isEmpty()) {
            if (!cfg.getBoolean("events.enabled", true) || ticks < nextEvent || phaseEndTick - ticks < 160) return;
            if (eventBag.isEmpty()) {
                for (String s : cfg.getStringList("events.kinds")) if (EVENTS.contains(s.toUpperCase(Locale.ROOT))) eventBag.add(s.toUpperCase(Locale.ROOT));
                Collections.shuffle(eventBag, rnd);
                if (eventBag.isEmpty()) return;
            }
            begin(eventBag.removeLast());
            return;
        }
        long age = ticks - evStart;
        World w = arena.world();
        switch (event) {
            case "WIND" -> {
                boolean blows = age >= 50;
                for (int i = 0; i < (blows ? 16 : 5); i++) {
                    double s = (rnd.nextDouble() - 0.5) * basePlatform.sizeX(), far = (rnd.nextDouble() - 0.5) * basePlatform.sizeX();
                    w.spawnParticle(Particle.CLOUD, show.middle.clone().add(evX * far - evZ * s, 0.4 + rnd.nextDouble() * 2.5, evZ * far + evX * s), 0, evX, 0.02, evZ, blows ? 1.1 : 0.3, null, true);
                }
                if (blows && age % 20 == 10) w.playSound(show.middle, Sound.ENTITY_BREEZE_WIND_BURST, 3f, 0.6f);
                if (age >= 50 + cfg.getInt("events.wind-seconds", 4) * 20L) stopEvent();
            }
            case "TILT" -> {
                if (age >= 40) for (int i = 0; i < 8; i++) {
                    double s = (rnd.nextDouble() - 0.5) * basePlatform.sizeX();
                    w.spawnParticle(Particle.LAVA, show.middle.clone().add(evX * basePlatform.sizeX() / 2 - evZ * s, 0.2, evZ * basePlatform.sizeZ() / 2 + evX * s), 1, 0.2, 0, 0.2, 0);
                }
                if (age == 40) act = show.rocks(evX, evZ, cfg.getInt("events.tilt-seconds", 10) * 20, this::shove);
                if (age > 40 && act == null) stopEvent();
            }
            case "SHEEP" -> {
                if (age < 40 && age % 10 == 0) w.playSound(show.middle.clone().add(-evX * show.half, 0, -evZ * show.half), Sound.ENTITY_SHEEP_AMBIENT, 3f, 0.7f);
                if (age == 40) act = show.sheep(evX, evZ, this::shove);
                if (age > 40 && act == null) stopEvent();
            }
            case "DARK" -> {
                if (age == 20) for (Player p : activePlayers()) dark(p);
                if (age >= 20 + cfg.getInt("events.dark-seconds", 9) * 20L) stopEvent();
            }
            default -> stopEvent();
        }
        if (act != null && !act.run(activePlayers())) { act.end(); act = null; }
    }

    private void begin(String kind) {
        event = kind;
        evStart = ticks;
        int side = rnd.nextInt(4);
        evX = side == 0 ? 1 : side == 1 ? -1 : 0;
        evZ = side == 2 ? 1 : side == 3 ? -1 : 0;
        shout("knockout.event." + kind.toLowerCase(Locale.ROOT), kind.equals("DARK") ? null : new double[]{evX, evZ});
    }

    /** Ends what is going on and plans the next one. */
    private void stopEvent() {
        if (event.equals("DARK")) {
            if (show != null) show.eyesOff();
            for (UUID id : players) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || nl.kmc.core.Ghosts.isOut(p)) continue;
                p.removePotionEffect(PotionEffectType.INVISIBILITY);
                p.removePotionEffect(PotionEffectType.DARKNESS);
                showHand(p, p.getInventory().getItemInMainHand());
            }
        }
        if (act != null) { act.end(); act = null; }
        event = "";
        nextEvent = ticks + gamePlugin.getConfig().getInt("events.every-seconds", 14) * 20L;
    }

    private void dark(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 400, 0, false, false, false));
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 400, 0, false, false, false));
        show.eyes(p);
        showHand(p, new ItemStack(Material.AIR));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
    }

    private static void showHand(Player p, ItemStack it) {
        for (Player v : p.getWorld().getPlayers()) if (v != p) v.sendEquipmentChange(p, org.bukkit.inventory.EquipmentSlot.HAND, it);
    }

    /** Which way the floor and the wind carry somebody at this spot, in blocks per tick. */
    private double[] drift(Player p) {
        double x = p.getX() - show.middle.getX(), z = p.getZ() - show.middle.getZ(), h = p.getY() - show.middle.getY(), dx = 0, dz = 0;
        if (h < -0.6 || h > 6 || !basePlatform.containsXZ(p.getX(), p.getZ())) return new double[2];
        if (spinSpeed != 0 && Math.hypot(x, z) < show.half) { dx += z * spinSpeed; dz -= x * spinSpeed; }
        long age = ticks - evStart;
        double push = event.equals("WIND") && age >= 50 ? 0.19 : event.equals("TILT") && age >= 40 ? Math.min(0.13, (age - 40) * 0.002) : 0;
        if (p.isSneaking()) push *= 0.5;
        return new double[]{dx + evX * push, dz + evZ * push};
    }

    private void pushTick() {
        if (!live || phase != Phase.ROUND || show == null || paused()) return;
        for (Player p : activePlayers()) {
            if (inAir.containsKey(p.getUniqueId()) || held.containsKey(p.getUniqueId())) continue;
            double[] d = drift(p);
            if (d[0] == 0 && d[1] == 0) continue;
            boolean ground = ((org.bukkit.entity.Entity) p).isOnGround();
            nl.kmc.kmccore.fx.Impulse.send(p, nl.kmc.kmccore.fx.FxMath.keep(d[0], ground), 0, nl.kmc.kmccore.fx.FxMath.keep(d[1], ground));
        }
    }

    /** A title for everybody, with an arrow that points the way he sees it. */
    private void shout(String key, double[] way) {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            String arrow = "";
            if (way != null) {
                double a = Math.toDegrees(Math.atan2(-way[0], way[1])) - p.getLocation().getYaw();
                arrow = " " + new String[]{"⬆", "⬈", "➡", "⬊", "⬇", "⬋", "⬅", "⬉"}[(int) Math.floorMod(Math.round(a / 45), 8)];
            }
            p.sendTitle(api.tr(id, key + ".title") + arrow, api.tr(id, key + ".sub"), 3, 40, 8);
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.2f);
        }
    }

    /** Starts one of the events right now (/knockout event <name>). @return a message for the admin */
    public String forceEvent(String name) {
        String m = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (!EVENTS.contains(m)) return "§cOnbekend event. Kies uit: " + String.join(", ", EVENTS).toLowerCase(Locale.ROOT);
        if (phase != Phase.ROUND || !live) return "§cEr is geen ronde bezig.";
        stopEvent();
        begin(m);
        return "§aEvent §e" + m + "§a begint.";
    }

    /** The one with the most points wears the crown; nobody does when two have the same. */
    private void crownStep() {
        UUID best = null;
        int most = 0;
        boolean shared = false;
        for (UUID id : players) {
            if (!isParticipant(id)) continue;
            int n = book.player(id);
            if (n > most) { most = n; best = id; shared = false; } else if (n == most) shared = true;
        }
        if (best == null || shared || best.equals(show.king())) return;                    // a tie: who has it keeps it
        Player p = Bukkit.getPlayer(best);
        if (p == null || !isActive(best)) return;
        show.crown(p);
        for (UUID id : players) { Player v = Bukkit.getPlayer(id); if (v != null) actionBar(v, api.tr(id, "knockout.crown", nameOf(best))); }
    }

    /** Everything about one round that must not go on into the next. */
    private void quiet() {
        held.clear(); flying.clear(); inAir.clear(); aiming.clear(); shoved.clear(); fishUntil.clear(); nextBlow.clear();
        stopEvent();
        spinSpeed = 0;
        split = false;
        if (show != null) show.record(false);
    }

    /** A player fell off: credit the last valid attacker once and send the player to the respawn flow. */
    private void eliminate(Player victim) {
        UUID v = victim.getUniqueId();
        var cfg = gamePlugin.getConfig();
        int window = cfg.getInt("game.attribution-seconds", 6);
        UUID killer = recentAttacker(v, window);
        if (killer != null && (!isParticipant(killer) || killer.equals(v))) killer = null;
        String key = round + ":" + v + ":" + life.getOrDefault(v, 0);

        RoundStats vs = stats.computeIfAbsent(v, k -> new RoundStats());
        vs.deaths++;

        if (killer != null) {
            long now = ticks;
            long farmWindow = cfg.getInt("game.farm-window-seconds", 20) * 20L;
            int farmMax = Math.max(1, cfg.getInt("game.farm-max-kills", 1));
            String pair = killer + ">" + v;
            List<Long> paid = paidKills.computeIfAbsent(pair, k -> new ArrayList<>());
            paid.removeIf(t -> now - t > farmWindow);
            if (paid.size() >= farmMax) {
                log.warning("[KnockoutKings] farm limit: " + nameOf(killer) + " > " + nameOf(v)
                        + " (" + paid.size() + " paid within " + (farmWindow / 20) + "s) — no points");
            } else if (act("elim:" + key, killer, "knockout")) {
                if (now - lastHolding.getOrDefault(v, -1000L) <= 80) act("king:" + key, killer, "king");
                if (now - lastKnockout.getOrDefault(killer, -1000L) <= 100) act("double:" + key, killer, "double");
                lastKnockout.put(killer, now);
                if (isActive(killer) && now - nearEdge.getOrDefault(killer, -1000L) <= 100 && now - nearEdge.getOrDefault(killer, -1000L) > 10) act("comeback:" + key, killer, "comeback");
                paid.add(now);
                stats.computeIfAbsent(killer, k -> new RoundStats()).kills++;
                Player kp = Bukkit.getPlayer(killer);
                if (kp != null) actionBar(kp, api.tr(killer, "knockout.kill", victim.getName()));
                try { api.games().announceElimination(v, killer, registration.getId()); } catch (Throwable ignored) { }
            }
            // assists: everybody else who hit the victim inside the assist window, once each
            int aw = cfg.getInt("game.assist-window-seconds", 6);
            Map<UUID, Long> hits = hitLog.getOrDefault(v, Map.of());
            for (var en : hits.entrySet()) {
                UUID helper = en.getKey();
                if (helper.equals(killer) || helper.equals(v) || !isParticipant(helper)) continue;
                if (ticks - en.getValue() > aw * 20L) continue;
                if (act("assist:" + key + ":" + helper, helper, "assist")) {
                    stats.computeIfAbsent(helper, k -> new RoundStats()).assists++;
                }
            }
        }
        hitLog.remove(v);
        down(victim, killer);
        life.merge(v, 1, Integer::sum);
        held.remove(v);
        flying.remove(v);
        inAir.remove(v);
        Location start = safeGround(show.middle.getX(), show.middle.getZ());
        if (!cannons() || suddenDeath() || start == null) return;
        aiming.put(v, start);
        Location view = show.middle.clone().add(0, 17, -11);
        view.setPitch(57);
        victim.teleport(view);                                                              // from here he looks where he wants to land
    }

    // ── Weapon ────────────────────────────────────────────────────────────────

    private void giveWeapon(Player p) {
        p.getInventory().clear();
        Weapon now = ticks < fishUntil.getOrDefault(p.getUniqueId(), 0L) ? Weapon.FISH : weapon;
        ItemStack stick = new ItemStack(now.item);
        ItemMeta m = stick.getItemMeta();
        m.setDisplayName(api.tr(p.getUniqueId(), "knockout.weapon." + now.id()));
        m.addEnchant(Enchantment.KNOCKBACK, 2, true);
        m.setUnbreakable(true);
        stick.setItemMeta(m);
        p.getInventory().setItem(0, stick);
    }

    // ── Modifiers ─────────────────────────────────────────────────────────────

    private void applyModifierStart() {
        for (Player p : activePlayers()) applyModifierTo(p);
    }

    private void applyModifierTo(Player p) {
        if (!"LOW_GRAVITY".equals(modifier) || phase != Phase.ROUND) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, Integer.MAX_VALUE, 2, false, false, false));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, Integer.MAX_VALUE, 0, false, false, false));
    }

    private void clearModifier() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.removePotionEffect(PotionEffectType.JUMP_BOOST);
            p.removePotionEffect(PotionEffectType.SLOW_FALLING);
        }
        restoreBlocks();
        currentPlatform = basePlatform;
    }

    // ── Power-ups on the platform ─────────────────────────────

    private boolean powerupsOn() { return gamePlugin.getConfig().getBoolean("powerups.enabled", true); }

    private long powerupSpawnTicks() { return Math.max(3, gamePlugin.getConfig().getInt("powerups.spawn-seconds", 12)) * 20L; }

    /** Every powerups.spawn-seconds a new one lands on the platform (at most powerups.max-on-field at a time); walking over one picks it up. */
    private void powerupStep() {
        if (!powerupsOn() || arena.world() == null) return;
        var cfg = gamePlugin.getConfig();
        if (ticks >= nextPickupTick) {
            nextPickupTick = ticks + powerupSpawnTicks();
            if (pickups.size() < Math.max(1, cfg.getInt("powerups.max-on-field", 2))) spawnPickup();
        }
        for (Iterator<Pickup> it = pickups.iterator(); it.hasNext(); ) {
            Pickup pk = it.next();
            arena.world().spawnParticle(Particle.END_ROD, pk.at.clone().add(0, 0.6, 0), 2, 0.2, 0.3, 0.2, 0.01);
            for (UUID id : players) {
                if (!isActive(id)) continue;
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                Location l = p.getLocation();
                if (!FieldPowerups.inReach(l.getX(), l.getY(), l.getZ(), pk.at.getX(), pk.at.getY(), pk.at.getZ(), 1.3)) continue;
                apply(p, pk.kind);
                if (pk.item != null) pk.item.remove();
                it.remove();
                break;
            }
        }
    }

    private void spawnPickup() {
        Region plat = currentPlatform != null ? currentPlatform : basePlatform;
        var kind = FieldPowerups.pickKind(gamePlugin.getConfig().getStringList("powerups.kinds"), rnd);
        if (plat == null || kind == null) return;
        double[] s = FieldPowerups.spot(plat.minX(), plat.maxX(), plat.minZ(), plat.maxZ(), 2, rnd);
        Location floor = safeGround(s[0], s[1]);
        if (floor == null) return;
        s = new double[]{floor.getX(), floor.getZ()};
        Pickup pk = new Pickup();
        pk.kind = kind;
        pk.at = new Location(arena.world(), s[0], plat.maxY() + 0.2, s[1]);
        Material icon = switch (kind) {
            case SPEED -> Material.SUGAR;
            case JUMP -> Material.RABBIT_FOOT;
            case HEAVY -> Material.IRON_BOOTS;
            case PUNCH -> Material.BLAZE_POWDER;
            case FISH -> Material.COD;
        };
        pk.item = arena.world().dropItem(pk.at, new ItemStack(icon), i -> {
            i.setGravity(false);
            i.setVelocity(new Vector(0, 0, 0));
            i.setPickupDelay(Integer.MAX_VALUE);
            i.setUnlimitedLifetime(true);
            i.setCustomNameVisible(true);
            i.customName(net.kyori.adventure.text.Component.text(kind.id.toUpperCase(Locale.ROOT), net.kyori.adventure.text.format.NamedTextColor.AQUA));
        });
        pickups.add(pk);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            actionBar(p, api.tr(p.getUniqueId(), "knockout.power.spawned", api.tr(p.getUniqueId(), "knockout.power." + kind.id)));
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.5f);
        }
    }

    private void apply(Player p, FieldPowerups.Kind kind) {
        var cfg = gamePlugin.getConfig();
        int secs = Math.max(2, cfg.getInt("powerups.duration-seconds", 8));
        UUID id = p.getUniqueId();
        switch (kind) {
            case SPEED -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, secs * 20, 1, false, true, true));
            case JUMP -> p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, secs * 20, 2, false, true, true));
            case HEAVY -> heavyUntil.put(id, ticks + secs * 20L);
            case PUNCH -> punchUntil.put(id, ticks + secs * 20L);
            case FISH -> {
                fishUntil.put(id, ticks + secs * 20L);
                giveWeapon(p);
                final int nr = round;
                show.fx.later(secs * 20 + 2, () -> { if (live && phase == Phase.ROUND && round == nr && isActive(id) && ticks >= fishUntil.getOrDefault(id, 0L)) giveWeapon(p); });
            }
        }
        actionBar(p, api.tr(id, "knockout.power.got", api.tr(id, "knockout.power." + kind.id), secs));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0);
    }

    private void clearPickups() {
        for (Pickup pk : pickups) if (pk.item != null) pk.item.remove();
        pickups.clear();
        punchUntil.clear();
        heavyUntil.clear();
    }

    // ── King of the hill ─────────────────────────────────────

    private boolean hillOn() { return gamePlugin.getConfig().getBoolean("hill.enabled", true); }

    private long moveEveryTicks() { return Math.max(0, gamePlugin.getConfig().getInt("hill.move-seconds", 0)) * 20L; }

    /** The hill where it is now: the start position, or where it has moved to (hill.move-seconds). */
    private Region hill() {
        Region base = baseHill();
        return base == null ? null : movedHill != null ? movedHill : base;
    }

    /** The hill moves to a random spot on the platform as it is now (the platform may be shrinking); everyone is told. */
    private void moveHill() {
        Region base = baseHill();
        Region plat = currentPlatform != null ? currentPlatform : basePlatform;
        if (base == null || plat == null || arena.world() == null) return;
        double hx = (base.maxX() - base.minX()) / 2, hz = (base.maxZ() - base.minZ()) / 2;
        double loX = plat.minX() + hx + 1, hiX = plat.maxX() - hx - 1, loZ = plat.minZ() + hz + 1, hiZ = plat.maxZ() - hz - 1;
        double cx = hiX > loX ? loX + rnd.nextDouble() * (hiX - loX) : plat.centerX();
        double cz = hiZ > loZ ? loZ + rnd.nextDouble() * (hiZ - loZ) : plat.centerZ();
        movedHill = new Region(arena.world().getName(), cx - hx, base.minY(), cz - hz, cx + hx, base.maxY(), cz + hz);
        tellHillMoved();
    }

    private void tellHillMoved() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            actionBar(p, api.tr(id, "knockout.hill.moved"));
            p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_ENDER_DRAGON_FLAP, 0.8f, 1.3f);
        }
    }

    /** The hill: the region set with /knockout hill, else a square of hill.auto-radius around the middle of the platform. */
    private Region baseHill() {
        Region set = arena.region("hill");
        if (set != null) return set;
        if (basePlatform == null || arena.world() == null || !gamePlugin.getConfig().getBoolean("hill.auto", true)) return null;
        double r = Math.max(1.5, gamePlugin.getConfig().getDouble("hill.auto-radius", 3.0));
        double cx = basePlatform.centerX(), cz = basePlatform.centerZ();
        return new Region(arena.world().getName(), cx - r, basePlatform.minY(), cz - r, cx + r, basePlatform.maxY() + 4, cz + r);
    }

    /** Once a second: who stands on the hill? One player alone earns points; more than one and it is contested. */
    private void hillStep() {
        if (!hillOn() || ticks < nextHillTick) return;
        nextHillTick = ticks + 20;
        if (moveEveryTicks() > 0 && !split && ticks >= nextHillMoveTick) { moveHill(); nextHillMoveTick = ticks + moveEveryTicks(); }
        Region h = hill();
        if (h == null) return;
        List<Player> on = new ArrayList<>();
        for (UUID id : players) {
            if (!isActive(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Location l = p.getLocation();
            if (h.containsXZ(l.getX(), l.getZ()) && l.getY() >= h.minY() - 1 && l.getY() <= h.maxY() + 1) on.add(p);
        }
        hillHolder = null;
        hillContested = on.size() > 1;
        if (on.size() == 1) {
            Player p = on.get(0);
            UUID id = p.getUniqueId();
            hillHolder = id;
            var cfg = gamePlugin.getConfig();
            lastHolding.put(id, ticks);
            // one point per two seconds, at most hill.max-per-round of them
            int held = hillPaid.merge(id, 1, Integer::sum);
            if (held % 2 == 0 && held / 2 <= Math.max(1, cfg.getInt("hill.max-per-round", 15))) {
                act("hill:" + round + ":" + id + ":" + held, id, "hill");
                actionBar(p, api.tr(id, "knockout.hill.holding", held / 2));
            }
        } else if (hillContested) {
            for (Player p : on) actionBar(p, api.tr(p.getUniqueId(), "knockout.hill.contested"));
        }
        drawHill(h, hillHolder != null ? Color.LIME : hillContested ? Color.RED : Color.WHITE);
    }

    /** A ring of dust on the edge of the hill: white = free, green = held, red = contested. */
    private void drawHill(Region h, Color c) {
        World w = arena.world();
        if (w == null) return;
        double y = h.minY() + 1.2;
        var dust = new Particle.DustOptions(c, 1.6f);
        for (double x = h.minX(); x <= h.maxX(); x += 1) {
            w.spawnParticle(Particle.DUST, x, y, h.minZ(), 1, 0, 0, 0, 0, dust);
            w.spawnParticle(Particle.DUST, x, y, h.maxZ(), 1, 0, 0, 0, 0, dust);
        }
        for (double z = h.minZ(); z <= h.maxZ(); z += 1) {
            w.spawnParticle(Particle.DUST, h.minX(), y, z, 1, 0, 0, 0, 0, dust);
            w.spawnParticle(Particle.DUST, h.maxX(), y, z, 1, 0, 0, 0, 0, dust);
        }
    }

    // ── The platform falls apart ──────────────────────────────────────────────

    /** The platform gets smaller: what lies outside breaks off, one edge after the other. */
    private void updateShrink() {
        double total = Math.max(1, phaseEndTick - phaseStartTick);
        double progress = Math.max(0, Math.min(1, (ticks - phaseStartTick) / total));
        double finalFraction = gamePlugin.getConfig().getDouble("game.shrinking.final-fraction", 0.4);
        double shrink = (1 - finalFraction) * progress;
        currentPlatform = basePlatform.shrunk(shrink, gamePlugin.getConfig().getDouble("game.shrinking.min-size", 8));
        if (ticks % 10 == 0) breakOff((x, z) -> !currentPlatform.containsXZ(x + 0.5, z + 0.5), 5);
    }

    private void drawBorder() {
        World w = arena.world();
        if (w == null) return;
        Region r = currentPlatform;
        double y = r.minY() + 1.2;
        for (double x = r.minX(); x <= r.maxX(); x += 2) {
            w.spawnParticle(Particle.FLAME, x, y, r.minZ(), 1, 0, 0, 0, 0);
            w.spawnParticle(Particle.FLAME, x, y, r.maxZ(), 1, 0, 0, 0, 0);
        }
        for (double z = r.minZ(); z <= r.maxZ(); z += 2) {
            w.spawnParticle(Particle.FLAME, r.minX(), y, z, 1, 0, 0, 0, 0);
            w.spawnParticle(Particle.FLAME, r.maxX(), y, z, 1, 0, 0, 0, 0);
        }
    }

    private interface Spot { boolean is(int x, int z); }

    private final Set<Long> holes = new HashSet<>();             // columns of the platform that are gone
    private static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    /** Every column of the platform that this holds for breaks off and falls into the deep, with everything on and under it. */
    private void breakOff(Spot spot, int pieces) {
        World w = arena.world();
        if (w == null || show == null) return;
        int x0 = (int) Math.floor(basePlatform.minX()), z0 = (int) Math.floor(basePlatform.minZ()), top = (int) Math.ceil(basePlatform.maxY()) - 1;
        int[][] grid = new int[(int) Math.ceil(basePlatform.sizeX())][(int) Math.ceil(basePlatform.sizeZ())];
        List<Material> kinds = new ArrayList<>();
        int gone = 0;
        for (int i = 0; i < grid.length; i++) for (int k = 0; k < grid[0].length; k++) {
            grid[i][k] = -1;
            int x = x0 + i, z = z0 + k;
            if (!spot.is(x, z) || !holes.add(key(x, z))) continue;
            for (int y = top + 4; y >= killY; y--) {
                Block b = w.getBlockAt(x, y, z);
                if (b.getType().isAir()) continue;
                if (grid[i][k] < 0 && y <= top) {
                    if (!kinds.contains(b.getType())) kinds.add(b.getType());
                    grid[i][k] = kinds.indexOf(b.getType());
                }
                removedBlocks.putIfAbsent(b.getLocation(), b.getBlockData());
                b.setType(Material.AIR, false);
                gone++;
            }
        }
        if (gone == 0) return;
        Location corner = new Location(w, x0, top - 0.6, z0);
        show.fx.collapse(corner, RingShow.chop(nl.kmc.kmccore.fx.FxMath.merge(grid), pieces), kinds::get, 1.6);
        w.playSound(show.middle, Sound.BLOCK_DEEPSLATE_BREAK, 2.5f, 0.5f);
        w.playSound(show.middle, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.5f);
    }

    /** The volcano shakes: a piece of the platform tears, glows and breaks away; now and then a glowing rock comes down as well. */
    private void vanishStep() {
        var cfg = gamePlugin.getConfig();
        if (ticks < nextVanishTick) return;
        World w = arena.world();
        if (w == null) return;
        nextVanishTick = ticks + cfg.getInt("game.vanishing.interval-seconds", 5) * 20L;
        int size = Math.max(1, cfg.getInt("game.vanishing.size", 5)), warn = cfg.getInt("game.vanishing.warn-seconds", 2) * 20;
        double[] at = FieldPowerups.spot(basePlatform.minX(), basePlatform.maxX(), basePlatform.minZ(), basePlatform.maxZ(), size / 2.0, rnd);
        Location spot = new Location(w, at[0], basePlatform.maxY(), at[1]);
        double r = size / 2.0 + 0.3, lean = rnd.nextDouble() * 6;
        final int nr = round;
        show.fx.crack(spot, r + 0.5, warn + 6, Material.MAGMA_BLOCK);
        w.playSound(spot, Sound.ENTITY_WARDEN_HEARTBEAT, 2.5f, 0.6f);
        w.playSound(show.middle, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.4f);
        for (Player p : activePlayers()) p.playSound(p.getLocation(), Sound.BLOCK_GRAVEL_BREAK, 1f, 0.5f);
        show.fx.later(warn, () -> {
            if (!live || phase != Phase.ROUND || round != nr) return;
            breakOff((x, z) -> {
                double dx = x + 0.5 - spot.getX(), dz = z + 0.5 - spot.getZ();
                return Math.hypot(dx, dz) < r + 0.7 * Math.sin(Math.atan2(dz, dx) * 3 + lean);       // no neat circle
            }, 2);
            show.fx.chunks(spot.clone().add(0, -2, 0), List.of(Material.MAGMA_BLOCK, Material.BLACKSTONE), 10, 1.8, 0.5);
        });
        if (cfg.getBoolean("game.vanishing.rocks", true)) for (int i = 0; i < 2; i++) {
            Location to = ground(basePlatform.minX() + 2 + rnd.nextDouble() * (basePlatform.sizeX() - 4), basePlatform.minZ() + 2 + rnd.nextDouble() * (basePlatform.sizeZ() - 4));
            if (to != null) show.fx.later(20 + i * 26, () -> show.fx.fall(to, Material.MAGMA_BLOCK, 1.8, 30, 34, () -> {
                if (!live || phase != Phase.ROUND) return;
                for (Player p : activePlayers()) {
                    Vector d = p.getLocation().toVector().subtract(to.toVector()).setY(0);
                    if (d.length() < 3.4 && Math.abs(p.getY() - to.getY()) < 2.5) shove(p, d.lengthSquared() < 0.01 ? new Vector(0, 0.7, 0) : d.normalize().multiply(1.1).setY(0.5));
                }
            }));
        }
    }

    // ── The platform turns, or splits ─────────────────────────────────────────

    private double spinSpeed;                                    // radians per tick
    private boolean split;
    private boolean splitAlongX;

    /** The ring breaks in two with a gap you can jump over; the hill moves from one half to the other. */
    private void splitStep() {
        long age = ticks - phaseStartTick;
        double half = Math.max(1, gamePlugin.getConfig().getDouble("game.split.gap", 3)) / 2;
        if (age == 100) {
            splitAlongX = rnd.nextBoolean();
            for (int i = -2; i <= 2; i++) show.fx.crack(show.middle.clone().add(splitAlongX ? i * basePlatform.sizeX() / 5 : 0, 0, splitAlongX ? 0 : i * basePlatform.sizeZ() / 5), basePlatform.sizeX() / 9, 66, Material.ORANGE_CONCRETE);
            arena.world().playSound(show.middle, Sound.ENTITY_WARDEN_HEARTBEAT, 3f, 0.5f);
            shout("knockout.event.split", null);
        }
        if (age == 160) {
            split = true;
            breakOff((x, z) -> Math.abs(splitAlongX ? z + 0.5 - basePlatform.centerZ() : x + 0.5 - basePlatform.centerX()) < half, 3);
            arena.world().playSound(show.middle, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.5f);
        }
        if (split && (age - 160) % 300 == 0) otherHalf(((age - 160) / 300) % 2 == 0 ? 1 : -1);
    }

    private void otherHalf(int side) {
        Region base = baseHill();
        if (base == null) return;
        double hx = Math.min(3, base.sizeX() / 2), hz = Math.min(3, base.sizeZ() / 2);
        double cx = basePlatform.centerX() + (splitAlongX ? 0 : side * basePlatform.sizeX() / 4), cz = basePlatform.centerZ() + (splitAlongX ? side * basePlatform.sizeZ() / 4 : 0);
        movedHill = new Region(base.world(), cx - hx, base.minY(), cz - hz, cx + hx, base.maxY(), cz + hz);
        tellHillMoved();
    }

    private void restoreBlocks() {
        for (var en : removedBlocks.entrySet()) {
            Location l = en.getKey();
            if (l.getWorld() != null) l.getBlock().setBlockData(en.getValue(), false);
        }
        removedBlocks.clear();
        holes.clear();
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        RoundStats s = stats.getOrDefault(id, new RoundStats());
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "knockout.sb.round", Math.max(1, round), totalRounds));
        l.add(api.tr(id, "knockout.sb.time", mmss(Math.max(0, phaseEndTick - ticks) / 20)));
        l.add(api.tr(id, "knockout.sb.mod", api.tr(id, "knockout.mod." + modifier.toLowerCase(Locale.ROOT))));
        l.add(api.tr(id, "knockout.sb.weapon", api.tr(id, "knockout.weapon." + weapon.id())));
        l.add(api.tr(id, "knockout.sb.percent", KingMath.colour(percentOf(id)) + percentOf(id) + "%"));
        if (hillOn() && hill() != null)
            l.add(api.tr(id, "knockout.sb.hill", hillHolder != null ? "&e" + nameOf(hillHolder)
                    : hillContested ? api.tr(id, "knockout.hill.contested-short") : api.tr(id, "knockout.hill.free")));
        l.add("");
        l.add(api.tr(id, "knockout.sb.kills", s.kills));
        l.add(api.tr(id, "knockout.sb.deaths", s.deaths));
        return l;
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        clearModifier();
        List<UUID> order = book.rankPlayers(players);
        List<String> teams = book.rankTeams(activeTeams());

        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "knockout.results"));
            for (int i = 0; i < Math.min(8, order.size()); i++) {
                UUID id = order.get(i);
                v.sendMessage("  §7#" + (i + 1) + " §f" + nameOf(id) + " §8— §e" + book.player(id) + " ptn");
            }
        }
        UUID top = order.isEmpty() ? null : order.get(0);
        String winner = !teams.isEmpty() && !teams.get(0).startsWith("solo_") ? teamName(teams.get(0))
                : top != null ? nameOf(top) : "-";
        return new Result(winner, top, top != null ? nameOf(top) : null, order);
    }

    @Override
    protected void cleanupGame() {
        quiet();
        restoreBlocks();
        clearPickups();
        if (pusher != null) { pusher.cancel(); pusher = null; }
        if (show != null) { show.clear(); show = null; }
        percent.clear();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.removePotionEffect(PotionEffectType.JUMP_BOOST);
                p.removePotionEffect(PotionEffectType.SLOW_FALLING);
            }
        }
        stats.clear();
        hillPaid.clear();
        hillHolder = null;
        movedHill = null;
    }
}
