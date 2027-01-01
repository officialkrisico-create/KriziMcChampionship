package nl.kmc.kmccore.lobby.living;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.scoring.PointsLedger;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The lobby that remembers the tournament: a camp per team that grows with its points, the flag of the leader highest, a monument for every
 * game that was played, a clock of blocks, northern lights after a record and floating blocks after Chaos Carousel. Everything is a picture of
 * displays: no block of the lobby changes. Nothing is there while nobody is in the lobby.
 *
 * <p>While the results are secret the camps and the flags stay as they were and a monument does not tell who won.</p>
 */
public final class LivingLobby {

    private static final int STEP = 2;
    private static final double NEAR = 130;

    /** A game that was played, and the team that had most points in it ("" when nobody had any). */
    record Played(String game, String winner) { }

    private final KMCCore plugin;
    private final File file;
    private final LobbySpots own;
    private final List<Played> played = new ArrayList<>();
    private final Map<String, Integer> levels = new HashMap<>();

    // what stands there now
    private LobbySpots scene;
    private final List<Camp> camps = new ArrayList<>();
    private final List<Monument> monuments = new ArrayList<>();
    private BlockClock clock;
    private Aurora aurora;
    private Drift drift;
    private boolean wantAurora, wantDrift, hidden;
    private Preview preview;
    private BukkitTask task;
    private int tick;

    /** A lobby as it looks after some games, with made up results ({@code /kmctest lobby stage}). */
    private record Preview(List<Played> played, Map<String, Integer> points, int total) { }

    private final class Monument {
        final Figure stone, model;
        final TextDisplay label;
        final Played of;
        int age;
        boolean told;

        Monument(Location at, Played of, boolean fresh) {
            this.of = of;
            told = !secret();
            KMCTeam w = told ? plugin.getTeamManager().getTeam(of.winner) : null;                  // not even the colour while it is secret
            stone = new Figure(at, Miniatures.PEDESTAL, w == null ? Material.GOLD_BLOCK : Boxes.concrete(w.getColor()), 1);
            model = new Figure(at, Miniatures.of(of.game), w == null ? Material.GOLD_BLOCK : Boxes.concrete(w.getColor()), 0.85);
            label = at.getWorld().spawn(at.clone().add(0, 4.2, 0), TextDisplay.class, d -> {
                Boxes.common(d);
                d.addScoreboardTag(Figure.TAG);
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(true);
            });
            age = fresh ? 0 : 100;
            stone.pose(0, fresh ? -1 : 0, 1, 0);
            var g = plugin.getGameManager().getGame(of.game);
            label.setText("§e§l" + (g == null ? of.game : ChatColor.stripColor(MessageUtil.color(g.getDisplayName()))) + (w != null ? "\n§6★ " + w.getColor() + w.getDisplayName() : ""));
        }

        void tick() {
            if (age == 0) { stone.pose(0, 0, 1, 20); label.getWorld().playSound(label.getLocation(), Sound.BLOCK_STONE_PLACE, 1.5f, 0.6f); }
            age += STEP;
            if (age >= 24 && tick % 20 == 0) model.pose(tick * 0.012, 0.85 + 0.06 * Math.sin(tick * 0.05), 1, 20);
        }

        int size() { return stone.size() + model.size() + 1; }

        void remove() { stone.remove(); model.remove(); label.remove(); }
    }

    public LivingLobby(KMCCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "living-lobby.yml");
        var y = YamlConfiguration.loadConfiguration(file);
        own = LobbySpots.load(y.getConfigurationSection("spots"));
        for (String s : y.getStringList("played")) { String[] p = s.split(" ", 2); played.add(new Played(p[0], p.length > 1 ? p[1] : "")); }
        var l = y.getConfigurationSection("levels");
        if (l != null) for (String k : l.getKeys(false)) levels.put(k, l.getInt(k));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40, STEP);
    }

    private void save() {
        var y = new YamlConfiguration();
        own.save(y.createSection("spots"));
        y.set("played", played.stream().map(p -> (p.game + " " + p.winner).trim()).toList());
        levels.forEach((k, v) -> y.set("levels." + k, v));
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("living-lobby.yml: " + e.getMessage()); }
    }

    private boolean on(String part) { return plugin.getConfig().getBoolean("living-lobby." + part, true); }

    private boolean secret() { return preview == null && plugin.getTournamentManager().resultsSecret(); }

    // ── Setup ─────────────────────────────────────────────────────────────────

    /** The places in the real lobby. Call {@link #changed()} after touching it. */
    public LobbySpots spots() { return own; }

    public void changed() { save(); sleep(); }

    /** The same places, built again: a team changed its logo. */
    public void redraw() { sleep(); }

    // ── What happens in the tournament ────────────────────────────────────────

    public void onTournamentStart() { played.clear(); levels.clear(); wantAurora = wantDrift = false; save(); sleep(); }

    /** A game was booked: it gets its monument, and the camps may grow. */
    public void onGame(int seq) {
        var info = plugin.getPointsLedger().game(seq);
        if (info == null) return;
        var teams = PointsLedger.byTeam(plugin.getPointsLedger().forGame(seq));
        played.add(new Played(info.gameId(), teams.isEmpty() ? "" : teams.keySet().iterator().next()));
        if (info.gameId().equals("chaos_carousel")) wantDrift = true;
        save();
    }

    public void onRecord() { wantAurora = true; }

    /** Made up results of {@code games} games; 0 = an untouched lobby, below 0 = the real one again. */
    public void preview(int games) {
        sleep();
        if (games < 0) { preview = null; return; }
        var all = plugin.getGameManager().getEnabledGames();
        var teams = new ArrayList<>(plugin.getTeamManager().getAllTeams());
        int total = Math.max(all.size(), games), n = Math.min(games, all.size());
        List<Played> p = new ArrayList<>();
        Map<String, Integer> points = new HashMap<>();
        for (int i = 0; i < n && !teams.isEmpty(); i++) {
            p.add(new Played(all.get(i).getId(), teams.get((i * 5 + 2) % teams.size()).getId()));
            for (int k = 0; k < teams.size(); k++) points.merge(teams.get(k).getId(), 900 - 90 * ((k + 3) % teams.size()) + 40 * ((i + k) % 3), Integer::sum);
        }
        preview = new Preview(p, points, total);
    }

    public boolean previewing() { return preview != null; }

    public void showAurora() { wantAurora = true; }

    public void showDrift() { wantDrift = true; }

    /** Gone for as long as a show needs the same places (the opening raises its own flags). */
    public void hide(boolean on) { hidden = on; if (on) sleep(); }

    // ── Every two ticks ───────────────────────────────────────────────────────

    private LobbySpots here() {
        if (hidden || !on("enabled")) return null;
        LobbySpots s = plugin.getIsland() != null && plugin.getIsland().isLobby() ? plugin.getIsland().spots() : own;
        if (s == null || s.empty() || s.any().getWorld() == null) return null;
        for (Player p : s.any().getWorld().getPlayers()) if (p.getLocation().distanceSquared(s.any()) < NEAR * NEAR) return s;
        return null;
    }

    private void tick() {
        try {
            if (tick % 10 == 0 || scene == null) {
                LobbySpots now = here();
                if (now != scene || scene != null && !alive()) { sleep(); scene = now; if (now != null) wake(); }
            }
            tick += STEP;
            if (scene == null) return;
            if (tick % 20 == 0) update();
            for (Camp c : camps) c.tick(tick, STEP);
            for (Monument m : monuments) m.tick();
            if (clock != null && tick % 10 == 0) clock.show(plugin.getAutomationManager().secondsToNextGame());
            if (aurora != null && !aurora.tick(STEP)) { aurora.remove(); aurora = null; }
            if (drift != null && !drift.tick(STEP)) { drift.remove(); drift = null; }
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "[Lobby] stopped the living lobby", e);
            sleep();
            task.cancel();
        }
    }

    private boolean alive() {
        for (Camp c : camps) if (!c.alive()) return false;
        for (Monument m : monuments) if (!Boxes.there(m.label)) return false;
        return clock == null || clock.alive();
    }

    private List<KMCTeam> teams() {
        List<KMCTeam> out = new ArrayList<>();
        for (KMCTeam t : plugin.getTeamManager().getTeamsInOrder()) if (preview != null || !t.getMembers().isEmpty()) out.add(t);
        return out.isEmpty() ? new ArrayList<>(plugin.getTeamManager().getTeamsInOrder()) : out;
    }

    private int points(KMCTeam t) { return preview != null ? preview.points.getOrDefault(t.getId(), 0) : t.getPoints(); }

    private List<Played> games() { return preview != null ? preview.played : played; }

    private void wake() {
        List<KMCTeam> teams = teams();
        if (on("camps")) for (int i = 0; i < scene.camps.size() && i < teams.size(); i++) {
            KMCTeam t = teams.get(i);
            camps.add(new Camp(scene.camps.get(i), t, level(t, teams), height(t, teams)));
        }
        if (on("clock") && scene.clock != null) clock = new BlockClock(scene.clock);
        update(false);
    }

    /** What a camp has reached it keeps, and while the results are secret nothing changes. */
    private int level(KMCTeam t, List<KMCTeam> teams) {
        if (preview != null) return CampMath.level(points(t), best(teams), games().size(), preview.total);
        int had = levels.getOrDefault(t.getId(), 0);
        if (secret()) return had;
        int now = Math.max(had, CampMath.level(points(t), best(teams), played.size(), plugin.getAutomationManager().getTotalGames()));
        if (now != had) { levels.put(t.getId(), now); save(); }
        return now;
    }

    private int best(List<KMCTeam> teams) { int b = 0; for (KMCTeam t : teams) b = Math.max(b, points(t)); return b; }

    private double height(KMCTeam t, List<KMCTeam> teams) {
        if (secret()) return CampMath.flag(1, 1, false);
        int rank = 1;
        for (KMCTeam o : teams) if (points(o) > points(t)) rank++;
        return CampMath.flag(rank, teams.size(), best(teams) > 0);
    }

    private void update() { update(true); }

    private void update(boolean fresh) {
        List<KMCTeam> teams = teams();
        boolean secret = secret();
        for (Camp c : camps) {
            c.grow(level(c.team, teams));
            if (!secret) c.flag.hoist(height(c.team, teams));
        }
        List<Played> games = games();
        if (!secret) for (int i = 0; i < monuments.size(); i++) if (!monuments.get(i).told) {             // now everybody may see who won
            monuments.get(i).remove();
            monuments.set(i, new Monument(scene.monuments.get(i), monuments.get(i).of, false));
        }
        if (on("monuments")) for (int i = monuments.size(); i < games.size() && i < scene.monuments.size(); i++) {
            monuments.add(new Monument(scene.monuments.get(i), games.get(i), fresh));
            if (fresh) break;                                                  // one at a time
        }
        Location at = scene.any(), middle = plugin.getArenaManager().getLobby();
        if (middle == null || middle.getWorld() != at.getWorld()) middle = at;
        if (wantDrift && drift == null) { wantDrift = false; if (on("chaos-blocks")) drift = new Drift(middle); }
        if (wantAurora && aurora == null) { wantAurora = false; if (on("northern-lights")) aurora = new Aurora(plugin, middle); }
    }

    /** Everything away; it comes back by itself when somebody is there. */
    private void sleep() {
        camps.forEach(Camp::remove);
        camps.clear();
        monuments.forEach(Monument::remove);
        monuments.clear();
        if (clock != null) clock.remove();
        if (aurora != null) aurora.remove();
        if (drift != null) drift.remove();
        clock = null; aurora = null; drift = null; scene = null;
    }

    public void stop() { sleep(); if (task != null) task.cancel(); }

    /** The boxes that stand there, for the check of the camera views: {minX, minY, minZ, maxX, maxY, maxZ} with a name. */
    public Map<String, double[]> boxes() {
        Map<String, double[]> out = new java.util.LinkedHashMap<>();
        for (Camp c : camps) {
            Location f = c.flag.foot();
            out.put("de vlag van " + ChatColor.stripColor(c.team.getDisplayName()), box(f, 3, c.flag.height()));
        }
        for (int i = 0; i < monuments.size(); i++) out.put("monument " + (i + 1), box(monuments.get(i).label.getLocation().subtract(0, 4.2, 0), 1.7, 4));
        if (clock != null && scene != null) out.put("de klok", box(scene.clock, 7.5, 5));
        return out;
    }

    private static double[] box(Location at, double wide, double high) {
        return new double[]{at.getX() - wide, at.getY(), at.getZ() - wide, at.getX() + wide, at.getY() + high, at.getZ() + wide};
    }

    /** How many displays are there now, and what is standing: for the tests and {@code /kmclobby spots}. */
    public String status() {
        int n = clock == null ? 0 : clock.size();
        for (Camp c : camps) n += c.size();
        for (Monument m : monuments) n += m.size();
        if (aurora != null) n += aurora.size();
        if (drift != null) n += drift.size();
        StringBuilder s = new StringBuilder("camps " + camps.size() + " [");
        for (Camp c : camps) s.append(c.team.getId()).append(' ').append(c.level()).append(' ').append(String.format(java.util.Locale.ROOT, "%.1f", c.flag.height())).append(", ");
        return s + "] monuments " + monuments.size() + " clock " + (clock != null) + " aurora " + (aurora != null) + " drift " + (drift != null) + " displays " + n;
    }

    public World world() { return scene == null ? null : scene.any().getWorld(); }
}
