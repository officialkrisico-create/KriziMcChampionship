package nl.kmc.kmccore.presentation.closing;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lang.Texts.Both;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import nl.kmc.kmccore.presentation.CeremonyFireworks.Moment;
import nl.kmc.kmccore.presentation.Confetti;
import nl.kmc.kmccore.presentation.NightSky;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.closing.ScoreTowers.Climber;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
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
import static nl.kmc.kmccore.lang.Texts.known;
import static nl.kmc.kmccore.lang.Texts.t;

/**
 * Everything around the podium that makes the end of the tournament as big as the opening: night falls, the ten best players climb behind the
 * stage as towers of light until only three secrets are left and those get their names too, then the teams do the same but leave their three
 * secrets to the podium, and at the very end the plane takes the champions home under the last fireworks. Needs nothing but the stage (else the host, else the lobby); without the Pyro Engine only the fireworks are missing.
 * Settings: {@code closing-stage} in config.yml.
 */
public final class ClosingStage {

    private static final String TOWERS = "closing-towers", PLAYERS = "closing-players", CREDITS = "closing-credits", CHAMPIONS = "closing-champions", FAREWELL = "closing-farewell";
    private static final int FIREWORK_TICKS = 640, TOP = 10;

    private static ClosingStage active;

    private final KMCCore plugin;
    private final boolean demo;
    private final Location stage;
    private final List<KMCTeam> standings;
    private final List<BukkitTask> tasks = new ArrayList<>(), partTasks = new ArrayList<>();
    private NightSky night;
    /** Of the players or of the teams, whoever is on; {@link #climbers} are the ones on it. */
    private ScoreTowers towers;
    private List<Climber> climbers = List.of();
    private boolean teamsUp;
    private RescuePlane plane;
    private Runnable partDone, demoEnd;

    private ClosingStage(KMCCore plugin, boolean demo) {
        this.plugin = plugin;
        this.demo = demo;
        this.stage = plugin.getCeremonyFireworks().stage();
        this.standings = plugin.getTournamentManager().getFinalStandings().stream().filter(t -> !t.getMembers().isEmpty() || t.getPoints() > 0).toList();
    }

    private static List<Climber> teams(List<KMCTeam> standings) { return standings.stream().map(Climber::of).toList(); }

    /** The best players of the tournament, at most ten, in the colours of their team. */
    private static List<Climber> bestPlayers(KMCCore plugin) {
        return plugin.getPlayerDataManager().getLeaderboard().stream().filter(p -> p.getPoints() > 0).limit(TOP).map(p -> {
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUuid());
            return new Climber(p.getUuid().toString(), p.getName(), t == null || t.getColor() == null ? ChatColor.WHITE : t.getColor(), p.getPoints(), p.getUuid());
        }).toList();
    }

    /** Will the best player be named on a tower? Then nobody else has to name an MVP. */
    public static boolean showsPlayers(KMCCore plugin) {
        ClosingStage s = active != null ? active : new ClosingStage(plugin, false);
        return s.on("players") && bestPlayers(plugin).size() >= 2;
    }

    /** Opens the stage for the end of a tournament (and tidies one that is still there). */
    public static void open(KMCCore plugin) { open(plugin, false); }

    private static void open(KMCCore plugin, boolean demo) {
        close();
        active = new ClosingStage(plugin, demo);
        if (active.on("night")) active.night = NightSky.fall(plugin, active.stage.getWorld());
    }

    /** Takes everything away again: towers, plane, night and cameras. */
    public static void close() {
        ClosingStage s = active;
        active = null;
        if (s == null) return;
        s.endPart();
        s.tasks.forEach(BukkitTask::cancel);
        if (s.night != null) s.night.day();
        if (s.towers != null) s.towers.remove();
    }

    private boolean on(String part) {
        var c = plugin.getConfig();
        return stage != null && stage.getWorld() != null && c.getBoolean("closing-stage.enabled", true) && c.getBoolean("closing-stage." + part, true);
    }

    // ── A test run ──────────────────────────────────────────────────────────

    /** {@code /kmchost players|towers|farewell}: one part with the points as they stand now. @return false when there is nothing to show */
    public static boolean demo(KMCCore plugin, String part, Runnable done) {
        open(plugin, true);
        ClosingStage s = active;
        Runnable end = () -> { if (active == s) close(); done.run(); };
        s.demoEnd = end;
        if ((part.equals("players") ? bestPlayers(plugin).size() < 2 : s.standings.isEmpty()) || !s.on(part)) { close(); return false; }
        if (part.equals("players")) players(end);
        else if (part.equals("towers")) towers(() -> s.finale(end));
        else { s.build(teams(s.standings)); s.teamsUp = true; s.climbers.forEach(c -> s.towers.reveal(c, false)); farewell(end); }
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

    // ── The towers ──────────────────────────────────────────────────────────

    private void build(List<Climber> who) {
        if (towers != null) towers.remove();
        climbers = who;
        out.clear();
        towers = new ScoreTowers(who, stage, Math.max(6, plugin.getConfig().getDouble("closing-stage.towers-behind", 9)));
    }

    /** The race of the teams: from the last one up to the fourth everybody gets a place, the first three stay a secret for the podium. */
    public static void towers(Runnable done) {
        ClosingStage s = active;
        if (s == null || !s.on("towers") || s.standings.size() < 2 || Bukkit.getOnlinePlayers().isEmpty()) { done.run(); return; }
        s.teamsUp = true;
        s.speak("top-teams");
        s.race(teams(s.standings), both(() -> t("&6&lDE TEAMS")), both(() -> t("&7Wie vliegt er naar huis?")),
                both(() -> s.standings.size() > 3 ? t("&eNog drie teams over") : t("&eWie staat waar?")), () -> s.finishPart(done), 80);
        s.partDone = () -> { s.settle(); s.finishPart(done); };
    }

    /** The race of the best players; here the three secrets are told at once and the first one is the MVP of the tournament. */
    public static void players(Runnable done) {
        ClosingStage s = active;
        List<Climber> best = s == null ? List.of() : bestPlayers(s.plugin);
        if (s == null || !s.on("players") || best.size() < 2 || Bukkit.getOnlinePlayers().isEmpty()) { done.run(); return; }
        Runnable away = () -> { if (s.towers != null) s.towers.remove(); s.towers = null; s.finishPart(done); };
        s.speak("top-players");
        int end = s.race(best, both(() -> t("&b&lTOP {0} SPELERS", best.size())), both(() -> t("&7Wie haalde de meeste punten?")),
                both(() -> t("&eNog drie namen")), () -> { }, 0);
        s.partDone = away;
        long at = end + 90L;
        for (int place = Math.min(3, best.size()); place >= 1; place--) {
            int p = place;
            if (p == 1) for (int i = 0; i < 16; i++) { int n = i; s.part(at + i * 4L, () -> sound(Sound.BLOCK_NOTE_BLOCK_SNARE, 0.3f + n * 0.04f, 0.8f + n * 0.04f)); }
            if (p == 1) at += 70;
            s.part(at, () -> s.unveil(p));
            at += p == 1 ? 170 : 75;
        }
        s.part(at, () -> { s.towers.sink(30); sound(Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.8f); });
        s.part(at + 32, away);
    }

    /** One of the best three players gets his name. */
    private void unveil(int place) {
        Climber c = climbers.get(place - 1);
        towers.reveal(c, place > 1);
        line(place, c);
        title(both(() -> place == 1 ? t("&b&l★ MVP VAN HET TOERNOOI ★") : place == 2 ? t("&7&lTWEEDE SPELER") : t("&c&lDERDE SPELER")),
                both(() -> t("{0} &8— &e{1} punten", c.label(), c.points())), place == 1 ? 120 : 50);
        sound(place == 1 ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_NOTE_BLOCK_BELL, 1f, place == 1 ? 1.1f : 1.4f - place * 0.1f);
        if (place > 1) return;
        plugin.getCeremonyFireworks().play(Moment.MVP, false, List.of(c.color()));
        Player p = c.head() == null ? null : Bukkit.getPlayer(c.head());
        if (p != null) partTasks.add(Confetti.shower(plugin, p::getLocation, 3, 120));
    }

    /**
     * Everybody starts to climb at the same speed; whoever stops gets a name, until three are left.
     *
     * @return the tick at which those three stop; {@code after} runs {@code hold} ticks later
     */
    private int race(List<Climber> who, Both<String> top, Both<String> sub, Both<String> left, Runnable after, int hold) {
        build(who);
        TowerPlan plan = towers.plan;
        int end = plan.end();
        boolean players = !teamsUp;
        if (!players) plugin.getCeremonyFireworks().play(Moment.CLOSING);
        camera(players ? PLAYERS : TOWERS, players ? "players" : "closing",
                players ? CeremonyCameras.players(stage, end, 510) : CeremonyCameras.towers(stage, end + 90));
        title(top, sub, 60);
        part(TowerPlan.START, towers::grow);
        for (int i = 0; TowerPlan.START + i * 5 < end; i++) {
            float pitch = 0.5f + 1.4f * i * 5 / end;
            part(TowerPlan.START + i * 5L, () -> sound(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 0.5f, pitch));
        }
        for (int place = who.size(); place > TowerPlan.MYSTERY; place--) {
            int p = place;
            part(plan.stop(place), () -> dropOut(p, true));
        }
        part(end, () -> {
            towers.mystery();
            title(both(() -> "&6&l? ? ?"), left, 60);
            sound(Sound.BLOCK_BELL_RESONATE, 1f, 0.8f);
            sound(Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        });
        part(end + (long) hold, after);
        return end;
    }

    /** Skipped: everything stands as it should. */
    private void settle() {
        for (int place = climbers.size(); place > TowerPlan.MYSTERY; place--) dropOut(place, false);
        towers.mystery();
    }

    private final Set<Integer> out = new HashSet<>();

    private void dropOut(int place, boolean show) {
        if (!out.add(place)) return;
        Climber c = climbers.get(place - 1);
        towers.reveal(c, show);
        line(place, c);
        if (show) sound(Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.7f + 0.8f * (climbers.size() - place) / climbers.size());
    }

    private static void line(int place, Climber c) {
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(both(() -> t("  §7{0}e  {1} §8- §e{2} punten", place, c.label(), c.points())).of(p));
    }

    /** What the host says with it, when there is one. */
    private void speak(String dialogue) {
        try { if (plugin.getHost() != null) plugin.getHost().onClosing(dialogue, demo); }
        catch (RuntimeException e) { plugin.getLogger().warning("[KMC] Host bij " + dialogue + ": " + e); }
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
        towers.reveal(Climber.of(team), place > 1);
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
    public static void salute(KMCTeam team) { if (active != null && active.towers != null) active.towers.salute(team.getId()); }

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
            List<String> thanks = plugin.getConfig().getStringList("credits.thanks");        // the only goodbye of the evening
            String first = thanks.isEmpty() ? "&6&lBedankt voor het spelen!" : thanks.get(0), then = thanks.size() < 2 ? "&7Tot het volgende KMC-event!" : thanks.get(1);
            title(both(() -> known(first)), both(() -> known(then)), 110);
            for (String l : thanks.stream().skip(2).toList()) for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(MessageUtil.color(both(() -> known(l)).of(p)));
            sound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        });
        partDone = () -> { finishPart(() -> { if (night != null) night.day(); tasks.forEach(BukkitTask::cancel); tasks.clear(); done.run(); }); };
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
        stop(PLAYERS, "players");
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
