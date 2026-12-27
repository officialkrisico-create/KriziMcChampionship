package nl.kmc.maze;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.PointAward;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.game.api.arcade.RaceLogic;
import nl.kmc.game.api.arcade.TemporaryBlocks;
import nl.kmc.maze.MazeBuilder.Plot;
import nl.kmc.maze.MazeGenerator.Params;
import nl.kmc.maze.MazeLayout.Cell;
import nl.kmc.maze.MazeLayout.Dir;
import nl.kmc.maze.MazeLayout.Gate;
import nl.kmc.maze.MazeLayout.GateType;
import nl.kmc.maze.ObjectiveBoard.Objective;
import nl.kmc.maze.RoleAssigner.Role;
import nl.kmc.stats.service.StatisticsService;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Maze Protocol: every team runs the same seeded, multilevel maze in a plot of its own. The team's four roles see
 * different things — the Scout the clue boards, the Engineer the switch panels, the Runner the items, the Navigator
 * the map — so nobody can solve it alone and the team has to talk. The maze comes from {@link MazeGenerator} and is
 * proven solvable by {@link MazeVerifier}; the objectives are tracked by an {@link ObjectiveBoard} per team, so
 * nothing is unlocked or paid twice. Everything built is recorded in {@link TemporaryBlocks} and removed at the end.
 */
public final class MazeProtocolManager extends ArcadeGameManager {

    private enum HookKind { GATE, LAMP, LEVER, SECRET }

    private record Hook(String team, HookKind kind, int a, int b) { }

    /** A hidden-by-default display that only some roles are shown (null roles = everybody on the team). */
    private record Disp(Entity entity, Set<Role> roles) { }

    /** Everything that belongs to one team during a run. */
    private static final class TeamRun {
        final String id;
        final Plot plot;
        List<UUID> members = new ArrayList<>();
        Map<UUID, Set<Role>> roles = new LinkedHashMap<>();
        ObjectiveBoard board;
        boolean[] gateOpen;
        boolean[] gateMistake;
        int[] lampProgress;
        int[] plateHold;
        long[] timedUntil;
        final Map<Integer, List<Block>> plugs = new HashMap<>();
        final Map<Cell, List<Block>> secretPlugs = new HashMap<>();
        final Map<Cell, Integer> secretIndex = new HashMap<>();
        boolean[] secretOpen;
        final List<Disp> displays = new ArrayList<>();
        final Map<String, Disp> itemMarkers = new HashMap<>();      // "key:2" / "power:3" -> its marker
        final Map<UUID, Set<String>> held = new HashMap<>();
        final Map<UUID, Long> liftReady = new HashMap<>();
        final Map<Integer, Block[]> lamps = new HashMap<>();
        long penaltyTicks;
        int mistakes;
        long finishTick = -1;
        long lastProgress;
        int gatesDone;
        long exitHintAt;
        Location lastSafe;

        TeamRun(String id, Plot plot) { this.id = id; this.plot = plot; }

        boolean finished() { return finishTick >= 0; }
        long finalTicks() { return finishTick + penaltyTicks; }
    }

    private final MazeProtocolPlugin plugin;
    private final TemporaryBlocks blocks = new TemporaryBlocks();
    private final Map<String, TeamRun> runs = new LinkedHashMap<>();
    private final Map<Long, Hook> hooks = new HashMap<>();
    private MazeLayout layout;
    private long durationTicks;
    private NamespacedKey itemKey, mapKey;

    public MazeProtocolManager(MazeProtocolPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§3§lMAZE PROTOCOL"; }
    @Override protected String introSubKey() { return "@maze.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@maze.tut.1", "@maze.tut.2", "@maze.tut.3", "@maze.tut.4", "@maze.tut.5", "@maze.tut.6", "@maze.tut.7");
    }
    @Override protected Combat combat() { return Combat.NONE; }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>(plugin.configProblems());
        int teams = Math.max(1, distinctOnlineTeams());
        int have = arena.locs("plots").size();
        if (have < teams) p.add("er zijn " + teams + " teams maar maar " + have + " plots (/maze plot add)");
        return p;
    }

    private int distinctOnlineTeams() {
        Set<String> ids = new HashSet<>();
        for (Player pl : Bukkit.getOnlinePlayers()) {
            try {
                var t = api.teams().getTeamByPlayer(pl.getUniqueId());
                ids.add(t.isPresent() ? t.get().getId() : "solo_" + pl.getUniqueId());
            } catch (Throwable ignored) { ids.add("solo_" + pl.getUniqueId()); }
        }
        return ids.size();
    }

    @Override protected List<Location> spawnPoints() { return arena.locs("plots"); }

    @Override
    protected Location flyoverCenter() {
        var l = arena.locs("plots");
        if (l.isEmpty()) return null;
        return l.get(0).clone().add(MazeBuilder.PITCH * plugin.mazeWidth() / 2.0, 14, MazeBuilder.PITCH * plugin.mazeDepth() / 2.0);
    }

    @Override
    protected void prepareGame() {
        var cfg = gamePlugin.getConfig();
        itemKey = new NamespacedKey(gamePlugin, "maze_item");
        mapKey = new NamespacedKey(gamePlugin, "maze_map");
        runs.clear();
        hooks.clear();

        int minSize = Integer.MAX_VALUE;
        for (String t : activeTeams()) minSize = Math.min(minSize, membersOf(t).size());
        long seed = cfg.getLong("maze.seed", 0) != 0 ? cfg.getLong("maze.seed", 0) : new Random().nextLong();
        layout = MazeGenerator.generateVerified(seed, plugin.params(minSize <= 1), cfg.getInt("maze.tries", 80));
        if (layout == null) {
            log.severe("Maze Protocol: could not generate a solvable maze for these settings");
            end();
            return;
        }
        durationTicks = cfg.getInt("game.max-seconds", 330) * 20L;

        List<Location> plots = arena.locs("plots");
        List<String> teams = activeTeams();
        for (int i = 0; i < teams.size(); i++) {
            Location o = plots.get(i % plots.size());
            Plot plot = new Plot(o.getWorld(), o.getBlockX(), o.getBlockY(), o.getBlockZ());
            TeamRun t = new TeamRun(teams.get(i), plot);
            runs.put(t.id, t);
            setUp(t);
        }
    }

    /** Builds one team's maze and everything in it, and gives the team its roles. */
    private void setUp(TeamRun t) {
        MazeLayout m = layout;
        var built = MazeBuilder.build(blocks, t.plot, m);
        t.plugs.putAll(built.gatePlugs());
        t.secretPlugs.putAll(built.secretPlugs());

        // objectives
        List<Objective> objs = new ArrayList<>();
        for (Gate g : m.gates) objs.add(new Objective("gate:" + g.index, true, g.index == 0 ? List.of() : List.of("gate:" + (g.index - 1))));
        objs.add(new Objective("exit", true, m.gates.isEmpty() ? List.of() : List.of("gate:" + (m.gates.size() - 1))));
        int j = 0;
        for (Cell room : m.secret.keySet()) { t.secretIndex.put(room, j); objs.add(new Objective("bonus:" + j, false, List.of())); j++; }
        t.board = new ObjectiveBoard(objs);
        t.gateOpen = new boolean[m.gates.size()];
        t.gateMistake = new boolean[m.gates.size()];
        t.lampProgress = new int[m.gates.size()];
        t.plateHold = new int[m.gates.size()];
        t.timedUntil = new long[m.gates.size()];
        t.secretOpen = new boolean[m.secret.size()];

        // members and roles
        t.members = new ArrayList<>(membersOf(t.id));
        t.roles = RoleAssigner.assign(t.members, plugin.rolePolicy(t.members.size()), layout.seed ^ t.id.hashCode());

        // the gates and what belongs to them
        for (Gate g : m.gates) placeGate(t, g);
        for (var en : m.secret.entrySet()) {
            Cell room = en.getKey();
            for (Block b : t.secretPlugs.get(room)) hooks.put(key(b), new Hook(t.id, HookKind.SECRET, t.secretIndex.get(room), 0));
        }
        Location start = t.plot.stand(m.start);
        t.lastSafe = start;
        // label the start and the exit for everybody
        label(t, t.plot.stand(m.start).add(0, 1.3, 0), "§a§lSTART", null);
        label(t, t.plot.stand(m.exit).add(0, 1.3, 0), "§6§lUITGANG", null);

        for (UUID id : t.members) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                GamePlayerUtil.safeTeleport(p, start);
                GamePlayerUtil.freezePlayer(p, 20 * 60);
            }
        }
        refreshVisibility(t);
    }

    private static final String[] COLORS = {"§crode", "§9blauwe", "§agroene", "§egele", "§5paarse", "§6oranje", "§bcyane"};

    private static String colorName(int gate) { return COLORS[gate % COLORS.length]; }

    private void placeGate(TeamRun t, Gate g) {
        Plot pl = t.plot;
        List<Block> plug = t.plugs.get(g.index);
        for (Block b : plug) hooks.put(key(b), new Hook(t.id, HookKind.GATE, g.index, 0));
        Block mid = plug.get(4);
        String name = switch (g.type) {
            case KEY -> "§cSLOT §7(" + colorName(g.index) + " §7sleutel)";
            case CODE -> "§5CODESLOT §7(Engineer: toetsenbord)";
            case SWITCHES -> "§3SCHAKELPOORT §7(Engineer: schakelaars)";
            case PLATES -> "§aDRUKPLATEN §7(twee tegelijk)";
            case POWER -> "§eSTROOMSLOT §7(energiecel)";
            case TIMED -> "§6TIJDPOORT §7(hendel, " + g.seconds + " s)";
            case BRIDGE -> "§9BRUG §7(hendel)";
        };
        label(t, mid.getLocation().add(0.5, 1.6, 0.5), "§f§lPOORT " + (g.index + 1) + "\n" + name, null);

        switch (g.type) {
            case KEY -> {
                Cell c = g.cells.get(0);
                marker(t, "key:" + g.index, pl.stand(c).add(0, 0.6, 0), Material.TRIPWIRE_HOOK,
                        "§e" + capital(colorName(g.index)) + " sleutel", Set.of(Role.RUNNER));
            }
            case POWER -> {
                Cell c = g.cells.get(0);
                marker(t, "power:" + g.index, pl.stand(c).add(0, 0.6, 0), Material.AMETHYST_SHARD, "§eEnergiecel", Set.of(Role.RUNNER));
            }
            case CODE -> {
                for (int i = 0; i < 3; i++) {
                    Cell c = g.cells.get(i);
                    label(t, pl.stand(c).add(0, 1.2, 0), "§dCode-cijfer " + (i + 1) + " van 3 §8(poort " + (g.index + 1) + ")\n§f§l" + g.code[i], Set.of(Role.SCOUT));
                }
            }
            case SWITCHES -> {
                Cell room = g.cells.get(0), clue = g.cells.get(1);
                Block[] lamps = new Block[3];
                // the lamps sit IN a closed wall of the room (middle height), never in a passage and never in the middle
                // of the room where they would be a barrier; a room with four passages uses the north wall anyway
                MazeLayout.Dir wall = MazeLayout.Dir.N;
                for (MazeLayout.Dir dir : new MazeLayout.Dir[]{MazeLayout.Dir.N, MazeLayout.Dir.S, MazeLayout.Dir.W, MazeLayout.Dir.E})
                    if (!layout.open(room, dir)) { wall = dir; break; }
                for (int i = 0; i < 3; i++) {
                    int lx = pl.cellX(room.x()), lz = pl.cellZ(room.z());
                    switch (wall) {
                        case N -> { lx += -1 + i; lz -= 2; }
                        case S -> { lx += -1 + i; lz += 2; }
                        case W -> { lx -= 2; lz += -1 + i; }
                        default -> { lx += 2; lz += -1 + i; }
                    }
                    Block b = pl.block(lx, pl.baseY(room.f()) + 2, lz);
                    blocks.set(b, Material.REDSTONE_LAMP);
                    lamps[i] = b;
                    hooks.put(key(b), new Hook(t.id, HookKind.LAMP, g.index, i));
                    label(t, b.getLocation().add(0.5, 1.4, 0.5), "§b§l" + (char) ('A' + i) + " §8(poort " + (g.index + 1) + ")", Set.of(Role.ENGINEER));
                }
                t.lamps.put(g.index, lamps);
                StringBuilder seq = new StringBuilder();
                for (int i = 0; i < 3; i++) seq.append(i > 0 ? " §7→ " : "").append("§f§l").append((char) ('A' + g.order[i]));
                label(t, pl.stand(clue).add(0, 1.2, 0), "§bSchakelvolgorde §8(poort " + (g.index + 1) + ")\n" + seq, Set.of(Role.SCOUT));
            }
            case PLATES -> {
                for (int i = 0; i < 2; i++) {
                    Cell c = g.cells.get(i);
                    Block b = pl.block(pl.cellX(c.x()), pl.baseY(c.f()) + 1, pl.cellZ(c.z()));
                    blocks.set(b, Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
                    label(t, b.getLocation().add(0.5, 1.2, 0.5), "§aDrukplaat " + (char) ('A' + i) + " §8(poort " + (g.index + 1) + ")", Set.of(Role.SCOUT, Role.RUNNER));
                }
            }
            case TIMED, BRIDGE -> {
                Cell c = g.cells.get(0);
                Block b = pl.block(pl.cellX(c.x()), pl.baseY(c.f()) + 1, pl.cellZ(c.z()));
                blocks.set(b, Material.REDSTONE_LAMP);
                t.lamps.put(g.index, new Block[]{b});
                hooks.put(key(b), new Hook(t.id, HookKind.LEVER, g.index, 0));
                label(t, b.getLocation().add(0.5, 1.4, 0.5), (g.type == GateType.TIMED ? "§6Hendel tijdpoort " : "§9Hendel brug ") + (g.index + 1), Set.of(Role.ENGINEER));
            }
        }
    }

    private static String capital(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == '§') i += 2;
        return s.substring(0, i) + (i < s.length() ? Character.toUpperCase(s.charAt(i)) + s.substring(i + 1) : "");
    }

    private static long key(Block b) {
        return ((long) (b.getX() & 0x3FFFFFF) << 38) | ((long) (b.getZ() & 0x3FFFFFF) << 12) | (b.getY() & 0xFFFL);
    }

    // ── Displays (some only for some roles) ───────────────────────────────────

    private void label(TeamRun t, Location at, String text, Set<Role> roles) {
        World w = at.getWorld();
        TextDisplay td = w.spawn(at, TextDisplay.class, d -> {
            d.text(LegacyComponentSerializer.legacySection().deserialize(text));
            d.setBillboard(Display.Billboard.CENTER);
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setViewRange(0.4f);
        });
        t.displays.add(new Disp(td, roles));
    }

    private void marker(TeamRun t, String id, Location at, Material m, String name, Set<Role> roles) {
        ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(m));
            e.setBillboard(Display.Billboard.CENTER);
            e.setPersistent(false);
            e.setVisibleByDefault(false);
            e.setGlowing(true);
            e.setViewRange(0.4f);
        });
        Disp disp = new Disp(d, roles);
        t.displays.add(disp);
        t.itemMarkers.put(id, disp);
        label(t, at.clone().add(0, 0.7, 0), name, roles);
    }

    /** Hides every display from the team, then shows each one to the members whose role may see it. */
    private void refreshVisibility(TeamRun t) {
        for (Disp d : t.displays) {
            if (!d.entity().isValid()) continue;
            for (UUID id : t.members) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                boolean allowed = d.roles() == null || d.roles().stream().anyMatch(r -> RoleAssigner.has(t.roles, id, r));
                try {
                    if (allowed) p.showEntity(gamePlugin, d.entity()); else p.hideEntity(gamePlugin, d.entity());
                } catch (Throwable ignored) { }
            }
        }
    }

    // ── Starting ──────────────────────────────────────────────────────────────

    @Override
    protected void beginPlay() {
        for (TeamRun t : runs.values()) {
            for (UUID id : t.members) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                GamePlayerUtil.unfreezePlayer(p);
                p.getInventory().clear();
                p.setGameMode(GameMode.ADVENTURE);
                giveRoleItems(t, p);
                announceRoles(t, p);
            }
            refreshVisibility(t);
        }
    }

    private void giveRoleItems(TeamRun t, Player p) {
        if (RoleAssigner.has(t.roles, p.getUniqueId(), Role.NAVIGATOR)) {
            ItemStack map = new ItemStack(Material.FILLED_MAP);
            ItemMeta m = map.getItemMeta();
            m.setDisplayName(tr(p.getUniqueId(), "maze.map.item"));
            m.setLore(List.of(tr(p.getUniqueId(), "maze.map.lore")));
            m.getPersistentDataContainer().set(mapKey, PersistentDataType.BYTE, (byte) 1);
            map.setItemMeta(m);
            p.getInventory().setItem(4, map);
        }
    }

    private void announceRoles(TeamRun t, Player p) {
        UUID id = p.getUniqueId();
        Set<Role> mine = t.roles.getOrDefault(id, Set.of());
        StringBuilder names = new StringBuilder();
        for (Role r : mine) names.append(names.length() > 0 ? "§7 + " : "").append(tr(id, "maze.role." + r.name().toLowerCase(Locale.ROOT) + ".name"));
        p.sendTitle(names.toString(), tr(id, "maze.role.sub"), 5, 70, 15);
        p.sendMessage(tr(id, "maze.role.header", names.toString()));
        for (Role r : mine) p.sendMessage(tr(id, "maze.role." + r.name().toLowerCase(Locale.ROOT) + ".desc"));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.4f);
    }

    /** {@code /mazerole}: the player's roles again. */
    public void showRole(Player p) {
        TeamRun t = runOf(p.getUniqueId());
        if (t == null || !live) { p.sendMessage(tr(p.getUniqueId(), "maze.no-game")); return; }
        announceRoles(t, p);
    }

    private TeamRun runOf(UUID id) { return runs.get(teamOf.get(id)); }

    // ── Admin tools for testing: the solution and teleports (/maze solution, /maze tp) ───────────────

    private static String where(Cell c) { return "§7(verd. " + (c.f() + 1) + ", x " + c.x() + ", z " + c.z() + ")§f"; }

    /** Everything a tester needs: the codes, the lamp order, where the keys and clues lie. Empty when no maze is built. */
    public List<String> solution(MazeLayout m) {
        List<String> out = new ArrayList<>();
        if (m == null) return out;
        out.add("§6§l═══ Oplossing — seed " + m.seed + " ═══");
        out.add("§7Start " + where(m.start) + " §7→ uitgang " + where(m.exit) + " §8(§f/maze tp start§8, §f/maze tp exit§8)");
        for (Gate g : m.gates) {
            String head = "§e§lPoort " + (g.index + 1) + " §f" + g.type + " §8— ";
            switch (g.type) {
                case KEY -> out.add(head + "§fsleutel ligt in " + where(g.cells.get(0)) + " §8(§f/maze tp gate " + (g.index + 1) + "§8)");
                case POWER -> out.add(head + "§fenergiecel ligt in " + where(g.cells.get(0)) + " §8(§f/maze tp gate " + (g.index + 1) + "§8)");
                case CODE -> {
                    out.add(head + "§fcode §a§l" + g.code[0] + " " + g.code[1] + " " + g.code[2] + " §7(in deze volgorde op het toetsenbord)");
                    for (int i = 0; i < 3; i++)
                        out.add("   §7cijfer " + (i + 1) + " = §a§l" + g.code[i] + " §7in " + where(g.cells.get(i)) + " §8(§f/maze tp gate " + (g.index + 1) + " " + (i + 1) + "§8)");
                }
                case SWITCHES -> {
                    out.add(head + "§flampen in de volgorde §a§l" + (char) ('A' + g.order[0]) + " → " + (char) ('A' + g.order[1]) + " → " + (char) ('A' + g.order[2]));
                    out.add("   §7lampenkamer " + where(g.cells.get(0)) + " §8(§f/maze tp gate " + (g.index + 1) + " 1§8) §7| aanwijzing in " + where(g.cells.get(1)) + " §8(§f/maze tp gate " + (g.index + 1) + " 2§8)");
                }
                case PLATES -> out.add(head + "§ftwee drukplaten tegelijk, in " + where(g.cells.get(0)) + " §7en " + where(g.cells.get(1)));
                case TIMED -> out.add(head + "§fhendel in " + where(g.cells.get(0)) + " §7(de poort blijft " + g.seconds + " s open)");
                case BRIDGE -> out.add(head + "§fhendel in " + where(g.cells.get(0)));
            }
        }
        int i = 1;
        for (Cell room : m.secret.keySet()) out.add("§d§lGeheime kamer " + (i++) + " §fin " + where(room) + " §8(§f/maze tp secret " + (i - 1) + "§8)");
        return out;
    }

    /** {@code /maze solution}: of the maze that is built now. */
    public List<String> solution() { return solution(layout); }

    /**
     * {@code /maze tp start|exit|gate <n> [k]|secret <n>}: puts an admin in a cell of his team's maze (the first one when he
     * has no team). Only while a maze is built. @return a message
     */
    public String teleportTo(Player p, String[] a) {
        if (layout == null || runs.isEmpty()) return "§cEr is nu geen doolhof gebouwd: start een testronde (/maze start dry).";
        TeamRun t = runOf(p.getUniqueId());
        if (t == null) t = runs.values().iterator().next();
        if (a.length < 2) return "§cGebruik: /maze tp <start|exit|gate <n> [k]|secret <n>>";
        Cell target = null;
        switch (a[1].toLowerCase(Locale.ROOT)) {
            case "start" -> target = layout.start;
            case "exit" -> target = layout.exit;
            case "gate" -> {
                int n = a.length > 2 ? parse(a[2]) : 0;
                if (n < 1 || n > layout.gates.size()) return "§cPoort 1-" + layout.gates.size() + ".";
                Gate g = layout.gates.get(n - 1);
                int k = a.length > 3 ? parse(a[3]) : 1;
                target = g.cells.isEmpty() ? g.edge.a() : g.cells.get(Math.max(0, Math.min(g.cells.size() - 1, k - 1)));
            }
            case "secret" -> {
                int n = a.length > 2 ? parse(a[2]) : 1;
                int i = 1;
                for (Cell room : layout.secret.keySet()) if (i++ == n) target = room;
                if (target == null) return "§cGeen geheime kamer " + n + ".";
            }
            default -> { return "§cGebruik: /maze tp <start|exit|gate <n> [k]|secret <n>>"; }
        }
        p.teleport(t.plot.stand(target));
        return "§aJe staat in " + where(target) + "§a van het doolhof van team " + t.id + ".";
    }

    private static int parse(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; } }

    // ── The loop ──────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        for (TeamRun t : runs.values()) {
            if (t.finished()) continue;
            tickTeam(t);
        }
        if (ticks % 20 == 0) refreshOpenMaps();
        long left = Math.max(0, durationTicks - ticks) / 20;
        long done = runs.values().stream().filter(TeamRun::finished).count();
        bar("§3§lMAZE PROTOCOL §8| §e" + RaceLogic.clock(Math.max(0, durationTicks - ticks)) + " §8| §a" + done + "/" + runs.size() + " ✔",
                1.0 - (double) ticks / Math.max(1, durationTicks), left <= 30 ? BarColor.RED : BarColor.BLUE);
        boolean allDone = true;
        for (TeamRun t : runs.values()) if (!t.finished() && anyoneLeft(t)) { allDone = false; break; }
        if (allDone || ticks >= durationTicks) end();
    }

    private boolean anyoneLeft(TeamRun t) {
        for (UUID id : t.members) if (!gone.contains(id)) return true;
        return false;
    }

    private void tickTeam(TeamRun t) {
        MazeLayout m = layout;
        List<Player> active = new ArrayList<>();
        for (UUID id : t.members) {
            if (gone.contains(id) || !isActive(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p != null) active.add(p);
        }
        for (Player p : active) {
            Location l = p.getLocation();
            if (!t.plot.contains(l, m)) {                        // never out of the maze
                GamePlayerUtil.safeTeleport(p, t.lastSafe);
                continue;
            }
            if (p.isOnGround()) t.lastSafe = l.clone();
            liftCheck(t, p, l);
            pickUp(t, p, l);
            Cell c = t.plot.cellAt(l, m);
            if (c == null) continue;
            bonusCheck(t, c);
            passCheck(t, p, c);
        }
        platesCheck(t, active);
        timedCheck(t);
        exitCheck(t, active);
    }

    private void liftCheck(TeamRun t, Player p, Location l) {
        if (m().lifts.isEmpty()) return;
        long ready = t.liftReady.getOrDefault(p.getUniqueId(), 0L);
        if (ready > ticks) return;
        Cell c = t.plot.cellAt(l, m());
        if (c == null) return;
        Location pad = t.plot.stand(c);
        if (Math.abs(l.getX() - pad.getX()) > 1.0 || Math.abs(l.getZ() - pad.getZ()) > 1.0 || Math.abs(l.getY() - pad.getY()) > 0.6) return;
        Cell to = null;
        if (m().hasLiftUp(c)) to = new Cell(c.f() + 1, c.x(), c.z());
        else if (m().hasLiftDown(c)) to = new Cell(c.f() - 1, c.x(), c.z());
        if (to == null) return;
        t.liftReady.put(p.getUniqueId(), ticks + 60);
        Location dest = t.plot.stand(to);
        dest.setYaw(l.getYaw());
        p.setFallDistance(0f);
        p.teleport(dest);
        p.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.2);
        p.playSound(dest, Sound.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.5f);
        actionBar(p, tr(p.getUniqueId(), "maze.lift", to.f() + 1));
    }

    private MazeLayout m() { return layout; }

    /** A Runner walks into an item marker and takes it. */
    private void pickUp(TeamRun t, Player p, Location l) {
        UUID id = p.getUniqueId();
        if (!RoleAssigner.has(t.roles, id, Role.RUNNER)) return;
        for (var en : new ArrayList<>(t.itemMarkers.entrySet())) {
            Entity e = en.getValue().entity();
            if (!e.isValid() || e.getWorld() != l.getWorld() || e.getLocation().distanceSquared(l) > 2.2 * 2.2) continue;
            String item = en.getKey();
            int gate = Integer.parseInt(item.substring(item.indexOf(':') + 1));
            if (t.gateOpen[gate]) continue;
            t.itemMarkers.remove(item);
            e.remove();
            t.held.computeIfAbsent(id, k -> new HashSet<>()).add(item);
            p.getInventory().addItem(itemStack(id, item));
            actionBar(p, tr(id, "maze.item-taken", itemName(id, item)));
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.3f);
            t.lastProgress = ticks;
        }
    }

    private String itemName(UUID id, String item) {
        int gate = Integer.parseInt(item.substring(item.indexOf(':') + 1));
        return item.startsWith("key:") ? capital(colorName(gate)) + " sleutel" : "§eEnergiecel";
    }

    private ItemStack itemStack(UUID id, String item) {
        ItemStack it = new ItemStack(item.startsWith("key:") ? Material.TRIPWIRE_HOOK : Material.AMETHYST_SHARD);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(itemName(id, item) + " §8(poort " + (Integer.parseInt(item.substring(item.indexOf(':') + 1)) + 1) + ")");
        meta.setLore(List.of(tr(id, "maze.item.lore")));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, item);
        it.setItemMeta(meta);
        return it;
    }

    private String itemOf(ItemStack it) {
        if (it == null || !it.hasItemMeta() || itemKey == null) return null;
        return it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    // ── Gates ─────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (!live || !getState().isRunning()) return;
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        TeamRun t = runOf(id);
        if (t == null || !isParticipant(id)) return;
        ItemStack held = e.getItem();
        if ((e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) && held != null
                && held.getType() == Material.FILLED_MAP && held.hasItemMeta() && mapKey != null
                && held.getItemMeta().getPersistentDataContainer().has(mapKey, PersistentDataType.BYTE)) {
            e.setCancelled(true);
            openMap(p, t, Math.max(0, Math.min(layout.floors - 1, floorOf(t, p))));
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Hook h = hooks.get(key(e.getClickedBlock()));
        if (h == null) return;
        e.setCancelled(true);
        if (!h.team().equals(t.id)) return;
        switch (h.kind()) {
            case GATE -> useGate(t, p, layout.gates.get(h.a()), held);
            case LAMP -> useLamp(t, p, layout.gates.get(h.a()), h.b());
            case LEVER -> useLever(t, p, layout.gates.get(h.a()));
            case SECRET -> useSecret(t, p, h.a());
        }
    }

    private int floorOf(TeamRun t, Player p) {
        Cell c = t.plot.cellAt(p.getLocation(), layout);
        return c == null ? 0 : c.f();
    }

    private boolean needRole(TeamRun t, Player p, Role r) {
        if (RoleAssigner.has(t.roles, p.getUniqueId(), r)) return true;
        actionBar(p, tr(p.getUniqueId(), "maze.need-role", tr(p.getUniqueId(), "maze.role." + r.name().toLowerCase(Locale.ROOT) + ".name")));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.9f);
        return false;
    }

    private void useGate(TeamRun t, Player p, Gate g, ItemStack held) {
        UUID id = p.getUniqueId();
        if (t.gateOpen[g.index]) return;
        switch (g.type) {
            case KEY, POWER -> {
                String want = (g.type == GateType.KEY ? "key:" : "power:") + g.index;
                if (!want.equals(itemOf(held))) {
                    actionBar(p, tr(id, g.type == GateType.KEY ? "maze.gate.need-key" : "maze.gate.need-power", capital(colorName(g.index))));
                    p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.9f);
                    return;
                }
                held.setAmount(held.getAmount() - 1);
                Set<String> hs = t.held.get(id);
                if (hs != null) hs.remove(want);
                openGate(t, g, p, true);
            }
            case CODE -> {
                if (!needRole(t, p, Role.ENGINEER)) return;
                p.openInventory(new Keypad(t.id, g.index).getInventory());
            }
            case SWITCHES -> actionBar(p, tr(id, "maze.gate.info-switches"));
            case PLATES -> actionBar(p, tr(id, "maze.gate.info-plates"));
            case TIMED, BRIDGE -> actionBar(p, tr(id, "maze.gate.info-lever"));
        }
    }

    private void useLamp(TeamRun t, Player p, Gate g, int lamp) {
        if (t.gateOpen[g.index] || !needRole(t, p, Role.ENGINEER)) return;
        UUID id = p.getUniqueId();
        int step = t.lampProgress[g.index];
        Block[] lamps = t.lamps.get(g.index);
        if (g.order[step] == lamp) {
            t.lampProgress[g.index] = step + 1;
            setLamp(lamps[lamp], true);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 0.8f + 0.3f * step);
            if (step + 1 >= 3) openGate(t, g, p, true);
        } else {
            t.lampProgress[g.index] = 0;
            for (Block b : lamps) setLamp(b, false);
            mistake(t, g, p, "maze.wrong-order");
        }
    }

    private void setLamp(Block b, boolean on) {
        if (b == null) return;
        var data = Bukkit.createBlockData(Material.REDSTONE_LAMP);
        if (data instanceof Lightable l) l.setLit(on);
        blocks.setData(b, data);
    }

    private void useLever(TeamRun t, Player p, Gate g) {
        if (t.gateOpen[g.index] || !needRole(t, p, Role.ENGINEER)) return;
        Block[] lamp = t.lamps.get(g.index);
        setLamp(lamp[0], true);
        if (g.type == GateType.BRIDGE) { openGate(t, g, p, true); return; }
        // timed: the passage is open for a while; it counts as done when somebody gets through
        if (t.timedUntil[g.index] > ticks) return;
        t.timedUntil[g.index] = ticks + g.seconds * 20L;
        for (Block b : t.plugs.get(g.index)) blocks.set(b, Material.AIR);
        for (UUID id : t.members) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) { actionBar(m, tr(id, "maze.timed-open", g.seconds)); m.playSound(m.getLocation(), Sound.BLOCK_PISTON_EXTEND, 1f, 1.2f); }
        }
    }

    private void useSecret(TeamRun t, Player p, int idx) {
        if (t.secretOpen[idx] || !needRole(t, p, Role.SCOUT)) return;
        t.secretOpen[idx] = true;
        for (var en : t.secretIndex.entrySet()) {
            if (en.getValue() != idx) continue;
            for (Block b : t.secretPlugs.get(en.getKey())) { hooks.remove(key(b)); blocks.set(b, Material.AIR); }
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_STONE_BREAK, 1f, 0.7f);
        p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 25, 0.6, 0.6, 0.6, 0, Material.STONE_BRICKS.createBlockData());
        actionBar(p, tr(p.getUniqueId(), "maze.secret-open"));
    }

    private void mistake(TeamRun t, Gate g, Player by, String key) {
        int secs = gamePlugin.getConfig().getInt("penalty.wrong-attempt-seconds", 5);
        t.penaltyTicks += secs * 20L;
        t.mistakes++;
        t.gateMistake[g.index] = true;
        for (UUID id : t.members) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) { m.sendMessage(tr(id, key, secs)); m.playSound(m.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f); }
        }
    }

    /** The plug goes away; the objective of the gate is completed unless it is a timed gate (that waits for a pass). */
    private void openGate(TeamRun t, Gate g, Player by, boolean complete) {
        if (t.gateOpen[g.index]) return;
        t.gateOpen[g.index] = true;
        for (Block b : t.plugs.get(g.index)) { hooks.remove(key(b)); blocks.set(b, Material.AIR); }
        Location mid = t.plugs.get(g.index).get(4).getLocation().add(0.5, 0.5, 0.5);
        mid.getWorld().spawnParticle(Particle.FIREWORK, mid, 40, 0.8, 0.8, 0.8, 0.05);
        mid.getWorld().playSound(mid, Sound.BLOCK_IRON_DOOR_OPEN, 1.2f, 1f);
        mid.getWorld().playSound(mid, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
        if (complete) completeGate(t, g, by);
    }

    private void completeGate(TeamRun t, Gate g, Player by) {
        var unlocked = t.board.complete("gate:" + g.index);
        if (unlocked == null) return;
        t.gatesDone++;
        t.lastProgress = ticks;
        var cfg = gamePlugin.getConfig();
        awardShared("gate:" + t.id + ":" + g.index, t.id, t.members, cfg.getInt("points.gate", 15), PointAward.Reason.OBJECTIVE, "gate");
        if (!t.gateMistake[g.index])
            awardShared("clean:" + t.id + ":" + g.index, t.id, t.members, cfg.getInt("points.clean-gate", 5), PointAward.Reason.BONUS, "clean");
        reportObjective(by != null ? by.getUniqueId() : null, t.id, nl.kmc.core.event.GameObjectiveEvent.Type.PUZZLE_SOLVED);
        for (UUID id : t.members) {
            Player m = Bukkit.getPlayer(id);
            if (m == null) continue;
            m.sendMessage(tr(id, "maze.gate-open", g.index + 1, t.gatesDone, layout.gates.size()));
            m.sendTitle("", tr(id, "maze.gate-open-title", g.index + 1), 0, 25, 8);
        }
    }

    // ── Plates, timed gates, passing, bonus rooms, exit ───────────────────────

    private void platesCheck(TeamRun t, List<Player> active) {
        for (Gate g : layout.gates) {
            if (g.type != GateType.PLATES || t.gateOpen[g.index]) continue;
            Set<UUID> onA = new HashSet<>(), onB = new HashSet<>();
            for (Player p : active) {
                Location l = p.getLocation();
                for (int i = 0; i < 2; i++) {
                    Cell c = g.cells.get(i);
                    if (l.getBlockX() == t.plot.cellX(c.x()) && l.getBlockZ() == t.plot.cellZ(c.z()) && l.getBlockY() == t.plot.baseY(c.f()) + 1)
                        (i == 0 ? onA : onB).add(p.getUniqueId());
                }
            }
            boolean both = false;
            for (UUID a : onA) for (UUID b : onB) if (!a.equals(b)) both = true;
            int need = gamePlugin.getConfig().getInt("game.plate-hold-ticks", 40);
            if (both) {
                t.plateHold[g.index] += STEP;
                for (Player p : active) actionBar(p, tr(p.getUniqueId(), "maze.plates-hold", Math.min(100, t.plateHold[g.index] * 100 / need)));
                if (t.plateHold[g.index] >= need) openGate(t, g, null, true);
            } else t.plateHold[g.index] = 0;
        }
    }

    /** The cell beyond a gate (the later one on the way to the exit). */
    private Cell beyond(Gate g) {
        return layout.path.indexOf(g.edge.a()) > layout.path.indexOf(g.edge.b()) ? g.edge.a() : g.edge.b();
    }

    private void passCheck(TeamRun t, Player p, Cell c) {
        for (Gate g : layout.gates) {
            if (!t.gateOpen[g.index] || t.board.done("gate:" + g.index)) continue;
            if (c.equals(beyond(g))) completeGate(t, g, p);
        }
    }

    private void timedCheck(TeamRun t) {
        for (Gate g : layout.gates) {
            if (g.type != GateType.TIMED || t.board.done("gate:" + g.index) || t.timedUntil[g.index] == 0) continue;
            if (t.timedUntil[g.index] > ticks) continue;
            // time is up: close the passage again unless somebody stands in it
            List<Block> plug = t.plugs.get(g.index);
            boolean occupied = false;
            for (UUID id : t.members) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                for (Block b : plug) if (p.getBoundingBox().overlaps(b.getBoundingBox().expand(0.1))) { occupied = true; break; }
                if (occupied) break;
            }
            if (occupied) { t.timedUntil[g.index] = ticks + 10; continue; }
            t.timedUntil[g.index] = 0;
            t.gateOpen[g.index] = false;
            for (Block b : plug) blocks.set(b, MazeBuilder.plugMaterial(g.type));
            Block[] lamp = t.lamps.get(g.index);
            if (lamp != null) setLamp(lamp[0], false);
            for (UUID id : t.members) {
                Player m = Bukkit.getPlayer(id);
                if (m != null) { actionBar(m, tr(id, "maze.timed-closed")); m.playSound(m.getLocation(), Sound.BLOCK_PISTON_CONTRACT, 1f, 0.9f); }
            }
        }
    }

    private void bonusCheck(TeamRun t, Cell c) {
        Integer idx = t.secretIndex.get(c);
        if (idx == null || !t.secretOpen[idx]) return;
        if (t.board.complete("bonus:" + idx) == null) return;
        t.lastProgress = ticks;
        awardShared("bonus:" + t.id + ":" + idx, t.id, t.members, gamePlugin.getConfig().getInt("points.bonus-room", 25), PointAward.Reason.BONUS, "bonus");
        for (UUID id : t.members) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) { m.sendMessage(tr(id, "maze.bonus-found")); m.playSound(m.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f); }
        }
    }

    private void exitCheck(TeamRun t, List<Player> active) {
        if (!t.board.available("exit")) {
            // somebody stands in the exit but gates are still shut (flown over, walked around): say which ones, instead of nothing happening
            if (ticks - t.exitHintAt >= 60) {
                for (Player p : active) {
                    if (!layout.exit.equals(t.plot.cellAt(p.getLocation(), layout))) continue;
                    StringBuilder missing = new StringBuilder();
                    for (Gate g : layout.gates) if (!t.board.done("gate:" + g.index)) missing.append(missing.length() > 0 ? ", " : "").append(g.index + 1);
                    if (missing.length() == 0) continue;
                    t.exitHintAt = ticks;
                    actionBar(p, tr(p.getUniqueId(), "maze.exit-locked", missing.toString()));
                    p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.8f);
                }
            }
            return;
        }
        int inside = 0;
        for (Player p : active) {
            Cell c = t.plot.cellAt(p.getLocation(), layout);
            if (layout.exit.equals(c)) inside++;
        }
        int needed = Math.min(Math.max(1, gamePlugin.getConfig().getInt("finish.members-needed", 1)), Math.max(1, active.size()));
        if (inside < needed) return;
        finishTeam(t);
    }

    private void finishTeam(TeamRun t) {
        if (t.board.complete("exit") == null) return;
        t.finishTick = ticks;
        int place = 1;
        for (TeamRun o : runs.values()) if (o != t && o.finished() && o.finalTicks() <= t.finalTicks()) place++;
        String time = RaceLogic.clock(t.finalTicks());
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (isParticipant(v.getUniqueId()))
                v.sendMessage(tr(v.getUniqueId(), "maze.finished", teamName(t.id), place, time));
        }
        for (UUID id : t.members) {
            Player m = Bukkit.getPlayer(id);
            if (m == null) continue;
            m.sendTitle(tr(id, "maze.finish.title", place), tr(id, "maze.finish.sub", time), 5, 60, 15);
            m.playSound(m.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            nl.kmc.core.Ghosts.apply(m);
        }
        try { for (UUID id : t.members) api.games().announceFinish(id, place, runs.size(), registration.getId()); } catch (Throwable ignored) { }
        reportObjective(null, t.id, nl.kmc.core.event.GameObjectiveEvent.Type.RACE_FINISHED);
    }

    // ── GUIs: the Navigator's map and the Engineer's keypad ───────────────────

    private final class MapView implements InventoryHolder {
        final String team;
        final int floor;
        private Inventory inv;
        MapView(String team, int floor) { this.team = team; this.floor = floor; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final class Keypad implements InventoryHolder {
        final String team;
        final int gate;
        final List<Integer> entered = new ArrayList<>();
        private final Inventory inv;
        Keypad(String team, int gate) {
            this.team = team; this.gate = gate;
            this.inv = Bukkit.createInventory(this, 36, "§5Codeslot — poort " + (gate + 1));
            redraw();
        }
        @Override public Inventory getInventory() { return inv; }

        void redraw() {
            inv.clear();
            for (int i = 0; i < 3; i++) {
                ItemStack it = new ItemStack(i < entered.size() ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE);
                ItemMeta m = it.getItemMeta();
                m.setDisplayName(i < entered.size() ? "§a§l" + entered.get(i) : "§7_");
                it.setItemMeta(m);
                inv.setItem(3 + i, it);
            }
            int[] slots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
            for (int d = 1; d <= 9; d++) inv.setItem(slots[d - 1], digit(d));
            inv.setItem(31, digit(0));
            ItemStack clear = new ItemStack(Material.RED_STAINED_GLASS_PANE);
            ItemMeta cm = clear.getItemMeta();
            cm.setDisplayName("§cWissen");
            clear.setItemMeta(cm);
            inv.setItem(32, clear);
        }

        private ItemStack digit(int d) {
            ItemStack it = new ItemStack(Material.WHITE_STAINED_GLASS_PANE, Math.max(1, d));
            ItemMeta m = it.getItemMeta();
            m.setDisplayName("§f§l" + d);
            it.setItemMeta(m);
            return it;
        }
    }

    private void openMap(Player p, TeamRun t, int floor) {
        MapView holder = new MapView(t.id, floor);
        holder.inv = Bukkit.createInventory(holder, 54, tr(p.getUniqueId(), "maze.map.title", floor + 1, layout.floors));
        p.openInventory(holder.getInventory());
        drawMap(holder, t, p);
    }

    private void refreshOpenMaps() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof MapView mv) {
                TeamRun t = runs.get(mv.team);
                if (t != null) drawMap(mv, t, p);
            }
        }
    }

    private static final String[] ARROWS = {"→", "↓", "←", "↑"};

    private void drawMap(MapView mv, TeamRun t, Player viewer) {
        MazeLayout m = layout;
        Inventory inv = mv.inv;
        UUID vid = viewer.getUniqueId();
        inv.clear();
        Map<Cell, Gate> nearGate = new HashMap<>();
        for (Gate g : m.gates) {
            Cell near = beyond(g).equals(g.edge.a()) ? g.edge.b() : g.edge.a();
            nearGate.put(near, g);
        }
        Map<Cell, String> rooms = new HashMap<>();
        Map<Cell, Material> roomIcon = new HashMap<>();
        for (Gate g : m.gates) {
            if (t.gateOpen[g.index]) continue;
            String tag = "poort " + (g.index + 1);
            switch (g.type) {
                case KEY -> { rooms.put(g.cells.get(0), "§eSleutelkamer §8(" + tag + ")"); roomIcon.put(g.cells.get(0), Material.TRIPWIRE_HOOK); }
                case POWER -> { rooms.put(g.cells.get(0), "§eEnergiekamer §8(" + tag + ")"); roomIcon.put(g.cells.get(0), Material.AMETHYST_SHARD); }
                case CODE -> { for (Cell c : g.cells) { rooms.put(c, "§dRaadselkamer §8(" + tag + ")"); roomIcon.put(c, Material.PAPER); } }
                case SWITCHES -> {
                    rooms.put(g.cells.get(0), "§bSchakelkamer §8(" + tag + ")"); roomIcon.put(g.cells.get(0), Material.REDSTONE_LAMP);
                    rooms.put(g.cells.get(1), "§dRaadselkamer §8(" + tag + ")"); roomIcon.put(g.cells.get(1), Material.PAPER);
                }
                case PLATES -> { for (Cell c : g.cells) { rooms.put(c, "§aDrukplaatkamer §8(" + tag + ")"); roomIcon.put(c, Material.HEAVY_WEIGHTED_PRESSURE_PLATE); } }
                case TIMED, BRIDGE -> { rooms.put(g.cells.get(0), "§9Hendelkamer §8(" + tag + ")"); roomIcon.put(g.cells.get(0), Material.LEVER); }
            }
        }
        Set<Cell> scouts = new HashSet<>();
        Map<Cell, String> scoutNames = new HashMap<>();
        for (UUID id : t.members) {
            if (!RoleAssigner.has(t.roles, id, Role.SCOUT)) continue;
            Player sp = Bukkit.getPlayer(id);
            if (sp == null) continue;
            Cell c = t.plot.cellAt(sp.getLocation(), m);
            if (c != null) { scouts.add(c); scoutNames.put(c, sp.getName()); }
        }
        for (int z = 0; z < m.d; z++) {
            for (int x = 0; x < m.w; x++) {
                Cell c = new Cell(mv.floor, x, z);
                Material icon = Material.LIGHT_GRAY_STAINED_GLASS_PANE;
                List<String> lore = new ArrayList<>();
                StringBuilder exits = new StringBuilder();
                Dir[] order = {Dir.E, Dir.S, Dir.W, Dir.N};
                for (int i = 0; i < 4; i++) {
                    Cell n = c.step(order[i]);
                    if (m.open(c, order[i]) && !m.isSecretRoom(n) && !m.isSecretRoom(c)) exits.append(ARROWS[i]);
                }
                String name = "§7(" + (x + 1) + "," + (z + 1) + ") §f" + exits;
                lore.add("§7Uitgangen: §f" + (exits.length() == 0 ? "-" : exits));
                if (m.hasLiftUp(c)) { icon = Material.LIGHT_BLUE_GLAZED_TERRACOTTA; name = "§b↑ Lift omhoog §f" + exits; }
                if (m.hasLiftDown(c)) { icon = Material.LIGHT_BLUE_GLAZED_TERRACOTTA; name = "§b↓ Lift omlaag §f" + exits; }
                if (rooms.containsKey(c)) { icon = roomIcon.get(c); lore.add(rooms.get(c)); }
                Gate g = nearGate.get(c);
                if (g != null) {
                    lore.add((t.gateOpen[g.index] ? "§a✔ " : "§c🔒 ") + "Poort " + (g.index + 1) + " (" + g.type + ") naast deze cel");
                    if (!t.gateOpen[g.index]) icon = Material.IRON_BARS;
                }
                if (c.equals(m.start)) { icon = Material.LIME_CONCRETE; name = "§a§lStart §f" + exits; }
                if (c.equals(m.exit)) { icon = Material.GOLD_BLOCK; name = "§6§lUitgang §f" + exits; }
                ItemStack it = new ItemStack(icon);
                ItemMeta meta = it.getItemMeta();
                if (scouts.contains(c)) {
                    name += " §a[Scout: " + scoutNames.get(c) + "]";
                    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                    meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
                }
                meta.setDisplayName(name);
                meta.setLore(lore);
                it.setItemMeta(meta);
                inv.setItem(z * 9 + x, it);
            }
        }
        for (int f = 0; f < m.floors && f < 7; f++) {
            ItemStack it = new ItemStack(f == mv.floor ? Material.LIME_DYE : Material.GRAY_DYE);
            ItemMeta meta = it.getItemMeta();
            meta.setDisplayName(tr(vid, "maze.map.floor", f + 1));
            it.setItemMeta(meta);
            inv.setItem(45 + f, it);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (h instanceof MapView mv) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getView().getTopInventory()) return;
            int slot = e.getSlot();
            TeamRun t = runs.get(mv.team);
            if (t != null && slot >= 45 && slot < 45 + layout.floors && slot - 45 != mv.floor) openMap(p, t, slot - 45);
        } else if (h instanceof Keypad kp) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getView().getTopInventory()) return;
            TeamRun t = runs.get(kp.team);
            if (t == null) return;
            Gate g = layout.gates.get(kp.gate);
            if (t.gateOpen[g.index]) { p.closeInventory(); return; }
            int slot = e.getSlot();
            int[] slots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
            int digit = -1;
            for (int i = 0; i < slots.length; i++) if (slots[i] == slot) digit = i + 1;
            if (slot == 31) digit = 0;
            if (slot == 32) { kp.entered.clear(); kp.redraw(); return; }
            if (digit < 0) return;
            kp.entered.add(digit);
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
            kp.redraw();
            if (kp.entered.size() < 3) return;
            boolean ok = true;
            for (int i = 0; i < 3; i++) if (kp.entered.get(i) != g.code[i]) ok = false;
            p.closeInventory();
            if (ok) openGate(t, g, p, true);
            else mistake(t, g, p, "maze.wrong-code");
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof MapView || h instanceof Keypad) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) { /* nothing is stored in the GUIs */ }

    // ── Leaving ───────────────────────────────────────────────────────────────

    @Override
    protected void onPlayerLeft(UUID id) {
        TeamRun t = runOf(id);
        if (t == null || t.finished()) return;
        // what the player carried goes back into the maze
        Set<String> carried = t.held.remove(id);
        if (carried != null) for (String item : carried) respawnItem(t, item);
        List<UUID> rest = new ArrayList<>();
        for (UUID m : t.members) if (!m.equals(id) && !gone.contains(m)) rest.add(m);
        if (rest.isEmpty()) return;
        t.roles = RoleAssigner.assign(rest, plugin.rolePolicy(rest.size()), layout.seed ^ t.id.hashCode() ^ rest.size());
        t.roles.put(id, Set.of());
        refreshVisibility(t);
        for (UUID m : rest) {
            Player mp = Bukkit.getPlayer(m);
            if (mp == null) continue;
            giveRoleItems(t, mp);
            mp.sendMessage(tr(m, "maze.roles-changed"));
            announceRoles(t, mp);
        }
    }

    private void respawnItem(TeamRun t, String item) {
        int gate = Integer.parseInt(item.substring(item.indexOf(':') + 1));
        Gate g = layout.gates.get(gate);
        if (t.gateOpen[gate] || g.cells.isEmpty()) return;
        boolean key = item.startsWith("key:");
        marker(t, item, t.plot.stand(g.cells.get(0)).add(0, 0.6, 0), key ? Material.TRIPWIRE_HOOK : Material.AMETHYST_SHARD,
                key ? "§e" + capital(colorName(gate)) + " sleutel" : "§eEnergiecel", Set.of(Role.RUNNER));
        refreshVisibility(t);
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        TeamRun t = runOf(id);
        l.add(tr(id, "maze.sb.time", RaceLogic.clock(Math.max(0, durationTicks - ticks))));
        if (t != null && t.board != null) {
            l.add(tr(id, "maze.sb.gates", t.gatesDone, layout.gates.size()));        // the gates only: the exit is not a puzzle
            l.add(tr(id, "maze.sb.bonus", t.board.doneOptional(), t.secretIndex.size()));
            if (t.penaltyTicks > 0) l.add(tr(id, "maze.sb.penalty", t.penaltyTicks / 20));
            StringBuilder r = new StringBuilder();
            for (Role role : t.roles.getOrDefault(id, Set.of()))
                r.append(r.length() > 0 ? "§7+" : "").append(tr(id, "maze.role." + role.name().toLowerCase(Locale.ROOT) + ".name"));
            l.add(tr(id, "maze.sb.role", r));
            l.add("");
        }
        List<TeamRun> ranked = new ArrayList<>(runs.values());
        ranked.sort(this::compare);
        int shown = 0;
        for (TeamRun o : ranked) {
            if (shown++ >= 4) break;
            l.add(o.finished() ? tr(id, "maze.sb.top-done", shown, teamName(o.id), RaceLogic.clock(o.finalTicks()))
                    : tr(id, "maze.sb.top", shown, teamName(o.id), o.board.mandatoryDone(), o.board.mandatoryTotal()));
        }
        return l;
    }

    private int compare(TeamRun a, TeamRun b) {
        if (a.finished() != b.finished()) return a.finished() ? -1 : 1;
        if (a.finished()) return Long.compare(a.finalTicks(), b.finalTicks());
        if (a.gatesDone != b.gatesDone) return Integer.compare(b.gatesDone, a.gatesDone);
        return Long.compare(a.lastProgress, b.lastProgress);
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        var cfg = gamePlugin.getConfig();
        List<TeamRun> ranked = new ArrayList<>(runs.values());
        ranked.sort(this::compare);
        int first = cfg.getInt("points.placement-first", 320), step = cfg.getInt("points.placement-step", 10);
        List<UUID> order = new ArrayList<>();
        int place = 0;
        for (TeamRun t : ranked) {
            place++;
            order.addAll(t.members);
            if (!t.finished()) continue;                        // no placement points without reaching the exit
            awardShared("place:" + t.id, t.id, t.members, RaceLogic.placementPoints(place, first, step), PointAward.Reason.PLACEMENT, "placement");
            if (t.mistakes == 0)
                awardShared("flawless:" + t.id, t.id, t.members, cfg.getInt("points.no-mistakes", 30), PointAward.Reason.BONUS, "flawless");
        }
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(tr(vid, "maze.results"));
            int i = 1;
            for (TeamRun t : ranked) {
                v.sendMessage(t.finished()
                        ? tr(vid, "maze.result.done", i, teamName(t.id), RaceLogic.clock(t.finalTicks()), t.mistakes)
                        : tr(vid, "maze.result.dnf", i, teamName(t.id), t.board.mandatoryDone(), t.board.mandatoryTotal()));
                i++;
            }
        }
        UUID mvp = null;
        if (!ranked.isEmpty() && !ranked.get(0).members.isEmpty()) mvp = ranked.get(0).members.get(0);
        return new Result(ranked.isEmpty() ? "-" : teamName(ranked.get(0).id), mvp, mvp == null ? null : nameOf(mvp), order);
    }

    @Override
    protected void cleanupGame() {
        for (TeamRun t : runs.values()) for (Disp d : t.displays) if (d.entity().isValid()) d.entity().remove();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof MapView
                    || p.getOpenInventory().getTopInventory().getHolder() instanceof Keypad) p.closeInventory();
        }
        blocks.restoreAll();
        hooks.clear();
        runs.clear();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) GamePlayerUtil.unfreezePlayer(p);
        }
    }
}
