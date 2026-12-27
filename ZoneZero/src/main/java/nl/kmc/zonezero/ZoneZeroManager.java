package nl.kmc.zonezero;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.PointAward;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.CaptureMeter;
import nl.kmc.game.api.arcade.ArcadeLogic.CaptureStatus;
import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Zone Zero (capture the zone): zones are spread over the whole map and all of them are open all game. A team
 * captures a zone by being the only team inside for the capture time; the zone stays theirs until another
 * team takes it. Every zone a team owns pays points every second, and the more zones a team owns, the more each
 * of them is worth (a chain bonus), so snowballing is the point. The payout is collected and booked every few
 * seconds. All capture rules sit in {@link CaptureMeter} (tested); this class wires them to the world.
 */
public final class ZoneZeroManager extends ArcadeGameManager {

    private static final class Zone {
        final String id;
        final Region region;
        CaptureMeter meter;
        boolean active = true;               // game.rotation: only some of the zones are open at a time
        String name;
        double multiplier = 1;
        int speed;
        int changes;
        Zone(String id, Region region, CaptureMeter meter) { this.id = id; this.region = region; this.meter = meter; }
    }

    private final ZoneZeroPlugin plugin;
    private final Map<String, Zone> zones = new LinkedHashMap<>();
    private final Map<UUID, Integer> contribution = new HashMap<>();
    /** Points a team has earned from held zones but that are not booked yet (fractions carry over). */
    private final Map<String, Double> earned = new HashMap<>();
    private long durationTicks;
    private long nextRotateTick, warnTick;
    private ZoneRotation.Move pendingMove;
    private String lastOpened, lastClosed;

    public ZoneZeroManager(ZoneZeroPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§5§lZONE ZERO"; }
    @Override protected String introSubKey() { return "@zonezero.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@zonezero.tut.1", "@zonezero.tut.2", "@zonezero.tut.3", "@zonezero.tut.4");
    }
    @Override protected Combat combat() { return Combat.TEAM_PVP; }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld (/zonezero world)");
        int n = arena.regions("zones").size();
        if (n == 0) p.add("geen zones (/zonezero zone add <id>)");
        else if (n < 2) p.add("minstens 2 zones nodig (er is er " + n + ")");
        if (arena.locs("spawns").isEmpty()) p.add("geen spawns (/zonezero spawn add)");
        return p;
    }

    @Override protected List<Location> spawnPoints() { return arena.locs("spawns"); }

    @Override
    protected Location flyoverCenter() {
        World w = arena.world();
        var rs = arena.regions("zones").values();
        if (w == null || rs.isEmpty()) return null;
        double x = 0, y = 0, z = 0;
        for (Region r : rs) { x += r.centerX(); y += r.centerY(); z += r.centerZ(); }
        return new Location(w, x / rs.size(), y / rs.size() + 5, z / rs.size());
    }

    @Override
    protected void prepareGame() {
        var cfg = gamePlugin.getConfig();
        zones.clear();
        contribution.clear();
        earned.clear();
        double cap = cfg.getDouble("game.capture-seconds", 5);
        double decay = cfg.getDouble("game.decay-per-second", 1.0);
        for (var en : arena.regions("zones").entrySet()) {
            Zone z = new Zone(en.getKey(), en.getValue(), new CaptureMeter(cap, decay));
            z.name = cfg.getString("zone-props." + en.getKey() + ".name", en.getKey());
            z.multiplier = cfg.getDouble("zone-props." + en.getKey() + ".score-multiplier", 1.0);
            z.speed = cfg.getInt("zone-props." + en.getKey() + ".speed", 0);
            zones.put(en.getKey(), z);
        }
        durationTicks = cfg.getInt("game.duration-seconds", 300) * 20L;

        pendingMove = null;
        lastOpened = lastClosed = null;
        if (rotationOn()) {
            Set<String> open = ZoneRotation.initial(new ArrayList<>(zones.keySet()), cfg.getInt("game.rotation.active-zones", 3), rnd);
            for (Zone z : zones.values()) z.active = open.contains(z.id);
            long every = rotateEveryTicks();
            nextRotateTick = every;
            warnTick = every - Math.max(1, cfg.getInt("game.rotation.warn-seconds", 6)) * 20L;
        }
    }

    // ── Moving zones (game.rotation) ──────────────────────────────────────────

    private final Random rnd = new Random();

    private boolean rotationOn() {
        return gamePlugin.getConfig().getBoolean("game.rotation.enabled", false) && zones.size() > 1;
    }

    private long rotateEveryTicks() { return Math.max(10, gamePlugin.getConfig().getInt("game.rotation.interval-seconds", 45)) * 20L; }

    private int openZones() {
        int n = 0;
        for (Zone z : zones.values()) if (z.active) n++;
        return n;
    }

    /** Warns shortly before a zone moves, then closes it and opens another; the closed zone loses its owner and its capture progress. */
    private void rotationStep() {
        if (!rotationOn()) return;
        if (pendingMove == null && ticks >= warnTick) {
            Set<String> open = new LinkedHashSet<>();
            for (Zone z : zones.values()) if (z.active) open.add(z.id);
            pendingMove = ZoneRotation.next(new ArrayList<>(zones.keySet()), open, lastOpened, lastClosed, rnd);
            if (pendingMove == null) { warnTick = Long.MAX_VALUE; return; }
            Zone from = zones.get(pendingMove.leaving()), to = zones.get(pendingMove.arriving());
            long secs = Math.max(1, (nextRotateTick - ticks) / 20);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!isParticipant(p.getUniqueId())) continue;
                p.sendMessage(api.tr(p.getUniqueId(), "zonezero.rot.warn", from.name, to.name, secs));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 0.8f);
            }
        }
        if (pendingMove != null && ticks >= nextRotateTick) {
            Zone from = zones.get(pendingMove.leaving()), to = zones.get(pendingMove.arriving());
            var cfg = gamePlugin.getConfig();
            from.active = false;
            from.meter = new CaptureMeter(cfg.getDouble("game.capture-seconds", 5), cfg.getDouble("game.decay-per-second", 1.0));
            to.active = true;
            to.meter = new CaptureMeter(cfg.getDouble("game.capture-seconds", 5), cfg.getDouble("game.decay-per-second", 1.0));
            lastOpened = to.id;
            lastClosed = from.id;
            pendingMove = null;
            nextRotateTick = ticks + rotateEveryTicks();
            warnTick = nextRotateTick - Math.max(1, cfg.getInt("game.rotation.warn-seconds", 6)) * 20L;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!isParticipant(p.getUniqueId())) continue;
                p.sendMessage(api.tr(p.getUniqueId(), "zonezero.rot.now", from.name, to.name));
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.2f);
            }
        }
    }

    @Override
    protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) giveKit(p);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            p.sendTitle(api.tr(p.getUniqueId(), "zonezero.start.title"),
                    api.tr(p.getUniqueId(), "zonezero.start.sub", zones.size()), 5, 50, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
        }
    }

    // ── Points ────────────────────────────────────────────────────────────────

    /** Zones a team holds right now (owned and not being contested). */
    private int heldBy(String team) {
        int n = 0;
        for (Zone z : zones.values())
            if (z.active && team.equals(z.meter.owner()) && z.meter.status() != CaptureStatus.CONTESTED) n++;
        return n;
    }

    /** Points per second for a team: every held zone pays, and each one more the more zones the team holds. */
    private double rate(String team) {
        var cfg = gamePlugin.getConfig();
        double base = cfg.getDouble("points.per-zone-per-second", 1.0);
        double chain = cfg.getDouble("points.chain-bonus", 0.25);
        double sum = 0;
        int held = heldBy(team);
        if (held == 0) return 0;
        for (Zone z : zones.values())
            if (z.active && team.equals(z.meter.owner()) && z.meter.status() != CaptureStatus.CONTESTED) sum += base * z.multiplier;
        return sum * (1 + (held - 1) * chain);
    }

    /** Books what the teams earned since the last payout. */
    private void payout() {
        var cfg = gamePlugin.getConfig();
        int allBonus = cfg.getInt("points.all-zones-bonus", 30);
        for (String team : activeTeams()) {
            double pts = earned.getOrDefault(team, 0.0);
            int whole = (int) Math.floor(pts);
            int held = heldBy(team);
            if (allBonus > 0 && openZones() >= 2 && held == openZones()) {
                whole += allBonus;
                for (Player p : Bukkit.getOnlinePlayers())
                    if (isParticipant(p.getUniqueId())) p.sendMessage(api.tr(p.getUniqueId(), "zonezero.all", teamName(team)));
            }
            earned.put(team, pts - Math.floor(pts));
            if (whole <= 0) continue;
            List<UUID> crew = new ArrayList<>();
            for (UUID id : membersOf(team)) if (isActive(id)) crew.add(id);
            if (awardShared("hold:" + team + ":" + ticks, team, crew, whole, PointAward.Reason.OBJECTIVE, "hold")) {
                for (UUID id : crew) contribution.merge(id, 1, Integer::sum);
                for (UUID id : crew) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) actionBar(p, api.tr(id, "zonezero.payout", whole, held, String.format(Locale.ROOT, "%.1f", rate(team))));
                }
            }
        }
    }

    // ── Loop ──────────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        var cfg = gamePlugin.getConfig();
        double dt = STEP / 20.0;

        rotationStep();

        // capture meters of all open zones
        for (Zone z : zones.values()) {
            if (!z.active) continue;
            Map<String, List<UUID>> present = new HashMap<>();
            for (UUID pid : players) {
                if (!isActive(pid)) continue;
                Player p = Bukkit.getPlayer(pid);
                Location l = p.getLocation();
                if (z.region.contains(l.getX(), l.getY(), l.getZ()))
                    present.computeIfAbsent(teamId(pid), k -> new ArrayList<>()).add(pid);
            }
            CaptureMeter.Change change = z.meter.update(present.keySet(), dt);
            if (change != null) onCaptured(z, change, present.getOrDefault(change.owner(), List.of()));
            if (z.speed > 0 && ticks % 20 == 0) {
                for (List<UUID> list : present.values())
                    for (UUID pid : list) {
                        Player p = Bukkit.getPlayer(pid);
                        if (p != null) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, z.speed - 1, false, false, false));
                    }
            }
        }

        // the held zones pay every second; the payout is booked every few seconds
        for (String team : activeTeams()) {
            double r = rate(team);
            if (r > 0) earned.merge(team, r * dt, Double::sum);
        }
        long interval = Math.max(1, cfg.getInt("points.payout-interval-seconds", 5)) * 20L;
        if (ticks > 0 && ticks % interval == 0) payout();

        if (ticks % 10 == 0) drawZones();
        long left = Math.max(0, durationTicks - ticks) / 20;
        bar("§5§lZONE ZERO §8| §e" + mmss(left) + " §8| §7" + openZones() + " zones",
                1.0 - (double) ticks / Math.max(1, durationTicks), left <= 20 ? BarColor.RED : BarColor.PURPLE);
        if (ticks >= durationTicks) end();
    }

    private void onCaptured(Zone z, CaptureMeter.Change c, List<UUID> present) {
        var cfg = gamePlugin.getConfig();
        int n = ++z.changes;
        int cap = (int) Math.round(cfg.getInt("points.capture", 20) * z.multiplier);
        // the players who stood in the zone get the points themselves (the team gets them through them)
        awardShared("cap:" + z.id + ":" + n, c.owner(), present, cap, PointAward.Reason.OBJECTIVE, "capture");
        if (c.previous() != null) {
            awardShared("take:" + z.id + ":" + n, c.owner(), present, cfg.getInt("points.takeover", 10),
                    PointAward.Reason.BONUS, "takeover");
        }
        // personal contribution: everybody standing in the zone when it flipped
        for (UUID id : present) contribution.merge(id, 3, Integer::sum);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            p.sendMessage(api.tr(p.getUniqueId(), c.previous() != null ? "zonezero.takeover" : "zonezero.captured",
                    teamName(c.owner()), z.name, c.previous() != null ? teamName(c.previous()) : ""));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
        }
    }

    // ── Visuals / HUD ─────────────────────────────────────────────────────────

    private void drawZones() {
        World w = arena.world();
        if (w == null) return;
        for (Zone z : zones.values()) {
            if (!z.active && !(pendingMove != null && z.id.equals(pendingMove.arriving()))) continue;
            Region r = z.region;
            Particle.DustOptions dust;
            if (pendingMove != null && z.id.equals(pendingMove.leaving())) {
                dust = new Particle.DustOptions(ticks / 10 % 2 == 0 ? Color.RED : Color.BLACK, 1.6f);   // about to close: blinks
            } else if (pendingMove != null && z.id.equals(pendingMove.arriving())) {
                dust = new Particle.DustOptions(Color.LIME, 1.6f);
            } else if (z.meter.status() == CaptureStatus.CONTESTED) {
                dust = new Particle.DustOptions(Color.WHITE, 1.4f);
            } else {
                String owner = z.meter.owner() != null ? z.meter.owner() : z.meter.capturer();
                Color color = owner != null ? colorOf(teamColor(owner)) : Color.YELLOW;
                dust = new Particle.DustOptions(color, 1.4f);
            }
            double step = Math.max(2, Math.min(4, Math.max(r.sizeX(), r.sizeZ()) / 8));
            double y0 = r.minY() + 0.3, y1 = Math.min(r.maxY(), r.minY() + 3);
            for (double x = r.minX(); x <= r.maxX(); x += step) {
                for (double y = y0; y <= y1; y += 1.5) {
                    w.spawnParticle(Particle.DUST, x, y, r.minZ(), 1, 0, 0, 0, 0, dust);
                    w.spawnParticle(Particle.DUST, x, y, r.maxZ(), 1, 0, 0, 0, 0, dust);
                }
            }
            for (double zz = r.minZ(); zz <= r.maxZ(); zz += step) {
                for (double y = y0; y <= y1; y += 1.5) {
                    w.spawnParticle(Particle.DUST, r.minX(), y, zz, 1, 0, 0, 0, 0, dust);
                    w.spawnParticle(Particle.DUST, r.maxX(), y, zz, 1, 0, 0, 0, 0, dust);
                }
            }
        }
    }

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        String team = teamId(id);
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "zonezero.sb.time", mmss(Math.max(0, durationTicks - ticks) / 20)));
        l.add(api.tr(id, "zonezero.sb.mine", heldBy(team), openZones(),
                String.format(Locale.ROOT, "%.1f", rate(team))));
        // the teams that hold zones, best first
        List<String> teams = new ArrayList<>(activeTeams());
        teams.sort((a, b) -> Double.compare(rate(b), rate(a)));
        int shown = 0;
        for (String t : teams) {
            if (heldBy(t) == 0 || t.equals(team)) continue;
            l.add(api.tr(id, "zonezero.sb.team", teamName(t), heldBy(t), String.format(Locale.ROOT, "%.1f", rate(t))));
            if (++shown >= 3) break;
        }
        return l;
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        List<String> ranked = book.rankTeams(activeTeams());
        awardTeamPlacements(ranked);

        List<UUID> order = new ArrayList<>();
        for (String t : ranked) {
            List<UUID> m = membersOf(t);
            m.sort((a, b) -> Integer.compare(contribution.getOrDefault(b, 0), contribution.getOrDefault(a, 0)));
            order.addAll(m);
        }
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "zonezero.results"));
            int i = 1;
            for (String t : ranked) {
                v.sendMessage("  §7#" + (i++) + " " + teamName(t) + " §8— §e" + shownTeamPoints(t) + " ptn §8(§7capture "
                        + book.categoryTotal(t, "capture") + ", hold " + book.categoryTotal(t, "hold") + "§8)");
            }
        }
        UUID mvp = null;
        int best = -1;
        for (UUID id : players) {
            int c = contribution.getOrDefault(id, 0);
            if (c > best) { best = c; mvp = id; }
        }
        String winner = ranked.isEmpty() ? "-" : teamName(ranked.get(0));
        return new Result(winner, mvp, mvp != null ? nameOf(mvp) : null, order);
    }

    @Override
    protected void cleanupGame() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.removePotionEffect(PotionEffectType.SPEED);
        }
        zones.clear();
        earned.clear();
    }
}
