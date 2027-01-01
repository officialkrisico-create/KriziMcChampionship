package nl.kmc.kmccore.module;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.achievements.AchievementManager;
import nl.kmc.kmccore.gui.StatsGUI;
import nl.kmc.kmccore.history.TournamentHistoryManager;
import nl.kmc.kmccore.hof.HoFNpcManager;
import nl.kmc.stats.service.AchievementService;

/**
 * Phase 2 engagement layer: achievements, history, Hall of Fame NPC, and
 * the per-player stats GUI.
 *
 * <p>Handles the V1/V2 achievement system selector. Depends on {@link CoreModule} and
 * {@link InfraModule} being enabled first.
 */
public class EngagementModule implements PluginModule {

    private final KMCCore plugin;

    /** V1 achievement system — only created when {@code achievement-system=v1}. */
    private AchievementManager       achievementManager;
    private TournamentHistoryManager tournamentHistoryManager;
    private HoFNpcManager            hoFNpcManager;
    private StatsGUI                 statsGUI;
    /** V2 achievement service — only wired when {@code achievement-system=v2}. */
    private AchievementService       achievementServiceV2;

    public EngagementModule(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public void enable() {
        boolean useV2 = "v2".equalsIgnoreCase(
                plugin.getConfig().getString("settings.achievement-system", "v1"));

        if (!useV2) {
            achievementManager = new AchievementManager(plugin);
            plugin.getServer().getPluginManager().registerEvents(achievementManager, plugin);
            plugin.getLogger().info("[KMCCore] Achievements: " + nl.kmc.kmccore.achievements.AchievementRegistry.count() + ".");
            // The advancement tab (L) works for V1 as well; registered a tick later, when the server is ready.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                try { achievementManager.enableAdvancements(); }
                catch (Throwable t) { plugin.getLogger().warning("[KMCCore] Advancement tab unavailable: " + t); }
            });
        } else {
            plugin.getLogger().info("[KMCCore] Achievement system: V2 — V1 AchievementManager skipped.");
        }

        tournamentHistoryManager = new TournamentHistoryManager(plugin);
        statsGUI                 = new StatsGUI(plugin);
        hoFNpcManager            = new HoFNpcManager(plugin);

        if (useV2) {
            achievementServiceV2 = new AchievementService(plugin, plugin.getDatabaseManager().achievementStore(),
                    () -> plugin.getTournamentManager().getEventNumber());
            achievementServiceV2.setAfterPodium(nl.kmc.kmccore.tournament.EventEndSequence::afterPodium);
            plugin.getServer().getPluginManager().registerEvents(achievementServiceV2, plugin);
            plugin.getLogger().info("[KMCCore] Achievement V2 service enabled — "
                    + achievementServiceV2.getAll().size() + " definition(s) loaded.");
        }
    }

    /** Starts background tasks that require all managers to be fully wired. */
    public void startBackgroundTasks() {
        hoFNpcManager.start();
    }

    @Override
    public void disable() {
        if (hoFNpcManager != null) hoFNpcManager.stop();
        // achievementManager, statsGUI, tournamentHistoryManager: no shutdown needed
    }

    public AchievementManager       getAchievementManager()       { return achievementManager; }
    public TournamentHistoryManager getTournamentHistoryManager() { return tournamentHistoryManager; }
    public HoFNpcManager            getHoFNpcManager()            { return hoFNpcManager; }
    public StatsGUI                 getStatsGUI()                 { return statsGUI; }
    public AchievementService       getAchievementServiceV2()     { return achievementServiceV2; }
}
