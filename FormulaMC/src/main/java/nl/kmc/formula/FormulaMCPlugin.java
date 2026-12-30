package nl.kmc.formula;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.formula.commands.FmcCommand;
import nl.kmc.formula.listeners.RaceListener;
import nl.kmc.formula.managers.CircuitManager;
import nl.kmc.formula.managers.FormulaGameManagerV2;
import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Gate;
import nl.kmc.game.api.AbstractGamePlugin;
import nl.kmc.game.api.BaseGameManager;
import nl.kmc.game.api.TestArenaKit;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

/** Formula MC — boat racing on a hand-built ice circuit. */
public final class FormulaMCPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "formula_mc";

    private CircuitManager circuitManager;
    private FormulaGameManagerV2 gameManager;

    // ── Metadata ──────────────────────────────────────────────────────────────

    @Override protected String   gameId()      { return GAME_ID; }
    @Override protected String   displayName() { return "Formula MC"; }
    @Override protected Material icon()        { return Material.BLUE_ICE; }
    @Override protected int      minPlayers()  { return 1; }
    @Override protected String   description() { return "Race in een boot over een ijsbaan — meerdere rondes, geen botsingen."; }
    @Override protected String   objective()   { return "Voltooi als eerste alle rondes."; }
    @Override protected List<String> scoringLines() {
        return List.of(actionLine("lap"), actionLine("grid1"), actionLine("fastest"), actionLine("gained"), actionLine("lead"), placementLine());
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        circuitManager = new CircuitManager(this);
        gameManager = new FormulaGameManagerV2(this, reg, stats);
        return gameManager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new FmcCommand(this);
        var bukkitCmd = getCommand("fmc");
        if (bukkitCmd != null) { bukkitCmd.setExecutor(cmd); bukkitCmd.setTabCompleter(cmd); }
        getServer().getPluginManager().registerEvents(new RaceListener(this), this);
    }

    @Override
    protected void onGameDisable() {
        if (gameManager != null && gameManager.isRunning()) gameManager.end();
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /**
     * /kmctest: the street circuit through the neon city ({@link nl.kmc.formula.managers.CityCircuit}) as circuit "test": three
     * laps, five checkpoints, a grid of 32 places, item boxes, two boost pads and a patch of rough ice.
     */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        var city = new nl.kmc.formula.managers.CityCircuit(TestArenaKit.anchor(origin));
        Location view = city.build();
        World w = view.getWorld();
        w.setTime(18000);
        Circuit c = circuitManager.get("test");
        if (c == null) c = circuitManager.create("test", "Neon City", w);
        c.setDisplayName("Neon City");
        city.setUp(c);
        circuitManager.select("test");
        circuitManager.save();
        view.setYaw(-90f);
        view.setPitch(15f);
        return view;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public CircuitManager        getCircuitManager() { return circuitManager; }
    public FormulaGameManagerV2  getGameManagerV2()  { return gameManager; }
}
