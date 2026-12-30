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
        return rs.get(rnd.nextInt(rs.size()));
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
    }

    @Override
    protected void beginPlay() {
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
        List<String> mods = cfg.getStringList("game.modifiers");
        modifier = mods.isEmpty() ? "NONE" : mods.get((n - 1) % mods.size()).toUpperCase(Locale.ROOT);
        nextVanishTick = ticks + cfg.getInt("game.vanishing.interval-seconds", 6) * 20L;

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
                    api.tr(id, "knockout.mod." + modifier.toLowerCase(Locale.ROOT)), 5, 50, 10);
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
    }

    private void endRound() {
        phase = Phase.INTERMISSION;
        var cfg = gamePlugin.getConfig();
        clearModifier();
        clearPickups();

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
            if (!isActive(id)) continue;
            Player p = Bukkit.getPlayer(id);
            Location l = p.getLocation();
            boolean outside = !plat.containsXZ(l.getX(), l.getZ()) && (l.getY() < plat.maxY() + 0.5 || ((org.bukkit.entity.Entity) p).isOnGround());   // or standing on something beside it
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

    public static final List<String> MODIFIERS = List.of("NONE", "LOW_GRAVITY", "POWER_KNOCKBACK", "VANISHING_PLATFORMS", "SHRINKING_ARENA");

    /** Sets the modifier of the round that is running, right now (/knockout chaos <modifier>). @return a message for the admin */
    public String forceModifier(String name) {
        String m = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (!MODIFIERS.contains(m)) return "§cOnbekende modifier. Kies uit: " + String.join(", ", MODIFIERS).toLowerCase(Locale.ROOT);
        if (phase != Phase.ROUND || !live) return "§cEr is geen ronde bezig.";
        clearModifier();
        currentPlatform = basePlatform;
        modifier = m;
        nextVanishTick = ticks + gamePlugin.getConfig().getInt("game.vanishing.interval-seconds", 6) * 20L;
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

        var cfg = gamePlugin.getConfig();
        long cd = cfg.getInt("game.hit-cooldown-ticks", 8);
        if (ticks - lastHitTick.getOrDefault(v, -1000L) < cd) return true;
        lastHitTick.put(v, ticks);

        double kb = cfg.getDouble("game.knockback", 1.15);
        if ("POWER_KNOCKBACK".equals(modifier)) kb *= cfg.getDouble("game.power-knockback-multiplier", 1.6);
        if (attacker.isSprinting()) kb *= 1.2;
        kb *= FieldPowerups.knockbackFactor(ticks < punchUntil.getOrDefault(a, 0L), ticks < heavyUntil.getOrDefault(v, 0L),
                cfg.getDouble("powerups.punch-multiplier", 1.6), cfg.getDouble("powerups.heavy-multiplier", 0.5));
        Vector dir = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
        if (dir.lengthSquared() < 1e-4) dir = attacker.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
        dir.normalize().multiply(kb);
        dir.setY(cfg.getDouble("game.knockback-vertical", 0.42));
        victim.setVelocity(dir);
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.1f);
        victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.1);

        noteAttack(a, v);
        hitLog.computeIfAbsent(v, k -> new LinkedHashMap<>()).put(a, ticks);
        return true;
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
    }

    // ── Weapon ────────────────────────────────────────────────────────────────

    private void giveWeapon(Player p) {
        p.getInventory().clear();
        ItemStack stick = new ItemStack(Material.STICK);
        ItemMeta m = stick.getItemMeta();
        m.setDisplayName(api.tr(p.getUniqueId(), "knockout.weapon"));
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
        Pickup pk = new Pickup();
        pk.kind = kind;
        pk.at = new Location(arena.world(), s[0], plat.maxY() + 0.2, s[1]);
        Material icon = switch (kind) {
            case SPEED -> Material.SUGAR;
            case JUMP -> Material.RABBIT_FOOT;
            case HEAVY -> Material.IRON_BOOTS;
            case PUNCH -> Material.BLAZE_POWDER;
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
        return base == null ? null : movedHill != null && moveEveryTicks() > 0 ? movedHill : base;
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
        hillPaid.replaceAll((k, v) -> v);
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
        if (moveEveryTicks() > 0 && ticks >= nextHillMoveTick) { moveHill(); nextHillMoveTick = ticks + moveEveryTicks(); }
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

    private void updateShrink() {
        double total = Math.max(1, phaseEndTick - phaseStartTick);
        double progress = Math.max(0, Math.min(1, (ticks - phaseStartTick) / total));
        double finalFraction = gamePlugin.getConfig().getDouble("game.shrinking.final-fraction", 0.4);
        double shrink = (1 - finalFraction) * progress;
        currentPlatform = basePlatform.shrunk(shrink, gamePlugin.getConfig().getDouble("game.shrinking.min-size", 8));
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

    private void vanishStep() {
        var cfg = gamePlugin.getConfig();
        if (ticks < nextVanishTick) return;
        World w = arena.world();
        if (w == null) return;
        nextVanishTick = ticks + cfg.getInt("game.vanishing.interval-seconds", 6) * 20L;
        int size = Math.max(1, cfg.getInt("game.vanishing.size", 3));
        int cx = (int) (basePlatform.minX() + rnd.nextDouble() * basePlatform.sizeX());
        int cz = (int) (basePlatform.minZ() + rnd.nextDouble() * basePlatform.sizeZ());
        List<Block> blocks = new ArrayList<>();
        for (int dx = 0; dx < size; dx++) {
            for (int dz = 0; dz < size; dz++) {
                int x = cx + dx, z = cz + dz;
                if (!basePlatform.containsXZ(x + 0.5, z + 0.5)) continue;
                for (int y = (int) basePlatform.maxY() - 1; y >= (int) basePlatform.minY(); y--) {
                    Block b = w.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) { blocks.add(b); break; }
                }
            }
        }
        if (blocks.isEmpty()) return;
        for (Block b : blocks) w.spawnParticle(Particle.DUST, b.getLocation().add(0.5, 1.1, 0.5), 6, 0.3, 0.05, 0.3, 0,
                new Particle.DustOptions(Color.RED, 1.5f));
        long warn = cfg.getInt("game.vanishing.warn-seconds", 2) * 20L;
        Bukkit.getScheduler().runTaskLater(gamePlugin, () -> {
            if (!live || phase != Phase.ROUND) return;
            for (Block top : blocks) for (Block b = top; b.getY() >= killY; b = b.getRelative(0, -1, 0)) {   // a hole, not a pit: also what is below
                if (b.getType().isAir()) continue;
                removedBlocks.putIfAbsent(b.getLocation(), b.getBlockData());
                b.setType(Material.AIR, false);
            }
        }, warn);
    }

    private void restoreBlocks() {
        for (var en : removedBlocks.entrySet()) {
            Location l = en.getKey();
            if (l.getWorld() != null) l.getBlock().setBlockData(en.getValue(), false);
        }
        removedBlocks.clear();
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
        restoreBlocks();
        clearPickups();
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
