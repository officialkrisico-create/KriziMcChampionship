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
     * /kmctest: three circuits beside each other. Zandvoort ({@link nl.kmc.formula.managers.Zandvoort}) is the one that is raced on; now and
     * then it is the shopping mall ({@link nl.kmc.formula.managers.Mall}) or the neon city ({@link nl.kmc.formula.managers.CityCircuit}, id "test").
     */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        var zandvoort = new nl.kmc.formula.managers.Zandvoort(TestArenaKit.anchor(origin));
        Location view = zandvoort.build();
        w.setTime(6000);
        zandvoort.setUp(circuit("zandvoort", "Zandvoort", w));
        var mall = new nl.kmc.formula.managers.Mall(TestArenaKit.anchor(origin.clone().add(260, 0, 0)));
        mall.build();
        mall.setUp(circuit("mall", "KMC Mall", w));
        var city = new nl.kmc.formula.managers.CityCircuit(TestArenaKit.anchor(origin.clone().add(-270, 0, 0)));
        city.build();
        city.setUp(circuit("test", "Neon City", w));
        circuitManager.select("zandvoort");
        circuitManager.save();
        return view;
    }

    private Circuit circuit(String id, String name, World w) {
        Circuit c = circuitManager.get(id);
        if (c == null) c = circuitManager.create(id, name, w);
        c.setDisplayName(name);
        return c;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public CircuitManager        getCircuitManager() { return circuitManager; }
    public FormulaGameManagerV2  getGameManagerV2()  { return gameManager; }
}
