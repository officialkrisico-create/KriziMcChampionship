package nl.kmc.kmccore.lobby;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lobby.ParkourRun.Spot;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Practice in the lobby while waiting: a parkour with a start, checkpoints and a finish that anybody can run for fun (no points). Runs only
 * when no game is being played; your best time is kept and {@code /kmcparkour top} shows the fastest. Setup: {@code /kmcparkour setstart},
 * {@code addcheckpoint}, {@code setfinish} on the spot where you stand.
 */
public final class LobbyParkour implements Listener {

    private final KMCCore plugin;
    private final File file;
    private YamlConfiguration cfg;
    private final Map<UUID, ParkourRun> runs = new HashMap<>();
    private final Map<UUID, Long> lastCheck = new HashMap<>();
    private final Map<UUID, Long> best = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private long tick;

    public LobbyParkour(KMCCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "lobby-parkour.yml");
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, () -> tick++, 1L, 1L);
    }

    // ── Data ──────────────────────────────────────────────────────────────────

    private void load() {
        cfg = YamlConfiguration.loadConfiguration(file);
        best.clear();
        var sec = cfg.getConfigurationSection("times");
        if (sec != null) for (String k : sec.getKeys(false)) {
            try {
                UUID id = UUID.fromString(k);
                best.put(id, sec.getLong(k + ".ticks"));
                names.put(id, sec.getString(k + ".name", "?"));
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void save() {
        try { cfg.save(file); } catch (IOException e) { plugin.getLogger().warning("Lobby parkour opslaan mislukt: " + e.getMessage()); }
    }

    private static List<Double> pt(Location l) { return List.of(l.getX(), l.getY(), l.getZ()); }

    private Spot spot(Object o) {
        if (o instanceof List<?> l && l.size() >= 3 && l.get(0) instanceof Number x && l.get(1) instanceof Number y && l.get(2) instanceof Number z)
            return new Spot(x.doubleValue(), y.doubleValue(), z.doubleValue());
        return null;
    }

    private String t(Player p, String key, Object... args) { return plugin.getLanguageManager().tr(p, key, args); }

    /** The course of the KMC island, while that is the lobby. */
    private YamlConfiguration lent;

    private YamlConfiguration course() { return lent != null ? lent : cfg; }

    /** Another course for a while: start, checkpoints, finish (null = the real one again). Times on it are not kept. */
    public void lend(List<Location> points) {
        runs.clear();
        lent = null;
        if (points == null) return;
        lent = new YamlConfiguration();
        lent.set("world", points.get(0).getWorld().getName());
        lent.set("start", pt(points.get(0)));
        lent.set("finish", pt(points.get(points.size() - 1)));
        lent.set("checkpoints", points.subList(1, points.size() - 1).stream().map(LobbyParkour::pt).toList());
    }

    private World world() { return Bukkit.getWorld(course().getString("world", "")); }

    /** What is missing for the parkour to work (empty = ready). */
    public List<String> problems() {
        List<String> p = new ArrayList<>();
        if (world() == null) p.add("geen wereld (zet de start met /kmcparkour setstart)");
        if (spot(cfg.get("start")) == null) p.add("geen start (/kmcparkour setstart)");
        if (spot(cfg.get("finish")) == null) p.add("geen finish (/kmcparkour setfinish)");
        return p;
    }

    public String info() {
        return "start: " + (cfg.get("start") != null) + ", checkpoints: " + cfg.getList("checkpoints", List.of()).size() + ", finish: " + (cfg.get("finish") != null)
                + ", tijden: " + best.size();
    }

    // ── Setup ─────────────────────────────────────────────────────────────────

    public void setStart(Location l) { cfg.set("world", l.getWorld().getName()); cfg.set("start", pt(l)); runs.clear(); save(); }

    public void setFinish(Location l) { cfg.set("finish", pt(l)); runs.clear(); save(); }

    public int addCheckpoint(Location l) {
        List<List<Double>> l2 = new ArrayList<>();
        for (Object o : cfg.getList("checkpoints", List.of())) { Spot s = spot(o); if (s != null) l2.add(List.of(s.x(), s.y(), s.z())); }
        l2.add(pt(l));
        cfg.set("checkpoints", l2);
        runs.clear();
        save();
        return l2.size();
    }

    public void clearCourse() { cfg.set("start", null); cfg.set("finish", null); cfg.set("checkpoints", null); runs.clear(); save(); }

    public void resetTimes() { cfg.set("times", null); best.clear(); names.clear(); save(); }

    public List<String> topLines(int n) {
        List<String> out = new ArrayList<>();
        int i = 1;
        for (var e : ParkourRun.top(best, n)) out.add("§7" + (i++) + ". §f" + names.getOrDefault(e.getKey(), "?") + " §8— §a" + ParkourRun.clock(e.getValue()));
        return out;
    }

    public Long bestOf(UUID id) { return best.get(id); }

    // ── The run ───────────────────────────────────────────────────────────────

    private ParkourRun newRun() {
        var cfg = course();
        Spot s = spot(cfg.get("start")), f = spot(cfg.get("finish"));
        if (s == null || f == null) return null;
        List<Spot> cps = new ArrayList<>();
        for (Object o : cfg.getList("checkpoints", List.of())) { Spot c = spot(o); if (c != null) cps.add(c); }
        return new ParkourRun(s, cps, f, cfg.getDouble("radius", plugin.getConfig().getDouble("lobby-parkour.radius", 1.8)),
                plugin.getConfig().getDouble("lobby-parkour.fall-depth", 8));
    }

    private boolean gameRunning() {
        try { return plugin.getGameManager().getActiveGame() != null; } catch (Throwable t) { return false; }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (!plugin.getConfig().getBoolean("lobby-parkour.enabled", true) || e.getTo() == null) return;
        if (e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockY() == e.getTo().getBlockY()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        World w = world();
        if (w == null || !p.getWorld().equals(w)) { cancel(p); return; }
        if (gameRunning()) { cancel(p); return; }
        ParkourRun run = runs.get(p.getUniqueId());
        if (run == null) {
            run = newRun();
            if (run == null) return;
            runs.put(p.getUniqueId(), run);
        }
        Location to = e.getTo();
        ParkourRun.Event ev = run.update(to.getX(), to.getY(), to.getZ(), tick);
        switch (ev.kind()) {
            case STARTED -> {
                p.sendActionBar(net.kyori.adventure.text.Component.text(t(p, "parkour.started", run.checkpointCount())));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.3f);
            }
            case CHECKPOINT -> {
                p.sendActionBar(net.kyori.adventure.text.Component.text(t(p, "parkour.checkpoint", ev.index(), run.checkpointCount(), ParkourRun.clock(ev.ticks()))));
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            }
            case FELL -> {
                Spot s = run.respawn();
                p.teleport(new Location(w, s.x(), s.y() + 0.2, s.z(), p.getLocation().getYaw(), 0));
                p.sendActionBar(net.kyori.adventure.text.Component.text(t(p, "parkour.fell")));
            }
            case FINISHED -> finished(p, ev.ticks());
            default -> {
                if (run.running() && tick - lastCheck.getOrDefault(p.getUniqueId(), 0L) >= 10) {
                    lastCheck.put(p.getUniqueId(), tick);
                    p.sendActionBar(net.kyori.adventure.text.Component.text(t(p, "parkour.time", ParkourRun.clock(run.elapsed(tick)))));
                }
            }
        }
    }

    private void finished(Player p, long ticks) {
        UUID id = p.getUniqueId();
        Long old = best.get(id);
        boolean pb = old == null || ticks < old;
        p.sendTitle(t(p, "parkour.finish"), pb ? t(p, "parkour.record", ParkourRun.clock(ticks)) : t(p, "parkour.no-record", ParkourRun.clock(ticks), ParkourRun.clock(old)), 5, 50, 10);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        if (pb && lent == null) {
            best.put(id, ticks);
            names.put(id, p.getName());
            cfg.set("times." + id + ".ticks", ticks);
            cfg.set("times." + id + ".name", p.getName());
            save();
            if (ParkourRun.top(best, 3).stream().anyMatch(en -> en.getKey().equals(id)))
                for (Player v : Bukkit.getOnlinePlayers()) v.sendMessage(t(v, "parkour.broadcast", p.getName(), ParkourRun.clock(ticks)));
        }
    }

    private void cancel(Player p) {
        ParkourRun r = runs.remove(p.getUniqueId());
        if (r != null && r.running()) p.sendActionBar(net.kyori.adventure.text.Component.text(t(p, "parkour.stopped")));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { runs.remove(e.getPlayer().getUniqueId()); lastCheck.remove(e.getPlayer().getUniqueId()); }
}
