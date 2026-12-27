package nl.kmc.bomberman;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.AbstractGamePlugin;
import nl.kmc.game.api.BaseGameManager;
import nl.kmc.game.api.TestArenaKit;
import nl.kmc.game.api.arcade.ArcadeCommand;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class BombermanPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "bomberman";

    private ArenaConfig arena;
    private BombermanManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Bomberman"; }
    @Override protected Material icon() { return Material.TNT; }
    @Override protected int minPlayers() { return 2; }
    @Override protected String description() { return "Zet bommen neer, blaas kratten op en blijf als laatste over."; }
    @Override protected String objective() { return "Blijf als laatste (team) staan."; }
    @Override protected List<String> scoringLines() {
        return List.of("+40 ptn — iemand opblazen", "+2 ptn — krat kapot", "+30 ptn — nog in leven aan het eind",
                "Plaatsing — hoe langer je blijft staan, hoe meer");
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new BombermanManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new BombCommand();
        var c = getCommand("bomberman");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }
    @Override protected void onV1GameStart(String gameId) { }

    List<String> problems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld");
        var g = arena.region("grid");
        if (g == null) p.add("geen speelveld (/bomberman pos1 + pos2 + grid)");
        else if (g.sizeX() < 7 || g.sizeZ() < 7) p.add("het speelveld is te klein (minstens 7x7)");
        return p;
    }

    private final class BombCommand extends ArcadeCommand {
        BombCommand() {
            super(BombermanPlugin.this, BombermanPlugin.this.arena,
                    () -> (ArcadeGameManager) BombermanPlugin.this.manager, "bomberman.admin", "Bomberman");
        }

        @Override protected List<String> problems() { return BombermanPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("grid"); }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
            if (!sub.equals("grid")) return false;
            Location[] sel = arena.selection(p);
            if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 op de hoeken van het speelveld (een blok boven de vloer)."); return true; }
            arena.setRegion("grid", sel[0], sel[1]);
            var g = arena.region("grid");
            ok(s, "Speelveld gezet: " + Math.round(g.sizeX()) + " x " + Math.round(g.sizeZ()) + " cellen (even groottes worden oneven gemaakt).");
            return true;
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** A 21x17 field on a smooth stone floor with a stone brick wall around it. */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), y = a.getBlockY();
        int hx = 10, hz = 8;
        TestArenaKit.fill(w, cx - hx - 3, y - 1, cz - hz - 3, cx + hx + 3, y + 8, cz + hz + 3, Material.AIR);
        TestArenaKit.platform(w, cx, y, cz, hx + 1, hz + 1, Material.SMOOTH_STONE);
        TestArenaKit.walls(w, cx, y + 1, cz, hx + 1, hz + 1, 4, Material.STONE_BRICKS);

        arena.setWorld(w);
        arena.setRegion("grid", new Location(w, cx - hx, y + 1, cz - hz), new Location(w, cx + hx, y + 3, cz + hz));
        return new Location(w, cx - hx + 0.5, y + 1, cz - hz + 0.5, -45f, 0f);
    }
}
