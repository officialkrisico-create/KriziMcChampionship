package nl.kmc.floorfall;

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
import java.util.Locale;

/**
 * Floor Is Falling: a multilevel arena whose floors collapse section by section while the players descend.
 * Setup with {@code /floor}; {@code /kmctest floor_is_falling} builds a complete five-level tower.
 */
public final class FloorIsFallingPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "floor_is_falling";

    private ArenaConfig arena;
    private FloorFallingManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Floor Is Falling"; }
    @Override protected Material icon() { return Material.RED_CONCRETE_POWDER; }
    @Override protected int minPlayers() { return 1; }
    @Override protected String description() { return "De vloer stort in terwijl je naar beneden moet: spring van platform naar platform."; }
    @Override protected String objective() { return "Daal als eerste af naar de finish onderaan (of blijf het langst over)."; }
    @Override protected List<String> scoringLines() {
        var c = getConfig();
        return List.of("+" + c.getInt("points.placement-first", 320) + " ptn — 1e plaats, elke plek " + c.getInt("points.placement-step", 10) + " minder",
                "+" + c.getInt("points.checkpoint", 5) + " ptn — elk checkpoint, +" + c.getInt("points.level", 3) + " ptn — elk nieuw niveau",
                "+" + c.getInt("points.clean-bonus", 20) + " ptn — finish zonder te vallen",
                "+" + c.getInt("points.token", 5) + " ptn — token");
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new FloorFallingManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new FloorCommand();
        var c = getCommand("floor");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }
    @Override protected void onV1GameStart(String gameId) { }

    List<String> problems() { return FloorCourse.load(arena, getConfig()).problems; }

    // ── /floor ────────────────────────────────────────────────────────────────

    private final class FloorCommand extends ArcadeCommand {
        FloorCommand() {
            super(FloorIsFallingPlugin.this, FloorIsFallingPlugin.this.arena,
                    () -> (ArcadeGameManager) FloorIsFallingPlugin.this.manager, "floor.admin", "Floor Is Falling");
        }

        @Override protected List<String> problems() { return FloorIsFallingPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("bounds", "finish", "section", "level", "checkpoint", "token", "voidy", "mode", "info"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (a.length == 2) {
                return switch (sub) {
                    case "section", "checkpoint", "token" -> List.of("add", "remove", "list", "clear");
                    case "level" -> List.of("add", "list", "clear");
                    case "mode" -> List.of("descent", "survivors");
                    case "voidy" -> List.of("clear");
                    default -> List.of();
                };
            }
            if (a.length == 3 && a[1].equalsIgnoreCase("remove")) {
                return switch (sub) {
                    case "section" -> new ArrayList<>(arena.regions("sections").keySet());
                    case "checkpoint" -> new ArrayList<>(arena.regions("checkpoints").keySet());
                    default -> List.of();
                };
            }
            return List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
            switch (sub) {
                case "bounds", "finish" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 (hoogte erbij nemen)."); return true; }
                    arena.setRegion(sub, sel[0], sel[1]);
                    ok(s, sub.equals("bounds") ? "Arena-grenzen gezet: er wordt nooit een blok buiten verwijderd." : "Finish gezet.");
                }
                case "section" -> section(s, act, a, label);
                case "level" -> level(s, act);
                case "checkpoint" -> checkpoint(s, act, a, label);
                case "token" -> {
                    switch (act) {
                        case "add" -> {
                            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                            ok(s, "Token #" + arena.addLoc("tokens", p.getLocation().add(0, 1, 0)) + " gezet.");
                        }
                        case "clear" -> { arena.clearLocs("tokens"); ok(s, "Tokens gewist."); }
                        default -> s.sendMessage("§7Tokens: §f" + arena.locs("tokens").size());
                    }
                }
                case "voidy" -> {
                    if (act.equals("clear")) { getConfig().set("arena.void-y", null); saveConfig(); ok(s, "Void-niveau wordt automatisch bepaald."); return true; }
                    double y;
                    if (a.length > 1) {
                        try { y = Double.parseDouble(a[1]); } catch (NumberFormatException e) { err(s, "Geen getal."); return true; }
                    } else if (s instanceof Player p) y = p.getLocation().getY();
                    else { err(s, "Geef een hoogte."); return true; }
                    getConfig().set("arena.void-y", y);
                    saveConfig();
                    ok(s, "Void-niveau: Y=" + y);
                }
                case "mode" -> {
                    if (a.length < 2 || !(act.equals("descent") || act.equals("survivors"))) { err(s, "Gebruik: /" + label + " mode <descent|survivors>"); return true; }
                    getConfig().set("game.mode", act.toUpperCase(Locale.ROOT));
                    saveConfig();
                    ok(s, "Spelmodus: " + act.toUpperCase(Locale.ROOT));
                }
                case "info" -> {
                    FloorCourse c = FloorCourse.load(arena, getConfig());
                    var plan = FallLogic.plan(c.specs(), FallLogic.Pattern.parse(getConfig().getString("collapse.pattern", "SEQUENCE")), new java.util.Random(1));
                    var at = FallLogic.schedule(plan, getConfig().getDouble("collapse.start-seconds", 20), getConfig().getDouble("collapse.interval-seconds", 12),
                            getConfig().getDouble("collapse.speedup-seconds", 1.0), getConfig().getDouble("collapse.min-interval-seconds", 4));
                    s.sendMessage("§6Floor Is Falling §7— modus: §f" + getConfig().getString("game.mode", "DESCENT") + " §7| secties: §f" + c.sections.size()
                            + " §7| niveaus: §f" + c.floors.size() + " §7| checkpoints: §f" + c.checkpoints.size() + " §7| tokens: §f" + c.tokens.size());
                    s.sendMessage("§7Instortingen: §f" + FallLogic.describe(plan, at));
                }
                default -> { return false; }
            }
            return true;
        }

        private void section(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    if (a.length < 4) { err(s, "Gebruik: /" + label + " section add <id> <volgorde> [niveau] [extra-seconden]  (volgorde 0 = stort nooit in)"); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return; }
                    int order, level = 1;
                    double extra = 0;
                    try {
                        order = Integer.parseInt(a[3]);
                        if (a.length > 4) level = Integer.parseInt(a[4]);
                        if (a.length > 5) extra = Double.parseDouble(a[5]);
                    } catch (NumberFormatException e) { err(s, "Volgorde, niveau en seconden moeten getallen zijn."); return; }
                    arena.setRegion("sections." + a[2], sel[0], sel[1]);
                    String base = "arena.sections." + a[2];
                    getConfig().set(base + ".order", order); getConfig().set(base + ".level", level); getConfig().set(base + ".extra-seconds", extra);
                    saveConfig();
                    ok(s, "Sectie " + a[2] + " gezet (volgorde " + order + ", niveau " + level + ").");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Geef een id."); return; }
                    arena.remove("sections." + a[2]);
                    ok(s, "Sectie " + a[2] + " verwijderd.");
                }
                case "clear" -> { arena.remove("sections"); ok(s, "Alle secties gewist."); }
                default -> {
                    var rs = arena.regions("sections");
                    if (rs.isEmpty()) s.sendMessage("§7Geen secties.");
                    rs.forEach((id, r) -> s.sendMessage("§7- §f" + id + " §8(volgorde " + getConfig().getInt("arena.sections." + id + ".order") + ", niveau "
                            + getConfig().getInt("arena.sections." + id + ".level", 1) + ")"));
                }
            }
        }

        private void level(CommandSender s, String act) {
            List<Double> ys = new ArrayList<>();
            for (Object o : getConfig().getList("arena.floors", List.of())) if (o instanceof Number n) ys.add(n.doubleValue());
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    ys.add((double) p.getLocation().getBlockY() - 1);          // the floor block you stand on
                    ys.sort((x, y) -> Double.compare(y, x));
                    getConfig().set("arena.floors", ys);
                    saveConfig();
                    ok(s, "Niveau toegevoegd op Y=" + (p.getLocation().getBlockY() - 1) + " (" + ys.size() + " niveaus, de bovenste eerst).");
                }
                case "clear" -> { getConfig().set("arena.floors", null); saveConfig(); ok(s, "Niveaus gewist."); }
                default -> s.sendMessage("§7Niveaus (bovenaan eerst): §f" + ys);
            }
        }

        private void checkpoint(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 (maak het gebied hoog genoeg, ook voor wie langs valt)."); return; }
                    int n = 1;
                    for (String id : arena.regions("checkpoints").keySet()) {
                        try { n = Math.max(n, Integer.parseInt(id) + 1); } catch (NumberFormatException ignored) { }
                    }
                    if (a.length > 2) {
                        try { n = Integer.parseInt(a[2]); } catch (NumberFormatException e) { err(s, "Het nummer is geen getal."); return; }
                    }
                    arena.setRegion("checkpoints." + n, sel[0], sel[1]);
                    arena.setLoc("cpspawn." + n, p.getLocation());
                    ok(s, "Checkpoint " + n + " gezet (je respawnt hier waar je nu staat).");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Geef een nummer."); return; }
                    arena.remove("checkpoints." + a[2]);
                    arena.remove("cpspawn." + a[2]);
                    ok(s, "Checkpoint " + a[2] + " verwijderd (de nummers moeten 1, 2, 3... blijven).");
                }
                case "clear" -> { arena.remove("checkpoints"); arena.remove("cpspawn"); ok(s, "Alle checkpoints gewist."); }
                default -> s.sendMessage("§7Checkpoints: §f" + arena.regions("checkpoints").keySet());
            }
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /**
     * A five-level tower: four collapsing floors (3 x 3 sections of 6 x 6, a row collapsing at a time, top level
     * first) 8 blocks apart, and a golden finish floor at the bottom. The checkpoints are full-width gates on levels
     * 2-5, so falling past a level counts as passing it; two tokens hang above levels 2 and 3.
     */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), top = a.getBlockY();
        int[] ys = new int[5];
        for (int i = 0; i < 5; i++) ys[i] = top - 8 * i;
        int bottom = ys[4];
        Material[] mats = {Material.WHITE_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.LIME_CONCRETE, Material.YELLOW_CONCRETE};

        TestArenaKit.fill(w, cx - 14, bottom - 3, cz - 14, cx + 14, top + 14, cz + 14, Material.AIR);
        for (String p : new String[]{"sections", "checkpoints", "cpspawn", "finish", "bounds", "tokens", "void-y", "floors"}) arena.remove(p);
        arena.setWorld(w);

        int order = 0;
        for (int k = 0; k < 4; k++) {
            for (int r = 0; r < 3; r++) {
                order++;
                for (int c = 0; c < 3; c++) {
                    int x1 = cx - 9 + c * 6, z1 = cz - 9 + r * 6;
                    TestArenaKit.fill(w, x1, ys[k], z1, x1 + 5, ys[k], z1 + 5, mats[k]);
                    String id = "L" + (k + 1) + "R" + r + "C" + c;
                    arena.setRegion("sections." + id, new Location(w, x1, ys[k], z1), new Location(w, x1 + 5, ys[k], z1 + 5));
                    String base = "arena.sections." + id;
                    getConfig().set(base + ".order", order); getConfig().set(base + ".level", k + 1); getConfig().set(base + ".extra-seconds", r == 2 ? 3.0 : 0.0);
                }
            }
        }
        TestArenaKit.fill(w, cx - 12, bottom, cz - 12, cx + 11, bottom, cz + 11, Material.GOLD_BLOCK);
        TestArenaKit.walls(w, cx, bottom + 1, cz, 12, 12, 2, Material.GLASS);

        List<Double> floors = new ArrayList<>();
        for (int y : ys) floors.add((double) y);
        getConfig().set("arena.floors", floors);
        for (int k = 1; k <= 4; k++) {                       // gates on levels 2-5: whoever falls through counts
            int y = ys[k];
            arena.setRegion("checkpoints." + k, new Location(w, cx - 9, y - 3, cz - 9), new Location(w, cx + 8, y + 4, cz + 8));
            arena.setLoc("cpspawn." + k, TestArenaKit.stand(w, cx - 7.5, y + 1, cz - 7.5, 0));
        }
        arena.setRegion("finish", new Location(w, cx - 12, bottom + 1, cz - 12), new Location(w, cx + 11, bottom + 4, cz + 11));
        arena.setRegion("bounds", new Location(w, cx - 13, bottom - 2, cz - 13), new Location(w, cx + 12, top + 12, cz + 12));
        arena.clearLocs("spawns");
        for (Location s : TestArenaKit.ring(w, cx, top + 1, cz, 6, 8)) arena.addLoc("spawns", s);
        arena.clearLocs("tokens");
        arena.addLoc("tokens", new Location(w, cx + 7.5, ys[1] + 1.5, cz + 7.5));
        arena.addLoc("tokens", new Location(w, cx - 7.5, ys[2] + 1.5, cz + 7.5));
        getConfig().set("arena.void-y", (double) (bottom - 12));
        saveConfig();
        return TestArenaKit.stand(w, cx + 0.5, top + 1, cz + 0.5, 0);
    }
}
