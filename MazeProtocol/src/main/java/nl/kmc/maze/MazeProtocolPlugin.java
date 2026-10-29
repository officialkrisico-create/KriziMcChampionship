package nl.kmc.maze;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.AbstractGamePlugin;
import nl.kmc.game.api.BaseGameManager;
import nl.kmc.game.api.TestArenaKit;
import nl.kmc.game.api.arcade.ArcadeCommand;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.maze.MazeGenerator.Params;
import nl.kmc.maze.MazeLayout.GateType;
import nl.kmc.maze.RoleAssigner.Role;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Maze Protocol: a cooperative maze race with four roles. Every team gets a plot (set with {@code /maze plot add});
 * the maze is generated from a seed when the game starts, verified solvable and built in each plot.
 */
public final class MazeProtocolPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "maze_protocol";

    private ArenaConfig arena;
    private MazeProtocolManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Maze Protocol"; }
    @Override protected Material icon() { return Material.TRIPWIRE_HOOK; }
    @Override protected int minPlayers() { return 1; }
    @Override protected String description() { return "Navigeer als team met vier rollen door een doolhof vol sloten, codes en schakelaars."; }
    @Override protected String objective() { return "Open alle poorten en bereik als eerste team de uitgang."; }
    @Override protected List<String> scoringLines() {
        var c = getConfig();
        return List.of("+" + c.getInt("points.placement-first", 320) + " ptn — 1e plaats, elke plek " + c.getInt("points.placement-step", 10) + " minder",
                "+" + c.getInt("points.gate", 15) + " ptn — elke geopende poort, +" + c.getInt("points.clean-gate", 5) + " zonder foutje",
                "+" + c.getInt("points.bonus-room", 25) + " ptn — geheime kamer",
                "Foute code of volgorde: +" + c.getInt("penalty.wrong-attempt-seconds", 5) + " s");
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new MazeProtocolManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new MazeCommand();
        var c = getCommand("maze");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
        var role = getCommand("mazerole");
        if (role != null) role.setExecutor((CommandExecutor) (s, command, label, a) -> {
            if (s instanceof Player p && manager != null) manager.showRole(p);
            return true;
        });
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }
    @Override protected void onV1GameStart(String gameId) { }

    // ── Settings ──────────────────────────────────────────────────────────────

    int mazeWidth() { return getConfig().getInt("maze.width", 9); }
    int mazeDepth() { return getConfig().getInt("maze.depth", 5); }

    /** The gate types in the order a team meets them (unknown names are ignored; see {@link #configProblems}). */
    List<GateType> gateTypes() {
        List<GateType> out = new ArrayList<>();
        for (String s : getConfig().getStringList("maze.gates")) {
            try {
                GateType g = GateType.valueOf(s.trim().toUpperCase(Locale.ROOT));
                if (g != GateType.SWITCHES) out.add(g);            // the switch gate is retired: it never worked well in play
            } catch (IllegalArgumentException ignored) { }
        }
        return out;
    }

    /** @param noPlates a team of one cannot press two plates at once: those gates become key gates */
    Params params(boolean noPlates) {
        List<GateType> gates = new ArrayList<>();
        for (GateType g : gateTypes()) gates.add(noPlates && g == GateType.PLATES ? GateType.KEY : g);
        return new Params(mazeWidth(), mazeDepth(), getConfig().getInt("maze.floors", 3), gates,
                getConfig().getInt("maze.bonus-rooms", 2), getConfig().getInt("maze.timed-seconds", 15));
    }

    /** The configured roles per player slot for a team of {@code size}, or null for the default. */
    List<List<Role>> rolePolicy(int size) {
        var sec = getConfig().getList("roles.policy." + Math.min(size, 4));
        if (sec == null) return null;
        List<List<Role>> out = new ArrayList<>();
        try {
            for (Object o : sec) {
                List<Role> one = new ArrayList<>();
                if (o instanceof List<?> l) for (Object r : l) one.add(Role.valueOf(String.valueOf(r).trim().toUpperCase(Locale.ROOT)));
                else one.add(Role.valueOf(String.valueOf(o).trim().toUpperCase(Locale.ROOT)));
                out.add(one);
            }
        } catch (IllegalArgumentException e) { return null; }
        return out;
    }

    /** Everything wrong with the settings and the plots (empty = ready). */
    List<String> configProblems() {
        List<String> p = new ArrayList<>();
        var c = getConfig();
        if (arena.world() == null) p.add("geen arena-wereld (/maze world)");
        int w = c.getInt("maze.width", 9), d = c.getInt("maze.depth", 5), f = c.getInt("maze.floors", 3);
        if (w < 3 || w > 9) p.add("maze.width moet 3-9 zijn (de kaart van de Navigator heeft 9 kolommen)");
        if (d < 3 || d > 5) p.add("maze.depth moet 3-5 zijn (de kaart van de Navigator heeft 5 rijen)");
        if (f < 1 || f > 6) p.add("maze.floors moet 1-6 zijn");
        for (String s : c.getStringList("maze.gates")) {
            try { GateType.valueOf(s.trim().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { p.add("onbekend poorttype '" + s + "' in maze.gates (" + java.util.Arrays.toString(GateType.values()) + ")"); }
        }
        if (gateTypes().isEmpty()) p.add("maze.gates is leeg: minstens één poort");
        var plots = arena.locs("plots");
        if (plots.isEmpty()) p.add("geen plots (/maze plot add, één per team)");
        int sx = w * MazeBuilder.PITCH + 1, sz = d * MazeBuilder.PITCH + 1, sy = f * MazeBuilder.FLOOR_H + 1;
        for (int i = 0; i < plots.size(); i++) {
            for (int j = i + 1; j < plots.size(); j++) {
                Location a = plots.get(i), b = plots.get(j);
                if (a.getWorld() == b.getWorld() && Math.abs(a.getBlockX() - b.getBlockX()) < sx + 1 && Math.abs(a.getBlockZ() - b.getBlockZ()) < sz + 1
                        && Math.abs(a.getBlockY() - b.getBlockY()) < sy + 1) {
                    p.add("plot " + (i + 1) + " en " + (j + 1) + " overlappen (elk plot is " + sx + " x " + sz + " x " + sy + " blokken)");
                }
            }
        }
        if (p.isEmpty()) {
            MazeLayout m = MazeGenerator.generateVerified(1, params(false), 80);
            if (m == null) p.add("met deze instellingen kan geen oplosbaar doolhof worden gemaakt (maak het doolhof groter of verlaag het aantal poorten)");
        }
        return p;
    }

    // ── /maze ─────────────────────────────────────────────────────────────────

    private final class MazeCommand extends ArcadeCommand {
        MazeCommand() {
            super(MazeProtocolPlugin.this, MazeProtocolPlugin.this.arena,
                    () -> (ArcadeGameManager) MazeProtocolPlugin.this.manager, "maze.admin", "Maze Protocol");
        }

        @Override protected List<String> problems() { return MazeProtocolPlugin.this.configProblems(); }
        @Override protected List<String> extraSubs() { return List.of("plot", "generate", "info", "solution", "tp"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (sub.equals("plot") && a.length == 2) return List.of("add", "clear", "list");
            if (sub.equals("tp") && a.length == 2) return List.of("start", "exit", "gate", "secret");
            return List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "plot" -> {
                    String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
                    switch (act) {
                        case "add" -> {
                            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                            Location at = p.getLocation().getBlock().getLocation();
                            ok(s, "Plot #" + arena.addLoc("plots", at) + " gezet: dit is de noordwest-onderhoek. Het plot is "
                                    + (mazeWidth() * MazeBuilder.PITCH + 1) + " x " + (getConfig().getInt("maze.floors", 3) * MazeBuilder.FLOOR_H + 1) + " x "
                                    + (mazeDepth() * MazeBuilder.PITCH + 1) + " blokken (x, hoogte, z) en moet leeg zijn.");
                        }
                        case "clear" -> { arena.clearLocs("plots"); ok(s, "Plots gewist."); }
                        default -> {
                            int i = 1;
                            for (Location l : arena.locs("plots")) s.sendMessage("§7#" + (i++) + " §f" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ());
                        }
                    }
                }
                case "generate" -> {
                    long seed = 1;
                    if (a.length > 1) {
                        try { seed = Long.parseLong(a[1]); } catch (NumberFormatException e) { err(s, "De seed is geen getal."); return true; }
                    }
                    MazeLayout m = MazeGenerator.generateVerified(seed, params(false), 80);
                    if (m == null) { err(s, "Geen oplosbaar doolhof voor deze instellingen."); return true; }
                    var problems = MazeVerifier.problems(m);
                    ok(s, "Doolhof (seed " + m.seed + "): " + m.w + "x" + m.d + "x" + m.floors + ", pad " + m.path.size() + " cellen, "
                            + m.gates.size() + " poorten, " + m.secret.size() + " geheime kamers, " + m.lifts.size() + " liften. "
                            + (problems.isEmpty() ? "§aOplosbaar ✔" : "§c" + problems));
                    StringBuilder g = new StringBuilder();
                    for (var gate : m.gates) g.append(gate.type).append(' ');
                    s.sendMessage("§7Poorten in volgorde: §f" + g);
                }
                case "solution" -> {
                    // of the maze that is built now (a running or test round), else of the configured / first seed
                    List<String> lines = manager != null ? manager.solution() : List.of();
                    if (lines.isEmpty()) {
                        long seed = getConfig().getLong("maze.seed", 0) != 0 ? getConfig().getLong("maze.seed", 0) : 1;
                        if (a.length > 1) { try { seed = Long.parseLong(a[1]); } catch (NumberFormatException e) { err(s, "De seed is geen getal."); return true; } }
                        MazeLayout m = MazeGenerator.generateVerified(seed, params(false), 80);
                        if (m == null) { err(s, "Geen oplosbaar doolhof voor deze instellingen."); return true; }
                        lines = manager != null ? manager.solution(m) : List.of();
                        s.sendMessage("§7(Geen doolhof gebouwd: dit is de oplossing van seed " + seed + " met de huidige instellingen; in een spel met teams van één speler kunnen de drukplaten schakelaars zijn.)");
                    }
                    for (String line : lines) s.sendMessage(line);
                }
                case "tp" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    s.sendMessage(manager != null ? manager.teleportTo(p, a) : "§cNiet beschikbaar.");
                }
                case "info" -> {
                    s.sendMessage("§6Maze Protocol §7— plots: §f" + arena.locs("plots").size() + " §7| doolhof: §f" + mazeWidth() + "x" + mazeDepth() + "x"
                            + getConfig().getInt("maze.floors", 3) + " §7| poorten: §f" + gateTypes());
                }
                default -> { return false; }
            }
            return true;
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** Eight plots in the sky (a grid of 4 x 2); the maze itself is built in them when the game starts. */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        var w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        arena.setWorld(w);
        // a test round that shows everything: a fixed maze (the same every time) with every kind of gate, three bonus
        // rooms and enough time to try it all; /maze solution shows the codes and where everything lies
        getConfig().set("maze.seed", 4242);
        getConfig().set("maze.gates", List.of("KEY", "CODE", "PLATES", "POWER", "TIMED", "BRIDGE"));
        getConfig().set("maze.bonus-rooms", 3);
        getConfig().set("game.max-seconds", 900);
        saveConfig();
        arena.clearLocs("plots");
        int sx = mazeWidth() * MazeBuilder.PITCH + 1, sz = mazeDepth() * MazeBuilder.PITCH + 1;
        int x0 = a.getBlockX() - (4 * (sx + 8)) / 2, z0 = a.getBlockZ() - (sz + 8);
        for (int i = 0; i < 8; i++)
            arena.addLoc("plots", new Location(w, x0 + (i % 4) * (sx + 8), a.getBlockY(), z0 + (i / 4) * (sz + 8)));
        return new Location(w, x0 + sx / 2.0, a.getBlockY() + 12, z0 - 6, 0, 30);
    }
}
