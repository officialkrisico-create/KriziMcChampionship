package nl.kmc.bingo;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.AbstractGamePlugin;
import nl.kmc.game.api.BaseGameManager;
import nl.kmc.bingo.commands.BingoCommand;
import nl.kmc.bingo.listeners.InventoryListener;
import nl.kmc.bingo.managers.BingoGameManagerV2;
import nl.kmc.bingo.managers.CardGenerator;
import nl.kmc.bingo.managers.WorldManager;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Material;

import java.util.List;

public final class BingoPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "bingo_teams";

    private CardGenerator      cardGenerator;
    private WorldManager       worldManager;
    private BingoGameManagerV2 bingoManagerV2;

    // ── Metadata ──────────────────────────────────────────────────────────────

    @Override protected String      gameId()      { return GAME_ID; }
    @Override protected String      displayName() { return "Bingo"; }
    @Override protected Material    icon()        { return Material.PAPER; }
    @Override protected int         minPlayers()  { return 4; }
    @Override protected String      description() { return "Verzamel items om je bingokaart te voltooien vóór de andere teams!"; }
    @Override protected String      objective()   { return "Voltooi als eerste een volledige lijn (rij, kolom of diagonaal)."; }
    @Override protected List<String> scoringLines() {
        return List.of(
            actionLine("square"), actionLine("rank1"), actionLine("line"), actionLine("firstline"), actionLine("hard"), teamPlacementLine()
        );
    }

    // ── Factory ───────────────────────────────────────────────────────────────

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        cardGenerator = new CardGenerator(this);
        worldManager  = new WorldManager(this);
        bingoManagerV2 = new BingoGameManagerV2(this, reg, stats);
        return bingoManagerV2;
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected java.util.List<nl.kmc.core.setup.SetupStep> extraSetupSteps(org.bukkit.entity.Player viewer) {
        if (worldManager == null) return java.util.List.of();
        var wm = worldManager;
        java.util.List<nl.kmc.core.setup.SetupStep> s = new java.util.ArrayList<>();

        if (wm.lands()) return java.util.List.of(nl.kmc.core.setup.SetupStep.action("Wereld", "✓ 25 landen (wordt vanzelf gemaakt)", true, org.bukkit.Material.FILLED_MAP,
                p -> { var l = wm.getDefaultSpawn(); if (l != null) p.teleport(l); }, "Klik: bekijk een voorbeeld van de wereld"));
        boolean tmpl = wm.templateExists();
        s.add(nl.kmc.core.setup.SetupStep.action("Template wereld",
                tmpl ? "✓ " + wm.getTemplateWorldName() : "ontbreekt", tmpl,
                org.bukkit.Material.GRASS_BLOCK,
                p -> { wm.setTemplateWorld(p.getWorld().getName());
                       p.sendMessage("§a[Setup] Template-wereld gezet op " + p.getWorld().getName()); },
                "Klik: gebruik je huidige wereld als bingo-template"));

        // Don't force-load the world here — a spawn is available whenever the
        // template exists (its spawn is the default) or a custom spawn is set.
        boolean spawnSet = getConfig().isConfigurationSection("world.default-spawn") || wm.templateExists();
        s.add(nl.kmc.core.setup.SetupStep.action("Spawn",
                spawnSet ? "✓ ingesteld" : "niet ingesteld", spawnSet, org.bukkit.Material.RED_BED,
                p -> { var loc = p.getLocation();
                       getConfig().set("world.default-spawn.x", loc.getX());
                       getConfig().set("world.default-spawn.y", loc.getY());
                       getConfig().set("world.default-spawn.z", loc.getZ());
                       getConfig().set("world.default-spawn.yaw", loc.getYaw());
                       getConfig().set("world.default-spawn.pitch", loc.getPitch());
                       saveConfig();
                       p.sendMessage("§a[Setup] Spawn opgeslagen op jouw locatie (in de template-wereld)."); },
                "Klik: zet de spawn op jouw locatie (sta in de template-wereld)"));
        return s;
    }

    /** The world /kmctest makes as the bingo template (a plain generated survival world). */
    private static final String TEST_TEMPLATE = "bingo_test_template";

    @Override protected boolean supportsTestArena() { return true; }

    /** Bingo has no arena: the world that is being played in, else the template. */
    @Override protected org.bukkit.Location lookAround() { return worldManager == null ? null : worldManager.getDefaultSpawn(); }

    /**
     * /kmctest: the world of 25 lands, which the plugin makes itself for every match; the admin gets an example to look at.
     * With world.mode TEMPLATE: Bingo plays in a clone of a template world, so the "arena" is a template: a freshly generated
     * survival world (made once, reused afterwards) that is set as the template with its spawn. The world is
     * saved and unloaded again so every match can copy its files cleanly. The admin stays where they are.
     */
    @Override
    protected org.bukkit.Location buildTestArena(org.bukkit.entity.Player admin, org.bukkit.Location origin) {
        if (worldManager == null) worldManager = new WorldManager(this);
        if (worldManager.lands()) return worldManager.getDefaultSpawn();
        org.bukkit.World w = org.bukkit.Bukkit.getWorld(TEST_TEMPLATE);
        if (w == null) {
            admin.sendMessage("§7Bingo: een template-wereld genereren (dit duurt even)...");
            w = org.bukkit.Bukkit.createWorld(new org.bukkit.WorldCreator(TEST_TEMPLATE));
        }
        if (w == null) throw new IllegalStateException("kon de template-wereld niet maken");
        org.bukkit.Location spawn = w.getSpawnLocation();
        int y = w.getHighestBlockYAt(spawn.getBlockX(), spawn.getBlockZ()) + 1;
        if (worldManager == null) worldManager = new WorldManager(this);
        worldManager.setTemplateWorld(TEST_TEMPLATE);
        getConfig().set("world.default-spawn.x", spawn.getBlockX() + 0.5);
        getConfig().set("world.default-spawn.y", (double) y);
        getConfig().set("world.default-spawn.z", spawn.getBlockZ() + 0.5);
        getConfig().set("world.default-spawn.yaw", 0.0);
        getConfig().set("world.default-spawn.pitch", 0.0);
        saveConfig();
        w.save();
        if (!w.getPlayers().isEmpty()) {
            admin.sendMessage("§eBingo: de template-wereld blijft geladen omdat er spelers in staan.");
        } else if (!org.bukkit.Bukkit.unloadWorld(w, true)) {
            admin.sendMessage("§eBingo: de template-wereld kon niet worden ontladen; dat is geen probleem voor een testronde.");
        }
        return null;
    }

    @Override
    protected void onGameEnable() {
        if (cardGenerator == null) {
            // V1-only path: initialise supporting managers here
            cardGenerator = new CardGenerator(this);
            worldManager  = new WorldManager(this);
        }

        BingoCommand cmd = new BingoCommand(this);
        var bukkitCmd = getCommand("bingo");
        if (bukkitCmd != null) { bukkitCmd.setExecutor(cmd); bukkitCmd.setTabCompleter(cmd); }
        getServer().getPluginManager().registerEvents(new InventoryListener(this), this);
    }

    @Override
    protected void onGameDisable() {
        if (bingoManagerV2 != null && bingoManagerV2.isRunning()) bingoManagerV2.end();
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public CardGenerator      getCardGenerator()  { return cardGenerator; }
    public WorldManager       getWorldManager()   { return worldManager; }
    /** Returns the V2 manager cast to BingoGameManagerV2, or null. */
    public BingoGameManagerV2 getBingoManagerV2() { return bingoManagerV2; }
}
