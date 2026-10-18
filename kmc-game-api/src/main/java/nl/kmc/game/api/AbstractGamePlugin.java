package nl.kmc.game.api;

import nl.kmc.core.KMCConstants;
import nl.kmc.core.KMCCorePlugin;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.event.GameStartEvent;
import nl.kmc.core.service.GameRegistryService;
import nl.kmc.core.service.PlayerService;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Base class for all KMC game plugins.
 *
 * <p>Eliminates the 60-line V2 tournament bootstrap block that was
 * copy-pasted into every game plugin. Subclasses only declare their
 * game metadata and wire up their game-specific managers/commands/listeners
 * inside {@link #onGameEnable()} and {@link #onGameDisable()}.
 *
 * <h2>Minimal subclass</h2>
 * <pre>{@code
 * public final class SkyWarsPlugin extends AbstractGamePlugin {
 *
 *     public static final String GAME_ID = "team_skywars";
 *
 *     private ArenaManager       arenaManager;
 *     private SkyWarsGameManagerV2 gameManagerV2;
 *
 *     @Override protected String  gameId()      { return GAME_ID; }
 *     @Override protected String  displayName() { return "Team SkyWars"; }
 *     @Override protected Material icon()       { return Material.ENDER_CHEST; }
 *     @Override protected int     minPlayers()  { return 4; }
 *     @Override protected String  description() { return "PvP on floating islands."; }
 *     @Override protected String  objective()   { return "Last team standing wins."; }
 *     @Override protected List<String> scoringLines() {
 *         return List.of("+50 pts — Kill", "+500 pts — 1st Place", "+5 pts — Survival bonus");
 *     }
 *
 *     @Override
 *     protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
 *         arenaManager = new ArenaManager(this);
 *         gameManagerV2 = new SkyWarsGameManagerV2(this, reg, stats);
 *         return gameManagerV2;
 *     }
 *
 *     @Override
 *     protected void onGameEnable() {
 *         // register commands, listeners, etc.
 *     }
 *
 *     @Override
 *     protected void onGameDisable() {
 *         if (gameManagerV2 != null && gameManagerV2.isRunning()) gameManagerV2.end();
 *     }
 * }
 * }</pre>
 */
public abstract class AbstractGamePlugin extends JavaPlugin {

    /** The V1 KMCCore plugin, always available. */
    protected KMCCore kmcCore;

    /** The V2 game manager, or {@code null} when only the V1 path is active. */
    protected BaseGameManager gameManagerV2;

    // ── Abstract metadata ─────────────────────────────────────────────────────

    /** Unique machine-readable identifier for this game (e.g. {@code "team_skywars"}). */
    protected abstract String gameId();

    /** Human-readable display name (e.g. {@code "Team SkyWars"}). */
    protected abstract String displayName();

    /** Item icon used in the voting GUI. */
    protected abstract Material icon();

    /** Minimum online players required to start. */
    protected abstract int minPlayers();

    /** One-sentence game description shown in the intro card. */
    protected abstract String description();

    /** One-sentence win objective shown in the intro card. */
    protected abstract String objective();

    /**
     * Scoring lines shown in the intro card (e.g. {@code "+50 pts — Kill"}).
     * Return an empty list to omit scoring info.
     */
    protected abstract List<String> scoringLines();

    /** Intro line for the individual end placement, read from the real KMC points table (points.yml). */
    protected final String placementLine() {
        try {
            var pm = kmcCore.getPointsManager();
            return "+" + pm.getBasePointsForPlacement(1) + " / +" + pm.getBasePointsForPlacement(2) + " / +"
                    + pm.getBasePointsForPlacement(3) + " ptn — 1e / 2e / 3e eindplaats";
        } catch (Throwable t) {
            return "Punten voor je eindplaats";
        }
    }

    /** Intro line for the team placement bonus (only for games that award it). */
    protected final String teamPlacementLine() {
        try {
            var pm = kmcCore.getPointsManager();
            return "+" + pm.getTeamPlacementBase(1) + " / +" + pm.getTeamPlacementBase(2) + " / +"
                    + pm.getTeamPlacementBase(3) + " ptn — team-bonus voor de 1e / 2e / 3e plek";
        } catch (Throwable t) {
            return "Team-bonus voor de beste teams";
        }
    }

    /**
     * Factory: create the V2 game manager for this plugin.
     * Called after {@code GameRegistration} is built and registered.
     * Subclasses may also initialise supporting managers (ArenaManager etc.)
     * inside this method since it runs in {@code onEnable()} order.
     *
     * @param stats the shared statistics service for this plugin
     * @param reg   the registered {@link GameRegistration}
     * @return the concrete {@link BaseGameManager} for this game
     */
    protected abstract BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg);

    /**
     * Called after V2 bootstrap (or V1 fallback) is complete.
     * Register game-specific commands, listeners, and managers here.
     */
    protected abstract void onGameEnable();

    /**
     * Called from {@link #onDisable()}. Clean up game-specific resources.
     * The base class does NOT call {@link BaseGameManager#end()} — subclasses
     * are responsible for stopping their own managers.
     */
    protected abstract void onGameDisable();

    // ── Optional hooks ────────────────────────────────────────────────────────

    /**
     * Called when the V1 automation engine selects this game.
     * Override to start the V1 game manager. Default is a no-op.
     *
     * @param gameId the game id chosen by the V1 automation engine
     */
    protected void onV1GameStart(String gameId) {}

    /**
     * The config sections (dotted paths allowed) that hold this game's arena: world, spawns, regions, checkpoints.
     * The central arena system (/kmcarena) mirrors them automatically whenever the game saves its config. The default
     * covers the usual names; override it when a game keeps its arena somewhere else.
     */
    protected java.util.List<String> arenaSections() { return nl.kmc.kmccore.arena.ArenaSpec.DEFAULT_SECTIONS; }

    /**
     * Override (together with {@link #buildTestArena}) to let {@code /kmctest} generate a small
     * throw-away arena for this game and configure the game to use it — so it can be tested
     * without building a map. Default: not supported.
     */
    protected boolean supportsTestArena() { return false; }

    /**
     * Builds a test arena around {@code origin} (use {@link TestArenaKit}) and points the game's
     * own arena configuration at it.
     *
     * @return where to teleport the admin to look at it, or {@code null}
     */
    protected org.bukkit.Location buildTestArena(org.bukkit.entity.Player admin, org.bukkit.Location origin)
            throws Exception {
        return null;
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public final void onEnable() {
        saveDefaultConfig();

        // KMCCore (V1) is required
        if (!(getServer().getPluginManager().getPlugin("KMCCore") instanceof KMCCore core)) {
            getLogger().severe("KMCCore not found — disabling " + getDescription().getName() + ".");
            setEnabled(false);
            return;
        }
        kmcCore = core;
        bindArena();

        // ── V2 tournament bootstrap ──────────────────────────────────────────
        KMCCorePlugin coreV2 = (KMCCorePlugin) getServer().getPluginManager()
                .getPlugin(KMCConstants.CORE_V2_PLUGIN_NAME);

        if (coreV2 != null) {
            PlayerService       playerService = coreV2.getContainer().get(PlayerService.class);
            GameRegistryService gameRegistry  = coreV2.getContainer().get(GameRegistryService.class);
            StatisticsService   statsService  = new StatisticsService(this, playerService);

            GameRegistration reg = GameRegistration.builder(gameId(), displayName())
                    .icon(icon())
                    .minPlayers(minPlayers())
                    .description(description())
                    .objective(objective())
                    .scoringLines(scoringLines())
                    .build();

            gameRegistry.register(reg);
            try { kmcCore.getGameManager().ensureRegistered(gameId(), displayName(), icon(), minPlayers()); }
            catch (Throwable t) { getLogger().warning("Could not add " + gameId() + " to the KMC rotation: " + t); }
            gameManagerV2 = createGameManagerV2(statsService, reg);

            // Build intro card
            GameIntroCard.Builder cardBuilder = GameIntroCard.builder(gameId(), displayName())
                    .objective(objective());
            for (String line : scoringLines()) cardBuilder.addScoringLine(line);
            GameIntroCardRegistry.register(cardBuilder.build());

            // Let /kmctest generate a throw-away arena for this game, if it knows how.
            if (supportsTestArena())
                TestArenaRegistry.register(gameId(), displayName(), (admin, origin) -> {
                    org.bukkit.Location view = buildTestArena(admin, origin);
                    // Tell right away whether the game accepts the arena, instead of failing at the first start.
                    try {
                        java.util.List<String> issues = gameManagerV2.getArenaIssues();
                        if (issues.isEmpty()) admin.sendMessage("§a✔ §7" + displayName() + " is klaar om te starten.");
                        else {
                            admin.sendMessage("§e⚠ §7" + displayName() + " is nog niet klaar:");
                            issues.forEach(i -> admin.sendMessage("§7  - §f" + i));
                        }
                    } catch (Throwable ignored) { }
                    return view;
                });

            // Listen for tournament engine start signal
            String id         = gameId();
            String pluginName = getDescription().getName();
            getServer().getPluginManager().registerEvents(new Listener() {
                @EventHandler
                public void onGameStart(GameStartEvent event) {
                    if (!id.equals(event.getGame().getId())) return;
                    getLogger().info("[" + pluginName + "] Tournament start signal — resetting arena then launching.");
                    Bukkit.getScheduler().runTaskLater(AbstractGamePlugin.this, () -> {
                        // Restore the arena (async: chunks preloaded, schematic read off-thread; no-op if
                        // not configured), then start the game 1 second later so world changes settle.
                        // The arena's world must be loaded (and blocks restored when set to) before anything else.
                        kmcCore.getArenas().prepareForStart(id, early -> {
                            for (String problem : early) getLogger().warning("[" + pluginName + "] arena: " + problem);
                            resetArenaThen(() -> Bukkit.getScheduler().runTaskLater(AbstractGamePlugin.this, () -> {
                            if (!gameManagerV2.start()) {
                                java.util.List<String> issues = new java.util.ArrayList<>(gameManagerV2.getArenaIssues());
                                for (String problem : early) if (!issues.contains(problem)) issues.add(problem);
                                getLogger().warning("[" + pluginName + "] V2 start() rejected — arena not ready:");
                                issues.forEach(i -> getLogger().warning("  - " + i));
                                // Tell online admins in chat so they don't have to read console.
                                for (org.bukkit.entity.Player op : Bukkit.getOnlinePlayers()) {
                                    if (!op.isOp() && !op.hasPermission("kmc.admin")) continue;
                                    op.sendMessage("§c[" + pluginName + "] Arena niet klaar:");
                                    if (issues.isEmpty()) op.sendMessage("§7  (geen details — check de arena setup)");
                                    issues.forEach(i -> op.sendMessage("§7  - §f" + i));
                                }
                            }
                        }, 20L));
                        });
                    }, 20L);
                }
            }, this);

            // Register this game in the unified Setup Dashboard.
            nl.kmc.core.setup.SetupService setupService =
                    coreV2.getContainer().get(nl.kmc.core.setup.SetupService.class);
            if (setupService != null) setupService.register(buildGameSetup());

            getLogger().info("[" + pluginName + "] V2 tournament integration enabled.");

        } else {
            // V1 fallback — delegate to subclass
            String id = gameId();
            kmcCore.getApi().onGameStart(gameId -> {
                if (!id.equals(gameId)) return;
                onV1GameStart(gameId);
            });
        }

        onGameEnable();
        getLogger().info(getDescription().getName() + " enabled!");
    }

    @Override
    public final void onDisable() {
        onGameDisable();
    }

    /** Makes the central arena system aware of this game; its existing arena is picked up without any setup. */
    private void bindArena() {
        try {
            kmcCore.getArenas().bind(new nl.kmc.kmccore.arena.ArenaGameBinding() {
                @Override public String gameId() { return AbstractGamePlugin.this.gameId(); }
                @Override public String displayName() { return AbstractGamePlugin.this.displayName(); }
                @Override public org.bukkit.plugin.java.JavaPlugin plugin() { return AbstractGamePlugin.this; }
                @Override public java.util.List<String> arenaSections() { return AbstractGamePlugin.this.arenaSections(); }
                @Override public java.util.List<String> issues() {
                    return gameManagerV2 == null ? java.util.List.of() : gameManagerV2.getArenaIssues();
                }
                @Override public boolean supportsTestArena() { return AbstractGamePlugin.this.supportsTestArena(); }
            });
        } catch (Throwable t) {
            getLogger().warning("Could not register with the arena system: " + t);
        }
    }

    /** Every save of the game's config (its setup commands all end in one) is mirrored into the central arena system. */
    @Override
    public void saveConfig() {
        super.saveConfig();
        try { if (kmcCore != null && kmcCore.getArenas() != null) kmcCore.getArenas().requestSync(gameId()); }
        catch (Throwable ignored) { }
    }

    /** Returns the V1 KMCCore plugin instance. */
    public KMCCore getKmcCore() { return kmcCore; }

    /**
     * Resets the arena by pasting {@code <gameId>mapschematic.schem} from
     * {@code plugins/KMCCore/schematics/} at the origin configured with
     * {@code /kmcgame setorigin <gameId>}.
     *
     * <p>Silently skips if WorldEdit is absent, the schematic file is missing,
     * or no origin has been set. Call this before each game start so the arena
     * is always in its original state, regardless of what players did last round.
     *
     * @return {@code true} if the paste succeeded or was skipped, {@code false} on error
     */
    protected boolean resetArena() {
        var sm = kmcCore.getSchematicManager();
        if (!sm.isWorldEditAvailable()) return true;
        String schematicName = gameId() + "mapschematic.schem";
        org.bukkit.Location origin = sm.getOriginForGame(gameId());
        if (origin == null) {
            getLogger().fine("[" + gameId() + "] No arena origin set — skipping schematic reset.");
            return true;
        }
        getLogger().info("[" + gameId() + "] Resetting arena: " + schematicName);
        return sm.resetArena(schematicName, origin);
    }

    /**
     * Like {@link #resetArena()} but without the main-thread stall: the schematic is read asynchronously and
     * the arena's chunks are preloaded first. {@code next} runs on the main thread when the paste is done (or
     * straight away when there is nothing to paste).
     */
    protected void resetArenaThen(Runnable next) {
        try {
            var sm = kmcCore.getSchematicManager();
            org.bukkit.Location origin = sm.getOriginForGame(gameId());
            if (!sm.isWorldEditAvailable() || origin == null) { next.run(); return; }
            String schematicName = gameId() + "mapschematic.schem";
            getLogger().info("[" + gameId() + "] Resetting arena (async): " + schematicName);
            sm.pasteSchematicAsync(schematicName, origin, ok -> next.run());
        } catch (Throwable t) {
            getLogger().warning("[" + gameId() + "] Async arena reset failed, continuing: " + t);
            next.run();
        }
    }


    // ── Setup Dashboard integration ───────────────────────────────────────────

    /**
     * Game-specific setup steps (spawns, powerup spots, jump pads, etc.) shown in
     * the Setup Dashboard. Override to add clickable actions; the base class
     * already contributes the shared arena-origin / schematic / readiness steps.
     *
     * @param viewer the admin viewing the dashboard
     */
    protected java.util.List<nl.kmc.core.setup.SetupStep> extraSetupSteps(org.bukkit.entity.Player viewer) {
        return java.util.List.of();
    }

    /** Builds the {@link nl.kmc.core.setup.GameSetup} registered for this game. */
    private nl.kmc.core.setup.GameSetup buildGameSetup() {
        final String id = gameId();
        final String name = displayName();
        final Material ic = icon();
        return new nl.kmc.core.setup.GameSetup() {
            @Override public String   gameId()      { return id; }
            @Override public String   displayName() { return name; }
            @Override public Material  icon()        { return ic; }
            @Override public boolean  isReady() {
                return gameManagerV2 != null && gameManagerV2.getArenaIssues().isEmpty();
            }
            @Override public java.util.List<String> issues() {
                return gameManagerV2 != null ? gameManagerV2.getArenaIssues() : java.util.List.of();
            }
            @Override public java.util.List<nl.kmc.core.setup.SetupStep> steps(org.bukkit.entity.Player viewer) {
                java.util.List<nl.kmc.core.setup.SetupStep> out = new java.util.ArrayList<>();

                // Shared: arena schematic origin (used to auto-reset arenas between rounds).
                nl.kmc.kmccore.managers.SchematicManager sm = kmcCore.getSchematicManager();
                boolean originSet = sm.getOriginForGame(id) != null;
                out.add(nl.kmc.core.setup.SetupStep.action(
                        "Arena origin", originSet ? "✓ ingesteld" : "niet ingesteld", originSet,
                        Material.LODESTONE,
                        p -> { sm.setOriginForGame(id, p.getLocation());
                               p.sendMessage("§a[Setup] Arena origin gezet op jouw locatie."); },
                        "Klik: zet de schematic-origin op jouw locatie"));

                String schemName = id + "mapschematic.schem";
                boolean schemPresent = new java.io.File(sm.getSchematicFolder(), schemName).exists();
                out.add(nl.kmc.core.setup.SetupStep.info(
                        "Schematic", schemPresent ? "✓ " + schemName : "ontbreekt (" + schemName + ")",
                        schemPresent, Material.STRUCTURE_BLOCK));

                // Game-specific actions provided by the subclass.
                out.addAll(extraSetupSteps(viewer));

                // Any remaining validation problems, surfaced as red display rows.
                if (gameManagerV2 != null) {
                    for (String issue : gameManagerV2.getArenaIssues()) {
                        out.add(nl.kmc.core.setup.SetupStep.info("Probleem", issue, false, Material.BARRIER));
                    }
                }
                return out;
            }
        };
    }
}
