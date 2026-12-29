package nl.kmc.kmccore.presentation.closing;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lang.Texts.Both;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import nl.kmc.kmccore.presentation.CeremonyFireworks.Moment;
import nl.kmc.kmccore.presentation.Confetti;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static nl.kmc.kmccore.lang.Texts.both;
import static nl.kmc.kmccore.lang.Texts.t;

/**
 * Everything around the podium that makes the end of the tournament as big as the opening: night falls, a tower of light per team climbs behind
 * the stage until only three secrets are left, the podium lights those up one by one, and at the very end the plane takes the champions home
 * under the last fireworks. Needs nothing but the stage (else the host, else the lobby); without the Pyro Engine only the fireworks are missing.
 * Settings: {@code closing-stage} in config.yml.
 */
public final class ClosingStage {

    private static final String TOWERS = "closing-towers", CREDITS = "closing-credits", CHAMPIONS = "closing-champions", FAREWELL = "closing-farewell";
    private static final long NIGHT = 18000;
    private static final int NIGHTFALL = 100, FIREWORK_TICKS = 640;

    private static ClosingStage active;

    private final KMCCore plugin;
    private final boolean demo;
    private final Location stage;
    private final List<KMCTeam> standings;
    private final List<BukkitTask> tasks = new ArrayList<>(), partTasks = new ArrayList<>();
    private final Set<UUID> dark = new HashSet<>();
    private ScoreTowers towers;
    private RescuePlane plane;
    private Runnable partDone, demoEnd;

    private ClosingStage(KMCCore plugin, boolean demo) {
        this.plugin = plugin;
        this.demo = demo;
        this.stage = plugin.getCeremonyFireworks().stage();
        this.standings = plugin.getTournamentManager().getFinalStandings().stream().filter(t -> !t.getMembers().isEmpty() || t.getPoints() > 0).toList();
    }

    /** Opens the stage for the end of a tournament (and tidies one that is still there). */
    public static void open(KMCCore plugin) { open(plugin, false); }

    private static void open(KMCCore plugin, boolean demo) {
        close();
        active = new ClosingStage(plugin, demo);
        if (active.on("night")) active.nightfall();
    }

    /** Takes everything away again: towers, plane, night and cameras. */
    public static void close() {
        ClosingStage s = active;
        active = null;
        if (s == null) return;
        s.endPart();
        s.tasks.forEach(BukkitTask::cancel);
        s.day();
        if (s.towers != null) s.towers.remove();
    }

    private boolean on(String part) {
        var c = plugin.getConfig();
        return stage != null && stage.getWorld() != null && c.getBoolean("closing-stage.enabled", true) && c.getBoolean("closing-stage." + part, true);
    }

    // ── A test run ──────────────────────────────────────────────────────────

    /** {@code /kmchost towers|farewell}: one part with the teams as they stand now. @return false when there is nothing to show */
    public static boolean demo(KMCCore plugin, String part, Runnable done) {
        open(plugin, true);
        ClosingStage s = active;
        Runnable end = () -> { if (active == s) close(); done.run(); };
        s.demoEnd = end;
        if (s.standings.isEmpty() || !s.on(part)) { close(); return false; }
        if (part.equals("towers")) towers(() -> s.finale(end));
        else { s.build(true); farewell(end); }
        return true;
    }

    /** The end of the towers test: the first three get their names after each other, as on the podium. */
    private void finale(Runnable end) {
        for (int place = Math.min(3, standings.size()); place >= 1; place--) {
            KMCTeam team = standings.get(place - 1);
            int p = place;
            part((3 - place) * 50L + 20, () -> reveal(team, p));
        }
        part(260, () -> finishPart(end));
        partDone = () -> finishPart(end);
    }

    public static boolean isDemo() { return active != null && active.demo; }

    /** Skips the part that is playing now. @return false when nothing is */
    public static boolean skip() {
        if (active == null || active.partDone == null) return false;
        if (active.demo) { active.demoEnd.run(); return true; }
        active.partDone.run();
        return true;
    }

    // ── Night ───────────────────────────────────────────────────────────────

    /** Only the sky the players see changes; the time of the world stays as it is. */
    private void nightfall() {
        long from = stage.getWorld().getTime() % 24000, way = Math.floorMod(NIGHT - from, 24000L);
        int[] t = {0};
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            t[0]++;
            if (t[0] > NIGHTFALL && t[0] % 20 != 0) return;
            double part = Math.min(1, t[0] / (double) NIGHTFALL);
            for (Player p : stage.getWorld().getPlayers()) if (t[0] <= NIGHTFALL || !dark.contains(p.getUniqueId())) {
                p.setPlayerTime((from + Math.round(way * part)) % 24000, false);
                dark.add(p.getUniqueId());
            }
        }, 1, 1));
    }

    private void day() {
        for (UUID u : dark) { Player p = Bukkit.getPlayer(u); if (p != null) p.resetPlayerTime(); }
        dark.clear();
    }

    // ── The score towers ────────────────────────────────────────────────────

    private void build(boolean finished) {
        if (towers != null) return;
        towers = new ScoreTowers(standings, stage, Math.max(6, plugin.getConfig().getDouble("closing-stage.towers-behind", 9)));
        if (finished) standings.forEach(t -> towers.reveal(t, false));
    }

    /** The race of the towers: from the last team up to the fourth everybody gets a place, the first three stay a secret. */
    public static void towers(Runnable done) {
        ClosingStage s = active;
        if (s == null || !s.on("towers") || s.standings.size() < 2 || Bukkit.getOnlinePlayers().isEmpty()) { done.run(); return; }
        s.race(done);
    }

    private void race(Runnable done) {
        build(false);
        TowerPlan plan = towers.plan;
        int end = plan.end();
        plugin.getCeremonyFireworks().play(Moment.CLOSING);
        camera(TOWERS, "closing", CeremonyCameras.towers(stage, end + 90));
        title(both(() -> t("&6&lDE EINDSTAND")), both(() -> t("&7Wie blijft er over?")), 60);
        part(TowerPlan.START, towers::grow);
        for (int i = 0; TowerPlan.START + i * 5 < end; i++) {
            float pitch = 0.5f + 1.4f * i * 5 / end;
            part(TowerPlan.START + i * 5L, () -> sound(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 0.5f, pitch));
        }
        for (int place = standings.size(); place > TowerPlan.MYSTERY; place--) {
            int p = place;
            part(plan.stop(place), () -> dropOut(p, true));
        }
        part(end, () -> {
            towers.mystery();
            title(both(() -> "&6&l? ? ?"), both(() -> standings.size() > 3 ? t("&eNog drie teams over") : t("&eWie staat waar?")), 60);
            sound(Sound.BLOCK_BELL_RESONATE, 1f, 0.8f);
            sound(Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        });
        partDone = () -> {                                                        // skipped, or simply over: everything stands as it should
            for (int place = standings.size(); place > TowerPlan.MYSTERY; place--) dropOut(place, false);
            towers.mystery();
            finishPart(done);
        };
        part(end + 80L, partDone);
    }

    private final Set<Integer> out = new HashSet<>();

    private void dropOut(int place, boolean show) {
        if (!out.add(place)) return;
        KMCTeam team = standings.get(place - 1);
        towers.reveal(team, show);
        for (Player p : Bukkit.getOnlinePlayers())
            p.sendMessage(both(() -> t("  §7{0}e  {1} §8- §e{2} punten", place, team.getColor() + "§l" + team.getDisplayName(), team.getPoints())).of(p));
        if (show) sound(Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.7f + 0.8f * (standings.size() - place) / standings.size());
    }

    /** True while the towers stand behind the stage (a camera that looks at the podium then has to show them too). */
    public static boolean towering() { return active != null && active.towers != null; }

    /** The podium names a team: its tower lights up, and the sky joins in. */
    public static void reveal(KMCCore plugin, KMCTeam team, int place) {
        Moment m = place == 1 ? Moment.WINNER : place == 2 ? Moment.SECOND : Moment.THIRD;
        plugin.getCeremonyFireworks().play(m, false, List.of(team.getColor()));
        if (active != null) active.reveal(team, place);
    }

    private void reveal(KMCTeam team, int place) {
        if (towers == null) return;
        towers.reveal(team, place > 1);
        if (place != 1) return;
        Location top = plugin.getPodium().isSet() ? plugin.getPodium().spot(1) : stage.clone();
        tasks.add(Confetti.shower(plugin, () -> top, 3, 300));
        sound(Sound.ENTITY_ENDER_DRAGON_GROWL, 0.25f, 1.6f);
    }

    /** From here on the viewers follow the tower of the champions instead of the host. The champions themselves stay on the podium. */
    public static void watchChampions(KMCCore plugin, java.util.Collection<UUID> onPodium, int ticks) {
        ClosingStage s = active;
        var cm = plugin.getCinematicManager();
        if (s == null || s.towers == null || cm == null || !s.on("cameras")) return;
        List<Player> viewers = new ArrayList<>(Bukkit.getOnlinePlayers());
        viewers.removeIf(p -> onPodium.contains(p.getUniqueId()));
        if (viewers.isEmpty()) return;
        cm.stopRoute(nl.kmc.kmccore.host.HostManager.CAMERA_KEY);
        cm.stopRoute(nl.kmc.kmccore.presentation.PodiumManager.CAMERA_KEY);
        cm.playRouteInstance(CHAMPIONS, CeremonyCameras.champions(s.stage, ticks), viewers, false, null);
    }

    public static void podiumOver(KMCCore plugin) {
        if (plugin.getCinematicManager() != null) plugin.getCinematicManager().stopRoute(CHAMPIONS);
    }

    // ── During the credits ──────────────────────────────────────────────────

    /** The camera glides past the towers while the credits roll. */
    public static void credits(int ticks) {
        ClosingStage s = active;
        if (s != null && s.towers != null) s.camera(CREDITS, "credits", CeremonyCameras.credits(s.stage, ticks));
    }

    public static void creditsOver() { if (active != null) active.stop(CREDITS, "credits"); }

    /** A team is on screen: a shell in its colour from its own tower. */
    public static void salute(KMCTeam team) { if (active != null && active.towers != null) active.towers.salute(team); }

    // ── The farewell ────────────────────────────────────────────────────────

    /** The plane with the champions, and then the last and biggest fireworks. After it, it is day again. */
    public static void farewell(Runnable done) {
        ClosingStage s = active;
        if (s == null || !s.on("farewell") || s.standings.isEmpty() || Bukkit.getOnlinePlayers().isEmpty()) { done.run(); return; }
        s.depart(done);
    }

    private void depart(Runnable done) {
        KMCTeam champions = standings.get(0);
        String name = champions.getColor() + "§l" + champions.getDisplayName();
        boolean works = nl.kmc.core.Fireworks.available() && plugin.getCeremonyFireworks().get(Moment.FAREWELL).enabled;
        int fly = RescuePlane.TICKS, end = fly + (works ? FIREWORK_TICKS : 120);
        camera(FAREWELL, "farewell", CeremonyCameras.farewell(stage, end));
        title(both(() -> t("&e&lNOG ÉÉN KEER")), both(() -> t("&7Kijk naar de lucht")), 50);
        part(30, () -> {
            plane = new RescuePlane(stage, 30, 17, champions);
            sound(Sound.ITEM_ELYTRA_FLYING, 0.5f, 0.6f);
            partTasks.add(Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (plane != null && !plane.fly()) { plane.remove(); plane = null; } }, 2, 1));
        });
        part(80, () -> title(both(() -> name), both(() -> t("&fvliegt naar huis")), 80));
        part(fly, () -> { quiet(); plugin.getCeremonyFireworks().play(Moment.FAREWELL); });
        part(end - 130L, () -> {
            String kmc = plugin.getConfig().getString("tournament.name", "KMC");
            title(both(() -> "&6&l" + kmc), both(() -> t("&eBedankt voor het spelen. Tot de volgende!")), 110);
            sound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        });
        partDone = () -> { finishPart(() -> { day(); tasks.forEach(BukkitTask::cancel); tasks.clear(); done.run(); }); };
        part(end, partDone);
    }

    private void quiet() { for (Player p : Bukkit.getOnlinePlayers()) p.stopSound(Sound.ITEM_ELYTRA_FLYING); }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private void part(long tick, Runnable r) { partTasks.add(Bukkit.getScheduler().runTaskLater(plugin, r, tick)); }

    /** Ends what plays now, once, and goes on. */
    private void finishPart(Runnable next) { if (partDone == null) return; endPart(); next.run(); }

    private void endPart() {
        partDone = null;
        partTasks.forEach(BukkitTask::cancel);
        partTasks.clear();
        if (plane != null) { plane.remove(); plane = null; quiet(); }
        stop(TOWERS, "closing");
        stop(CREDITS, "credits");
        podiumOver(plugin);
        stop(FAREWELL, "farewell");
        plugin.getCeremonyFireworks().stop(Moment.FAREWELL);
    }

    /** A route the admin recorded under {@code recorded} goes before the one that is worked out. */
    private void camera(String key, String recorded, CameraRoute route) {
        var cm = plugin.getCinematicManager();
        if (cm == null || !on("cameras")) return;
        var everybody = new ArrayList<Player>(Bukkit.getOnlinePlayers());
        if (cm.routeExists(recorded)) cm.playRoute(recorded, everybody, null);
        else cm.playRouteInstance(key, route, everybody, null);
    }

    private void stop(String key, String recorded) {
        var cm = plugin.getCinematicManager();
        if (cm == null) return;
        cm.stopRoute(key);
        cm.stopRoute(recorded);
    }

    private static void sound(Sound s, float volume, float pitch) { for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, s, volume, pitch); }

    private static void title(Both<String> top, Both<String> sub, int ticks) {
        for (Player p : Bukkit.getOnlinePlayers()) p.sendTitle(MessageUtil.color(top.of(p)), MessageUtil.color(sub.of(p)), 8, ticks, 12);
    }
}
