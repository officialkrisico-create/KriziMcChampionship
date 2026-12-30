package nl.kmc.game.api;

import nl.kmc.core.api.KMCApi;
import nl.kmc.core.api.KMCApiProvider;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.event.PlayerEliminatedEvent;
import nl.kmc.stats.model.GameStats;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.logging.Logger;

/**
 * Abstract base for all KMC V2 game managers.
 *
 * <p>Provides:
 * <ul>
 *   <li>Full FSM: IDLE → PREPARING → COUNTDOWN → GRACE → ACTIVE → DEATHMATCH → ENDED</li>
 *   <li>Scoreboard acquire/release lifecycle</li>
 *   <li>Reconnect snapshot capture and restoration</li>
 *   <li>Lazy listener registration (only during ACTIVE phase)</li>
 *   <li>Automatic GameResultEvent firing on game end</li>
 *   <li>Arena validation before start</li>
 * </ul>
 *
 * <p>Game plugins override only the abstract methods.
 */
public abstract class BaseGameManager implements Listener {

    /**
     * True while the tournament host has paused the event: a paused tournament between games, or {@code /pause} during a
     * game (everybody stands still and is untouchable). A game's timers and spawners check this and wait.
     */
    public static boolean tournamentPaused() {
        try {
            var core = nl.kmc.kmccore.KMCCore.getInstance();
            if (core == null) return false;
            var am = core.getAutomationManager();
            if (am != null && am.getState() == nl.kmc.kmccore.managers.AutomationManager.State.PAUSED) return true;
            return core.getDirector() != null && core.getDirector().isFrozen();
        } catch (Throwable t) { return false; }
    }


    protected final Logger             log;
    protected final JavaPlugin         plugin;
    protected final GameRegistration   registration;
    protected final KMCApi             api;
    protected final StatisticsService  statsService;

    private GameState state = GameState.IDLE;
    private int       countdownTask = -1;
    private int       graceTask     = -1;

    // Reconnect snapshots: uuid → snapshot, only populated during ACTIVE state
    private final Map<UUID, PlayerGameState> reconnectSnapshots = new HashMap<>();

    // Participants who joined this game instance
    private final List<UUID> participants = new ArrayList<>();

    // Live MVP-crown particle effect (follows the current tournament points leader).
    private org.bukkit.scheduler.BukkitTask mvpCrownTask;
    private double mvpCrownAngle;

    protected BaseGameManager(JavaPlugin plugin, GameRegistration registration,
                               StatisticsService statsService) {
        this.plugin       = plugin;
        this.registration = registration;
        this.statsService = statsService;
        this.api          = KMCApiProvider.get();
        this.log          = Logger.getLogger("[KMC/" + registration.getId() + "]");
    }

    // ── Abstract contract ─────────────────────────────────────────────────────

    /**
     * Called in the {@code PREPARING} phase.
     * Implementations should load/validate the arena and teleport players to a
     * pre-game lobby area. The countdown starts automatically when this method returns.
     */
    protected abstract void onPrepare();

    /**
     * Called when the countdown reaches zero (transition {@code COUNTDOWN → GRACE}).
     * Implementations should lock inventories, apply starting kits, and freeze
     * player positions. PvP is still disabled during this phase.
     */
    protected abstract void onCountdownStart();

    /**
     * Called when the grace period expires (transition {@code GRACE → ACTIVE}).
     * PvP is now enabled. Implementations should start game-specific tasks
     * (timers, mob waves, etc.) here.
     */
    protected abstract void onGameStart();

    /**
     * Called when the game ends normally (state is already {@code ENDED}).
     * Implementations should compute the finish order and call
     * {@link #fireResult(String, UUID, String, java.util.List)} exactly once.
     * Do not call {@link #end()} from inside this method — it is already being
     * executed from within {@code end()}.
     */
    protected abstract void onGameEnd();

    /**
     * Captures game-specific mid-game state for reconnect recovery.
     * Called automatically when a participant disconnects during {@code ACTIVE} or {@code GRACE}.
     * Store game-specific data in {@link PlayerGameState#extra}.
     *
     * @param player the disconnecting player
     * @return populated snapshot, or {@code null} to skip reconnect for this player
     */
    protected abstract PlayerGameState capturePlayerState(Player player);

    /**
     * Restores a previously captured state when a player reconnects.
     * Only called if the snapshot has not expired (configurable via
     * {@code reconnect.timeout-seconds} in config). Implementations should
     * teleport the player, restore inventory, and re-apply game-specific state
     * from {@link PlayerGameState#extra}.
     *
     * @param player   the reconnecting player
     * @param snapshot the snapshot captured at disconnect time
     */
    protected abstract void restorePlayerState(Player player, PlayerGameState snapshot);

    /**
     * Returns the arena validator used by {@link #start()} before the game begins.
     * Typically delegated to the game's {@code ArenaManager}.
     */
    protected abstract ArenaValidator getArenaValidator();

    /**
     * Override to return {@code true} if this game handles player-vs-player damage in its own listeners
     * (it cancels what it doesn't want, applies what it does). The server-wide "no PvP" rule then leaves
     * this game's players alone. Games without PvP keep the default and stay protected.
     */
    protected boolean handlesPlayerPvp() { return false; }

    /**
     * Sends a lang-file message to every online player in THEIR OWN language (nl/en, see KMCCore/lang).
     * Prefer this over hard-coded strings in {@link #broadcast}, which are the same for everyone.
     */
    protected void tellKey(String key, Object... args) {
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(api.tr(p.getUniqueId(), key, args));
    }

    /** Title + subtitle from {@code keyBase.title} / {@code keyBase.sub}, per player language. */
    protected void titleKey(String keyBase, int fadeIn, int stay, int fadeOut) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendTitle(api.tr(p.getUniqueId(), keyBase + ".title"), api.tr(p.getUniqueId(), keyBase + ".sub"),
                    fadeIn, stay, fadeOut);
        }
    }

    // ── Points ────────────────────────────────────────────────────────────────

    /** A player did something that pays, {@code times} times: the keys and the amounts are in points.yml (actions.<game>). */
    protected void pay(UUID player, String action, int times) { api.points().action(registration.getId(), player, action, times); }

    protected final void pay(UUID player, String action) { pay(player, action, 1); }

    private int outlastStart, outlastSteps;

    /** A round begins with this many players, see {@link #outlast}. */
    protected final void outlastBegin(int started) { outlastStart = started; outlastSteps = 0; }

    /** Call it when somebody went out: every time a quarter of the starters is gone (8 of 32), everybody who is still in gets {@code action}. */
    protected final void outlast(String action, java.util.Collection<UUID> alive) {
        if (outlastStart < 2) return;
        int steps = (outlastStart - alive.size()) / Math.max(1, (outlastStart + 3) / 4);
        if (steps <= outlastSteps) return;
        for (UUID id : java.util.List.copyOf(alive)) pay(id, action, steps - outlastSteps);
        outlastSteps = steps;
    }

    /** True if player nametags should be hidden for the duration of this game (e.g. QuakeCraft). */
    protected boolean hidesNametags() { return false; }

    /** True when a player who is out is back within seconds (QuakeCraft): no spectator compass, items or hint for him. */
    protected boolean respawnsQuickly() { return false; }

    /**
     * Closes player chat (also for operators) while this game explains itself — for games that run their
     * own intro instead of {@link StandardStartFlow}. Always released when the game ends or aborts.
     */
    protected final void muteChat() {
        try { nl.kmc.kmccore.KMCCore.getInstance().getChatGate().mute("flow:" + registration.getId()); }
        catch (Throwable ignored) { }
    }

    protected final void unmuteChat() {
        try { nl.kmc.kmccore.KMCCore.getInstance().getChatGate().unmute("flow:" + registration.getId()); }
        catch (Throwable ignored) { }
    }

    // ── Automatic overtime ────────────────────────────────────────────────────

    private int overtimeExtensions;
    private boolean overtimeActive;

    /**
     * Override to say whether the game would end level right now on something that matters
     * (the top places are tied). Only consulted when the clock runs out.
     */
    protected boolean isTiedForTheWin() { return false; }

    /**
     * Called when overtime begins: extend the game's own timer by {@code seconds} and switch to the
     * tie-breaking rule (golden goal, next kill wins, ...). The game must NOT end itself afterwards.
     */
    protected void onOvertimeStart(int seconds) { }

    /** Whether overtime is on when {@code games.<id>.overtime.enabled} is not set in the config. */
    protected boolean overtimeDefault() { return true; }

    /** True while an overtime is being played. */
    protected final boolean isOvertime() { return overtimeActive; }

    /**
     * Call this where the game would end because time ran out. If the rules allow it (overtime enabled in
     * config, extensions left, and the game is {@linkplain #isTiedForTheWin() tied}) the game is extended
     * and this returns {@code true} — the caller must then NOT end the game. Otherwise it returns
     * {@code false} and the caller ends the game as before.
     */
    protected final boolean tryOvertime() {
        if (!state.isRunning()) return false;
        var cfg = plugin.getConfig();
        String base = "games." + registration.getId() + ".overtime.";
        if (!cfg.getBoolean(base + "enabled", overtimeDefault())) return false;
        if (overtimeExtensions >= Math.max(0, cfg.getInt(base + "max-extensions", 1))) return false;
        try { if (!isTiedForTheWin()) return false; }
        catch (Throwable t) { log.warning("isTiedForTheWin failed: " + t); return false; }

        overtimeExtensions++;
        overtimeActive = true;
        int seconds = Math.max(10, cfg.getInt(base + "seconds", 60));
        tellKey("game.overtime.chat", seconds);
        titleKey("game.overtime", 5, 50, 10);
        try { onOvertimeStart(seconds); }
        catch (Throwable t) { log.warning("onOvertimeStart failed: " + t); }
        return true;
    }

    // ── FSM ───────────────────────────────────────────────────────────────────

    /**
     * Starts the game.
     * Runs arena validation, then transitions {@code IDLE → PREPARING → COUNTDOWN}.
     *
     * @return {@code true} if the game started successfully;
     *         {@code false} if the state is not {@code IDLE} or arena validation fails
     */
    /**
     * Runs arena validation without starting the game.
     * Use this when {@link #start()} returns {@code false} to report exactly
     * what is missing.
     */
    public ValidationResult validateArena() {
        return getArenaValidator().validate();
    }

    /**
     * Player-friendly list of the reasons the arena isn't ready (errors only,
     * with the {@code [ERROR]} prefix stripped). Empty if the arena is valid.
     */
    public java.util.List<String> getArenaIssues() {
        return validateArena().getErrors().stream()
                .map(e -> e.replace("[ERROR] ", "").replace("[WARN]  ", ""))
                .toList();
    }

    /**
     * Sends a clear "arena not ready" message to a command sender, listing
     * exactly what's missing. Call this when {@link #start()} returns false.
     */
    public void reportArenaIssues(org.bukkit.command.CommandSender sender) {
        sender.sendMessage("§cStart geweigerd — arena niet klaar:");
        java.util.List<String> issues = getArenaIssues();
        if (issues.isEmpty()) {
            sender.sendMessage("§7  (geen details beschikbaar — controleer de arena setup met §estatus§7)");
        } else {
            issues.forEach(i -> sender.sendMessage("§7  - §f" + i));
        }
    }

    // ── Per-game sidebar scoreboard (optional) ────────────────────────────────

    /** Sidebar title shown while this game owns the scoreboard. Override to customise. */
    protected String getScoreboardTitle() { return "§6§l" + registration.getDisplayName(); }

    /**
     * Per-game sidebar lines (top → bottom), rebuilt each scoreboard tick and
     * painted onto each player's board (KMC team colours preserved). Defaults to
     * a live tournament-standings board ({@link #defaultScoreboardLines}) so
     * every game shows something useful; override to add game-specific info
     * (kills, timers, objectives, …) — optionally re-using the default lines.
     */
    protected java.util.List<String> getScoreboardLines(Player viewer) {
        return defaultScoreboardLines(viewer);
    }

    /** Generic live board: phase, round, top teams, and the viewer's team. */
    protected final java.util.List<String> defaultScoreboardLines(Player viewer) {
        java.util.List<String> l = new java.util.ArrayList<>();
        try {
            java.util.UUID id = viewer.getUniqueId();
            l.add(api.tr(id, "game.board.phase", phaseLabel(viewer)));
            int round = api.games().getCurrentRound();
            if (round > 0) l.add(api.tr(id, "game.board.round", round));
            l.add("");
            l.add(api.tr(id, "game.board.top-teams"));
            java.util.List<nl.kmc.core.domain.KMCTeam> standings = api.teams().getStandings();
            for (int i = 0; i < Math.min(5, standings.size()); i++) {
                nl.kmc.core.domain.KMCTeam t = standings.get(i);
                l.add(" §7" + (i + 1) + ". " + t.getColor() + t.getDisplayName() + " §8- §e" + t.getPoints());
            }
            nl.kmc.core.domain.KMCTeam mine = api.teams().getTeamByPlayer(id).orElse(null);
            if (mine != null) {
                l.add("");
                l.add(api.tr(id, "game.board.your-team"));
                l.add(mine.getColor() + mine.getDisplayName() + " §8- §e" + mine.getPoints() + "p");
            }
        } catch (Throwable t) {
            return null; // never break the board on a transient API hiccup
        }
        return l;
    }

    /**
     * Every game sidebar ends the way the lobby sidebar does: the game's own lines on top, then "Jouw Team:" with the team in
     * its colour and its points, then "Jouw Punten:" with the player's total. A game that already shows a team block
     * (the default board) is left as it is.
     */
    private java.util.List<String> withLobbyFooter(Player viewer, java.util.List<String> own) {
        if (own == null) return null;
        try {
            java.util.UUID id = viewer.getUniqueId();
            String head = api.tr(id, "scoreboard.your-team"), head2 = api.tr(id, "game.board.your-team");
            for (String s : own) if (head.equals(s) || head2.equals(s)) return own;
            java.util.List<String> footer = new java.util.ArrayList<>();
            nl.kmc.core.domain.KMCTeam mine = api.teams().getTeamByPlayer(id).orElse(null);
            footer.add("");
            if (mine != null) {
                footer.add(head);
                footer.add(mine.getColor() + mine.getDisplayName() + " §8- §e" + mine.getPoints() + "p");
                footer.add(" ");
            }
            int pts = 0;
            var core = nl.kmc.kmccore.KMCCore.getInstance();
            if (core != null && core.getPlayerDataManager() != null) {
                var pd = core.getPlayerDataManager().get(id);
                if (pd != null) pts = pd.getPoints();
            }
            int now = api.points().earnedNow(id);
            footer.add(api.tr(id, "scoreboard.your-points", pts) + (now > 0 ? " §a+" + now : ""));
            int room = Math.max(0, 15 - footer.size());                 // a sidebar holds 15 lines: the footer stays, the game's lines give way
            java.util.List<String> out = new java.util.ArrayList<>(own.size() > room ? own.subList(0, room) : own);
            out.addAll(footer);
            return out;
        } catch (Throwable t) {
            return own;
        }
    }

    /** Localised label for the current lifecycle phase, for sidebars. */
    protected final String phaseLabel(Player viewer) {
        java.util.UUID id = viewer.getUniqueId();
        return switch (state) {
            case IDLE       -> api.tr(id, "game.phase.idle");
            case PREPARING  -> api.tr(id, "game.phase.preparing");
            case COUNTDOWN  -> api.tr(id, "game.phase.countdown");
            case GRACE      -> api.tr(id, "game.phase.grace");
            case ACTIVE     -> api.tr(id, "game.phase.active");
            case DEATHMATCH -> api.tr(id, "game.phase.deathmatch");
            case ENDED      -> api.tr(id, "game.phase.ended");
        };
    }

    private void installScoreboard() {
        try {
            api.games().setScoreboard(registration.getId(), new nl.kmc.core.api.GameScoreboard() {
                @Override public String title(Player viewer) { return getScoreboardTitle(); }
                @Override public java.util.List<String> lines(Player viewer) { return withLobbyFooter(viewer, getScoreboardLines(viewer)); }
            });
        } catch (Throwable t) { log.warning("setScoreboard failed: " + t); }
    }

    public boolean start() {
        // Allow starting from IDLE or ENDED. Also recover from a stuck PREPARING
        // (a previous start whose onPrepare() threw) so a game can never get
        // permanently wedged.
        if (state != GameState.IDLE && state != GameState.ENDED && state != GameState.PREPARING) {
            log.warning("Cannot start — current state is " + state + " (use /<game> stop first).");
            return false;
        }
        // One game at a time: players can only be in one, and there is one pot with points.
        String busy = nl.kmc.core.RunningGames.other(registration.getId());
        if (busy == null) busy = nl.kmc.core.Series.other(registration.getId());
        if (busy != null) {
            tellOps("§c[" + registration.getDisplayName() + "] Start niet: " + busy + " is nog bezig (ook tussen twee rondes). Stop die eerst.");
            return false;
        }
        if (state == GameState.PREPARING) abortToIdle();   // recover from a stuck prepare
        if (state == GameState.ENDED)     state = GameState.IDLE; // fresh start

        ValidationResult validation = getArenaValidator().validate();
        if (!validation.isValid()) {
            log.severe("Arena validation failed for " + registration.getId() + ":");
            validation.getErrors().forEach(e -> log.severe("  " + e));
            return false;
        }
        if (validation.hasWarnings()) {
            validation.getWarnings().forEach(w -> log.warning("  " + w));
        }

        // A game needs at least two players on a team (fake players of /kmcbot count): alone it makes no sense.
        long present = plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> api.teams().getTeamByPlayer(p.getUniqueId()).isPresent()).count();
        int need = Math.max(2, registration.getMinPlayers());
        boolean solo = false;
        try { solo = nl.kmc.kmccore.KMCCore.getInstance().getConfig().getBoolean("games.allow-solo-start", false); } catch (Throwable ignored) { }
        if (present < need && !solo) {
            String msg = "§c[" + registration.getDisplayName() + "] Te weinig spelers: " + present + "/" + need
                    + " (alleen spelers in een team tellen mee; /kmcbot add <n> voegt nepspelers toe).";
            tellOps(msg);
            return false;
        }

        overtimeExtensions = 0;
        leftDuringGame.clear();
        overtimeActive = false;
        // A game with series.rounds > 1 is played that many times in a row; the points are shared out once, after the last round, and the presentation is only shown before round 1.
        if (!seriesRestarting) { cancelSeriesTask(); seriesRound = 1; seriesAborted = false; api.points().beginGame(registration.getId()); }
        seriesRestarting = false;
        int seriesTotal = seriesRounds();
        if (seriesTotal > 1) {
            nl.kmc.core.Series.begin(registration.getId(), seriesRound, seriesTotal);
        } else {
            nl.kmc.core.Series.end(registration.getId());
        }
        transitionTo(GameState.PREPARING);
        nl.kmc.core.RunningGames.open(registration.getId(), handlesPlayerPvp(), () -> participants);
        if (hidesNametags()) nl.kmc.core.RunningGames.hideNametags(registration.getId(), true);
        if (respawnsQuickly()) nl.kmc.core.RunningGames.fastRespawn(registration.getId(), true);
        api.games().acquireScoreboard(registration.getId());
        installScoreboard();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        // Guard prepare/countdown: if a game's onPrepare() throws, reset cleanly
        // to IDLE instead of leaving the game wedged in PREPARING — and log why.
        try {
            onPrepare();
            startCountdown();
        } catch (Throwable t) {
            log.severe("Game '" + registration.getId() + "' failed to start during prepare/countdown:");
            t.printStackTrace();
            abortToIdle();
            return false;
        }
        return true;
    }

    /** Cleans up a half-started game and returns to IDLE (no result fired). */
    private void abortToIdle() {
        endSeries();
        cancelTask(countdownTask);
        cancelTask(graceTask);
        stopMvpCrown();
        nl.kmc.core.RunningGames.close(registration.getId());
        unmuteChat();
        try { HandlerList.unregisterAll(this); }                       catch (Exception ignored) {}
        try { api.games().clearScoreboard(registration.getId()); }     catch (Exception ignored) {}
        try { api.games().releaseScoreboard(registration.getId()); }   catch (Exception ignored) {}
        state = GameState.IDLE;
        log.info("Game '" + registration.getId() + "' reset to IDLE.");
    }

    protected void startCountdown() {
        transitionTo(GameState.COUNTDOWN);
        int countdownSeconds = plugin.getConfig().getInt(
                "games." + registration.getId() + ".countdown", 10);

        int[] remaining = {countdownSeconds};
        countdownTask = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            if (remaining[0] <= 0) {
                cancelTask(countdownTask);
                countdownTask = -1;
                beginGrace();
                return;
            }
            if (remaining[0] <= 5 || remaining[0] == 10) {
                for (Player cp : Bukkit.getOnlinePlayers())
                    cp.sendTitle("§e" + remaining[0], api.tr(cp.getUniqueId(), "flow.starting"), 5, 15, 5);
            }
            remaining[0]--;
        }, 0L, 20L);
    }

    protected void beginGrace() {
        transitionTo(GameState.GRACE);
        onCountdownStart();

        // Collect participants
        participants.clear();
        plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> api.teams().getTeamByPlayer(p.getUniqueId()).isPresent())
                .map(Player::getUniqueId)
                .forEach(participants::add);

        // Start statistics tracking
        statsService.onGameStart(registration.getId(),
                api.games().getCurrentRound(), participants);

        int graceSeconds = plugin.getConfig().getInt(
                "games." + registration.getId() + ".grace-period", 15);
        graceTask = Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            transitionTo(GameState.ACTIVE);
            GameSfx.playToAll(plugin, participantPlayers(), "game-start",
                    org.bukkit.Sound.EVENT_RAID_HORN, 1f, 1f);
            // The MVP crown is lobby-only now (KMCCore LobbyMvpCrown) — no particles during games.
            bootsMode = BootsMode.startIfEnabled(plugin, this::participantPlayers);      // boots-mode.enabled in the game's config
            if (kmc() != null && kmc().getPredictions() != null) kmc().getPredictions().close();
            onGameStart();
            graceTask = -1;
        }, graceSeconds * 20L);
    }

    /**
     * Ends the game immediately, regardless of current state.
     * Cancels any pending countdown/grace tasks, transitions to {@code ENDED},
     * finalises statistics, releases the scoreboard, unregisters listeners,
     * and calls {@link #onGameEnd()}.
     * Safe to call multiple times — subsequent calls are no-ops.
     */
    public void end() {
        if (pendingResult != null && (state == GameState.ENDED || state == GameState.IDLE)) {       // stopped in the break between two rounds
            Runnable result = pendingResult;
            abortSeries();
            result.run();
            return;
        }
        if (state == GameState.ENDED || state == GameState.IDLE) return;
        if (bootsMode != null) { bootsMode.stop(); bootsMode = null; }
        cancelTask(countdownTask);
        cancelTask(graceTask);
        stopMvpCrown();
        nl.kmc.core.RunningGames.close(registration.getId());
        unmuteChat();
        transitionTo(GameState.ENDED);
        GameSfx.playToAll(plugin, participantPlayers(), "game-end",
                org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        try { statsService.onGameEnd(); }                            catch (Throwable t) { log.warning("statsService.onGameEnd failed: " + t); }
        try { api.games().clearScoreboard(registration.getId()); }   catch (Throwable t) { log.warning("clearScoreboard failed: " + t); }
        try { api.games().releaseScoreboard(registration.getId()); } catch (Throwable t) { log.warning("releaseScoreboard failed: " + t); }
        HandlerList.unregisterAll(this);
        try { onGameEnd(); }                                         catch (Throwable t) { log.severe("onGameEnd failed: " + t); t.printStackTrace(); }
        log.info("Game ended.");

        if (!plugin.isEnabled()) { state = GameState.IDLE; return; }     // the server stops: no more tasks

        // Return to IDLE shortly after cleanup so the game can be started again.
        int resetTicks = Math.max(1, plugin.getConfig().getInt("post-game-reset-ticks", 100));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (state == GameState.ENDED) {
                state = GameState.IDLE;
                log.info("Game reset to IDLE — ready to start again.");
            }
        }, resetTicks);
    }

    /**
     * Fires a {@link GameResultEvent} and signals the tournament engine that this game is over.
     * Call this exactly once from {@link #onGameEnd()} after computing final standings.
     *
     * @param winnerDescription human-readable winner label (e.g. "Team Red wins")
     * @param mvpUuid           UUID of the standout player, or {@code null}
     * @param mvpName           display name of the MVP, or {@code null}
     * @param finishOrder       UUIDs in placement order (1st at index 0)
     */
    protected void fireResult(String winnerDescription, UUID mvpUuid, String mvpName,
                              List<UUID> finishOrder) {
        if (finishOrder != null) api.points().rankRound(registration.getId(), finishOrder);
        if (seriesRound >= 1 && seriesRound < seriesRounds() && !seriesAborted && plugin.isEnabled()) {     // not while the server stops
            betweenRounds(winnerDescription, mvpUuid, mvpName, finishOrder);          // not the last round: play the next one
            return;
        }
        endSeries();
        deliverResult(winnerDescription, mvpUuid, mvpName, finishOrder);
    }

    // ── Series: the game is played several times in a row ─────────────────────────

    private int seriesRound;
    private boolean seriesRestarting;
    private boolean seriesAborted;
    private int seriesTask = -1;
    /** In the break between two rounds: hands out the result of the last round, for when the series stops here. */
    private Runnable pendingResult;
    /** In the break this manager is not registered as a listener, but a skip or forced end still has to reach it. */
    private Listener breakListener;

    private void tellOps(String msg) {
        log.warning(msg.replaceAll("§.", ""));
        for (Player op : plugin.getServer().getOnlinePlayers()) if (op.isOp()) op.sendMessage(msg);
    }

    /** How many rounds this game is played in a row (`series.rounds` in the game's config; 1 = just once). */
    protected int seriesRounds() { return Math.max(1, plugin.getConfig().getInt("series.rounds", 1)); }

    /** The round of the series that is being played (1 when there is no series). */
    public int seriesRound() { return Math.max(1, seriesRound); }

    /** The stop command: ends the round or the break, and no next round follows. @return false when there was nothing to stop */
    public boolean stopSeries() {
        boolean busy = pendingResult != null || isRunning();
        if (pendingResult == null) abortSeries();
        end();
        return busy;
    }

    /** An admin stops the game for good: the series is over, no next round follows. */
    public void abortSeries() {
        seriesAborted = true;
        cancelSeriesTask();
        endSeries();
    }

    private static nl.kmc.kmccore.KMCCore kmc() { return nl.kmc.kmccore.KMCCore.getInstance(); }

    private void leaveBreak() {
        pendingResult = null;
        if (breakListener != null) { HandlerList.unregisterAll(breakListener); breakListener = null; }
    }

    private void cancelSeriesTask() {
        leaveBreak();
        if (seriesTask != -1) { Bukkit.getScheduler().cancelTask(seriesTask); seriesTask = -1; }
    }

    private void endSeries() {
        cancelSeriesTask();
        seriesRound = 0;
        nl.kmc.core.Series.end(registration.getId());
    }

    private void betweenRounds(String winner, UUID mvpUuid, String mvpName, List<UUID> finishOrder) {
        final int done = seriesRound, total = seriesRounds();
        int breakTicks = Math.max(120, plugin.getConfig().getInt("series.break-seconds", 12) * 20);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (api.teams().getTeamByPlayer(p.getUniqueId()).isEmpty()) continue;
            java.util.UUID id = p.getUniqueId();
            p.sendTitle(api.tr(id, "series.round-over.title", done, total), api.tr(id, "series.round-over.sub", winner == null ? "-" : winner), 5, 50, 10);
            p.sendMessage(api.tr(id, "series.round-over.chat", done, total, winner == null ? "-" : winner, done + 1));
        }
        pendingResult = () -> deliverResult(winner, mvpUuid, mvpName, finishOrder);
        breakListener = new Listener() {
            @EventHandler public void onStop(nl.kmc.core.event.GameStopRequestEvent e) { if (registration.getId().equals(e.getGameId())) abortSeries(); }
        };
        plugin.getServer().getPluginManager().registerEvents(breakListener, plugin);
        seriesTask = Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            seriesTask = -1;
            leaveBreak();
            if (seriesAborted) return;
            seriesRestarting = true;
            seriesRound = done + 1;
            if (!start()) {                                           // the next round can not start: close the series now
                seriesRestarting = false;
                endSeries();
                deliverResult(winner, mvpUuid, mvpName, finishOrder);
            }
        }, breakTicks);
    }

    private void deliverResult(String winnerDescription, UUID mvpUuid, String mvpName,
                               List<UUID> finishOrder) {
        try { api.points().settle(registration.getId()); }
        catch (Throwable t) { log.severe("The points of this game could not be shared out: " + t); t.printStackTrace(); }
        List<GameStats> stats = statsService.getActiveStatsList();
        GameResultEvent event = new GameResultEvent(
                registration, winnerDescription, mvpUuid, mvpName, stats, finishOrder);
        plugin.getServer().getPluginManager().callEvent(event);

        // Record the game MVP (drives the reveal + tournament/lifetime tracking).
        try { if (mvpUuid != null) api.games().recordGameMvp(mvpUuid, mvpName, registration.getId()); }
        catch (Throwable t) { log.warning("recordGameMvp failed: " + t); }

        // Signal tournament engine
        api.games().signalGameEnd(registration.getId(), winnerDescription);
    }

    /** An admin force-ended this game ({@code /kmcauto endgame}, skip) — really stop it, don't let it run on. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onGameStopRequest(nl.kmc.core.event.GameStopRequestEvent event) {
        if (!registration.getId().equals(event.getGameId())) return;
        abortSeries();
        if (state != GameState.ENDED && state != GameState.IDLE) end();
    }

    // ── Reconnect ─────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (state != GameState.ACTIVE && state != GameState.GRACE) return;
        Player p = event.getPlayer();
        if (!participants.contains(p.getUniqueId())) return;

        PlayerGameState snapshot = capturePlayerState(p);
        if (snapshot != null) {
            reconnectSnapshots.put(p.getUniqueId(), snapshot);
            log.info("Captured reconnect snapshot for " + p.getName());
        } else {
            leftDuringGame.add(p.getUniqueId());
        }
    }

    /** True when the game itself decides what happens to this player when he comes back (then he is not made a ghost here). */
    protected boolean handlesReturn(UUID id) { return false; }

    /** Somebody who was not online when the participants were counted plays after all. */
    protected final void addParticipant(UUID id) { if (!participants.contains(id)) participants.add(id); }

    /** Players who left in the middle of the game and have no snapshot to come back to: they come back as a ghost. */
    private final Set<UUID> leftDuringGame = new HashSet<>();

    /**
     * Whoever leaves in the middle of a game is out of it. Coming back they must not walk around the arena as an ordinary
     * player (mining, taking items ...): they watch as a ghost until the game is over.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRejoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (!leftDuringGame.remove(p.getUniqueId()) || handlesReturn(p.getUniqueId())) return;
        if (state == GameState.IDLE || state == GameState.ENDED) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || state == GameState.IDLE || state == GameState.ENDED) return;
            nl.kmc.core.Ghosts.apply(p);
            p.sendMessage(nl.kmc.kmccore.KMCCore.getInstance().getLanguageManager().tr(p, "game.rejoin-ghost"));
        }, 5L);
    }

    /**
     * Attempts to restore a player who just reconnected.
     * Called by the game plugin's {@code PlayerJoinEvent} handler.
     *
     * @param player the reconnecting player
     * @return {@code true} if a valid (non-expired) snapshot was found and restored;
     *         {@code false} if the player had no snapshot or it had expired
     */
    public boolean handleReconnect(Player player) {
        PlayerGameState snapshot = reconnectSnapshots.get(player.getUniqueId());
        if (snapshot == null) return false;

        long timeout = plugin.getConfig().getLong("reconnect.timeout-seconds", 300) * 1000L;
        if (snapshot.isExpired(timeout)) {
            reconnectSnapshots.remove(player.getUniqueId());
            log.info("Reconnect snapshot expired for " + player.getName());
            return false;
        }

        reconnectSnapshots.remove(player.getUniqueId());
        restorePlayerState(player, snapshot);
        log.info("Restored state for reconnecting player " + player.getName());
        return true;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    protected void transitionTo(GameState newState) {
        log.info("State: " + state + " → " + newState);
        this.state = newState;
    }

    private void cancelTask(int taskId) {
        if (taskId != -1) Bukkit.getScheduler().cancelTask(taskId);
    }

    protected void broadcastTitle(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        String t = colorize(title), s = colorize(subtitle);
        participants.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .forEach(p -> p.sendTitle(t, s, fadeIn, stay, fadeOut));
    }

    /** Sends to every participant. {@code &}-colour codes (as written in game configs) are translated here. */
    protected void broadcast(String message) {
        String m = colorize(message);
        participants.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .forEach(p -> p.sendMessage(m));
    }

    private static String colorize(String s) {
        return s == null ? "" : org.bukkit.ChatColor.translateAlternateColorCodes('&', s);
    }

    /** Currently-online participants, for sound/effect fan-out. */
    /** The race-like games: team boots, and nearby players show only their boots. */
    private BootsMode bootsMode;

    private List<Player> participantPlayers() {
        return participants.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * Starts a small rotating gold-dust "crown" above whichever participant
     * currently has the most tournament points — live, so it follows the
     * lead as it changes mid-game. Runs for every game via this shared base,
     * no per-game wiring needed.
     */
    private void startMvpCrown() {
        mvpCrownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            List<Player> online = participantPlayers();
            if (online.isEmpty()) return;
            Player leader = null;
            int best = -1;
            for (Player p : online) {
                int pts = api.stats().getPoints(p.getUniqueId());
                if (pts > best) { best = pts; leader = p; }
            }
            if (leader == null || best <= 0) return;

            mvpCrownAngle += 0.35;
            org.bukkit.World world = leader.getWorld();
            org.bukkit.Location head = leader.getLocation().add(0, 2.5, 0);
            int points = 6;
            for (int i = 0; i < points; i++) {
                double a = mvpCrownAngle + (2 * Math.PI * i / points);
                double x = Math.cos(a) * 0.4, z = Math.sin(a) * 0.4;
                world.spawnParticle(org.bukkit.Particle.DUST, head.clone().add(x, 0, z), 1, 0, 0, 0, 0,
                        new org.bukkit.Particle.DustOptions(org.bukkit.Color.fromRGB(255, 215, 0), 1.1f));
            }
        }, 10L, 2L);
    }

    private void stopMvpCrown() {
        if (mvpCrownTask != null) { mvpCrownTask.cancel(); mvpCrownTask = null; }
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public GameState         getState()          { return state; }
    public GameRegistration  getRegistration()   { return registration; }
    public List<UUID>        getParticipants()   { return Collections.unmodifiableList(participants); }
    public boolean           isRunning()         { return state.isRunning(); }
    public boolean           isIdle()            { return state.isIdle(); }
}
