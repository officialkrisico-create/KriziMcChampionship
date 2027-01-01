package nl.kmc.kmccore.managers;

import static nl.kmc.kmccore.lang.Texts.both;
import static nl.kmc.kmccore.lang.Texts.known;
import static nl.kmc.kmccore.lang.Texts.t;

import nl.kmc.kmccore.lang.Texts;
import nl.kmc.kmccore.lang.Texts.Both;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.models.PlayerData;
import nl.kmc.kmccore.util.MessageUtil;
import nl.kmc.kmccore.presentation.opening.GrandShow;
import nl.kmc.kmccore.presentation.ChatLayout;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tournament automation engine.
 *
 * <p>FIX — auto-skip unconfigured games: {@link #enterPreStart(KMCGame)}
 * now checks arena readiness. If the next game has no arena configured,
 * it's skipped and the engine picks another. Prevents teleporting
 * players to null locations or pasting missing schematics.
 */
public class AutomationManager {

    public enum State { IDLE, GAME_ACTIVE, INTERMISSION, READY_CHECK, VOTING, PRE_START, PAUSED }

    private final KMCCore plugin;

    private State      state            = State.IDLE;
    private State      stateBeforePause = State.IDLE;
    private int        gamesThisRound   = 0;
    private int        countdownSeconds = 0;

    /** Games finished this tournament. */
    private int        gamesPlayedTotal = 0;

    /** /pause during a game: the automation holds still as soon as that game is over. */
    private boolean    pauseAfterGame;
    /** True while a rerun is tearing the running game down, so its end isn't treated as a result. */
    private boolean    rerunInProgress;

    /** Everything needed to roll the tournament back to the moment just before the last game launched. */
    record PreGameState(String gameId, String snapshotLabel, String tournamentData,
                                int gamesThisRound, int gamesPlayedTotal, int round,
                                String repGameId, int repetition, int maxRepetitions,
                                boolean goldenActive, double goldenMultiplier,
                                int ledgerEntries, int ledgerHighlights, int ledgerGameSeq) {}
    private PreGameState preGame;

    /** Standings just before the running game started — for the rise/fall animation afterwards. */
    private Map<String, Integer> ranksBefore = new HashMap<>();
    private Map<String, Integer> pointsBefore = new HashMap<>();

    private BukkitTask tickTask;
    private BossBar    bossBar, bossBarEn;            // the same bar for the Dutch and the English players

    /** Games already attempted this cycle (avoid infinite skip loops). */
    private final Set<String> attemptedThisCycle = new HashSet<>();

    // Repetition tracking — how many times the current game plays back-to-back.
    private String currentRepGameId  = null;
    private int    currentRepetition = 0;
    private int    maxRepetitions    = 1;

    // Scheduled auto-start (clock-time start of the whole ceremony flow).
    private BukkitTask scheduledStartTask;
    private long       scheduledStartAtMs;

    public AutomationManager(KMCCore plugin) {
        this.plugin = plugin;
        this.recoveryFile = new java.io.File(plugin.getDataFolder(), "recovery.yml");
    }

    /** Written when a game launches and removed when it ends: when it exists at startup the server went down in the middle of a game. */
    private final java.io.File recoveryFile;

    // ----------------------------------------------------------------
    // Control
    // ----------------------------------------------------------------

    /** Stages of the opening presentation, in order (each is a section of ceremonies.yml). */
    private static final List<String> OPENING_STAGES = List.of(
            "opening", "team-showcase", "how-it-works", "game-lineup", "official-start");

    private static final Map<String, String> STAGE_LABELS = Map.of(
            "opening",             "Opening",
            "how-it-works",        "Spelregels",
            "team-showcase",       "De teams",
            "game-lineup",         "De games",
            "official-start",      "De start");

    private static final BarColor[] STAGE_COLORS = {
            BarColor.YELLOW, BarColor.BLUE, BarColor.GREEN, BarColor.PURPLE, BarColor.RED };

    /** Chat accent colour per stage: gold, aqua, dark aqua, green, red. */
    private static final char[] STAGE_CHAT_COLORS = { '6', 'b', '3', 'a', 'c' };

    // Opening-presentation bookkeeping: every scheduled step carries the generation it was
    // scheduled in, so stop()/skip simply bump the counter and anything still pending is a no-op.
    private int                  ceremonyGeneration;
    private boolean              ceremonyActive;
    private final List<BukkitTask> ceremonyTasks = new ArrayList<>();
    private BukkitTask           stageBarTask;

    // ── Locator bar (the waypoint bar showing other players) is off for the whole event ──

    private final java.util.Map<java.util.UUID, Boolean> previousLocatorBar = new java.util.HashMap<>();

    private static org.bukkit.GameRule<Boolean> locatorBarRule() {
        return org.bukkit.GameRules.LOCATOR_BAR;
    }

    private void disableLocatorBar() {
        var rule = locatorBarRule();
        if (rule == null) return;
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            try {
                previousLocatorBar.putIfAbsent(w.getUID(), w.getGameRuleValue(rule));
                w.setGameRule(rule, false);
            } catch (Throwable ignored) { }
        }
    }

    /** The respawn button never shows during a session (the death screen of the ghost system replaces it). */
    private final java.util.Map<java.util.UUID, Boolean> previousImmediateRespawn = new java.util.HashMap<>();

    private void enableImmediateRespawn() {
        if (!plugin.getConfig().getBoolean("death-screen.instant-respawn", true)) return;
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            try {
                previousImmediateRespawn.putIfAbsent(w.getUID(), w.getGameRuleValue(org.bukkit.GameRules.IMMEDIATE_RESPAWN));
                w.setGameRule(org.bukkit.GameRules.IMMEDIATE_RESPAWN, true);
            } catch (Throwable ignored) { }
        }
    }

    private void restoreImmediateRespawn() {
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            Boolean prev = previousImmediateRespawn.get(w.getUID());
            if (prev == null) continue;
            try { w.setGameRule(org.bukkit.GameRules.IMMEDIATE_RESPAWN, prev); } catch (Throwable ignored) { }
        }
        previousImmediateRespawn.clear();
    }

    private void restoreLocatorBar() {
        var rule = locatorBarRule();
        if (rule == null) { previousLocatorBar.clear(); return; }
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            Boolean prev = previousLocatorBar.get(w.getUID());
            if (prev == null) continue;
            try { w.setGameRule(rule, prev); } catch (Throwable ignored) { }
        }
        previousLocatorBar.clear();
    }

    public void start() {
        if (demoStageRun) skipDemoStage();            // a test stage never blocks the real start
        if (state != State.IDLE || ceremonyActive) return;
        disableLocatorBar();
        enableImmediateRespawn();
        gamesThisRound = 0;
        gamesPlayedTotal = 0;
        pauseAfterGame = false;
        preGame = null;
        attemptedThisCycle.clear();
        nl.kmc.kmccore.scoring.StatsBook.removeFromAll();   // the book of the previous tournament
        createBossBar();
        host().ifPresent(h -> h.onAutomationStart());   // the host becomes active — once, only now
        // Opening presentation: opening → how it works → rounds & points → teams → games.
        // Each stage shows its title, reveals its chat lines one at a time (with a soft chime),
        // keeps a progress bar, and always leaves a read-pause before the next stage.
        ceremonyActive = true;
        plugin.getChatGate().mute("ceremony:opening");
        final int gen = ++ceremonyGeneration;
        boolean played = openingMode == null ? playableOpening(plugin.getConfig()) : openingMode.equals("playable");
        openingMode = null;
        if (played) {
            playOpening(gen, () -> {
                ceremonyActive = false;
                plugin.getChatGate().unmute("ceremony:opening");
                enterIntermission();
            });
            return;
        }
        // The host tells the KMC lore first (walking, with camera work); the opening presentation follows it.
        runLoreIntro(gen, () -> runCeremonyStage(gen, 0, () -> {
            cancelStageBar();
            // The countdown to the vote only starts when the host has said everything.
            awaitHost(gen, () -> {
                ceremonyActive = false;
                plugin.getChatGate().unmute("ceremony:opening");
                enterIntermission();
            });
        }));
    }

    // ── The opening that everybody plays himself (the plane crash) ────────────

    private nl.kmc.kmccore.presentation.opening.crash.CrashOpening crash;
    private String openingMode;

    /** Whether the opening is the one the players play themselves, or the old one that is watched through cameras. */
    public static boolean playableOpening(org.bukkit.configuration.ConfigurationSection cfg) { return !"camera".equalsIgnoreCase(cfg.getString("opening.mode", "playable")); }

    /** For the next start only: {@code playable} or {@code camera}. */
    public void nextOpening(String mode) { openingMode = mode; }

    /** Which part of the crash opening is busy, or null. */
    public String openingPart() { return crash == null ? null : crash.phase(); }

    private void playOpening(int gen, Runnable then) {
        var lm = plugin.getLanguageManager();
        crash = new nl.kmc.kmccore.presentation.opening.crash.CrashOpening(plugin, new nl.kmc.kmccore.presentation.opening.crash.CrashOpening.Desk() {
            @Override public void bar(String key, BarColor color, double progress, Object... args) { setBossBar(new Both<>(lm.tr("nl", key, args), lm.tr("en", key, args)), color, Math.max(0, Math.min(1, progress))); }
            @Override public void language() { announceLanguage(gen, 0); }
            @Override public void countdown(Runnable done) { officialStart(gen, false, done); }
        }, () -> { crash = null; if (gen == ceremonyGeneration) then.run(); });
        crash.start();
    }

    /** Plays the crash opening without a session ({@code /kmctest lobby opening}). */
    public boolean demoPlayableOpening() {
        if (state != State.IDLE || ceremonyActive) return false;
        demoStageRun = true;
        ceremonyActive = true;
        final int gen = ++ceremonyGeneration;
        host().ifPresent(h -> h.demoBegin());
        createBossBar();
        playOpening(gen, () -> finishDemoStage(gen));
        return true;
    }

    /** The server stops: nothing of the opening stays behind. */
    public void stopOpening() { if (crash != null) { crash.stop(); crash = null; } }

    /** How long until the next game begins when nothing is skipped; -1 when none is coming. */
    public int secondsToNextGame() {
        int pre = plugin.getConfig().getInt("automation.prestart-seconds", 10);
        int vote = plugin.getConfig().getBoolean("games.voting-enabled", true) ? plugin.getConfig().getInt("games.voting-duration", 30) : 0;
        return switch (state) {
            case INTERMISSION -> Math.max(0, countdownSeconds) + vote + pre;
            case VOTING -> Math.max(0, countdownSeconds) + pre;
            case PRE_START -> Math.max(0, countdownSeconds);
            default -> -1;
        };
    }

    /**
     * The KMC lore: the host's story at the start of the tournament. {@code then} runs exactly once when it is
     * over (or at once when there is none, or when the host fails to report back within the story's length).
     */
    private void runLoreIntro(int gen, Runnable then) {
        final boolean[] fired = {false};
        Runnable proceed = () -> {
            if (fired[0]) return;
            fired[0] = true;
            if (gen != ceremonyGeneration) return;          // skipped or stopped meanwhile
            cancelStageBar();
            then.run();
        };
        var hostMgr = host();
        int ticks = hostMgr.isPresent() ? hostMgr.get().playLoreIntro(proceed) : -1;
        if (ticks < 0) { proceed.run(); return; }
        setBossBar(both(() -> t("&6&lKMC &8| &eDe lore")), BarColor.PURPLE, 1.0);
        // Safety net: whatever happens to the host, the story never holds the tournament longer than this.
        ceremonyLater(gen, ticks + 200L, proceed);
    }

    /** Waits (at most a while) until the host has nothing left to say, then continues with {@code then}. */
    private void awaitHost(int gen, Runnable then) {
        final boolean[] fired = {false};
        Runnable proceed = () -> {
            if (fired[0]) return;
            fired[0] = true;
            if (gen != ceremonyGeneration) return;
            then.run();
        };
        var hostMgr = host();
        if (hostMgr.isEmpty()) { proceed.run(); return; }
        int max = Math.max(5, plugin.getConfig().getInt("host.lore-intro.wait-for-host-seconds", 120));
        hostMgr.get().whenQuiet(max, proceed);
        ceremonyLater(gen, (max + 5L) * 20L, proceed);
    }

    /** True while the opening presentation is still playing. */
    public boolean isCeremonyActive() { return ceremonyActive; }

    // ── Test run of one opening stage ({@code /kmchost opening|rules|overview|teams|lineup}) ──

    private boolean demoStageRun;

    /**
     * Runs ONE stage of the opening presentation exactly as {@code /kmcauto start} does (camera route, title,
     * chat blocks, fireworks, team showcase, host speech), without a session. Only when nothing real is going on.
     */
    public boolean demoStage(String phase) {
        int idx = OPENING_STAGES.indexOf(phase);
        var hostMgr = host();
        if (idx < 0 || state != State.IDLE || ceremonyActive || hostMgr.isEmpty()) return false;
        demoStageRun = true;
        ceremonyActive = true;
        final int gen = ++ceremonyGeneration;
        hostMgr.get().demoBegin();
        createBossBar();
        runCeremonyStage(gen, idx, () -> endDemoStage(gen));
        return true;
    }

    private void endDemoStage(int gen) {
        if (gen != ceremonyGeneration || !demoStageRun) return;
        cancelStageBar();
        // like the real flow: the stage is over when the host has said everything
        var hostMgr = host();
        if (hostMgr.isPresent()) hostMgr.get().whenQuiet(120, () -> finishDemoStage(gen));
        else finishDemoStage(gen);
    }

    private void finishDemoStage(int gen) {
        if (gen != ceremonyGeneration || !demoStageRun) return;
        cancelStageBar();
        hideBossBar();
        demoStageRun = false;
        ceremonyActive = false;
        host().ifPresent(h -> h.demoEnd());
    }

    /** True while a test stage ({@link #demoStage}) is playing. */
    public boolean isDemoStage() { return demoStageRun; }

    /** Stops a test stage; the real flow is not touched. @return false when none was running. */
    public boolean skipDemoStage() {
        if (!demoStageRun) return false;
        cancelCeremony();                       // also ends the demo state of the host
        host().ifPresent(h -> h.skipAll());
        for (Player p : Bukkit.getOnlinePlayers()) p.clearTitle();
        return true;
    }

    /** Skips the rest of the opening presentation and goes straight to the first intermission. */
    public boolean skipCeremony() {
        if (!ceremonyActive) return false;
        if (demoStageRun) return skipDemoStage();
        cancelCeremony();
        host().ifPresent(h -> h.skipAll());      // the lore and the stage speeches go with it
        for (Player p : Bukkit.getOnlinePlayers()) p.clearTitle();
        tell("auto.skip-presentation");
        enterIntermission();
        return true;
    }

    private nl.kmc.kmccore.presentation.TeamShowcase teamShowcase;

    private void cancelCeremony() {
        if (demoStageRun) { demoStageRun = false; hideBossBar(); host().ifPresent(h -> h.demoEnd()); }
        if (grandShow != null) { grandShow.stop(); grandShow = null; }
        stopOpening();
        if (teamShowcase != null) { teamShowcase.cancel(); teamShowcase = null; }
        host().ifPresent(h -> h.onShowcaseEnd());
        try { plugin.getCeremonyFireworks().cancelAll(); } catch (Throwable ignored) { }
        boolean wasActive = ceremonyActive;
        ceremonyGeneration++;
        ceremonyActive = false;
        plugin.getChatGate().unmute("ceremony:opening");
        ceremonyTasks.forEach(BukkitTask::cancel);
        ceremonyTasks.clear();
        cancelStageBar();
        if (wasActive) {
            var cm = plugin.getCinematicManager();
            if (cm != null) cm.stopAll();
        }
    }

    private void ceremonyLater(int gen, long delayTicks, Runnable r) {
        ceremonyTasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (gen == ceremonyGeneration) r.run();
        }, Math.max(0L, delayTicks)));
    }

    /**
     * Runs one stage of the opening presentation: plays its camera route (if any), shows its
     * title, reveals its lines spaced out, then waits at least the configured duration AND a
     * read buffer after the last line before moving to the next stage.
     */
    private void runCeremonyStage(int gen, int idx, Runnable done) {
        if (gen != ceremonyGeneration) return;
        if (idx >= OPENING_STAGES.size()) { done.run(); return; }

        String phase = OPENING_STAGES.get(idx);
        ceremonyTasks.clear();
        Runnable following = demoStageRun ? done : () -> runCeremonyStage(gen, idx + 1, done);
        Runnable next = !phase.equals("official-start") ? following : () -> awaitHost(gen, () -> officialStart(gen, true, following));

        stageCamera(phase, () -> {
            if (gen != ceremonyGeneration) return;
            var cm = plugin.getCeremonyManager();
            if (cm == null) { next.run(); return; }

            Map<String, String> ph = basePlaceholders();
            showCeremonyTitle(both(() -> cm.getTitle(phase, ph)), both(() -> cm.getSubtitle(phase, ph)));
            playStageSound(idx);
            stageBurst(idx);
            fireworksForStage(phase);
            host().ifPresent(h -> h.onCeremonyStage(phase));

            // Chat script for this stage: a framed header, then one block per message (laid out
            // with centring / wrapping), then stage-specific content, then a closing rule.
            char color = STAGE_CHAT_COLORS[idx % STAGE_CHAT_COLORS.length];
            boolean interactiveShowcase = phase.equals("team-showcase") && !plugin.getTeamManager().getTeamsSortedByPoints().isEmpty();
            Both<List<List<String>>> blocks = both(() -> stageBlocks(phase, color, cm, ph));
            long langHold = idx == 0 ? announceLanguage(gen, 50L) : 0L;   // the very first thing after the lore
            long end = revealBlocks(gen, blocks, langHold, cm);
            if (interactiveShowcase) {
                var teams = plugin.getTeamManager().getTeamsSortedByPoints();
                teamShowcase = new nl.kmc.kmccore.presentation.TeamShowcase(plugin);
                ceremonyLater(gen, end, () -> host().ifPresent(h -> h.onShowcaseBegin()));
                end = teamShowcase.schedule(teams, both(this::buildTeamShowcaseBlocks), end,
                        (delay, task) -> ceremonyLater(gen, delay, task));
                ceremonyLater(gen, end, () -> host().ifPresent(h -> h.onShowcaseEnd()));
                ceremonyLater(gen, end, () -> {
                    Bukkit.broadcastMessage(ChatLayout.rule(color));
                    Bukkit.broadcastMessage("");
                });
            }
            if (phase.equals("game-lineup")) end = Math.max(end, scheduleGameLineup(gen, cm, end));

            long total = Math.max(cm.getDuration(phase, 8) * 20L, end + cm.getReadBufferTicks());
            startStageBar(gen, idx, phase, total);
            ceremonyLater(gen, total, next);
        });
    }

    /** The chat script of a stage, in the language that is busy now. */
    private List<List<String>> stageBlocks(String phase, char color, CeremonyManager cm, Map<String, String> ph) {
            List<List<String>> blocks = new ArrayList<>();
            blocks.add(ChatLayout.header(color, ChatColor.stripColor(cm.getTitle(phase, ph)), ChatColor.stripColor(cm.getSubtitle(phase, ph))));
            for (String message : cm.getMessages(phase, ph)) {
                if (isSeparatorLine(message)) continue;   // the header/footer frame replaces old divider lines
                if (message.isBlank()) {                   // a blank line is spacing, not a new beat
                    if (blocks.size() > 1) blocks.get(blocks.size() - 1).add("");
                    continue;
                }
                // The "not all games" note must say what is actually true for this tournament.
                if (phase.equals("game-lineup") && isLineupNote(message)) message = "<c>" + MessageUtil.color(lineupNote());
                blocks.add(new ArrayList<>(ChatLayout.body(message)));
            }
            switch (phase) {
                case "how-it-works"  -> buildMultiplierLadderBlock().ifPresent(blocks::add);
                case "team-showcase" -> {
                    if (plugin.getTeamManager().getTeamsSortedByPoints().isEmpty()) blocks.addAll(buildTeamShowcaseBlocks());   // else staged per team
                }
                case "game-lineup"   -> {
                    // Always warn, even if an older ceremonies.yml on disk lacks the disclaimer line.
                    if (cm.getMessages(phase, ph).stream().noneMatch(AutomationManager::isLineupNote)) blocks.add(new ArrayList<>(ChatLayout.body("<c>" + MessageUtil.color(lineupNote()))));
                }
                default -> { }
            }

            if (!phase.equals("game-lineup") && (!phase.equals("team-showcase") || plugin.getTeamManager().getTeamsSortedByPoints().isEmpty()))
                blocks.add(List.of(ChatLayout.rule(color), ""));
            return blocks;
    }

    private static boolean isLineupNote(String message) {
        String m = ChatColor.stripColor(MessageUtil.color(message)).toLowerCase();
        return m.contains("niet alle games") || m.contains("not every game");
    }

    /** The camera flight before a stage: the recorded route with the name of the stage, else for the opening one that is worked out. */
    private void stageCamera(String phase, Runnable after) {
        var cm = plugin.getCinematicManager();
        var stage = phase.equals("opening") && cm != null && !cm.routeExists(phase)
                && plugin.getConfig().getBoolean("cinematic.auto-opening", true) ? plugin.getCeremonyFireworks().stage() : null;
        if (stage == null || someoneInCinematic()) {
            if (phase.equals("official-start")) after.run(); else playCinematic(phase, after);      // that one runs along with the show
            return;
        }
        cm.playRouteInstance(phase, nl.kmc.kmccore.presentation.CeremonyCameras.opening(stage, 200), new ArrayList<>(Bukkit.getOnlinePlayers()), after);
    }

    private boolean someoneInCinematic() {
        var cm = plugin.getCinematicManager();
        return cm != null && Bukkit.getOnlinePlayers().stream().anyMatch(p -> cm.isInCinematic(p.getUniqueId()));
    }

    /** The countdown and the show, for the planning of the evening. */
    public static final int START_SECONDS = (GrandShow.COUNTDOWN + GrandShow.TICKS) / 20;

    private GrandShow grandShow;

    /**
     * The end of the opening: counting down from ten while the show {@code kmc-start} builds up. The show opens at ten
     * seconds, so exactly on zero; then the KMC is open and the big show ({@link GrandShow}) goes on for more than a minute.
     */
    private void officialStart(int gen, boolean cameras, Runnable done) {
        var fireworks = plugin.getCeremonyFireworks();
        fireworks.cancelAll();
        fireworks.play(nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.START);
        var cm = plugin.getCinematicManager();
        var sky = fireworks.middle();
        if (grandShow != null) grandShow.stop();
        grandShow = GrandShow.start(plugin, sky);
        if (cameras && cm != null && plugin.getConfig().getBoolean("cinematic.auto-opening", true)) {
            cm.stopAll();                                              // the last shot of the host may still be running
            var everybody = new ArrayList<Player>(Bukkit.getOnlinePlayers());
            if (cm.routeExists("official-start")) cm.playRoute("official-start", everybody, null);
            else if (sky != null) cm.playRouteInstance("official-start", nl.kmc.kmccore.presentation.CeremonyCameras.show(sky), everybody, null);
        }
        for (int i = 10; i >= 1; i--) {
            final int n = i;
            ceremonyLater(gen, (10 - i) * 20L, () -> {
                setBossBar(both(() -> t("&6&lKMC &8| &eDe start over &c&l{0}", n)), n <= 3 ? BarColor.RED : BarColor.YELLOW, n / 10.0);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle((n <= 3 ? "§c§l" : "§e§l") + n, "", 0, 24, 4);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 0.6f);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 0.6f + (10 - n) * 0.1f);
                }
            });
        }
        ceremonyLater(gen, 200, () -> {
            setBossBar(both(() -> t("&6&lKMC &8| &aHet toernooi is begonnen!")), BarColor.GREEN, 1.0);
            String name = basePlaceholders().get("tournament_name");
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle(MessageUtil.color("&6&l" + name), MessageUtil.color(both(() -> t("&eis officieel geopend!")).of(p)), 0, 60, 20);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.8f, 1.1f);
            }
        });
        ceremonyLater(gen, GrandShow.COUNTDOWN + GrandShow.TICKS + 20, done);
    }

    /** One sentence for the game line-up: how many of the enabled games are really going to be played. */
    private String lineupNote() {
        int total = getTotalGames();
        int count = Math.max(1, plugin.getGameManager().getEnabledGames().size());
        int perRound = gamesPerRound();
        int rounds = Math.max(1, plugin.getTournamentManager().getTotalRounds());
        if (total >= count)
            return t("&a✔ &7Alle &f{0} &7games komen aan bod: &f{1} &7per ronde, &f{2} &7rondes.", count, perRound, rounds);
        return t("&e⚠ &7Er worden &f{0} &7van de &f{1} &7games gespeeld (&f{2} &7per ronde): jullie stemmen steeds mee.", total, count, perRound);
    }

    /** True for the old "&8§m      " divider lines in ceremonies.yml — the stage frame draws its own. */
    private static boolean isSeparatorLine(String message) {
        return message != null && message.contains("§m") && ChatColor.stripColor(message).isBlank();
    }

    /**
     * Reveals each block at once (with one chime) starting at {@code startTick}. How long a block
     * stays alone on screen scales with how much there is to read. Returns the tick at which the
     * last block has been on screen long enough to read.
     */
    private long revealBlocks(int gen, Both<List<List<String>>> blocks, long startTick, CeremonyManager cm) {
        long tick = startTick;
        for (int i = 0; i < blocks.nl().size(); i++) {
            Both<List<String>> block = new Both<>(blocks.nl().get(i), blocks.en().get(i));
            ceremonyLater(gen, tick, () -> {
                Texts.broadcast(block);
                if (block.nl().stream().anyMatch(l -> !l.isBlank() && !l.contains("§m"))) chime();
            });
            int chars = Math.max(readable(block.nl()), readable(block.en()));
            tick += Math.min(cm.getMaxBlockTicks(),
                    Math.max(cm.getLineDelayTicks(), Math.round(chars * cm.getTicksPerChar())));
        }
        return tick;
    }

    private static int readable(List<String> block) { return block.stream().mapToInt(ChatLayout::visibleLength).sum(); }

    /**
     * Every enabled game flashes by: its name and its goal on screen and one line in the chat. The rules and the points are told right before
     * a game is played, so not here.
     */
    private long scheduleGameLineup(int gen, CeremonyManager cm, long startTick) {
        List<KMCGame> games = plugin.getGameManager().getEnabledGames();
        long tick = startTick;
        for (int i = 0; i < games.size(); i++) {
            KMCGame g = games.get(i);
            boolean secret = plugin.getGameManager().isSurpriseHidden(g.getId());
            String objective   = secret ? "" : lookupObjective(g.getId());
            int n = i + 1, total = games.size();

            Both<String> shownName = both(() -> secret ? t("??? Verrassingsgame") : g.getDisplayName());
            Both<String> goal = both(() -> secret ? t("Jullie horen pas wat het is als hij gekozen wordt!") : shorten(known(objective), 60));
            long hold = cm.getSecondsPerGame() * 20L;

            float pitch = 0.8f + 0.7f * n / total;
            ceremonyLater(gen, tick, () -> {
                try { plugin.getCeremonyFireworks().play(nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.GAME_CARD); }
                catch (Throwable ignored) { }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(MessageUtil.color("  &8" + n + ". &e" + shownName.of(p) + (goal.of(p).isBlank() ? "" : " &8— &7" + goal.of(p))));
                    p.sendTitle(MessageUtil.color("&e&l" + shownName.of(p)), MessageUtil.color("&7" + goal.of(p)), n == 1 ? 5 : 0, (int) hold + 5, 5);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.6f, pitch);
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.4f, pitch);
                }
                stageBurst(2);
            });
            tick += hold;
        }
        return tick;
    }

    private static String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1).stripTrailing() + "…";
    }

    private void chime() {
        for (Player p : Bukkit.getOnlinePlayers())
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.35f, 1.5f);
    }

    private void playStageSound(int idx) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (idx == 0) {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1f);
                p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 1f);
            } else {
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 0.8f + 0.1f * idx);
            }
        }
    }

    /** Boss bar shows which stage of the presentation this is and drains over the stage's length. */
    private void startStageBar(int gen, int idx, String phase, long totalTicks) {
        cancelStageBar();
        setBossBar(both(() -> "&6&lKMC &8| &e" + known(STAGE_LABELS.getOrDefault(phase, phase))
                        + " &8(&7" + (idx + 1) + "/" + OPENING_STAGES.size() + "&8)"),
                STAGE_COLORS[idx % STAGE_COLORS.length], 1.0);
        final long[] elapsed = {0};
        stageBarTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (gen != ceremonyGeneration || bossBar == null) { cancelStageBar(); return; }
            elapsed[0] += 10;
            setBossBarProgress(1.0 - (double) elapsed[0] / Math.max(1, totalTicks));
        }, 10L, 10L);
    }

    private void cancelStageBar() {
        if (stageBarTask != null) { stageBarTask.cancel(); stageBarTask = null; }
    }

    /** Multiplier per round — a centred "ladder", four rounds per row. */
    private java.util.Optional<List<String>> buildMultiplierLadderBlock() {
        int rounds = plugin.getTournamentManager().getTotalRounds();
        List<String> parts = new ArrayList<>();
        for (int r = 1; r <= rounds; r++) {
            double m = plugin.getPointsManager().getMultiplierForRound(r);
            String shown = m == Math.rint(m) ? String.valueOf((int) m) : String.valueOf(m);
            parts.add(t("§8[§7RONDE §f{0}§8] §e§l{1}x", r, shown));
        }
        if (parts.isEmpty()) return java.util.Optional.empty();
        List<String> out = new ArrayList<>();
        out.add(ChatLayout.center(t("§d§lMULTIPLIER PER RONDE")));
        out.add("");
        for (int i = 0; i < parts.size(); i += 2) {
            out.add(ChatLayout.center(String.join("   §8|   ", parts.subList(i, Math.min(parts.size(), i + 2)))));
        }
        return java.util.Optional.of(out);
    }

    private java.util.Optional<nl.kmc.core.domain.GameRegistration> registration(String gameId) {
        return plugin.getServices().get(nl.kmc.core.service.GameRegistryService.class).get(gameId);
    }

    /** "How you score" lines of a game (from its registration), or an empty list. */
    private List<String> lookupScoring(String gameId) {
        return registration(gameId).map(nl.kmc.core.domain.GameRegistration::getScoringLines).orElse(List.of());
    }

    /** Fires the admin-configured fireworks for a ceremony stage (see /kmcopeningsceremony). */
    private void fireworksForStage(String phase) {
        var moment = switch (phase) {
            case "opening"       -> nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.OPENING;
            case "how-it-works"  -> nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.HOW_IT_WORKS;
            case "team-showcase" -> nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.TEAM_SHOWCASE;
            case "game-lineup"   -> nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.GAME_LINEUP;
            default -> null;
        };
        if (moment == null) return;
        try { plugin.getCeremonyFireworks().play(moment); } catch (Throwable ignored) { }
    }

    /**
     * Makes the language choice impossible to miss at the very start: a big three-language title, a clickable
     * chat card, and the language menu opens by itself for everyone who has not picked a language yet.
     * Returns how many ticks the rest of the opening should be held back.
     */
    private long announceLanguage(int gen, long startTick) {
        final String cmd = "/kmclanguage";
        ceremonyLater(gen, startTick, () -> {
            var lm = plugin.getLanguageManager();
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle("§e§l🌍 " + cmd, "§fKies je taal §8• §fChoose your language", 5, 110, 15);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.2f);
                String rule = "§6§m" + " ".repeat(73);
                p.sendMessage("");
                p.sendMessage(rule);
                p.sendMessage(nl.kmc.kmccore.presentation.ChatLayout.center("§e§l🌍 TAAL §8• §e§lLANGUAGE"));
                p.sendMessage(nl.kmc.kmccore.presentation.ChatLayout.center("§7Kies je taal §8• §7Choose your language"));
                p.sendMessage(languageLine("  &f&lNL &8» &7Klik hier of typ &e&l" + cmd));
                p.sendMessage(languageLine("  &f&lEN &8» &7Click here or type &e&l" + cmd));
                p.sendMessage(rule);
                p.sendMessage("");
            }
        });
        // The menu opens for everyone who never picked a language (they can close it at any time).
        ceremonyLater(gen, startTick + 25L, () -> {
            var lm = plugin.getLanguageManager();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (lm.hasChosen(p.getUniqueId())) continue;
                try { new nl.kmc.kmccore.gui.LanguageGui(plugin, p).open(p); } catch (Throwable ignored) { }
            }
        });
        return startTick + 150L;
    }

    /** A clickable chat line that runs /kmclanguage. */
    private static net.kyori.adventure.text.Component languageLine(String legacy) {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize(MessageUtil.color(legacy))
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/kmclanguage"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                        net.kyori.adventure.text.Component.text("Klik / Click / Tıkla")));
    }

    /** Particle burst around every player — the first stage gets the big totem-style one. */
    private void stageBurst(int idx) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            var at = p.getLocation().add(0, 1, 0);
            p.spawnParticle(Particle.FIREWORK, at, 40, 1.5, 1.0, 1.5, 0.05);
            if (idx == 0) p.spawnParticle(Particle.TOTEM_OF_UNDYING, at, 60, 1.2, 1.0, 1.2, 0.4);
        }
    }

    /** Broadcasts each line spaced out (used by the shorter mid-tournament ceremonies). */
    private void broadcastSpaced(Both<List<String>> lines) {
        var cm = plugin.getCeremonyManager();
        long delay = cm != null ? cm.getLineDelayTicks() : 50L;
        for (int i = 0; i < lines.nl().size(); i++) {
            Both<List<String>> line = new Both<>(List.of(lines.nl().get(i)), List.of(lines.en().get(i)));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Texts.broadcast(line);
                if (!line.nl().get(0).contains("§m")) chime();
            }, i * delay);
        }
    }

    public void stop() {
        AutomationRecovery.clear(recoveryFile);        // stopped on purpose: nothing to recover
        try { plugin.getMusicManager().stop(); } catch (Throwable ignored) { }
        plugin.getChatGate().clear();
        cancelCeremony();                              // first: a speech that ends now must not continue the opening
        host().ifPresent(h -> h.onAutomationStop());   // pending speech is dropped; nothing comes back
        restoreLocatorBar();
        restoreImmediateRespawn();
        cancelTick();
        plugin.getShow().clear();
        hideBossBar();
        try { plugin.getReadyUpManager().shutdown(); } catch (Throwable ignored) { }
        state = State.IDLE;
        pauseAfterGame = false;
        // A game that is still running must not be left behind as a ghost (it would keep its scoreboard,
        // timers and listeners and could kick players out of the next game later).
        try {
            if (plugin.getGameManager().getActiveGame() != null) plugin.getGameManager().forceSkipCurrentGame();
        } catch (Throwable t) {
            plugin.getLogger().warning("[KMC] Could not stop the running game on /kmcauto stop: " + t);
        }
    }

    // ----------------------------------------------------------------
    // Scheduled auto-start (the whole ceremony flow at a clock time)
    // ----------------------------------------------------------------

    /**
     * Schedules the full tournament (ceremonies + automation) to begin after
     * {@code delayTicks}. Replaces any existing schedule. Broadcasts reminders
     * at 5 min / 1 min / 10 s before start.
     */
    public void scheduleStart(long delayTicks) {
        cancelScheduledStart();
        if (delayTicks <= 0) { fireScheduledStart(); return; }
        scheduledStartAtMs = System.currentTimeMillis() + delayTicks * 50L;

        // Reminder broadcasts before the start.
        long[] remindersBeforeTicks = { 6000L, 1200L, 200L }; // 5 min, 1 min, 10 s
        for (long before : remindersBeforeTicks) {
            long at = delayTicks - before;
            if (at <= 0) continue;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                long secsLeft = Math.max(1, (scheduledStartAtMs - System.currentTimeMillis()) / 1000);
                tell("auto.start-in", formatDuration(secsLeft));
            }, at);
        }

        scheduledStartTask = Bukkit.getScheduler().runTaskLater(plugin, this::fireScheduledStart, delayTicks);
    }

    private void fireScheduledStart() {
        scheduledStartTask = null;
        scheduledStartAtMs = 0;
        if (state != State.IDLE) return; // already running
        if (!plugin.getTournamentManager().isActive()) plugin.getTournamentManager().start();
        start();
    }

    public void cancelScheduledStart() {
        if (scheduledStartTask != null) { scheduledStartTask.cancel(); scheduledStartTask = null; }
        scheduledStartAtMs = 0;
    }

    public boolean hasScheduledStart()    { return scheduledStartTask != null; }
    public long    scheduledStartInMs()   { return scheduledStartTask != null ? Math.max(0, scheduledStartAtMs - System.currentTimeMillis()) : -1; }

    private static String formatDuration(long seconds) {
        if (seconds >= 60) return (seconds / 60) + "m " + (seconds % 60) + "s";
        return seconds + "s";
    }

    private long lastGameEndMs = 0;

    public void onGameEnd(String winnerName) {
        if (rerunInProgress) return;   // the game was torn down for a rerun — not a result
        if (state != State.GAME_ACTIVE && state != State.PAUSED) {
            if (state == State.IDLE) return;
        }
        AutomationRecovery.clear(recoveryFile);        // the game ended: its result is in the points, a crash from here on loses nothing
        try { plugin.getMusicManager().onGameEnd(); } catch (Throwable ignored) { }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            try { nl.kmc.kmccore.commands.BalanceCommand.announceLastGame(plugin); } catch (Throwable ignored) { }
        }, 40L);
        try {
            KMCGame ended = currentRepGameId != null ? plugin.getGameManager().getGame(currentRepGameId) : null;
            plugin.getDiscordHook().postGameEnd(currentRepGameId, ended != null ? ended.getDisplayName() : String.valueOf(currentRepGameId), winnerName);
        } catch (Throwable ignored) { }
        // De-dupe: a game-end can be signalled from several paths in the same
        // moment (result-event bridge, stopGame, health monitor). Only handle
        // the first within a short window so the end ceremony/leaderboards
        // don't get broadcast twice.
        long now = System.currentTimeMillis();
        if (now - lastGameEndMs < 3000) return;
        lastGameEndMs = now;
        // Winner ceremony cinematic for the game that just finished, then continue.
        // (Active game is already cleared by stopGame, so use the tracked rep id.)
        String winnerRoute = currentRepGameId != null ? "winner-" + currentRepGameId : "winner";
        var cinematics = plugin.getCinematicManager();
        if (cinematics != null && cinematics.routeExists(winnerRoute)) playCinematic(winnerRoute, () -> continueGameEnd(winnerName));
        else {
            KMCGame justEnded = currentRepGameId != null ? plugin.getGameManager().getGame(currentRepGameId) : null;
            nl.kmc.kmccore.presentation.WinnerFlyover.playForLastGame(plugin,
                    justEnded != null ? org.bukkit.ChatColor.stripColor(MessageUtil.color(justEnded.getDisplayName())) : "", () -> continueGameEnd(winnerName));
        }
    }

    /** Runs the post-game flow after the winner cinematic finishes. */
    private void continueGameEnd(String winnerName) {
        ceremony("game-end");

        // ── Repetitions: replay the same game until maxRepetitions reached ──
        if (currentRepGameId != null && currentRepetition < maxRepetitions) {
            currentRepetition++;
            KMCGame same = plugin.getGameManager().getGame(currentRepGameId);
            int done = currentRepetition - 1;
            tell("auto.repeat-done", same != null ? same.getDisplayName() : currentRepGameId, done, maxRepetitions);
            plugin.getArenaManager().teleportAllToLobby();

            int interSec = plugin.getConfig().getInt("automation.repetition-intermission-seconds", 20);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (same != null) enterPreStart(same);   // re-runs intro + arena + countdown + launch
                else proceedAfterGame(winnerName);
            }, interSec * 20L);
            return;
        }

        // All repetitions done — clear tracking and advance the rotation.
        currentRepGameId  = null;
        currentRepetition = 0;
        maxRepetitions    = 1;
        proceedAfterGame(winnerName);
    }

    /** Advances the round counter and moves to the next game or round; after the last game the tournament ends. */
    private void proceedAfterGame(String winnerName) {
        gamesThisRound++;
        gamesPlayedTotal++;
        attemptedThisCycle.clear();

        int gamesPerRound = gamesPerRound();
        int totalGames = getTotalGames();
        boolean lastGame = totalGames > 0 && gamesPlayedTotal >= totalGames;
        boolean roundComplete = false;
        boolean midBreakNow = false;
        if (gamesThisRound >= gamesPerRound || lastGame) {
            gamesThisRound = 0;
            roundComplete  = true;
            int completedRound = plugin.getTournamentManager().getCurrentRound();
            // The number of games decides when the tournament is over. A schedule with more games than
            // rounds simply stays on the last round (and its multiplier) — nextRound() just refuses.
            boolean allDone = lastGame;
            if (!allDone) plugin.getTournamentManager().nextRound();
            if (allDone) {                                   // no standings now: the closing ceremony reveals them
                bookGame(plugin.getPointsLedger().lastGameSeq(), lastGameName());
                endTournament(winnerName);
                return;
            }
            // The breaks (default: two of 2.5 minutes, after a third and two thirds of the rounds; skippable).
            var cfg = plugin.getConfig();
            int total = plugin.getTournamentManager().getTotalRounds();
            BreakPlan plan = BreakPlan.of(cfg, total);
            breakNumber = plan.after(completedRound);
            breakCount = plan.afterRounds().size();
            midBreakNow = breakNumber > 0;
        }

        plugin.getArenaManager().teleportAllToLobby();
        // The round-end words, the half-way notice and the intermission (with its timer) all wait until the
        // score report and the leaderboard animation have been shown, so they do not talk over them.
        final boolean roundDoneNow = roundComplete, midBreak = midBreakNow;
        postGameLeaderboardChain(() -> {
            if (state == State.PAUSED) { stateBeforePause = State.INTERMISSION; return; }
            if (state != State.GAME_ACTIVE) return;          // stopped or skipped in the meantime
            if (roundDoneNow) ceremony("round-end");
            createBossBar();
            if (pauseAfterGame) {
                // /pause was used during the game: hold still here until /resume.
                pauseAfterGame = false;
                state = State.INTERMISSION;
                pause();
                return;
            }
            if (midBreak) {
                int secs = BreakPlan.of(plugin.getConfig(), plugin.getTournamentManager().getTotalRounds()).secondsEach();
                tell("auto.midbreak", formatDuration(secs), breakNumber, breakCount);
                nl.kmc.kmccore.music.KmcTune.play(plugin, nl.kmc.kmccore.music.KmcTune.Way.FULL, 5);
                enterIntermission(secs, true);
            } else {
                enterIntermission();
            }
        });
    }

    // ----------------------------------------------------------------
    // Total games
    // ----------------------------------------------------------------

    /**
     * Games in this tournament: {@code automation.total-games} when set, otherwise
     * rounds × games-per-round (the classic behaviour).
     */
    public int getTotalGames() {
        int cfg = plugin.getConfig().getInt("automation.total-games", 0);
        if (cfg > 0) return cfg;
        return Math.max(1, plugin.getTournamentManager().getTotalRounds()) * gamesPerRound();
    }

    public int getGamesPlayedTotal() { return gamesPlayedTotal; }

    /** The last game of the tournament is being played, or has just ended. */
    public boolean isLastGame() {
        if (state != State.GAME_ACTIVE && !(state == State.PAUSED && stateBeforePause == State.GAME_ACTIVE)) return false;
        return gamesPlayedTotal + 1 >= getTotalGames();
    }

    /** Games per round: the configured value, or enabled games / total rounds when it is 0. */
    private int gamesPerRound() {
        int cfg = plugin.getConfig().getInt("automation.games-per-round", 1);
        if (cfg > 0) return cfg;
        int total = Math.max(1, plugin.getTournamentManager().getTotalRounds());
        int games = Math.max(1, plugin.getGameManager().getEnabledGames().size());
        return Math.max(1, (int) Math.ceil(games / (double) total));
    }

    private boolean midBreakActive;
    /** Which break it is, and of how many. */
    private int breakNumber, breakCount;

    // ----------------------------------------------------------------
    // Rerun (rollback to just before the last game + play it again)
    // ----------------------------------------------------------------

    /** Remembers the whole tournament state just before a game launches, so it can be replayed safely. */
    private void capturePreGame(KMCGame game) {
        try {
            ranksBefore = nl.kmc.kmccore.presentation.LeaderboardAnimation.currentRanks(plugin);
            pointsBefore = nl.kmc.kmccore.presentation.LeaderboardAnimation.currentPoints(plugin);
        } catch (Throwable ignored) { }
        try {
            var pm = plugin.getPointsManager();
            String label = "auto-pre-" + game.getId() + "-" + (gamesPlayedTotal + 1);
            plugin.getSnapshotManager().snapshot(label);
            preGame = new PreGameState(game.getId(), label,
                    plugin.getTournamentDataStore().exportState(),
                    gamesThisRound, gamesPlayedTotal, plugin.getTournamentManager().getCurrentRound(),
                    currentRepGameId, currentRepetition, maxRepetitions,
                    pm.isGoldenHourActive(), pm.getCurrentMultiplier(),
                    plugin.getPointsLedger().size(), plugin.getPointsLedger().highlightCount(),
                    plugin.getPointsLedger().lastGameSeq());
            if (!nl.kmc.core.DryRun.active()) AutomationRecovery.save(recoveryFile, preGame);   // a dry-run has no points to roll back
        } catch (Throwable t) {
            preGame = null;
            plugin.getLogger().warning("[KMC] Could not capture the pre-game state (rerun unavailable): " + t);
        }
    }

    /** The id of the game that was running when the server went down, or {@code null} when there is nothing to recover. */
    public String recoverableGameId() {
        if (state != State.IDLE) return null;
        var saved = AutomationRecovery.load(recoveryFile);
        return saved == null ? null : saved.gameId();
    }

    /**
     * After a crash or restart in the middle of a game: rolls points and counters back to just before that game and plays it again
     * (the same as {@link #rerunLastGame()}, from the state that was saved to disk).
     *
     * @return null on success, otherwise a Dutch error message
     */
    public String recoverAfterCrash() {
        if (state != State.IDLE) return "De automatisering draait al; gebruik /kmcauto rerun voor de laatste game.";
        var saved = AutomationRecovery.load(recoveryFile);
        if (saved == null) return "Er is geen onderbroken game om te herstellen.";
        if (plugin.getGameManager().getGame(saved.gameId()) == null) return "Game " + saved.gameId() + " bestaat niet meer.";
        if (plugin.getSnapshotManager().findSnapshot(saved.snapshotLabel()) == null) return "De snapshot van voor de game is niet meer beschikbaar.";
        disableLocatorBar();
        enableImmediateRespawn();
        host().ifPresent(h -> h.onAutomationStart());
        preGame = saved;
        state = State.INTERMISSION;            // the rerun needs a running automation
        String err = rerunLastGame();
        if (err != null) { preGame = null; stop(); }
        return err;
    }

    /** Forgets the interrupted game (the points stay as they are now). */
    public boolean discardRecovery() {
        boolean had = AutomationRecovery.load(recoveryFile) != null;
        AutomationRecovery.clear(recoveryFile);
        return had;
    }

    /** The game a rerun would replay, or {@code null} when none is available. */
    public String getRerunnableGameId() { return preGame != null ? preGame.gameId() : null; }

    /**
     * Rolls points, rounds and counters back to just before the last launched game and plays that game
     * again. A running game is stopped without a result; a finished one is simply undone. Because the
     * state is restored (not patched), nothing is rewarded twice.
     *
     * @return null on success, otherwise a Dutch error message
     */
    public String rerunLastGame() {
        if (state == State.IDLE) return "De automatisering draait niet.";
        if (preGame == null) return "Er is nog geen game gestart — niets om opnieuw te spelen.";
        KMCGame game = plugin.getGameManager().getGame(preGame.gameId());
        if (game == null) return "Game " + preGame.gameId() + " bestaat niet meer.";
        var snap = plugin.getSnapshotManager().findSnapshot(preGame.snapshotLabel());
        if (snap == null) return "De snapshot van voor de game is niet meer beschikbaar.";

        PreGameState pg = preGame;
        rerunInProgress = true;
        try {
            cancelCeremony();
            cancelTick();
            plugin.getReadyUpManager().shutdown();
            pauseAfterGame = false;
            if (plugin.getGameManager().getActiveGame() != null) plugin.getGameManager().forceSkipCurrentGame();
            else {
                plugin.getArenaManager().resetArenaForGame(pg.gameId());
                plugin.getArenaManager().teleportAllToLobby();
            }

            plugin.getSnapshotManager().restore(pg.snapshotLabel());
            plugin.getTournamentDataStore().importState(pg.tournamentData());
            plugin.getPointsLedger().truncate(pg.ledgerEntries(), pg.ledgerHighlights(), pg.ledgerGameSeq());
            plugin.getTournamentManager().setRound(pg.round());
            plugin.getPointsManager().deactivateGoldenHour();
            if (pg.goldenActive()) plugin.getPointsManager().activateGoldenHour();

            gamesThisRound   = pg.gamesThisRound();
            gamesPlayedTotal = pg.gamesPlayedTotal();
            currentRepGameId  = pg.repGameId();
            currentRepetition = pg.repetition();
            maxRepetitions    = pg.maxRepetitions();
            attemptedThisCycle.clear();
        } finally {
            rerunInProgress = false;
        }

        tell("auto.rerun", game.getDisplayName());
        createBossBar();
        enterPreStart(game);
        return null;
    }

    /** Ends the mid-tournament break early (/kmcauto skip). */
    public boolean skipMidBreak() {
        if (!midBreakActive || state != State.INTERMISSION) return false;
        countdownSeconds = 1;   // the next tick moves on to voting / the next game
        tell("auto.break-skipped");
        return true;
    }

    /**
     * Pauses the tournament. Between games it holds the clocks at once; during a game it is a request:
     * the automation pauses as soon as that game is over (a running game can't be frozen safely).
     *
     * @return {@code true} if paused now, {@code false} if it was queued for after the game
     */
    public boolean requestPause() {
        if (state == State.GAME_ACTIVE) {
            pauseAfterGame = true;
            tell("auto.pause-queued");
            return false;
        }
        pause();
        return true;
    }

    public boolean isPauseQueued() { return pauseAfterGame; }

    public void cancelQueuedPause() { pauseAfterGame = false; }

    public void pause() {
        if (state == State.PAUSED || state == State.IDLE) return;
        if (state == State.GAME_ACTIVE) { requestPause(); return; }
        stateBeforePause = state;
        plugin.getShow().clear();
        if (state == State.READY_CHECK) plugin.getReadyUpManager().shutdown();
        state = State.PAUSED;
        cancelTick();
        hideBossBar();
        tell("auto.paused");
    }

    public void resume() {
        pauseAfterGame = false;
        if (state != State.PAUSED) return;
        state = stateBeforePause;
        createBossBar();
        switch (state) {
            case INTERMISSION -> enterIntermission();
            case READY_CHECK  -> beginReadyStep();
            case VOTING       -> enterVoting();
            case PRE_START    -> enterPreStart(plugin.getGameManager().getNextGame());
            default           -> {}
        }
        tell("auto.resumed");
    }

    // ----------------------------------------------------------------
    // State machine
    // ----------------------------------------------------------------

    private void enterIntermission() {
        enterIntermission(plugin.getConfig().getInt("automation.intermission-seconds", 30), false);
    }

    private void enterIntermission(int totalSeconds, boolean longBreak) {
        state            = State.INTERMISSION;
        midBreakActive   = longBreak;
        countdownSeconds = totalSeconds;
        final int intermissionTotal = Math.max(1, totalSeconds);

        boolean votingEnabled = plugin.getConfig().getBoolean("games.voting-enabled", true);

        if (longBreak) host().ifPresent(h -> h.onBreakStory());     // the break film: a chapter of the island story
        setBossBar(both(() -> votingEnabled ? t("Volgende game wordt gekozen over {0}s", countdownSeconds)
                : t("Volgende game start over {0}s", countdownSeconds)), BarColor.YELLOW, 1.0);
        tell("auto.intermission", countdownSeconds);

        startTick(() -> {
            countdownSeconds--;
            double progress = (double) countdownSeconds / intermissionTotal;
            setBossBarProgress(progress);
            if (!longBreak || countdownSeconds <= 10) playTickSound(countdownSeconds);
            setBossBarTitle(both(() -> longBreak
                    ? t("&6&lPauze {1} van {2}: &e{0} &8(/kmcauto skip)", formatDuration(countdownSeconds), breakNumber, breakCount)
                    : t("&eTussenpauze: &6{0}s", countdownSeconds)));

            if (countdownSeconds <= 0) {
                cancelTick();
                boolean wasLongBreak = midBreakActive;
                midBreakActive = false;
                afterIntermission(wasLongBreak);
            }
        });
    }

    /** What follows an intermission: an optional team ready-check, then voting or the next game. */
    private void afterIntermission(boolean wasLongBreak) {
        String mode = plugin.getConfig().getString("automation.ready-check.mode", "mid-break").toLowerCase();
        boolean ready = !mode.equals("off")
                && (mode.equals("every-break") || (mode.equals("mid-break") && wasLongBreak));
        if (ready) beginReadyStep();
        else continueAfterReady();
    }

    private void beginReadyStep() {
        state = State.READY_CHECK;
        setBossBar(both(() -> t("&a&lTeams: is jullie team ready?")), BarColor.GREEN, 1.0);
        int timeout = plugin.getConfig().getInt("automation.ready-check.timeout-seconds", 90);
        plugin.getReadyUpManager().beginReadyCheck(timeout, () -> {
            if (state != State.READY_CHECK) return;      // stopped / paused meanwhile
            continueAfterReady();
        });
    }

    private void continueAfterReady() {
        if (plugin.getConfig().getBoolean("games.voting-enabled", true)) {
            enterVoting();
        } else {
            enterPreStart(plugin.getGameManager().randomNextGame());
        }
    }

    /**
     * Skips whatever the automation is waiting on: the ceremony, an intermission/break, the vote or the
     * pre-start countdown, or a ready-check. @return a short Dutch description, or null if nothing to skip.
     */
    public String skipWait() {
        if (skipCeremony()) return "openingspresentatie";
        if (state == State.INTERMISSION) { countdownSeconds = 1; return "pauze"; }
        if (state == State.VOTING)       { countdownSeconds = 1; return "stemronde"; }
        if (state == State.PRE_START)    { countdownSeconds = 1; return "aftelling"; }
        if (skipReadyCheck()) return "ready-check";
        return null;
    }

    /** Ends a running ready-check at once (admin skip). */
    public boolean skipReadyCheck() {
        if (state != State.READY_CHECK || !plugin.getReadyUpManager().isActive()) return false;
        plugin.getReadyUpManager().forceSkip();
        return true;
    }

    private void enterVoting() {
        state            = State.VOTING;
        countdownSeconds = plugin.getConfig().getInt("games.voting-duration", 30);

        setBossBar(both(() -> t("Stem voor de volgende game!")), BarColor.BLUE, 1.0);
        // the very last choice of the regular part offers every game; the others a handful at random
        plugin.getGameManager().startVote(nl.kmc.kmccore.managers.VotePlan.isLastChoice(gamesPlayedTotal, getTotalGames()));

        startTick(() -> {
            countdownSeconds--;
            double progress = (double) countdownSeconds /
                    plugin.getConfig().getInt("games.voting-duration", 30);
            setBossBarProgress(progress);
            setBossBarTitle(both(() -> t("&bStemmen sluiten over: &e{0}s", countdownSeconds)));
            playTickSound(countdownSeconds);
            // everybody chose: a few seconds to change your mind, then on
            if (countdownSeconds > 5 && plugin.getConfig().getBoolean("games.voting-end-early", true) && plugin.getGameManager().everybodyVoted())
                countdownSeconds = 5;

            if (countdownSeconds <= 0) {
                cancelTick();
                plugin.getGameManager().endVote();
                KMCGame next = plugin.getGameManager().getNextGame();
                if (next == null) next = plugin.getGameManager().randomNextGame();
                enterPreStart(next);
            }
        });
    }

    /**
     * Pre-start countdown. If the picked game isn't configured (no arena),
     * auto-skip and pick another.
     */
    private void enterPreStart(KMCGame game) {
        if (game == null) {
            tell("auto.no-game");
            stop();
            stopTournamentCleanly();
            return;
        }

        // AUTO-SKIP check — game must be ready
        if (!isGameReadyUnified(game.getId())) {
            attemptedThisCycle.add(game.getId());
            String reason = readinessReasonUnified(game.getId());
            boolean secretGame = plugin.getGameManager().isSurpriseHidden(game.getId());
            // players only hear that it is skipped; what is missing is for the admins
            var lm = plugin.getLanguageManager();
            String shown = secretGame ? "???" : game.getDisplayName();
            for (Player p : Bukkit.getOnlinePlayers())
                p.sendMessage(lm.tr(p, "auto.game-skipped", shown, !secretGame && p.hasPermission("kmc.admin") ? " (" + reason + ")" : ""));
            Bukkit.getConsoleSender().sendMessage(lm.tr("nl", "auto.game-skipped", game.getDisplayName(), " (" + reason + ")"));

            // Try another game — avoid already-attempted ones
            KMCGame fallback = pickNextReadyGame();
            if (fallback == null) {
                tell("auto.none-configured");
                tell("auto.none-configured-hint");
                stop();
                stopTournamentCleanly();
                return;
            }
            enterPreStart(fallback);  // recurse with a ready game
            return;
        }

        // A surprise game is revealed now, with a little fanfare, before its countdown starts.
        if (plugin.getGameManager().isSurpriseHidden(game.getId())) {
            plugin.getGameManager().revealSurprise(game.getId());
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle(both(() -> t("§d§l✦ VERRASSING! ✦")).of(p), "§f" + game.getDisplayName(), 10, 70, 20);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
                p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            }
            tell("auto.surprise", game.getDisplayName());
            try { plugin.getCeremonyFireworks().play(nl.kmc.kmccore.presentation.CeremonyFireworks.Moment.GAME_CARD); }
            catch (Throwable ignored) { }
        }

        state            = State.PRE_START;
        countdownSeconds = plugin.getConfig().getInt("automation.prestart-seconds", 10);

        setBossBar(both(() -> t("&a{0} &estart over &6{1}s", game.getDisplayName(), countdownSeconds)), BarColor.GREEN, 1.0);
        tell("auto.game-starts", game.getDisplayName(), countdownSeconds);
        host().ifPresent(h -> h.onGameIntro(game, countdownSeconds));
        try { plugin.getShow().next(game); } catch (RuntimeException e) { plugin.getLogger().warning("[Show] no poster: " + e); }

        startTick(() -> {
            countdownSeconds--;
            double progress = (double) countdownSeconds /
                    plugin.getConfig().getInt("automation.prestart-seconds", 10);
            setBossBarProgress(progress);
            setBossBarTitle(both(() -> t("&a{0} &estart over &6{1}s", game.getDisplayName(), countdownSeconds)));

            if (countdownSeconds <= 5 && countdownSeconds > 0) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle(MessageUtil.color("&a" + game.getDisplayName()),
                            MessageUtil.color(both(() -> t("&eStart over &6{0}s", countdownSeconds)).of(p)),
                            0, 25, 5);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f,
                            0.5f + (5 - countdownSeconds) * 0.1f);
                }
            }

            if (countdownSeconds <= 0) {
                cancelTick();
                // Game showcase ceremony text, then game-intro + arena flyover
                // cinematics, then launch. Cinematics/ceremony are no-ops if
                // unconfigured, so the game launches immediately in that case.
                ceremonyGame("game-intro", game);
                playCinematicChain(
                        List.of("game-intro-" + game.getId(), "arena-" + game.getId()),
                        () -> plugin.getShow().travel(game, () -> { if (state == State.PRE_START) launchGame(game); }));
            }
        });
    }

    /**
     * Picks the next playable game, excluding ones we've already tried
     * this cycle and ones not configured.
     */
    private KMCGame pickNextReadyGame() {
        for (KMCGame candidate : plugin.getGameManager().getAvailableGames()) {
            if (attemptedThisCycle.contains(candidate.getId())) continue;
            if (isGameReadyUnified(candidate.getId())) {
                return candidate;
            }
            attemptedThisCycle.add(candidate.getId());
        }
        return null;
    }

    /**
     * Unified game-readiness check — the SINGLE source of truth, shared with
     * {@code /kmcsetup} and {@code /kmcvalidate}. Prefers the game's own
     * registered {@link nl.kmc.core.setup.GameSetup} (so games that manage
     * their own arena, like QuakeCraft via {@code /qc}, report correctly) and
     * only falls back to the KMCCore {@code /kmcarena} check for games without
     * a registered setup.
     */
    private boolean isGameReadyUnified(String gameId) {
        var setup = lookupSetup(gameId);
        if (setup != null) {
            try { return setup.isReady(); } catch (Throwable ignored) {}
        }
        return plugin.getArenaManager().isGameReady(gameId);
    }

    private String readinessReasonUnified(String gameId) {
        var setup = lookupSetup(gameId);
        if (setup != null) {
            try {
                var issues = setup.issues();
                return (issues == null || issues.isEmpty()) ? "klaar" : String.join(", ", issues);
            } catch (Throwable ignored) {}
        }
        return plugin.getArenaManager().getReadinessReason(gameId);
    }

    private nl.kmc.core.setup.GameSetup lookupSetup(String gameId) {
        return plugin.getServices().get(nl.kmc.core.setup.SetupService.class).get(gameId).orElse(null);
    }

    private void launchGame(KMCGame game) {
        // Initialise repetition tracking the first time a NEW game launches.
        // Re-launches of the same game (for repetitions) keep the counter.
        if (!game.getId().equals(currentRepGameId)) {
            currentRepGameId  = game.getId();
            currentRepetition = 1;
            maxRepetitions    = Math.max(1, plugin.getConfig().getInt(
                    "games.list." + game.getId() + ".repetitions", 1));
        }

        state = State.GAME_ACTIVE;
        attemptedThisCycle.clear();
        // Reveal Golden Hour (if this is the secretly-picked round) right as
        // the real game launches — the whole ceremony sequence (opening, team
        // showcase, intermission, voting, countdown) has already played by
        // now, so this can't collide with it.
        plugin.getTournamentManager().revealGoldenHourIfDue();
        try { plugin.getDiscordHook().postGameStart(game.getId(), game.getDisplayName(), plugin.getTournamentManager().getCurrentRound()); } catch (Throwable ignored) { }
        capturePreGame(game);
        try { plugin.getMusicManager().onGameStart(game.getId()); } catch (Throwable ignored) { }
        // Hide the automation bossbar entirely while the game runs — the game
        // shows its OWN bossbar + scoreboard, so we don't stack a second one.
        hideBossBar();
        plugin.getGameManager().startGame(game.getId());

        if (maxRepetitions > 1) {
            tell("auto.repetition", game.getDisplayName(), currentRepetition, maxRepetitions);
        }
    }

    private void endTournament(String lastWinner) {
        plugin.getTournamentManager().setRevealing(true);
        host().ifPresent(h -> h.prepareFinishing());   // the host presents the end sequence, then goes quiet
        stop();

        plugin.getTournamentManager().endTournament();   // the whole closing ceremony, see EventEndSequence
    }

    // ----------------------------------------------------------------
    // Post-game leaderboard chain (unchanged)
    // ----------------------------------------------------------------

    private void postGameLeaderboardChain() { postGameLeaderboardChain(() -> { }); }

    /** Records, personal goals and the points table of the game that just ended. */
    private void bookGame(int seq, String gameName) {
        if (plugin.getStatsHub() == null || seq <= 0) return;
        if (plugin.getLivingLobby() != null) plugin.getLivingLobby().onGame(seq);
        try { plugin.getStatsHub().onGameFinished(seq, gameName); }
        catch (Throwable t) { plugin.getLogger().warning("[Stats] could not book the game: " + t); }
    }

    private String lastGameName() {
        String gameName = "Laatste Game";
        KMCGame game = plugin.getGameManager().getActiveGame();
        if (game == null) {
            var played = plugin.getGameManager().getPlayedGamesThisTournament();
            if (!played.isEmpty()) {
                String lastId = played.stream().reduce((a, b) -> b).orElse(null);
                if (lastId != null && plugin.getGameManager().getGame(lastId) != null) {
                    gameName = plugin.getGameManager().getGame(lastId).getDisplayName();
                }
            }
        } else {
            gameName = game.getDisplayName();
        }
        return gameName;
    }

    private void postGameLeaderboardChain(Runnable afterAll) {
        final String finalGameName = lastGameName();

        int seq = plugin.getPointsLedger().lastGameSeq();
        // The host presents the result now that the points are booked (the ledger has them).
        host().ifPresent(h -> h.onGameResults(finalGameName, seq));
        bookGame(seq, finalGameName);
        try { plugin.getShow().booked(seq); } catch (RuntimeException e) { plugin.getLogger().warning("[Show] " + e); }
        if (nl.kmc.kmccore.scoring.ScoreReport.hasData(plugin, seq)) {
            // Where did THIS game's points come from: top players, per-team breakdown, "your game".
            nl.kmc.kmccore.scoring.ScoreReport.schedule(plugin, seq, finalGameName);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, () -> broadcastTopPlayers(finalGameName), 20L);
            Bukkit.getScheduler().runTaskLater(plugin, () -> broadcastGameTeamLeaderboard(finalGameName), 200L);
        }
        // The GG button, right after the score report has started.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            try { plugin.getGgManager().open(); } catch (Throwable ignored) { }
        }, 300L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (plugin.getConfig().getBoolean("presentation.leaderboard-animation", true)) {
                // a short breather after the last line, then on with the intermission
                nl.kmc.kmccore.presentation.LeaderboardAnimation.run(plugin, ranksBefore, pointsBefore,
                        () -> {
                            host().ifPresent(h -> h.onStandings());
                            Bukkit.getScheduler().runTaskLater(plugin, plugin.getShow()::close, 50L);      // after the title of the biggest riser
                            Bukkit.getScheduler().runTaskLater(plugin, afterAll, 90L);
                        });
            } else {
                broadcastOverallTeamLeaderboard();
                host().ifPresent(h -> h.onStandings());
                Bukkit.getScheduler().runTaskLater(plugin, afterAll, 60L);
            }
        }, 400L);
    }

    private void broadcastTopPlayers(String gameName) {
        broadcast("&6═══════════════════════════════════");
        tell("auto.top-players", gameName);
        broadcast("&6═══════════════════════════════════");
        List<PlayerData> top = plugin.getPlayerDataManager().getLeaderboard().stream().limit(5).toList();
        if (top.isEmpty()) tell("auto.no-data");
        else for (int i = 0; i < top.size(); i++) {
            PlayerData pd = top.get(i);
            tell("auto.player-line", medalOf(i), pd.getName(), pd.getPoints());
        }
        broadcast("&6═══════════════════════════════════");
    }

    private void broadcastGameTeamLeaderboard(String gameName) {
        broadcast("&6═══════════════════════════════════");
        tell("auto.top-teams", gameName);
        broadcast("&6═══════════════════════════════════");
        List<KMCTeam> teams = plugin.getTeamManager().getTeamsSortedByPoints().stream().limit(5).toList();
        if (teams.isEmpty()) tell("auto.no-teams-active");
        else for (int i = 0; i < teams.size(); i++) {
            KMCTeam t = teams.get(i);
            tell("auto.team-line", medalOf(i), t.getColor() + t.getDisplayName(), t.getPoints());
        }
        broadcast("&6═══════════════════════════════════");
    }

    private void broadcastOverallTeamLeaderboard() {
        broadcast("&6═══════════════════════════════════");
        tell("auto.overall-title");
        broadcast("&6═══════════════════════════════════");
        List<KMCTeam> all = plugin.getTeamManager().getTeamsSortedByPoints();
        if (all.isEmpty()) tell("auto.no-teams-registered");
        else for (int i = 0; i < all.size(); i++) {
            KMCTeam t = all.get(i);
            String medal = i == 0 ? "&6#1" : i == 1 ? "&7#2" : i == 2 ? "&c#3" : "&7#" + (i + 1);
            broadcast("  " + medal + " " + t.getColor() + t.getDisplayName() + " &8- &e" + t.getPoints());
        }
        // Individual ranking next to the team one.
        List<PlayerData> top = plugin.getPlayerDataManager().getLeaderboard().stream().limit(5).toList();
        if (!top.isEmpty()) {
            tell("auto.top-players-total");
            for (int i = 0; i < top.size(); i++) {
                PlayerData pd = top.get(i);
                KMCTeam pt = plugin.getTeamManager().getTeamByPlayer(pd.getUuid());
                tell("auto.player-total-line", i + 1, pd.getName(), pt != null ? " &8(" + pt.getColor() + pt.getDisplayName() + "&8)" : "", pd.getPoints());
            }
        }
        broadcast("&6═══════════════════════════════════");
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private void startTick(Runnable onTick) {
        cancelTick();
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, onTick, 20L, 20L);
    }
    private void cancelTick() {
        if (tickTask != null) { tickTask.cancel(); tickTask = null; }
    }

    private void createBossBar() {
        if (bossBar != null) hideBossBar();
        bossBar = Bukkit.createBossBar("KMC", BarColor.YELLOW, BarStyle.SOLID);
        bossBarEn = Bukkit.createBossBar("KMC", BarColor.YELLOW, BarStyle.SOLID);
        for (Player p : Bukkit.getOnlinePlayers()) addPlayerToBossBar(p);
    }

    private void hideBossBar() {
        if (bossBar == null) return;
        bossBar.removeAll();
        bossBarEn.removeAll();
        bossBar = null;
    }

    private void setBossBar(Both<String> title, BarColor color, double progress) {
        if (bossBar == null) return;
        setBossBarTitle(title);
        bossBar.setColor(color);
        bossBarEn.setColor(color);
        setBossBarProgress(progress);
    }

    private void setBossBarTitle(Both<String> title) {
        if (bossBar == null) return;
        bossBar.setTitle(nl.kmc.kmccore.platform.HudScale.fit(MessageUtil.color(title.nl()), 330, 120));
        bossBarEn.setTitle(nl.kmc.kmccore.platform.HudScale.fit(MessageUtil.color(title.en()), 330, 120));
        for (Player p : Bukkit.getOnlinePlayers()) addPlayerToBossBar(p);          // somebody may have chosen another language
    }

    private void setBossBarProgress(double progress) {
        if (bossBar == null) return;
        bossBar.setProgress(Math.max(0.0, Math.min(1.0, progress)));
        bossBarEn.setProgress(Math.max(0.0, Math.min(1.0, progress)));
    }

    public void addPlayerToBossBar(Player player) {
        if (bossBar == null) return;
        boolean en = Texts.english(player);
        (en ? bossBar : bossBarEn).removePlayer(player);
        (en ? bossBarEn : bossBar).addPlayer(player);
    }

    private void playTickSound(int secondsLeft) {
        if (secondsLeft != 10 && secondsLeft != 5 && secondsLeft > 3) return;
        if (secondsLeft <= 0) return;
        Sound s = secondsLeft <= 3 ? Sound.BLOCK_NOTE_BLOCK_BASS : Sound.BLOCK_NOTE_BLOCK_HAT;
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), s, 0.8f, 1f);
    }

    private void broadcast(String msg) {
        Bukkit.broadcastMessage(MessageUtil.color(msg));
    }

    /** An announcement to everybody in their own language (key in lang/*.yml under auto.*); the console gets the default language. */
    private void tell(String key, Object... args) {
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(lm.tr(p, key, args));
        Bukkit.getConsoleSender().sendMessage(lm.tr("nl", key, args));
    }

    private static String medalOf(int i) { return i == 0 ? "&6🥇" : i == 1 ? "&7🥈" : i == 2 ? "&c🥉" : "&7#" + (i + 1); }

    // ----------------------------------------------------------------
    // Cinematic presentation hooks
    // ----------------------------------------------------------------

    /**
     * Plays a single camera route for all players, then runs {@code after}.
     * If the route is missing/empty (or CinematicManager unavailable), runs
     * {@code after} immediately — the tournament continues safely.
     */
    private void playCinematic(String routeId, Runnable after) {
        var cm = plugin.getCinematicManager();
        if (cm != null && cm.routeExists(routeId)) {
            cm.playRouteForAll(routeId, after);
        } else {
            after.run();
        }
    }

    /**
     * Plays a list of camera routes back-to-back, then runs {@code after}.
     * Any route not configured is skipped. Used for multi-stage sequences
     * like the opening ceremony (opening → team-showcase → how-it-works).
     */
    private void playCinematicChain(List<String> routeIds, Runnable after) {
        if (routeIds == null || routeIds.isEmpty()) { after.run(); return; }
        playCinematic(routeIds.get(0),
                () -> playCinematicChain(routeIds.subList(1, routeIds.size()), after));
    }

    /**
     * Broadcasts the ceremony text (chat lines + title/subtitle) for a phase,
     * driven by {@code ceremonies.yml}. No-op if CeremonyManager is unavailable.
     */
    private void ceremony(String phase) {
        var cm = plugin.getCeremonyManager();
        if (cm == null) return;
        Map<String, String> ph = basePlaceholders();
        showCeremonyTitle(both(() -> cm.getTitle(phase, ph)), both(() -> cm.getSubtitle(phase, ph)));
        broadcastSpaced(both(() -> cm.getMessages(phase, ph))); // reveal lines one at a time
    }

    /** Like {@link #ceremony(String)} but adds game_name / game_objective placeholders. */
    private void ceremonyGame(String phase, KMCGame game) {
        var cm = plugin.getCeremonyManager();
        if (cm == null) return;
        Map<String, String> ph = basePlaceholders();
        ph.put("game_name", game.getDisplayName());
        Texts.broadcast(both(() -> {
            ph.put("game_objective", known(lookupObjective(game.getId())));
            return cm.getMessages(phase, ph);
        }));
        showCeremonyTitle(both(() -> cm.getTitle(phase, ph)), both(() -> cm.getSubtitle(phase, ph)));
        // The explanation of the game itself: goal, how it works and how you score, from what the game
        // registered and what host.yml knows. A hidden surprise game shows nothing.
        if (!plugin.getGameManager().isSurpriseHidden(game.getId())) {
            List<String> how = plugin.getHost() != null ? plugin.getHost().howToPlay(game.getId()) : List.of();
            Texts.broadcast(both(() -> ChatLayout.preGameCard(game.getDisplayName(), lookupDescription(game.getId()),
                    lookupObjective(game.getId()), how, lookupScoring(game.getId()))));
        }
    }

    /**
     * Auto-generates the "competing teams" roster for the team-showcase
     * ceremony: each team in standings order with its players (online players
     * highlighted). Pulled live from the TeamManager so it always matches the
     * actual teams + members assigned for the event.
     */
    private List<List<String>> buildTeamShowcaseBlocks() {
        List<List<String>> out = new ArrayList<>();
        var teams = plugin.getTeamManager().getTeamsSortedByPoints();
        if (teams.isEmpty()) {
            out.add(List.of(MessageUtil.color(t("  &7Geen teams ingesteld — gebruik &e/kmcrandomteams&7."))));
            return out;
        }
        for (var team : teams) {
            List<String> block = new ArrayList<>();
            var members = team.getMembers();
            block.add(MessageUtil.color(" " + team.getColor() + "&l▌ " + team.getDisplayName().toUpperCase()
                    + " &8» &7" + (members.size() == 1 ? t("1 speler") : t("{0} spelers", members.size()))));
            if (members.isEmpty()) {
                block.add(MessageUtil.color(t("   &8(nog geen spelers)")));
            } else {
                List<String> names = new ArrayList<>();
                for (java.util.UUID id : members) {
                    var op = Bukkit.getOfflinePlayer(id);
                    String name = nl.kmc.kmccore.util.PlayerNames.orShort(id);
                    names.add((op.isOnline() ? "&a" : "&7") + name);
                }
                // Wrapped so a full team never runs off the edge of the chat window.
                block.addAll(ChatLayout.wrap(MessageUtil.color(String.join("&8, ", names)),
                        ChatLayout.WRAP_PX, "   ", "   "));
            }
            block.add("");
            out.add(block);
        }
        return out;
    }

    private Map<String, String> basePlaceholders() {
        Map<String, String> m = new HashMap<>();
        m.put("tournament_name", plugin.getConfig().getString("tournament.name", "KMC Tournament"));
        m.put("round",       String.valueOf(plugin.getTournamentManager().getCurrentRound()));
        m.put("multiplier",  String.valueOf(plugin.getTournamentManager().getMultiplier()));
        m.put("team_count",  String.valueOf(plugin.getTeamManager().getTeamsSortedByPoints().size()));
        m.put("total_rounds",    String.valueOf(plugin.getTournamentManager().getTotalRounds()));
        m.put("games_per_round", String.valueOf(gamesPerRound()));
        m.put("game_count",      String.valueOf(plugin.getGameManager().getEnabledGames().size()));
        try {                                   // who is ahead (the champion once the tournament is decided)
            var standing = plugin.getTournamentManager().getFinalStandings();
            if (!standing.isEmpty()) {
                m.put("winner", standing.get(0).getDisplayName());
                m.put("champion", standing.get(0).getDisplayName());
            }
        } catch (Throwable ignored) { }
        return m;
    }

    private void showCeremonyTitle(Both<String> title, Both<String> subtitle) {
        if (title.nl().isBlank() && subtitle.nl().isBlank()) return;
        for (Player p : Bukkit.getOnlinePlayers()) p.sendTitle(title.of(p), subtitle.of(p), 10, 70, 15);
    }

    /** Looks up a game's short description from its registration, or "" if unavailable. */
    private String lookupDescription(String gameId) {
        var reg = registration(gameId);
        if (reg.isPresent() && reg.get().getDescription() != null && !reg.get().getDescription().isBlank()) return reg.get().getDescription();
        return plugin.getHost() != null ? plugin.getHost().gameText(gameId, "description") : "";
    }

    /** Looks up a game's objective text from its registration, or "" if unavailable. */
    private String lookupObjective(String gameId) {
        var reg = registration(gameId);
        if (reg.isPresent() && reg.get().getObjective() != null && !reg.get().getObjective().isBlank()) return reg.get().getObjective();
        return plugin.getHost() != null ? plugin.getHost().gameText(gameId, "objective") : "";
    }

    /**
     * Cleanly ends the tournament with a full closing ceremony — picks a
     * winner (whoever has the most points, even if zero), resets all
     * stats, and broadcasts the standard "TOERNOOI AFGELOPEN" announcement.
     * Used when automation halts due to misconfigured games.
     */
    private void stopTournamentCleanly() {
        try {
            if (plugin.getTournamentManager() != null
                    && plugin.getTournamentManager().isActive()) {
                plugin.getTournamentManager().endTournament();
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to end tournament cleanly: " + t.getMessage());
        }
    }

    /** Whether a game's arena/setup is complete (same check the automation uses before launching it). */
    public boolean isGameReady(String gameId) { return isGameReadyUnified(gameId); }

    /** Why a game is not ready (or "klaar"). */
    public String  getGameReadinessReason(String gameId) { return readinessReasonUnified(gameId); }

    private java.util.Optional<nl.kmc.kmccore.host.HostManager> host() {
        return java.util.Optional.ofNullable(plugin.getHost());
    }

    public State   getState()            { return state; }
    public boolean isRunning()          { return state != State.IDLE && state != State.PAUSED; }
    public int     getCountdownSeconds() { return countdownSeconds; }
}