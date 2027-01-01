package nl.kmc.spleef;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.AbstractGamePlugin;
import nl.kmc.game.api.BaseGameManager;
import nl.kmc.spleef.commands.SpleefCommand;
import nl.kmc.spleef.listeners.SpleefListener;
import nl.kmc.spleef.managers.ArenaManager;
import nl.kmc.spleef.managers.FloorManager;
import nl.kmc.spleef.managers.PowerupSpawner;
import nl.kmc.spleef.managers.SpleefGameManagerV2;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Material;

import java.util.List;

public final class SpleefPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "spleef_teams";

    private ArenaManager      arenaManager;
    private FloorManager      floorManager;
    private PowerupSpawner    powerupSpawner;
    private SpleefGameManagerV2 spleefGameManagerV2;

    // ── AbstractGamePlugin metadata ───────────────────────────────────────────

    @Override protected String   gameId()      { return GAME_ID; }
    @Override protected String   displayName() { return "Spleef"; }
    @Override protected Material icon()        { return Material.DIAMOND_SHOVEL; }
    @Override protected int      minPlayers()  { return 2; }
    @Override protected String   description() { return "Breek de vloer onder tegenstanders om ze te elimineren."; }
    @Override protected String   objective()   { return "Blijf als laatste speler op de sneeuwvloer staan."; }
    @Override protected List<String> scoringLines() {
        return List.of(
            actionLine("drop"), actionLine("outlast"), actionLine("last"),
            placementLine()
        );
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arenaManager      = new ArenaManager(this);
        floorManager      = new FloorManager(this);
        powerupSpawner    = new PowerupSpawner(this);
        spleefGameManagerV2 = new SpleefGameManagerV2(this, reg, stats);
        return spleefGameManagerV2;
    }

    @Override
    protected java.util.List<nl.kmc.core.setup.SetupStep> extraSetupSteps(org.bukkit.entity.Player viewer) {
        if (arenaManager == null) return java.util.List.of();
        var am = arenaManager;
        java.util.List<nl.kmc.core.setup.SetupStep> s = new java.util.ArrayList<>();
        s.add(nl.kmc.core.setup.SetupStep.action("Arena wereld", "klik om te zetten", false,
                org.bukkit.Material.GRASS_BLOCK,
                p -> { am.setWorld(p.getWorld()); p.sendMessage("§a[Setup] Wereld gezet op " + p.getWorld().getName()); },
                "Klik: zet de arena-wereld op die van jou"));
        s.add(nl.kmc.core.setup.SetupStep.action("Voeg spawn toe", "klik op je locatie", false,
                org.bukkit.Material.RED_BED,
                p -> { am.addPlayerSpawn(p.getLocation()); p.sendMessage("§a[Setup] Spawn toegevoegd."); },
                "Klik: voeg een spawn toe op jouw locatie"));
        s.add(nl.kmc.core.setup.SetupStep.action("Void Y-level", "jouw hoogte", false,
                org.bukkit.Material.LIGHT_GRAY_STAINED_GLASS,
                p -> { am.setVoidY(p.getLocation().getBlockY());
                       p.sendMessage("§a[Setup] Void-Y gezet op " + p.getLocation().getBlockY()); },
                "Klik: zet void-Y op jouw huidige hoogte"));
        return s;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new SpleefCommand(this);
        var bukkitCmd = getCommand("spleef");
        if (bukkitCmd != null) { bukkitCmd.setExecutor(cmd); bukkitCmd.setTabCompleter(cmd); }
        getServer().getPluginManager().registerEvents(new SpleefListener(this), this);
    }

    @Override protected boolean supportsTestArena() { return true; }

    /** /kmctest: three floors of 39x39 (7 blocks apart) in a cave of ice, with 32 places to start; see {@link nl.kmc.spleef.managers.IceCave}. */
    @Override
    protected org.bukkit.Location buildTestArena(org.bukkit.entity.Player admin, org.bukkit.Location origin) {
        var w = origin.getWorld();
        var a = nl.kmc.game.api.TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), y = a.getBlockY();
        int half = nl.kmc.spleef.managers.IceCave.HALF;
        var cave = new nl.kmc.spleef.managers.IceCave(a);
        cave.build();

        getConfig().set("arena.palace", true);                // its glass and drapes get another colour every round
        arenaManager.setWorld(w);
        arenaManager.setLayerPos1(cx - half, y, cz - half);
        arenaManager.setLayerPos2(cx + half, y, cz + half);   // also sets the void level to y - 10
        arenaManager.setLayerCount(3, 7);                     // two more floors below: break through to the next one
        arenaManager.restoreFloor();
        arenaManager.setPlayerSpawns(cave.sketch().spread(32, 1, 5, half - 2));
        return nl.kmc.game.api.TestArenaKit.stand(w, cx, y + 1, cz, 0);
    }

    @Override
    protected void onGameDisable() {
        if (spleefGameManagerV2 != null && spleefGameManagerV2.isRunning()) spleefGameManagerV2.end();
        if (floorManager        != null) floorManager.cancelTasks();
        if (powerupSpawner      != null) powerupSpawner.stop();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public ArenaManager       getArenaManager()    { return arenaManager; }
    public FloorManager       getFloorManager()    { return floorManager; }
    public PowerupSpawner     getPowerupSpawner()  { return powerupSpawner; }
    public SpleefGameManagerV2 getSpleefGameManagerV2() { return spleefGameManagerV2; }
}
