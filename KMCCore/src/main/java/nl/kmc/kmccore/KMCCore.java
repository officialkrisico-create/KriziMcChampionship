package nl.kmc.kmccore;

import nl.kmc.kmccore.achievements.AchievementManager;
import nl.kmc.kmccore.announce.WelcomeBroadcaster;
import nl.kmc.kmccore.api.KMCApi;
import nl.kmc.kmccore.commands.*;
import nl.kmc.kmccore.database.DatabaseManager;
import nl.kmc.kmccore.discord.DiscordWebhook;
import nl.kmc.kmccore.gui.StatsGUI;
import nl.kmc.kmccore.health.HealthMonitor;
import nl.kmc.kmccore.history.TournamentHistoryManager;
import nl.kmc.kmccore.hof.HoFNpcManager;
import nl.kmc.kmccore.leaderboard.BossBarLeaderboardManager;
import nl.kmc.kmccore.listeners.*;
import nl.kmc.kmccore.lobby.LobbyArmorListener;
import nl.kmc.kmccore.lobby.LobbyNPCManager;
import nl.kmc.kmccore.managers.*;
import nl.kmc.kmccore.managers.CeremonyManager;
import nl.kmc.kmccore.presentation.CinematicManager;
import nl.kmc.kmccore.maps.MapRotationManager;
import nl.kmc.kmccore.module.*;
import nl.kmc.kmccore.npc.NPCManager;
import nl.kmc.kmccore.preferences.PlayerPreferencesManager;
import nl.kmc.kmccore.readyup.ReadyUpManager;
import nl.kmc.kmccore.scoreboard.ScoreboardManager;
import nl.kmc.kmccore.simulation.SimulationEngine;
import nl.kmc.kmccore.snapshot.SnapshotManager;
import nl.kmc.kmccore.spectator.SpectatorManager;
import nl.kmc.kmccore.util.MessageUtil;
import nl.kmc.stats.service.AchievementService;
import org.bukkit.plugin.java.JavaPlugin;

public final class KMCCore extends JavaPlugin {

    private static KMCCore instance;

    // ── Modules (dependency order) ────────────────────────────────────────
    private CoreModule       coreModule;
    private InfraModule      infraModule;
    private MegapatchModule  megapatchModule;
    private EngagementModule engagementModule;
    private SimulationModule simulationModule;

    /** Shared "type in chat" helper for GUIs. */
    private nl.kmc.kmccore.gui.ChatInput chatInput;
    public nl.kmc.kmccore.gui.ChatInput getChatInput() { return chatInput; }

    /** Per-player language (NL/EN) — see {@code /kmclanguage}. */
    private nl.kmc.kmccore.lang.LanguageManager languageManager;
    public nl.kmc.kmccore.lang.LanguageManager getLanguageManager() { return languageManager; }

    /** Central store for tournament-presentation data (medals, future MVP/ELO/momentum). */
    private nl.kmc.kmccore.tournament.TournamentDataStore tournamentDataStore;
    public nl.kmc.kmccore.tournament.TournamentDataStore getTournamentDataStore() { return tournamentDataStore; }

    /** Book of every point award (score breakdown, awards, statsbook). */
    private nl.kmc.kmccore.scoring.PointsLedger pointsLedger;
    public nl.kmc.kmccore.scoring.PointsLedger getPointsLedger() { return pointsLedger; }

    /** Records and rankings per game over all tournaments, friend lists and personal goals. */
    private nl.kmc.kmccore.scoring.StatsHub statsHub;
    public nl.kmc.kmccore.scoring.StatsHub getStatsHub() { return statsHub; }
    private nl.kmc.kmccore.scoring.PredictionManager predictions;
    /** Who will win the next game, guessed by the players. */
    public nl.kmc.kmccore.scoring.PredictionManager getPredictions() { return predictions; }

    private nl.kmc.kmccore.style.PlayerStyles playerStyles;
    /** The dance, the title and the nickname of every player. */
    public nl.kmc.kmccore.style.PlayerStyles getPlayerStyles() { return playerStyles; }
    private nl.kmc.kmccore.style.TeamLogos teamLogos;
    /** The logos that the teams drew. */
    public nl.kmc.kmccore.style.TeamLogos getTeamLogos() { return teamLogos; }
    private nl.kmc.kmccore.show.Show show;
    /** What is shown between two games. */
    public nl.kmc.kmccore.show.Show getShow() { return show; }

    /** Kill-cam / finish-cam. */
    private nl.kmc.kmccore.presentation.CamService camService;
    public nl.kmc.kmccore.presentation.CamService getCamService() { return camService; }

    /** The GG button after a game. */
    private nl.kmc.kmccore.presentation.GgManager ggManager;
    public nl.kmc.kmccore.presentation.GgManager getGgManager() { return ggManager; }
    private nl.kmc.kmccore.platform.ClipMarkers clipMarkers;
    private nl.kmc.kmccore.platform.LiveApiServer liveApi;
    private nl.kmc.kmccore.music.MusicManager musicManager;
    private nl.kmc.kmccore.lobby.LobbyParkour lobbyParkour;
    public nl.kmc.kmccore.lobby.LobbyParkour getLobbyParkour() { return lobbyParkour; }
    private nl.kmc.kmccore.presentation.KillFeed killFeed;
    public nl.kmc.kmccore.presentation.KillFeed getKillFeed() { return killFeed; }
    public nl.kmc.kmccore.music.MusicManager getMusicManager() { return musicManager; }
    private nl.kmc.kmccore.platform.SafeTeleportGuard safeTeleportGuard;
    private nl.kmc.kmccore.platform.TeamEmblems teamEmblems;
    private nl.kmc.kmccore.platform.StoryManager storyManager;
    private nl.kmc.kmccore.presentation.camera.SplineRecorder splineRecorder;
    public nl.kmc.kmccore.platform.ClipMarkers getClipMarkers() { return clipMarkers; }
    public nl.kmc.kmccore.platform.LiveApiServer getLiveApi() { return liveApi; }
    public nl.kmc.kmccore.platform.SafeTeleportGuard getSafeTeleportGuard() { return safeTeleportGuard; }
    public nl.kmc.kmccore.platform.TeamEmblems getTeamEmblems() { return teamEmblems; }
    public nl.kmc.kmccore.presentation.camera.SplineRecorder getSplineRecorder() { return splineRecorder; }

    /** Lobby presenter that announces games, results and the champions. */
    private nl.kmc.kmccore.npc.PresenterManager presenter;
    public nl.kmc.kmccore.npc.PresenterManager getPresenter() { return presenter; }
    private nl.kmc.kmccore.presentation.PodiumManager podium;
    private nl.kmc.kmccore.checklist.Checklist checklist;
    public nl.kmc.kmccore.checklist.Checklist getChecklist() { return checklist; }
    public nl.kmc.kmccore.presentation.PodiumManager getPodium() { return podium; }
    private nl.kmc.kmccore.host.HostManager host;
    public nl.kmc.kmccore.host.HostManager getHost() { return host; }

    /** Live player ranking on NPCs (/kmcnpc rank ...). */
    private nl.kmc.kmccore.npc.RankNpcManager rankNpcManager;
    public nl.kmc.kmccore.npc.RankNpcManager getRankNpcManager() { return rankNpcManager; }

    /** Closes player chat while something is explained or celebrated. */
    private nl.kmc.kmccore.presentation.ChatGate chatGate;
    public nl.kmc.kmccore.presentation.ChatGate getChatGate() { return chatGate; }

    /** All-time track records and personal bests (Track Mastery). */
    private nl.kmc.kmccore.scoring.TrackRecords trackRecords;
    public nl.kmc.kmccore.scoring.TrackRecords getTrackRecords() { return trackRecords; }

    /** Event-director tools: presets, dry-run, emergency freeze. */
    private nl.kmc.kmccore.director.DirectorService director;
    public nl.kmc.kmccore.director.DirectorService getDirector() { return director; }

    /** Post-tournament "Fan Favorite" crowd vote. */
    private nl.kmc.kmccore.tournament.FanFavoriteManager fanFavoriteManager;
    public nl.kmc.kmccore.tournament.FanFavoriteManager getFanFavoriteManager() { return fanFavoriteManager; }

    /** Services that game plugins register themselves with (games, setup steps, validators). */
    private final nl.kmc.core.service.ServiceContainer services = new nl.kmc.core.service.ServiceContainer();
    public nl.kmc.core.service.ServiceContainer getServices() { return services; }

    /** Saves small data files in the background. */
    private nl.kmc.kmccore.util.AsyncFiles files;
    public nl.kmc.kmccore.util.AsyncFiles getFiles() { return files; }

    /** Plugins of earlier builds that are part of KMCCore now; loading them as well gives every class twice. */
    public java.util.List<String> outdatedPlugins() {
        return java.util.stream.Stream.of("KMCCoreV2", "kmc-stats", "KMCTournamentEngine")
                .filter(n -> getServer().getPluginManager().getPlugin(n) != null).toList();
    }

    @Override
    public void onLoad() {
        instance = this;
        files = new nl.kmc.kmccore.util.AsyncFiles(getLogger());
        services.register(nl.kmc.core.service.GameRegistryService.class, new nl.kmc.core.service.GameRegistryService());
        services.register(nl.kmc.core.setup.SetupService.class, new nl.kmc.core.setup.SetupService());
        services.register(nl.kmc.core.validation.ValidationManager.class, new nl.kmc.core.validation.ValidationManager());
        services.register(nl.kmc.core.service.PlayerDirectory.class, id -> java.util.Optional.ofNullable(
                nl.kmc.kmccore.api.V1KMCApi.toKMCPlayer(getPlayerDataManager().peek(id))));
    }

    @Override
    public void onEnable() {
        if (!outdatedPlugins().isEmpty())
            getLogger().severe("Remove the old jar(s) of " + String.join(", ", outdatedPlugins()) + " from the plugins folder and restart: "
                    + "they are part of KMCCore now, and games will not start properly while both are loaded.");
        saveDefaultConfig();
        pointsLedger = new nl.kmc.kmccore.scoring.PointsLedger(this);
        trackRecords = new nl.kmc.kmccore.scoring.TrackRecords(this);
        statsHub = new nl.kmc.kmccore.scoring.StatsHub(this);
        chatGate = new nl.kmc.kmccore.presentation.ChatGate(this);
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            pointsLedger.flush();
            trackRecords.flush();
            statsHub.flush();
        }, 600L, 600L);
        saveResource("messages.yml", false);
        saveResource("points.yml",   false);

        MessageUtil.init(this);

        // Enable modules in dependency order
        (coreModule       = new CoreModule(this)).enable();
        (infraModule      = new InfraModule(this)).enable();

        // Register the single, V1-backed game API. All game plugins write through
        // this (api.points()/games()...), so games and the lobby share ONE store.
        try {
            nl.kmc.core.api.KMCApiProvider.set(new nl.kmc.kmccore.api.V1KMCApi(this));
            getLogger().info("[KMCCore] Registered V1-backed KMCApi (single source of truth).");
        } catch (IllegalStateException e) {
            getLogger().warning("[KMCCore] KMCApi already registered — another plugin set it first: " + e.getMessage());
        }

        (megapatchModule  = new MegapatchModule(this)).enable();
        (engagementModule = new EngagementModule(this)).enable();
        (simulationModule = new SimulationModule(this)).enable();

        // Per-player language (needs the preferences manager from MegapatchModule).
        languageManager = new nl.kmc.kmccore.lang.LanguageManager(this);
        tournamentDataStore = new nl.kmc.kmccore.tournament.TournamentDataStore(this);
        fanFavoriteManager = new nl.kmc.kmccore.tournament.FanFavoriteManager(this);
        director = new nl.kmc.kmccore.director.DirectorService(this);
        rankNpcManager = new nl.kmc.kmccore.npc.RankNpcManager(this);
        presenter = new nl.kmc.kmccore.npc.PresenterManager(this);
        var vanillaAdv = new nl.kmc.kmccore.achievements.VanillaAdvancements(this);
        getServer().getPluginManager().registerEvents(vanillaAdv, this);
        getServer().getScheduler().runTask(this, () -> { if (getConfig().getBoolean("achievements.hide-vanilla-tabs", true)) vanillaAdv.hideNow(); });
        getServer().getScheduler().runTaskLater(this, () -> {
            vanillaAdv.writeSnippet();
            if (getConfig().getBoolean("achievements.hide-vanilla-tabs", true)) {
                String msg = vanillaAdv.applyToSpigot();
                if (msg != null) getLogger().info("[Achievements] " + msg);
            }
        }, 100L);
        podium = new nl.kmc.kmccore.presentation.PodiumManager(this);
        playerStyles = new nl.kmc.kmccore.style.PlayerStyles(this);
        teamLogos = new nl.kmc.kmccore.style.TeamLogos(this);
        show = new nl.kmc.kmccore.show.Show(this);
        checklist = new nl.kmc.kmccore.checklist.Checklist(new java.io.File(getDataFolder(), "checklist.yml"));
        host = new nl.kmc.kmccore.host.HostManager(this);
        getServer().getPluginManager().registerEvents(host, this);   // registered once; gated by the host state
        camService = new nl.kmc.kmccore.presentation.CamService(this);
        ggManager = new nl.kmc.kmccore.presentation.GgManager(this);
        clipMarkers = new nl.kmc.kmccore.platform.ClipMarkers(this);
        safeTeleportGuard = new nl.kmc.kmccore.platform.SafeTeleportGuard(this);
        teamEmblems = new nl.kmc.kmccore.platform.TeamEmblems(this);
        storyManager = new nl.kmc.kmccore.platform.StoryManager(this);
        splineRecorder = new nl.kmc.kmccore.presentation.camera.SplineRecorder(this);
        liveApi = new nl.kmc.kmccore.platform.LiveApiServer(this);
        musicManager = new nl.kmc.kmccore.music.MusicManager(this);
        lobbyParkour = new nl.kmc.kmccore.lobby.LobbyParkour(this);
        getServer().getPluginManager().registerEvents(lobbyParkour, this);
        killFeed = new nl.kmc.kmccore.presentation.KillFeed(this);
        var platformPm = getServer().getPluginManager();
        platformPm.registerEvents(clipMarkers, this);
        platformPm.registerEvents(safeTeleportGuard, this);
        platformPm.registerEvents(storyManager, this);
        platformPm.registerEvents(new nl.kmc.kmccore.presentation.closing.SecretGate(this), this);
        platformPm.registerEvents(new nl.kmc.kmccore.platform.SpectatorAutoHook(this), this);
        platformPm.registerEvents(new nl.kmc.kmccore.platform.GhostListener(this), this);
        platformPm.registerEvents(new nl.kmc.kmccore.platform.RecipeToastListener(this), this);
        arenas = new nl.kmc.kmccore.arena.ArenaService(this);
        arenas.start();
        arenas.bind(new nl.kmc.kmccore.arena.LobbyBinding(this));
        platformPm.registerEvents(new nl.kmc.kmccore.platform.LobbyAntiGriefListener(this), this);
        liveApi.start();
        // The MCC tab layout shows the live points of the running game, so it keeps moving.
        getServer().getScheduler().runTaskTimer(this, () -> {
            try { getTabListManager().refreshLive(); } catch (Throwable ignored) { }
        }, 100L, 40L);

        registerCommands();
        registerListeners();

        // Start background tasks after all managers are fully wired
        megapatchModule.startBackgroundTasks();
        engagementModule.startBackgroundTasks();

        // Welcome broadcast fires once when /kmctournament start runs
        WelcomeBroadcaster welcome = new WelcomeBroadcaster(this);
        getApi().onTournamentStart(welcome::broadcast);

        // Reset per-tournament presentation tallies (MVP + momentum) at start,
        // then reveal the historical power rankings.
        getApi().onTournamentStart(() -> {
            tournamentDataStore.resetTournamentMvp();
            tournamentDataStore.resetMomentum();
        });

        lobbyMvpCrown = new nl.kmc.kmccore.lobby.LobbyMvpCrown(this);
        lobbyMvpCrown.start();

        island = new nl.kmc.kmccore.island.Island(this);
        livingLobby = new nl.kmc.kmccore.lobby.living.LivingLobby(this);
        lobbyLab = new nl.kmc.kmccore.lobby.living.LobbyLab(this);
        getApi().onTournamentStart(livingLobby::onTournamentStart);
        getApi().onTournamentStart(playerStyles::forget);

        // Per-game camera setup: "/<game> cam" (see GameApiPlugin) opens this menu; the wand adds waypoints.
        getServer().getPluginManager().registerEvents(new nl.kmc.kmccore.listeners.CameraWandListener(this), this);
        getServer().getPluginManager().registerEvents(new nl.kmc.kmccore.listeners.FireworkSafetyListener(), this);

        getLogger().info("KMCCore v" + getDescription().getVersion() + " enabled!");
    }

    private nl.kmc.kmccore.lobby.LobbyMvpCrown lobbyMvpCrown;
    private nl.kmc.kmccore.island.Island island;
    private nl.kmc.kmccore.lobby.living.LivingLobby livingLobby;
    private nl.kmc.kmccore.lobby.living.LobbyLab lobbyLab;

    /** The KMC island: the scene of the opening and the test lobby. */
    public nl.kmc.kmccore.island.Island getIsland() { return island; }
    /** The camps, flags, monuments and the clock in the lobby. */
    public nl.kmc.kmccore.lobby.living.LivingLobby getLivingLobby() { return livingLobby; }
    /** /kmctest lobby. */
    public nl.kmc.kmccore.lobby.living.LobbyLab getLobbyLab() { return lobbyLab; }

    private nl.kmc.kmccore.presentation.CeremonyFireworks ceremonyFireworks;

    /** Configurable opening-ceremony fireworks (/kmcopeningsceremony). */
    public nl.kmc.kmccore.presentation.CeremonyFireworks getCeremonyFireworks() {
        if (ceremonyFireworks == null) ceremonyFireworks = new nl.kmc.kmccore.presentation.CeremonyFireworks(this);
        return ceremonyFireworks;
    }

    /** Opens the camera setup menu of one game ({@code /<game> cam}). */
    public void openGameCamera(org.bukkit.entity.Player admin, String gameId, String gameName) {
        nl.kmc.kmccore.lang.Texts.as(admin, () -> new nl.kmc.kmccore.gui.GameCameraGui(this, gameId, gameName, admin).open(admin));
    }

    private AutomationManager automationManagerSafe() { try { return getAutomationManager(); } catch (RuntimeException e) { return null; } }

    @Override
    public void onDisable() {
        if (automationManagerSafe() != null) automationManagerSafe().stopOpening();
        if (show != null) show.clear();
        if (teamLogos != null) teamLogos.stop();
        if (livingLobby != null) livingLobby.stop();
        if (island != null) island.release();
        if (lobbyMvpCrown != null) lobbyMvpCrown.stop();
        if (rankNpcManager != null) rankNpcManager.shutdown();
        if (liveApi != null) liveApi.stop();
        if (arenas != null) arenas.shutdown();
        if (splineRecorder != null) splineRecorder.shutdown();
        if (host != null) host.shutdown();
        if (presenter != null) presenter.shutdown();
        if (pointsLedger != null) pointsLedger.flush();
        if (trackRecords != null) trackRecords.flush();
        if (statsHub != null) statsHub.flush();
        // Release the shared API slot we own.
        try { nl.kmc.core.api.KMCApiProvider.clear(); } catch (Exception ignored) {}
        // Disable in reverse dependency order
        if (simulationModule  != null) simulationModule.disable();
        if (engagementModule  != null) engagementModule.disable();
        if (megapatchModule   != null) megapatchModule.disable();
        if (infraModule       != null) infraModule.disable();
        if (coreModule        != null) coreModule.disable();
        files.close();
        getLogger().info("KMCCore disabled.");
    }

    // ====================================================================
    // Commands
    // ====================================================================

    private void registerCommands() {
        setCmd("kmcteam",        new TeamCommand(this));
        setCmd("kmcregister",    new nl.kmc.kmccore.commands.RegisterCommand(this));
        setCmd("kmcstats",       new StatsCommand(this));
        var tournamentCommand = new TournamentCommand(this);
        var automationCommand = new AutomationCommand(this);
        setCmd("kmctournament",  tournamentCommand);
        setCmd("kmcgame",        new GameCommand(this));
        setCmd("kmclb",          new LeaderboardCommand(this));
        setCmd("kmcnpc",         new NPCCommand(this));
        var hostCommand = new nl.kmc.kmccore.host.HostCommand(this);
        setCmd("kmchost",        hostCommand);
        setCmd("kmcpodium",      new nl.kmc.kmccore.commands.PodiumCommand(this));
        setCmd("kmcchecklist",   new nl.kmc.kmccore.commands.ChecklistCommand(this));
        setCmd("kmctestlist",    new nl.kmc.kmccore.commands.TestListCommand(this));
        setCmd("kmcbalance",     new nl.kmc.kmccore.commands.BalanceCommand(this));
        setCmd("kmcmusic",       new nl.kmc.kmccore.commands.MusicCommand(this));
        setCmd("kmcparkour",     new nl.kmc.kmccore.commands.LobbyParkourCommand(this));
        setCmd("kmc",            new nl.kmc.kmccore.commands.KmcCommand(hostCommand, automationCommand, tournamentCommand));
        setCmd("kmcround",       new RoundCommand(this));
        setCmd("kmcpoints",      new PointsCommand(this));
        setCmd("tc",             new TeamChatCommand(this));
        setCmd("kmcvote",        new VoteCommand(this));
        setCmd("kmcauto",        automationCommand);
        setCmd("pause",          new nl.kmc.kmccore.commands.DirectorCommands.PauseCommand(this));
        setCmd("resume",         new nl.kmc.kmccore.commands.DirectorCommands.ResumeCommand(this));
        setCmd("kmcdirector",    new nl.kmc.kmccore.commands.DirectorCommands.DirectorCommand(this));
        setCmd("gg",             new nl.kmc.kmccore.commands.HistoryCommands.GgCommand(this));
        var platformCmd = new nl.kmc.kmccore.platform.PlatformCommands(this);
        for (String c : new String[] {"kmcaudit", "kmchud", "kmcemblem", "teamprofile", "kmcspec"})
            setCmd(c, platformCmd);
        setCmd("kmcseason",      new nl.kmc.kmccore.commands.HistoryCommands.SeasonCommand(this));
        setCmd("kmctrack",       new nl.kmc.kmccore.commands.HistoryCommands.TrackCommand(this));
        setCmd("kmcfeedback",    new nl.kmc.kmccore.commands.FeedbackCommand(this));
        setCmd("kmcarena",       new ArenaCommand(this));
        setCmd("kmclobby",       new LobbyCommand(this));
        setCmd("kmcrandomteams", new RandomTeamsCommand(this));
        setCmd("kmchof",         new nl.kmc.kmccore.commands.HofCommand(this));

        setCmd("kmcprefs",    new AdminCommands.PreferencesCommand(this));
        setCmd("kmchealth",   new AdminCommands.HealthCommand(this));
        setCmd("kmcready",    new AdminCommands.ReadyCommand(this));
        setCmd("kmcmap",      new AdminCommands.MapCommand(this));
        setCmd("kmclobbynpc", new AdminCommands.LobbyNPCCommand(this));

        setCmd("event",              new EventCommand(this));
        setCmd("kmcachievements",    new AchievementCommand());
        setCmd("kmcceremonies",      new CeremoniesCommand(this));
        setCmd("kmccamera",          new CameraCommand(this));
        setCmd("kmcopeningsceremony", new nl.kmc.kmccore.commands.OpeningCeremonyCommand(this));
        setCmd("kmcpresentation",    new PresentationCommand(this));
        var styleCommand = new nl.kmc.kmccore.commands.StyleCommand(this);
        setCmd("kmcstyle",           styleCommand);
        setCmd("kmctune",            styleCommand);
        setCmd("kmcsetup",           new SetupCommand(this));
        setCmd("tutorial",           new GuiCommands.TutorialCommand(this));
        setCmd("kmcprofile",         new GuiCommands.ProfileCommand(this));
        setCmd("kmcstandings",       new GuiCommands.StandingsCommand(this));
        setCmd("kmchelp",            new GuiCommands.HelpCommand(this));
        setCmd("kmcsettings",        new GuiCommands.SettingsCommand(this));
        setCmd("kmclanguage",        new GuiCommands.LanguageCommand(this));
        setCmd("kmcmedals",          new GuiCommands.MedalsCommand(this));
        var statsCommands = new nl.kmc.kmccore.commands.StatsCommands(this);
        predictions = new nl.kmc.kmccore.scoring.PredictionManager(this);
        if (getCommand("kmcpredict") != null) { getCommand("kmcpredict").setExecutor(predictions); getCommand("kmcpredict").setTabCompleter(predictions); }
        for (String c : new String[]{"kmcgamerank", "kmcmyrecords", "kmccompare", "kmcfriend", "kmcgoal", "kmcheatmap", "kmcexport"})
            setCmd(c, statsCommands);
        setCmd("kmcmvp",             new GuiCommands.MvpCommand(this));
        setCmd("kmcmomentum",        new GuiCommands.MomentumCommand(this));
        setCmd("kmcwinner",          new GuiCommands.WinnerCeremonyCommand(this));
        setCmd("kmcvalidate",        new ValidateCommand(this));
    }

    @SuppressWarnings("unchecked")
    private void setCmd(String name, Object executor) {
        var cmd = getCommand(name);
        if (cmd == null) {
            getLogger().warning("Command '" + name + "' not found in plugin.yml!");
            return;
        }
        var run = (org.bukkit.command.CommandExecutor) executor;
        cmd.setExecutor((sender, c, label, args) -> {                    // the menus it opens speak the language of the sender
            boolean[] ok = {true};
            nl.kmc.kmccore.lang.Texts.as(sender, () -> ok[0] = run.onCommand(sender, c, label, args));
            return ok[0];
        });
        cmd.setTabCompleter(nl.kmc.kmccore.commands.Completions.of(this, name, executor));
    }

    // ====================================================================
    // Listeners
    // ====================================================================

    private void registerListeners() {
        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerJoinQuitListener(this),  this);
        pm.registerEvents(new ChatListener(this),            this);
        pm.registerEvents(new PlayerKillListener(this),      this);
        pm.registerEvents(new LobbyProtectionListener(this), this);
        pm.registerEvents(new DeathListener(this),           this);
        pm.registerEvents(new GlobalPvPListener(this),       this);
        pm.registerEvents(new nl.kmc.kmccore.presentation.MomentCommentary(this), this);

        LobbyArmorListener lobbyArmor = new LobbyArmorListener(this);
        pm.registerEvents(lobbyArmor, this);
        lobbyArmor.applyToAllOnline();

        pm.registerEvents(engagementModule.getStatsGUI(),      this);
        pm.registerEvents(engagementModule.getHoFNpcManager(), this);
        pm.registerEvents(new GuiListener(), this);
        chatInput = new nl.kmc.kmccore.gui.ChatInput(this);
        pm.registerEvents(chatInput, this);
    }

    // ====================================================================
    // Static accessor
    // ====================================================================

    public static KMCCore getInstance() { return instance; }

    private nl.kmc.kmccore.arena.ArenaService arenas;

    /** The lobby (arena.lobby) is mirrored into the arena system whenever the config is saved, like a game's arena. */
    @Override
    public void saveConfig() {
        super.saveConfig();
        try { if (arenas != null) arenas.requestSync(nl.kmc.kmccore.arena.LobbyBinding.ID); } catch (Throwable ignored) { }
    }

    /** The central arena system: every game's arena, its void world, snapshots (see /kmcarena). */
    public nl.kmc.kmccore.arena.ArenaService getArenas() { return arenas; }

    // ====================================================================
    // Getters — delegate to modules (public API unchanged)
    // ====================================================================

    // Core
    public nl.kmc.kmccore.teams.Registrations getRegistrations() { return coreModule.getRegistrations(); }
    public DatabaseManager   getDatabaseManager()   { return coreModule.getDatabaseManager(); }
    public TeamManager       getTeamManager()       { return coreModule.getTeamManager(); }
    public PlayerDataManager getPlayerDataManager() { return coreModule.getPlayerDataManager(); }
    public PointsManager     getPointsManager()     { return coreModule.getPointsManager(); }
    public KMCApi            getApi()               { return coreModule.getApi(); }

    // Infra
    public TournamentManager getTournamentManager() { return infraModule.getTournamentManager(); }
    public GameManager       getGameManager()       { return infraModule.getGameManager(); }
    public SchematicManager  getSchematicManager()  { return infraModule.getSchematicManager(); }
    public CeremonyManager   getCeremonyManager()   { return infraModule.getCeremonyManager(); }
    public CinematicManager  getCinematicManager()  { return infraModule.getCinematicManager(); }
    public ArenaManager      getArenaManager()      { return infraModule.getArenaManager(); }
    public TabListManager    getTabListManager()    { return infraModule.getTabListManager(); }
    public ScoreboardManager getScoreboardManager() { return infraModule.getScoreboardManager(); }
    public NPCManager        getNpcManager()        { return infraModule.getNpcManager(); }
    public HallOfFameManager getHallOfFameManager() { return infraModule.getHallOfFameManager(); }
    public AutomationManager getAutomationManager() { return infraModule.getAutomationManager(); }

    // Megapatch
    public DiscordWebhook            getDiscordHook()        { return megapatchModule.getDiscordHook(); }
    public PlayerPreferencesManager  getPlayerPreferences()  { return megapatchModule.getPlayerPreferences(); }
    public MapRotationManager        getMapRotation()        { return megapatchModule.getMapRotation(); }
    public SpectatorManager          getSpectatorManager()   { return megapatchModule.getSpectatorManager(); }
    public LobbyNPCManager           getLobbyNPCManager()    { return megapatchModule.getLobbyNPCManager(); }
    public BossBarLeaderboardManager getBossBarLeaderboard() { return megapatchModule.getBossBarLeaderboard(); }
    public ReadyUpManager            getReadyUpManager()     { return megapatchModule.getReadyUpManager(); }
    public HealthMonitor             getHealthMonitor()      { return megapatchModule.getHealthMonitor(); }

    // Engagement
    /** Tells the achievements about something, when they are switched on. */
    public void achieve(java.util.function.Consumer<AchievementManager> what) {
        AchievementManager a = engagementModule == null ? null : engagementModule.getAchievementManager();
        if (a == null) return;
        try { what.accept(a); } catch (RuntimeException e) { getLogger().warning("[Achievements] " + e); }
    }
    public AchievementManager       getAchievementManager()       { return engagementModule.getAchievementManager(); }
    public TournamentHistoryManager getTournamentHistoryManager() { return engagementModule.getTournamentHistoryManager(); }
    public HoFNpcManager            getHoFNpcManager()            { return engagementModule.getHoFNpcManager(); }
    public StatsGUI                 getStatsGUI()                 { return engagementModule.getStatsGUI(); }
    public AchievementService       getAchievementServiceV2()     { return engagementModule.getAchievementServiceV2(); }

    // Simulation
    public SnapshotManager  getSnapshotManager()  { return simulationModule.getSnapshotManager(); }
    public SimulationEngine getSimulationEngine() { return simulationModule.getSimulationEngine(); }
}
