package nl.kmc.laser;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.Cooldowns;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.laser.LaserBoard.Comp;
import nl.kmc.laser.LaserBoard.Type;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Laser Logic: every team has its own puzzle board next to the others. Mirrors are turned with a
 * right-click, close by or from a distance with the pointer; the logical beam ({@link LaserSim}) decides what is solved, {@link BoardShow}
 * shows it. Boards are drawn into the world when the game starts and restored when it ends, after one shot at the moon together.
 */
public final class LaserLogicManager extends ArcadeGameManager {

    // ── Per-team state ────────────────────────────────────────────────────────

    private static final class TeamState {
        int boardIndex;
        PuzzleDef def;
        LaserBoard board;
        LaserSim.Result trace;
        Map<String, Boolean> solution;
        long startedTick;
        long nextAt;               // when the next puzzle replaces a solved one
        boolean locked;            // solved, waiting for the next puzzle
        int number;                // puzzles shown so far (1-based, also the key of rewards)
        int hints;                 // hints used on the current puzzle
        int solved, hintsTotal;
        int noHintRow;             // puzzles in a row solved without a hint
        final Set<UUID> turned = new HashSet<>();       // who turned a mirror of this puzzle
        long solveTicks;
        final int[] byDifficulty = new int[3];          // easy, medium, hard (expert counts as hard)
        final Set<String> used = new HashSet<>();
        BoardShow view;
        Robot robot;
        Set<Integer> bodies = Set.of();                  // cells somebody of the team stands in
        long lockedUntil, disturbedUntil, alarmUntil;    // after a wrong turn; while another team disturbs the board
        long lastDisturbed = -100000;
    }

    // ── State ─────────────────────────────────────────────────────────────────

    private final LaserLogicPlugin plugin;
    private final Map<String, TeamState> teams = new LinkedHashMap<>();
    private final Map<Long, String[]> mirrorAt = new HashMap<>();      // block key -> {team, x, y}
    private final List<PuzzleDef> pool = new ArrayList<>();
    private final Map<Integer, String> firstSolved = new HashMap<>();   // puzzle number -> first team to solve it
    private final Cooldowns cooldowns = new Cooldowns();
    private final Random rnd = new Random();
    private NamespacedKey hintKey, pointerKey;
    private Effects fx;
    private MoonShot moon;
    private final Set<UUID> red = new HashSet<>();                     // who sees a red screen
    private long durationTicks;

    public LaserLogicManager(LaserLogicPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private static Material parseMaterial(String s, Material def) {
        Material m = Material.matchMaterial(s == null ? "" : s);
        return m != null ? m : def;
    }

    /** A different colour for every rotatable mirror, shuffled again for every puzzle. */
    private Map<String, BoardShow.MirrorColor> assignColors(LaserBoard board) {
        List<BoardShow.MirrorColor> palette = new ArrayList<>(List.of(BoardShow.MirrorColor.values()));
        Collections.shuffle(palette, rnd);
        Map<String, BoardShow.MirrorColor> out = new HashMap<>();
        int i = 0;
        for (int[] m : LaserSim.rotatableMirrors(board)) out.put(m[0] + "," + m[1], palette.get(i++ % palette.size()));
        return out;
    }


    private int cfgInt(String path, int def) { return gamePlugin.getConfig().getInt(path, def); }

    /** The puzzles from config.yml, parsed; problems are collected for the validator. */
    List<PuzzleDef> loadPuzzles(List<String> problems) {
        List<PuzzleDef> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        List<Object> all = new ArrayList<>(gamePlugin.getConfig().getList("puzzles", List.of()));
        all.addAll(builtIn());
        all.addAll(CustomPuzzles.load(CustomPuzzles.file(gamePlugin.getDataFolder())));       // the puzzles made in the editor
        for (Object o : all) {
            if (!(o instanceof Map<?, ?> m)) { problems.add("puzzles: ongeldige regel " + o); continue; }
            PuzzleDef.Difficulty d;
            try { d = PuzzleDef.Difficulty.valueOf(String.valueOf(m.get("difficulty")).toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { d = PuzzleDef.Difficulty.EASY; }
            PuzzleDef def = PuzzleDef.parse(m, pointsFor(d), cfgInt("game.puzzle-seconds", 120), problems);
            if (def == null) continue;
            if (!ids.add(def.id())) { problems.add("puzzle id '" + def.id() + "' komt twee keer voor"); continue; }
            problems.addAll(def.validate());
            out.add(def);
        }
        return out;
    }

    private List<Map<?, ?>> builtIn;

    /** The puzzles inside the plugin, with the newer parts; they also reach servers that keep their old config.yml. */
    private List<Map<?, ?>> builtIn() {
        if (builtIn != null) return builtIn;
        try (var in = gamePlugin.getResource("builtin-puzzles.yml")) {
            return builtIn = in == null ? List.of() : org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getMapList("puzzles");
        } catch (java.io.IOException e) { return List.of(); }
    }

    private int pointsFor(PuzzleDef.Difficulty d) {
        return api.points().worth(registration.getId(), d.name().toLowerCase(Locale.ROOT));
    }
    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§b§lLASER LOGIC"; }
    @Override protected String introSubKey() { return "@laser.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@laser.tut.1", "@laser.tut.2", "@laser.tut.3", "@laser.tut.4", "@laser.tut.5", "@laser.tut.6");
    }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld (/laser world)");
        if (arena.locs("boards").isEmpty()) p.add("geen puzzelborden (/laser board add)");
        List<String> pp = new ArrayList<>();
        List<PuzzleDef> defs = loadPuzzles(pp);
        p.addAll(pp);
        if (defs.isEmpty() && !gamePlugin.getConfig().getBoolean("generator.enabled", true))
            p.add("geen puzzels in config.yml en de generator staat uit");
        return p;
    }

    @Override
    protected List<Location> spawnPoints() {
        List<Location> out = new ArrayList<>();
        var off = gamePlugin.getConfig().getDoubleList("board.spawn-offset");
        double dx = off.size() > 0 ? off.get(0) : -2, dy = off.size() > 1 ? off.get(1) : 0, dz = off.size() > 2 ? off.get(2) : 4;
        for (Location b : arena.locs("boards")) out.add(b.clone().add(dx, dy, dz));
        return out;
    }

    @Override
    protected Location flyoverCenter() {
        List<Location> b = arena.locs("boards");
        if (b.isEmpty()) return null;
        double x = 0, y = 0, z = 0;
        for (Location l : b) { x += l.getX(); y += l.getY(); z += l.getZ(); }
        return new Location(b.get(0).getWorld(), x / b.size() + 5, y / b.size() + 10, z / b.size() + 5);
    }

    // ── Preparation / start ───────────────────────────────────────────────────

    @Override
    protected void prepareGame() {
        teams.clear();
        mirrorAt.clear();
        firstSolved.clear();
        cooldowns.clear();
        pool.clear();
        pool.addAll(loadPuzzles(new ArrayList<>()));
        hintKey = new NamespacedKey(gamePlugin, "hint");
        pointerKey = new NamespacedKey(gamePlugin, "pointer");
        if (fx != null) fx.clear();
        fx = new Effects(gamePlugin, this::paused);
        durationTicks = cfgInt("game.duration-seconds", 420) * 20L;

        List<Location> boards = arena.locs("boards");
        List<String> ids = activeTeams();
        if (ids.size() > boards.size()) {
            String msg = "§c[Laser Logic] " + ids.size() + " teams maar " + boards.size()
                    + " puzzelborden — elk team heeft een eigen bord nodig (/laser board add).";
            for (Player op : Bukkit.getOnlinePlayers()) if (op.isOp() || op.hasPermission("laserlogic.admin")) op.sendMessage(msg);
            log.severe(msg);
            Bukkit.getScheduler().runTask(gamePlugin, this::end);
            return;
        }
        makeExperts(ids.size() * 3);
        for (int i = 0; i < ids.size(); i++) {
            TeamState ts = new TeamState();
            ts.boardIndex = i;
            double mid = boards.stream().mapToDouble(Location::getZ).average().orElse(0);
            boolean north = boards.get(i).getZ() <= mid;                       // a puzzle that stands upright looks at the middle of the hall
            Material team = Boxes.concrete(teamColor(ids.get(i)));
            ts.view = new BoardShow(boards.get(i), north, parseMaterial(gamePlugin.getConfig().getString("board.floor-material"), Material.BLACK_CONCRETE), team);
            List<Location> places = arena.locs("robots");
            if (gamePlugin.getConfig().getBoolean("effects.robots", true)) {
                Location r = i < places.size() ? places.get(i).clone() : boards.get(i).clone().add(-4, 0, north ? 0 : 8);
                r.setX(r.getBlockX() + 0.5); r.setZ(r.getBlockZ() + 0.5);
                ts.robot = new Robot(r, north ? 0 : 180, team);
            }
            teams.put(ids.get(i), ts);
        }
    }

    @Override
    protected void beginPlay() {
        for (var en : teams.entrySet()) startPuzzle(en.getKey(), en.getValue());
        for (Player p : activePlayers()) { giveHintItem(p); givePointer(p); }
    }

    /** Back after a lost connection: at the team's own board again. */
    @Override
    protected boolean onPlayerReturn(Player p) {
        respawnNow(p);
        giveHintItem(p);
        givePointer(p);
        return true;
    }

    /** An expert puzzle that was made beforehand, with its solution: finding that takes a tenth of a second, too long for the server's own thread. */
    private record Ready(PuzzleDef def, Map<String, Boolean> solution) { }
    private volatile Queue<Ready> ready = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private Map<String, Boolean> readySolution;

    private void makeExperts(int count) {
        if (!gamePlugin.getConfig().getBoolean("generator.enabled", true)) return;
        int w = cfgInt("generator.expert.width", 13), h = cfgInt("generator.expert.height", 14), lanes = Math.max(2, Math.min(4, cfgInt("generator.expert.lanes", 4))),
                turns = cfgInt("generator.expert.turns-per-lane", 3), points = pointsFor(PuzzleDef.Difficulty.EXPERT), secs = cfgInt("generator.expert.seconds", 300);
        Queue<Ready> into = ready = new java.util.concurrent.ConcurrentLinkedQueue<>();
        long seed = rnd.nextLong();
        Bukkit.getScheduler().runTaskAsynchronously(gamePlugin, () -> {
            Random r = new Random(seed);
            for (int i = 0; i < count && into == ready; i++) {
                PuzzleDef d = PuzzleGenerator.generateExpert("expert" + (i + 1), w, h, lanes, turns, points, secs, r);
                if (d != null) into.add(new Ready(d, LaserSim.solve(d.board(), PuzzleDef.MAX_STEPS)));
            }
        });
    }

    private PuzzleDef nextDefinition(String team, TeamState ts, int number) {
        List<String> order = gamePlugin.getConfig().getStringList("game.progression");
        PuzzleDef.Difficulty want = PuzzleDef.Difficulty.EASY;
        if (!order.isEmpty()) {
            try { want = PuzzleDef.Difficulty.valueOf(order.get(Math.min(number - 1, order.size() - 1)).toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { }
        }
        // the shipped EASY puzzles were far too easy: every puzzle comes one step up (game.difficulty-shift)
        int shift = Math.max(0, cfgInt("game.difficulty-shift", 1));
        for (int i = 0; i < shift && (want == PuzzleDef.Difficulty.EASY || want == PuzzleDef.Difficulty.MEDIUM); i++)
            want = want == PuzzleDef.Difficulty.EASY ? PuzzleDef.Difficulty.MEDIUM : PuzzleDef.Difficulty.HARD;
        // an EXPERT puzzle is built for four: a smaller team gets a HARD one instead
        if (want == PuzzleDef.Difficulty.EXPERT && membersOf(team).size() < cfgInt("game.expert-min-team", 3)) want = PuzzleDef.Difficulty.HARD;
        PuzzleDef.View look = viewFor(number);
        boolean tower = look == PuzzleDef.View.FLOORS && want != PuzzleDef.Difficulty.EXPERT;
        List<PuzzleDef> fresh = new ArrayList<>(), any = new ArrayList<>();
        for (PuzzleDef d : pool) {
            if (d.difficulty() != want || (d.view() == PuzzleDef.View.FLOORS) != tower) continue;
            any.add(d);
            if (!ts.used.contains(d.id())) fresh.add(d);
        }
        if (!fresh.isEmpty()) return fresh.get(rnd.nextInt(fresh.size()));
        // the configured puzzles of this difficulty are used up: a generated one (solution first), else a repeat
        if (want == PuzzleDef.Difficulty.EXPERT && gamePlugin.getConfig().getBoolean("generator.enabled", true)) {
            PuzzleDef g = null;
            Ready r = ready.poll();
            if (r != null) { readySolution = r.solution(); return r.def(); }
            for (int lanes = Math.max(2, Math.min(4, Math.max(membersOf(team).size(), cfgInt("generator.expert.lanes", 4)))); lanes >= 2 && g == null; lanes--) g = PuzzleGenerator.generateExpert("gen" + number, cfgInt("generator.expert.width", 13),
                    cfgInt("generator.expert.height", 14), lanes, cfgInt("generator.expert.turns-per-lane", 3),
                    pointsFor(want), cfgInt("generator.expert.seconds", 300), rnd);
            if (g != null) return g;
        }
        if (want != PuzzleDef.Difficulty.EXPERT && gamePlugin.getConfig().getBoolean("generator.enabled", true)) {
            int turns = want == PuzzleDef.Difficulty.EASY ? 3 : want == PuzzleDef.Difficulty.MEDIUM ? 5 : 7, secs = cfgInt("game.puzzle-seconds", 120);
            boolean hard = want == PuzzleDef.Difficulty.HARD;
            PuzzleDef g = tower ? PuzzleGenerator.generateFloors("gen" + number, want, 9, 7, hard ? 2 : 1, pointsFor(want), secs, rnd)
                    : want != PuzzleDef.Difficulty.EASY && rnd.nextBoolean() ? PuzzleGenerator.generatePrism("gen" + number, want, 11, 9, hard ? 2 : 1, pointsFor(want), secs, rnd) : null;
            if (g == null) g = PuzzleGenerator.generate("gen" + number, want, want == PuzzleDef.Difficulty.EASY ? 9 : 11, 9, turns, pointsFor(want),
                    secs, rnd);
            if (g != null) return g;
        }
        if (!any.isEmpty()) return any.get(rnd.nextInt(any.size()));
        if (!pool.isEmpty()) return pool.get(rnd.nextInt(pool.size()));
        return null;
    }

    /** How the puzzle with this number stands in the world (game.views, over and over). */
    private PuzzleDef.View viewFor(int number) {
        List<String> views = gamePlugin.getConfig().getStringList("game.views");
        if (views.isEmpty()) return PuzzleDef.View.FLAT;
        try { return PuzzleDef.View.valueOf(views.get((number - 1) % views.size()).toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { return PuzzleDef.View.FLAT; }
    }

    private void startPuzzle(String team, TeamState ts) {
        // clear the lookups of the previous board
        mirrorAt.values().removeIf(v -> v[0].equals(team));
        ts.number++;
        readySolution = null;
        PuzzleDef def = nextDefinition(team, ts, ts.number);
        if (def == null) { log.severe("[LaserLogic] geen puzzel beschikbaar voor " + team); return; }
        ts.used.add(def.id());
        ts.def = def;
        ts.board = def.board().copy();
        ts.trace = LaserSim.trace(ts.board, PuzzleDef.MAX_STEPS);
        ts.solution = readySolution != null ? readySolution : LaserSim.solve(ts.board, PuzzleDef.MAX_STEPS);
        ts.startedTick = ticks;
        ts.locked = false;
        ts.hints = 0;
        ts.turned.clear();
        ts.lockedUntil = ts.disturbedUntil = ts.alarmUntil = 0;
        ts.bodies = Set.of();
        ts.view.colors = assignColors(ts.board);
        PuzzleDef.View look = def.view() != PuzzleDef.View.AUTO ? def.view() : def.difficulty() == PuzzleDef.Difficulty.EXPERT ? PuzzleDef.View.WALL : viewFor(ts.number);
        if (look == PuzzleDef.View.FLOORS && def.view() != look) look = PuzzleDef.View.FLAT;
        ts.view.render(ts.board, look);
        for (int[] m : ts.board.find(Type.MIRROR)) {
            Block l = ts.view.block(m[0], m[1]);
            mirrorAt.put(key(l.getX(), l.getY(), l.getZ()),
                    new String[]{team, String.valueOf(m[0]), String.valueOf(m[1])});
        }
        ts.view.light(ts.board, ts.trace);
        for (UUID id : membersOf(team)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (isActive(id) && (!p.getLocation().getBlock().isPassable() || !p.getEyeLocation().getBlock().isPassable() || p.getY() > ts.view.origin.getY() + 2.5)) respawnNow(p);      // the new board stands where he stood
            p.sendTitle(api.tr(id, "laser.puzzle.title", ts.number), api.tr(id, "laser.puzzle.sub",
                    api.tr(id, "laser.diff." + def.difficulty().name().toLowerCase(Locale.ROOT)), def.points(), def.timeLimitSeconds()),
                    5, 50, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 1.3f);
        }
    }

    /** Light and mirrors again after something changed; may solve the puzzle. */
    private void retrace(String team, TeamState ts) {
        ts.trace = LaserSim.trace(ts.board, PuzzleDef.MAX_STEPS, ts.bodies);
        ts.view.light(ts.board, ts.trace);
        if (!ts.locked && moon == null && LaserSim.solved(ts.board, ts.trace)) completePuzzle(team, ts);
    }

    /** 0 to 1: how many of the mirrors stand right. */
    private double right(TeamState ts) {
        if (ts.solution == null || ts.solution.isEmpty()) return 0;
        int n = 0;
        for (int[] m : LaserSim.rotatableMirrors(ts.board)) if (Objects.equals(ts.solution.get(m[0] + "," + m[1]), ts.board.get(m[0], m[1]).slash)) n++;
        return n / (double) ts.solution.size();
    }

    // ── The pointer ───────────────────────────────────────────────────────────

    private void givePointer(Player p) {
        ItemStack item = new ItemStack(Material.BLAZE_ROD);
        item.editMeta(m -> {
            m.setDisplayName(api.tr(p.getUniqueId(), "laser.pointer.item"));
            m.setLore(List.of(api.tr(p.getUniqueId(), "laser.pointer.lore")));
            m.getPersistentDataContainer().set(pointerKey, PersistentDataType.BYTE, (byte) 1);
        });
        p.getInventory().setItem(0, item);
    }

    private boolean isPointer(ItemStack it) { return it != null && it.getType() == Material.BLAZE_ROD && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(pointerKey, PersistentDataType.BYTE); }

    /** The mirror this player looks at, near or far: {x, y}, or null. */
    private int[] aimedAt(Player p, TeamState ts) {
        var eye = p.getEyeLocation();
        var look = eye.getDirection();
        int[] best = null;
        double least = 0.95;
        for (int[] m : ts.board.find(Type.MIRROR)) {
            var to = ts.view.at(m[0], m[1]).toVector().subtract(eye.toVector());
            double along = to.dot(look);
            if (along < 0 || along > 60) continue;
            double off = to.subtract(look.clone().multiply(along)).length() + along * 0.004;
            if (off < least) { least = off; best = m; }
        }
        return best;
    }

    // ── Hint item ─────────────────────────────────────────────────────────────

    private int noHintWorth() { return api.points().worth(registration.getId(), "nohint"); }

    private boolean isHintItem(ItemStack it) {
        return it != null && it.getType() == Material.PAPER && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(hintKey, PersistentDataType.BYTE);
    }

    private void giveHintItem(Player p) {
        if (!gamePlugin.getConfig().getBoolean("hints.enabled", true)) return;
        for (ItemStack it : p.getInventory().getContents()) if (isHintItem(it)) return;
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(api.tr(p.getUniqueId(), "laser.hint.item"));
        meta.setLore(List.of(api.tr(p.getUniqueId(), "laser.hint.lore", cfgInt("hints.max-per-puzzle", 3),
                noHintWorth())));
        meta.getPersistentDataContainer().set(hintKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        p.getInventory().setItem(8, item);
    }

    private void useHint(Player p) {
        UUID id = p.getUniqueId();
        String team = teamId(id);
        TeamState ts = teams.get(team);
        if (ts == null || ts.locked || ts.board == null) return;
        int max = cfgInt("hints.max-per-puzzle", 3);
        if (ts.hints >= max) { actionBar(p, api.tr(id, "laser.hint.max")); return; }
        if (!cooldowns.ready("hint:" + team, ticks)) return;
        cooldowns.start("hint:" + team, ticks, 40);
        ts.hints++;
        ts.hintsTotal++;
        String lost = ts.hints == 1 && noHintWorth() > 0 ? api.tr(id, "laser.hint.lost") : "";

        List<String> want = new ArrayList<>();
        for (String r : ts.board.goalReceivers()) if (!ts.trace.isActive(r)) want.add(r);
        String text;
        if (ts.hints == 1) {
            List<String> labels = new ArrayList<>();
            for (String r : want) labels.add(receiverLabel(id, ts, r));
            text = api.tr(id, "laser.hint.1", labels.isEmpty() ? "-" : String.join("§f, ", labels));
        } else if (ts.hints == 2) {
            int[] wrong = null;
            if (ts.solution != null) {
                for (int[] m : LaserSim.rotatableMirrors(ts.board)) {
                    Boolean s = ts.solution.get(m[0] + "," + m[1]);
                    if (s != null && s != ts.board.get(m[0], m[1]).slash) { wrong = m; break; }
                }
            }
            BoardShow.MirrorColor wc = wrong != null ? ts.view.colors.get(wrong[0] + "," + wrong[1]) : null;
            String colourName = wc != null ? wc.code + api.tr(id, "laser.color." + wc.key) + "§f" : "";
            text = wrong != null ? api.tr(id, "laser.hint.2", wrong[0] + 1, wrong[1] + 1, colourName) : api.tr(id, "laser.hint.2-none");

            if (wrong != null) { Location l = ts.view.front(wrong[0], wrong[1], 0.7); l.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, l, 20, 0.3, 0.3, 0.3, 0); }
        } else {
            List<String> todo = new ArrayList<>();
            if (ts.solution != null) {
                for (int[] m : LaserSim.rotatableMirrors(ts.board)) {
                    Boolean s = ts.solution.get(m[0] + "," + m[1]);
                    if (s == null || s == ts.board.get(m[0], m[1]).slash) continue;
                    BoardShow.MirrorColor mc = ts.view.colors.get(m[0] + "," + m[1]);
                    todo.add((mc != null ? mc.code + api.tr(id, "laser.color." + mc.key) + " " : "") + api.tr(id, "laser.mirror")
                            + " §7(" + (m[0] + 1) + ", " + (m[1] + 1) + ")§f");
                }
            }
            text = todo.isEmpty() ? api.tr(id, "laser.hint.3-none")
                    : api.tr(id, "laser.hint.3", String.join(", ", todo.subList(0, Math.min(2, todo.size()))));
            showSolutionPath(ts);
        }
        for (UUID m : membersOf(team)) {
            Player mp = Bukkit.getPlayer(m);
            if (mp != null) mp.sendMessage(api.tr(m, "laser.hint.line", ts.hints, max, text) + lost);
        }
    }

    /** "A (3, 2) rode straal" — where an unlit receiver is and which beam colour it needs. */
    private String receiverLabel(UUID id, TeamState ts, String rid) {
        for (int[] p : ts.board.find(Type.RECEIVER)) {
            var c = ts.board.get(p[0], p[1]);
            if (c == null || !rid.equals(c.id)) continue;
            String need = "";
            if (c.needColor != null) {
                String key = c.needColor.toLowerCase(java.util.Locale.ROOT);
                boolean known = false;
                for (BoardShow.MirrorColor mc : BoardShow.MirrorColor.values()) if (mc.key.equals(key)) known = true;
                need = " §8– " + (known ? api.tr(id, "laser.color." + key) : key) + " straal§e";
            }
            return "§e" + rid + " §7(" + (p[0] + 1) + ", " + (p[1] + 1) + ")" + need;
        }
        return "§e" + rid;
    }

    /** Hint 3: the first stretch of the solution is drawn for a moment, the rest stays a puzzle. */
    private void showSolutionPath(TeamState ts) {
        if (ts.solution == null) return;
        LaserBoard solved = ts.board.copy();
        for (var e : ts.solution.entrySet()) {
            String[] p = e.getKey().split(",");
            Comp c = solved.get(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
            if (c != null) c.slash = e.getValue();
        }
        var res = LaserSim.trace(solved, PuzzleDef.MAX_STEPS);
        int shown = Math.max(2, res.segments.size() / 2);
        World w = ts.view.origin.getWorld();
        for (int i = 0; i < shown && i < res.segments.size(); i++) {
            var s = res.segments.get(i);
            w.spawnParticle(Particle.END_ROD, ts.view.front(s.x(), s.y(), 0.4), 2, 0.1, 0.1, 0.1, 0.01);
        }
    }

    // ── Interaction ───────────────────────────────────────────────────────────

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !live || !getState().isRunning()) return;
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (!isParticipant(id)) return;
        if ((e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) && isHintItem(e.getItem())) {
            e.setCancelled(true);
            if (isActive(id)) useHint(p);
            return;
        }
        if (moon != null || !e.getAction().isRightClick()) return;
        var b = e.getClickedBlock();
        String[] at = b == null ? null : mirrorAt.get(key(b.getX(), b.getY(), b.getZ()));
        if (at == null && isPointer(e.getItem())) {                      // from a distance
            e.setCancelled(true);
            TeamState ts = teams.get(teamId(id));
            int[] m = ts == null || ts.board == null || !isActive(id) ? null : aimedAt(p, ts);
            if (m != null) rotate(p, teamId(id), m[0], m[1]);
            return;
        }
        if (at == null) return;
        e.setCancelled(true);
        if (!isActive(id)) return;                                       // spectators and downed players
        if (!at[0].equals(teamId(id))) {                                 // somebody else's board
            actionBar(p, api.tr(id, "laser.foreign"));
            return;
        }
        rotate(p, at[0], Integer.parseInt(at[1]), Integer.parseInt(at[2]));
    }

    private void rotate(Player p, String team, int x, int y) {
        UUID id = p.getUniqueId();
        TeamState ts = teams.get(team);
        if (ts == null || ts.locked || ts.board == null) return;
        Comp c = ts.board.get(x, y);
        if (c == null || c.type != Type.MIRROR) return;
        if (!c.rotatable) { actionBar(p, api.tr(id, "laser.fixed")); return; }
        if (!LaserSim.canRotate(c, ts.trace)) { actionBar(p, api.tr(id, "laser.locked", c.unlockedBy)); return; }
        if (ticks < ts.lockedUntil) { actionBar(p, api.tr(id, "laser.alarm.locked")); return; }
        String ck = id + ":rot";
        if (!cooldowns.ready(ck, ticks)) return;
        cooldowns.start(ck, ticks, Math.max(0, cfgInt("rules.rotate-cooldown-ticks", 4)));

        c.slash = !c.slash;
        ts.turned.add(id);
        ts.view.mirror(x, y, c);
        Set<Integer> before = burned(ts);
        p.playSound(p.getLocation(), Sound.BLOCK_COMPARATOR_CLICK, 0.8f, 1.4f);
        float pitch = (float) (0.6 + 1.3 * right(ts));
        for (Player m : crew(team)) m.playSound(m.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, pitch);
        retrace(team, ts);
        if (!ts.locked && !before.containsAll(burned(ts))) alarm(team, ts);
    }

    private List<Player> crew(String team) { return activePlayers().stream().filter(p -> team.equals(teamId(p.getUniqueId()))).toList(); }

    /** The absorbers a beam runs into. */
    private static Set<Integer> burned(TeamState ts) {
        Set<Integer> out = new HashSet<>();
        for (LaserSim.Run r : ts.trace.runs) if (r.end == LaserSim.End.ABSORBER) { int[] c = r.target(); out.add(c[1] * ts.board.width() + c[0]); }
        return out;
    }

    /** A turn that sends the light into an absorber: the bay goes red and the mirrors are stuck for a moment. */
    private void alarm(String team, TeamState ts) {
        int lock = cfgInt("rules.alarm-ticks", 40);
        if (lock <= 0) return;
        ts.lockedUntil = ts.alarmUntil = ticks + lock;
        World w = ts.view.origin.getWorld();
        for (int c : burned(ts)) { Location l = ts.view.front(c % ts.board.width(), c / ts.board.width(), 0.6); fx.sparks(l, 25); w.spawnParticle(Particle.LARGE_SMOKE, l, 12, 0.3, 0.3, 0.3, 0.02); }
        for (Player p : crew(team)) {
            redScreen(p, true);
            actionBar(p, api.tr(p.getUniqueId(), "laser.alarm.hit"));
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.5f);
            p.playSound(p.getLocation(), Sound.ENTITY_BLAZE_HURT, 0.8f, 0.5f);
        }
    }

    /** A border far away with a warning that reaches the player: his screen gets red edges, and nothing else happens. */
    private void redScreen(Player p, boolean on) {
        if (!on) { if (red.remove(p.getUniqueId())) p.setWorldBorder(null); return; }
        if (!red.add(p.getUniqueId())) return;
        WorldBorder b = Bukkit.createWorldBorder();
        b.setCenter(p.getLocation());
        b.setSize(100000);
        b.setWarningDistance(200000);
        p.setWorldBorder(b);
    }

    // ── Disturbing another team ───────────────────────────────────────────────

    /** The first team that solves a puzzle hits the strongest other team: its light flickers and two mirrors turn. */
    private void disturb(String by) {
        if (!gamePlugin.getConfig().getBoolean("rules.disturb", true)) return;
        String to = null;
        for (var en : teams.entrySet()) {
            TeamState o = en.getValue();
            if (en.getKey().equals(by) || o.board == null || o.locked || ticks - o.lastDisturbed < cfgInt("rules.disturb-rest-seconds", 45) * 20L || crew(en.getKey()).isEmpty()) continue;
            if (to == null || book.team(en.getKey()) > book.team(to)) to = en.getKey();
        }
        if (to == null) return;
        String target = to;
        TeamState a = teams.get(by), ts = teams.get(to);
        ts.lastDisturbed = ticks;
        Location from = a.view.middle(), at = ts.view.middle();
        for (Player p : activePlayers()) {
            UUID id = p.getUniqueId();
            if (by.equals(teamId(id))) p.sendMessage(api.tr(id, "laser.disturb.sent", teamName(target)));
            if (target.equals(teamId(id))) p.sendTitle(api.tr(id, "laser.disturb.title"), api.tr(id, "laser.disturb.sub", teamName(by)), 0, 40, 10);
        }
        from.getWorld().playSound(from, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.6f);
        fx.fly(Material.REDSTONE_BLOCK, from, at, 9, 36, 2.2, () -> {
            fx.shockwave(at, 7, 16, Boxes.concrete(teamColor(by)));
            fx.sparks(at, 60);
            at.getWorld().playSound(at, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5f, 0.7f);
            if (ts.locked || ts.board == null || moon != null) return;
            ts.disturbedUntil = ticks + cfgInt("rules.disturb-seconds", 8) * 20L;
            List<int[]> all = new ArrayList<>(LaserSim.rotatableMirrors(ts.board));
            Collections.shuffle(all, rnd);
            for (int[] m : all.subList(0, Math.min(2, all.size()))) {
                Comp c = ts.board.get(m[0], m[1]);
                c.slash = !c.slash;
                if (LaserSim.solved(ts.board, PuzzleDef.MAX_STEPS)) { c.slash = !c.slash; continue; }          // never a present
                ts.view.mirror(m[0], m[1], c);
            }
            retrace(target, ts);
        });
    }

    // ── Scoring ───────────────────────────────────────────────────────────────

    private void completePuzzle(String team, TeamState ts) {
        ts.locked = true;
        ts.nextAt = ticks + 60;
        long solveTicks = ticks - ts.startedTick;
        ts.solved++;
        ts.solveTicks += solveTicks;
        ts.byDifficulty[Math.min(2, ts.def.difficulty().ordinal())]++;

        List<UUID> crew = membersOf(team);
        String key = "pz:" + team + ":" + ts.number, diff = ts.def.difficulty().name().toLowerCase(Locale.ROOT);
        ts.noHintRow = ts.hints == 0 ? ts.noHintRow + 1 : 0;
        List<String> extras = new ArrayList<>();
        if (firstSolved.putIfAbsent(ts.number, team) == null) extras.add("first");
        if (ts.hints == 0) extras.add("nohint");
        if (solveTicks * 2 <= ts.def.timeLimitSeconds() * 20L) extras.add("fast");
        if (ts.noHintRow > 0 && ts.noHintRow % 3 == 0) extras.add("nohint3");
        if (crew.size() > 1 && crew.stream().filter(this::isActive).allMatch(ts.turned::contains)) extras.add("everyone");
        actTeam(key, team, crew, diff);
        int base = api.points().worth(registration.getId(), diff), extra = 0;
        for (String x : extras) if (actTeam(key + ":" + x, team, crew, x)) extra += api.points().worth(registration.getId(), x);
        reportObjective(null, team, nl.kmc.core.event.GameObjectiveEvent.Type.PUZZLE_SOLVED);
        int total = base + extra;

        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            if (!isParticipant(vid)) continue;
            if (team.equals(teamId(vid))) {
                v.sendMessage(api.tr(vid, "laser.solved", ts.number, base, extra, total, solveTicks / 20));
                v.sendTitle("§a§l✔ " + total, "§7" + (solveTicks / 20) + "s", 0, 40, 10);
                v.playSound(v.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            } else {
                v.sendMessage(api.tr(vid, "laser.solved-other", teamName(team), ts.number));
            }
        }
        ts.view.alarm(0, 0);
        ts.view.flicker(2);                                                       // the whole beam swells in celebration
        if (ts.robot != null) ts.robot.wake();
        fx.shockwave(ts.view.middle(), 9, 20, Boxes.concrete(teamColor(team)));
        if (extras.contains("first")) disturb(team);
    }

    /** Up a floor with a jump, down with sneak, on the lift of a puzzle with three floors. */
    private void lift(Player p, int way) {
        TeamState ts = live && isActive(p.getUniqueId()) ? teams.get(teamId(p.getUniqueId())) : null;
        int f = ts == null || ts.board == null ? -1 : ts.view.lift(p.getLocation());
        if (f < 0 || f + way < 0 || f + way > 2 || !cooldowns.ready(p.getUniqueId() + ":lift", ticks)) return;
        cooldowns.start(p.getUniqueId() + ":lift", ticks, 8);
        Location l = p.getLocation();
        l.setY(ts.view.origin.getBlockY() + (f + way) * BoardShow.FLOOR);
        p.teleport(l);
        p.playSound(l, Sound.BLOCK_PISTON_EXTEND, 0.7f, way > 0 ? 1.5f : 1f);
        l.getWorld().spawnParticle(Particle.END_ROD, l, 15, 0.4, 0.1, 0.4, 0.05);
    }

    @EventHandler
    public void onJump(com.destroystokyo.paper.event.player.PlayerJumpEvent e) { lift(e.getPlayer(), 1); }

    @EventHandler
    public void onSneak(org.bukkit.event.player.PlayerToggleSneakEvent e) { if (e.isSneaking()) lift(e.getPlayer(), -1); }

    // ── Loop ──────────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        int now = (int) ticks;
        for (TeamState ts : teams.values()) if (ts.robot != null) ts.robot.tick(now);
        if (moon != null) { finaleTick(); return; }
        for (var en : teams.entrySet()) {
            TeamState ts = en.getValue();
            if (ts.def == null) continue;
            if (ts.locked) {
                if (ticks >= ts.nextAt) startPuzzle(en.getKey(), ts);
            } else if (ticks - ts.startedTick >= ts.def.timeLimitSeconds() * 20L) {
                for (UUID m : membersOf(en.getKey())) {
                    Player mp = Bukkit.getPlayer(m);
                    if (mp != null) mp.sendMessage(api.tr(m, "laser.timeout", ts.number));
                }
                ts.noHintRow = 0;
                startPuzzle(en.getKey(), ts);
            }
            if (ts.board != null) boardTick(en.getKey(), ts, now);
        }
        long left = Math.max(0, durationTicks - ticks) / 20;
        bar("§b§lLASER LOGIC §8| §e" + mmss(left), 1.0 - (double) ticks / Math.max(1, durationTicks),
                left <= 30 ? BarColor.RED : BarColor.BLUE);
        if (ticks >= durationTicks) { if (cfgInt("game.finale-seconds", 25) > 0) startFinale(); else end(); }
    }

    /** Who stands in the light, what is pointed at, the hum, the alarm and the disturbance. */
    private void boardTick(String team, TeamState ts, int now) {
        List<Player> crew = crew(team);
        Set<Integer> bodies = new HashSet<>();
        for (Player p : crew) { int c = ts.view.standsIn(p.getLocation()); if (c >= 0) bodies.add(c); }
        if (!bodies.equals(ts.bodies)) {
            ts.bodies = bodies;
            if (!ts.locked) retrace(team, ts);
        }
        ts.view.tick(now, ts.bodies);
        if (now % 4 == 0) {
            Set<Integer> aimed = new HashSet<>();
            for (Player p : crew) if (!ts.locked && isPointer(p.getInventory().getItemInMainHand())) {
                int[] m = aimedAt(p, ts);
                if (m != null && ts.board.get(m[0], m[1]).rotatable) aimed.add(m[1] * ts.board.width() + m[0]);
            }
            ts.view.aimed(aimed);
            if (ts.disturbedUntil > now && !ts.locked) ts.view.flicker(rnd.nextInt(3) == 0 ? 1 : rnd.nextDouble() * 0.4);
            else if (ts.disturbedUntil > 0 && !ts.locked) { ts.disturbedUntil = 0; ts.view.flicker(1); }
        }
        if (now % 30 == 0 && !ts.locked) { float pitch = (float) (0.55 + 1.3 * right(ts)); for (Player p : crew) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.5f, pitch); }
        if (ts.alarmUntil > now) { if (now % 6 == 0) ts.view.alarm(now % 12 == 0 ? 1 : 0.25, 6); }
        else if (ts.alarmUntil > 0) { ts.alarmUntil = 0; ts.view.alarm(0, 0); for (Player p : crew) redScreen(p, false); }
    }

    // ── The finale ────────────────────────────────────────────────────────────

    private void startFinale() {
        List<Location> at = arena.locs("moon"), tip = arena.locs("prism");
        Location c = flyoverCenter().add(0, 4, 0);
        for (TeamState ts : teams.values()) { ts.locked = true; ts.view.aimed(Set.of()); ts.view.alarm(0, 0); ts.view.flicker(0); }
        moon = new MoonShot(tip.isEmpty() ? c : tip.getFirst(), at.isEmpty() ? c.clone().add(-14, 10, 0) : at.getFirst(), fx, cfgInt("game.finale-seconds", 25) * 20);
        for (Player p : activePlayers()) {
            UUID id = p.getUniqueId();
            redScreen(p, false);
            p.getInventory().setHeldItemSlot(0);
            p.sendTitle(api.tr(id, "laser.finale.title"), api.tr(id, "laser.finale.sub"), 5, 70, 15);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.6f);
        }
    }

    private void finaleTick() {
        boolean was = moon.hit();
        boolean over = moon.tick(activePlayers());
        if (moon.hit() && !was) {
            for (TeamState ts : teams.values()) if (ts.robot != null) ts.robot.party();
            for (Player p : activePlayers()) p.sendTitle(api.tr(p.getUniqueId(), "laser.finale.won"), "", 0, 50, 15);
        }
        bar("§b§lLASER LOGIC §8| §e" + Math.round(moon.charged() * 100) + "%", moon.charged(), BarColor.PURPLE);
        if (over) end();
    }

    /** For an admin: the time is up now. */
    boolean skipToFinale() { if (!live || moon != null) return false; durationTicks = ticks; return true; }

    // ── HUD / result ──────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        String team = teamId(id);
        TeamState ts = teams.get(team);
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "laser.sb.time", mmss(Math.max(0, durationTicks - ticks) / 20)));
        if (ts != null && ts.def != null) {
            long left = Math.max(0, ts.def.timeLimitSeconds() * 20L - (ticks - ts.startedTick)) / 20;
            l.add(api.tr(id, "laser.sb.puzzle", ts.number,
                    api.tr(id, "laser.diff." + ts.def.difficulty().name().toLowerCase(Locale.ROOT))));
            l.add(api.tr(id, "laser.sb.left", ts.locked ? 0 : left));
            l.add(api.tr(id, "laser.sb.solved", ts.solved));
            l.add(api.tr(id, "laser.sb.hints", ts.hints, cfgInt("hints.max-per-puzzle", 3)));
        }
        l.add("");
        l.add(api.tr(id, "laser.sb.team", shownTeamPoints(team)));
        return l;
    }

    @Override
    protected Result finishGame() {
        List<String> ranked = book.rankTeams(teams.keySet());
        rankTeams(ranked);
        List<UUID> order = new ArrayList<>();
        for (String t : ranked) order.addAll(membersOf(t));
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "laser.results"));
            int i = 1;
            for (String t : ranked) {
                TeamState ts = teams.get(t);
                if (ts == null) continue;
                long avg = ts.solved > 0 ? ts.solveTicks / ts.solved / 20 : 0;
                v.sendMessage(api.tr(vid, "laser.result-line", i++, teamName(t), shownTeamPoints(t), ts.solved,
                        ts.byDifficulty[0], ts.byDifficulty[1], ts.byDifficulty[2], avg, ts.hintsTotal));
            }
        }
        String winner = ranked.isEmpty() ? "-" : teamName(ranked.get(0));
        UUID mvp = order.isEmpty() ? null : order.get(0);
        return new Result(winner, mvp, mvp != null ? nameOf(mvp) : null, order);
    }

    @Override
    protected void cleanupGame() {
        for (TeamState ts : teams.values()) { if (ts.view != null) ts.view.clear(); if (ts.robot != null) ts.robot.remove(); }
        if (moon != null) { moon.remove(); moon = null; }
        for (UUID id : red) { Player p = Bukkit.getPlayer(id); if (p != null) p.setWorldBorder(null); }
        red.clear();
        if (fx != null) { fx.clear(); fx = null; }
        mirrorAt.clear();
        teams.clear();
    }
}
