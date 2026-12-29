package nl.kmc.adventure;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.service.GameRegistryService;
import nl.kmc.core.service.PlayerDirectory;
import nl.kmc.core.event.GameStartEvent;
import nl.kmc.game.api.GameIntroCard;
import nl.kmc.game.api.GameIntroCardRegistry;
import nl.kmc.adventure.commands.AdventureCommand;
import nl.kmc.adventure.listeners.BlockStepListener;
import nl.kmc.adventure.listeners.LineCrossListener;
import nl.kmc.adventure.listeners.OutOfBoundsListener;
import nl.kmc.adventure.listeners.PlayerJoinQuitListener;
import nl.kmc.adventure.managers.AdventureEscapeGameManagerV2;
import nl.kmc.adventure.managers.ArenaManager;
import nl.kmc.adventure.managers.CheckpointManager;
import nl.kmc.adventure.managers.EffectBlockManager;
import nl.kmc.adventure.managers.RaceManager;
import nl.kmc.adventure.managers.TrialKeyManager;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class AdventureEscapePlugin extends JavaPlugin {

    private static AdventureEscapePlugin instance;
    public static final String GAME_ID = "adventure_escape";

    private KMCCore                    kmcCore;
    private ArenaManager               arenaManager;
    private EffectBlockManager         effectBlockManager;
    private CheckpointManager          checkpointManager;
    private RaceManager                raceManager;
    private TrialKeyManager            trialKeyManager;
    private OutOfBoundsListener        oobListener;
    private BlockStepListener          blockStepListener;
    private LineCrossListener          lineCrossListener;
    private AdventureEscapeGameManagerV2 gameManagerV2;

    /** The central arena system (/kmcarena) mirrors this game's arena like it does for every other game. */
    private void bindArena() {
        try {
            kmcCore.getArenas().bind(new nl.kmc.kmccore.arena.ArenaGameBinding() {
                @Override public String gameId() { return GAME_ID; }
                @Override public String displayName() { return "Adventure Escape"; }
                @Override public org.bukkit.plugin.java.JavaPlugin plugin() { return AdventureEscapePlugin.this; }
                @Override public java.util.List<String> issues() { return gameManagerV2 == null ? java.util.List.of() : gameManagerV2.getArenaIssues(); }
                @Override public boolean supportsTestArena() { return true; }
            });
        } catch (Throwable t) { getLogger().warning("Could not register with the arena system: " + t); }
    }

    @Override
    public void saveConfig() {
        super.saveConfig();
        try { if (kmcCore != null && kmcCore.getArenas() != null) kmcCore.getArenas().requestSync(GAME_ID); } catch (Throwable ignored) { }
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        if (!(getServer().getPluginManager().getPlugin("KMCCore") instanceof KMCCore core) || !core.isEnabled()) {
            getLogger().severe("KMCCore not found or not enabled! Disabling Adventure Escape.");
            setEnabled(false);
            return;
        }
        kmcCore = core;
        bindArena();

        arenaManager       = new ArenaManager(this);
        effectBlockManager = new EffectBlockManager(this);
        checkpointManager  = new CheckpointManager(this);
        raceManager        = new RaceManager(this);
        trialKeyManager    = new TrialKeyManager(this);
        oobListener        = new OutOfBoundsListener(this);

        // ── Tournament bootstrap ─────────────────────────────────────────────
        PlayerDirectory     players       = core.getServices().get(PlayerDirectory.class);
        GameRegistryService gameRegistry  = core.getServices().get(GameRegistryService.class);
        StatisticsService   statsService  = new StatisticsService(this, players);

        GameRegistration reg = GameRegistration.builder(GAME_ID, "Adventure Escape")
                .icon(Material.MAP)
                .minPlayers(2)
                .description("Drie rondes over een circuit vol pads, vleugels en water: wie is er het eerst?")
                .objective("Voltooi als eerste alle ronden — of kom het verst als de tijd om is.")
                .build();

        gameRegistry.register(reg);
        gameManagerV2 = new AdventureEscapeGameManagerV2(this, reg, statsService);

        // Register in the unified Setup Dashboard / Event Validation System.
        core.getServices().get(nl.kmc.core.setup.SetupService.class).register(buildSetup());

        GameIntroCardRegistry.register(GameIntroCard.builder(GAME_ID, "Adventure Escape")
                .objective("Voltooi als eerste alle ronden om te winnen")
                .addScoringLine("+50 ptn — Ronde voltooid")
                .addScoringLine("+150 ptn — Race voltooid")
                .addScoringLine("+500 ptn — 1e plaats")
                .build());

        nl.kmc.game.api.TestArenaRegistry.register(GAME_ID, "Adventure Escape", this::buildTestArena);

        getServer().getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onGameStart(GameStartEvent event) {
                if (!GAME_ID.equals(event.getGame().getId())) return;
                Bukkit.getScheduler().runTaskLater(AdventureEscapePlugin.this, () -> {
                    if (!gameManagerV2.start())
                        getLogger().warning("[Adventure] V2 start() failed — arena not ready.");
                }, 40L);
            }
        }, this);

        var cmd = new AdventureCommand(this);
        getCommand("adventure").setExecutor(cmd); getCommand("adventure").setTabCompleter(cmd);
        getCommand("ae").setExecutor(cmd);        getCommand("ae").setTabCompleter(cmd);

        blockStepListener = new BlockStepListener(this);
        lineCrossListener = new LineCrossListener(this);
        getServer().getPluginManager().registerEvents(blockStepListener, this);
        getServer().getPluginManager().registerEvents(lineCrossListener, this);
        getServer().getPluginManager().registerEvents(new PlayerJoinQuitListener(this), this);
        getServer().getPluginManager().registerEvents(trialKeyManager,                 this);

        oobListener.start();
        getLogger().info("Adventure Escape enabled!");
    }

    /** /kmctest: the KMC circuit, see {@link nl.kmc.adventure.managers.AceTrack}. */
    private org.bukkit.Location buildTestArena(org.bukkit.entity.Player admin, org.bukkit.Location origin) {
        if (getConfig().get("effect-blocks.gray_trident") == null || effectBlockManager.getForMaterial(Material.GRAY_GLAZED_TERRACOTTA) == null) {
            getConfig().set("effect-blocks.gray_trident.material", "GRAY_GLAZED_TERRACOTTA");         // a config from before the canal existed
            getConfig().set("effect-blocks.gray_trident.duration", 15);
            getConfig().set("effect-blocks.gray_trident.equipment", java.util.List.of("trident"));
            getConfig().set("effect-blocks.gray_trident.message", "&3🔱 &lDRIETAND! &7(gebruik hem in het water)");
            getConfig().set("effect-blocks.gray_trident.sound", "ITEM_TRIDENT_RETURN");
            saveConfig();
            effectBlockManager.load();
        }
        return new nl.kmc.adventure.managers.AceTrack(this, nl.kmc.game.api.TestArenaKit.anchor(origin)).build();
    }

    @Override
    public void onDisable() {
        if (gameManagerV2 != null && gameManagerV2.isRunning()) gameManagerV2.end();
        if (oobListener    != null) oobListener.stop();
    }

    public static AdventureEscapePlugin getInstance()             { return instance; }
    public KMCCore                      getKmcCore()              { return kmcCore; }
    public ArenaManager                 getArenaManager()         { return arenaManager; }
    public EffectBlockManager           getEffectBlockManager()   { return effectBlockManager; }
    public CheckpointManager            getCheckpointManager()    { return checkpointManager; }
    public RaceManager                  getRaceManager()          { return raceManager; }
    public TrialKeyManager              getTrialKeyManager()      { return trialKeyManager; }
    public AdventureEscapeGameManagerV2 getGameManagerV2()        { return gameManagerV2; }
    public BlockStepListener            getBlockStepListener()    { return blockStepListener; }
    public LineCrossListener            getLineCrossListener()    { return lineCrossListener; }

    /** Setup descriptor for the unified Setup Dashboard / EVS. */
    private nl.kmc.core.setup.GameSetup buildSetup() {
        return new nl.kmc.core.setup.GameSetup() {
            @Override public String   gameId()      { return GAME_ID; }
            @Override public String   displayName() { return "Adventure Escape"; }
            @Override public Material  icon()        { return Material.MAP; }
            @Override public boolean   isReady()     { return arenaManager != null && arenaManager.isReady(); }
            @Override public java.util.List<String> issues() {
                java.util.List<String> out = new java.util.ArrayList<>();
                if (arenaManager == null) return out;
                if (arenaManager.getRaceWorld() == null) out.add("Geen race-wereld ingesteld");
                if (arenaManager.getSpawns().isEmpty()) out.add("Geen spawns ingesteld");
                if (arenaManager.getLaps() <= 0) out.add("Aantal laps niet ingesteld");
                return out;
            }
            @Override public java.util.List<nl.kmc.core.setup.SetupStep> steps(org.bukkit.entity.Player viewer) {
                java.util.List<nl.kmc.core.setup.SetupStep> s = new java.util.ArrayList<>();
                var am = arenaManager;
                if (am == null) return s;
                boolean w = am.getRaceWorld() != null;
                s.add(nl.kmc.core.setup.SetupStep.action("Race wereld",
                        w ? "✓ " + am.getRaceWorld().getName() : "niet ingesteld", w, Material.GRASS_BLOCK,
                        p -> { am.setRaceWorld(p.getWorld()); p.sendMessage("§a[Setup] Race-wereld gezet op " + p.getWorld().getName()); },
                        "Klik: zet de race-wereld op die van jou"));
                int spawns = am.getSpawns().size();
                s.add(nl.kmc.core.setup.SetupStep.action("Spawns", spawns + " (min. 1)", spawns >= 1, Material.RED_BED,
                        p -> { am.addSpawn(p.getLocation()); p.sendMessage("§a[Setup] Spawn #" + am.getSpawns().size() + " toegevoegd."); },
                        "Klik: voeg een spawn toe op jouw locatie"));
                int laps = am.getLaps();
                s.add(nl.kmc.core.setup.SetupStep.action("Laps", laps + " ronden", laps > 0, Material.CLOCK,
                        p -> { am.setLaps(laps >= 5 ? 1 : laps + 1); p.sendMessage("§a[Setup] Laps gezet."); },
                        "Klik: cycle aantal laps 1 → 5"));
                s.add(nl.kmc.core.setup.SetupStep.info("Start/finish + checkpoints",
                        "via /ae setstartline, setfinishline, setcheckpoint", true, Material.OAK_SIGN));
                return s;
            }
        };
    }
}
