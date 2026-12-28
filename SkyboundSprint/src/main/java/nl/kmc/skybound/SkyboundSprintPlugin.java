package nl.kmc.skybound;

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
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Skybound Sprint (the former Parkour Warrior): a floating, multilevel parkour time trial. Setup is done with
 * {@code /sprint}; {@code /kmctest skybound_sprint} builds a complete course in the sky.
 */
public final class SkyboundSprintPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "skybound_sprint";

    private ArenaConfig arena;
    private SkyboundSprintManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Skybound Sprint"; }
    @Override protected Material icon() { return Material.FEATHER; }
    @Override protected int minPlayers() { return 1; }
    @Override protected String description() { return "Race zo snel mogelijk door een zwevend parkourparcours vol checkpoints, shortcuts en launch pads."; }
    @Override protected String objective() { return "Haal alle checkpoints in volgorde en finish zo snel mogelijk."; }
    @Override protected List<String> scoringLines() {
        var c = getConfig();
        return List.of("+" + c.getInt("points.placement-first", 320) + " ptn — 1e plaats, elke plek " + c.getInt("points.placement-step", 10) + " minder",
                "+" + c.getInt("points.checkpoint", 5) + " ptn — elk checkpoint",
                "+" + c.getInt("points.shortcut", 10) + " ptn — shortcut / bonuszone",
                "Vallen kost " + c.getInt("penalty.void-seconds", 5) + " s");
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new SkyboundSprintManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new SprintCommand();
        var c = getCommand("sprint");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    List<String> problems() { return SprintCourse.load(arena, getConfig()).problems; }

    // ── /sprint ───────────────────────────────────────────────────────────────

    private final class SprintCommand extends ArcadeCommand {
        SprintCommand() {
            super(SkyboundSprintPlugin.this, SkyboundSprintPlugin.this.arena,
                    () -> (ArcadeGameManager) SkyboundSprintPlugin.this.manager, "sprint.admin", "Skybound Sprint");
        }

        @Override protected List<String> problems() { return SkyboundSprintPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("finish", "checkpoint", "shortcut", "bonus", "pad", "obstacle", "voidy", "info"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (a.length == 2) {
                switch (sub) {
                    case "checkpoint": return List.of("add", "remove", "respawn", "list");
                    case "shortcut", "bonus": return List.of("add", "remove", "list");
                    case "pad": return List.of("add", "remove", "list");
                    case "obstacle": return List.of("add", "set", "remove", "list");
                    case "voidy": return List.of("clear");
                    default: return List.of();
                }
            }
            if (sub.equals("obstacle")) {
                if (a.length == 3) return a[1].equalsIgnoreCase("add") ? List.of("sweeper", "slider", "blink") : obstacleIds();
                if (a.length == 4 && a[1].equalsIgnoreCase("set")) return ObstacleField.KEYS;
                return List.of();
            }
            if (a.length == 3 && a[1].equalsIgnoreCase("remove")) {
                return switch (sub) {
                    case "checkpoint" -> new ArrayList<>(arena.regions("checkpoints").keySet());
                    case "shortcut" -> new ArrayList<>(arena.regions("shortcuts").keySet());
                    case "bonus" -> new ArrayList<>(arena.regions("bonuses").keySet());
                    case "pad" -> padIds();
                    default -> List.of();
                };
            }
            return List.of();
        }

        private List<String> obstacleIds() {
            ConfigurationSection s = getConfig().getConfigurationSection("arena.obstacles");
            return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
        }

        private List<String> padIds() {
            ConfigurationSection s = getConfig().getConfigurationSection("arena.pads");
            return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
            switch (sub) {
                case "finish" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 (hoogte erbij nemen)."); return true; }
                    arena.setRegion("finish", sel[0], sel[1]);
                    ok(s, "Finish gezet.");
                }
                case "checkpoint" -> checkpoint(s, act, a, label);
                case "shortcut" -> zone(s, "shortcuts", act, a, label);
                case "bonus" -> zone(s, "bonuses", act, a, label);
                case "pad" -> pad(s, act, a, label);
                case "obstacle" -> obstacle(s, act, a, label);
                case "voidy" -> {
                    if (act.equals("clear")) { getConfig().set("arena.void-y", null); saveConfig(); ok(s, "Void-niveau wordt automatisch bepaald."); return true; }
                    double y;
                    if (a.length > 1) {
                        try { y = Double.parseDouble(a[1]); } catch (NumberFormatException e) { err(s, "Geen getal."); return true; }
                    } else if (s instanceof Player p) y = p.getLocation().getY();
                    else { err(s, "Geef een hoogte."); return true; }
                    getConfig().set("arena.void-y", y);
                    saveConfig();
                    ok(s, "Wie lager dan Y=" + y + " komt, valt (tijdstraf + terug naar zijn checkpoint).");
                }
                case "info" -> {
                    SprintCourse c = SprintCourse.load(arena, getConfig());
                    s.sendMessage("§6Skybound Sprint §7— checkpoints: §f" + c.checkpoints.size() + " §7| shortcuts: §f" + c.shortcuts.size()
                            + " §7| bonussen: §f" + c.bonuses.size() + " §7| launch pads: §f" + c.pads.size() + " §7| obstakels: §f" + c.obstacles.all().size() + " §7| void-Y: §f" + c.voidY);
                }
                default -> { return false; }
            }
            return true;
        }

        private void checkpoint(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 (hoogte erbij nemen)."); return; }
                    int n = nextCheckpointNumber();
                    if (a.length > 2) {
                        try { n = Integer.parseInt(a[2]); } catch (NumberFormatException e) { err(s, "Het nummer is geen getal."); return; }
                    }
                    arena.setRegion("checkpoints." + n, sel[0], sel[1]);
                    arena.setLoc("cpspawn." + n, p.getLocation());
                    ok(s, "Checkpoint " + n + " gezet (je respawnt hier waar je nu staat).");
                }
                case "respawn" -> {
                    if (!(s instanceof Player p) || a.length < 3) { err(s, "Gebruik: /" + label + " checkpoint respawn <nummer> (sta op de plek)."); return; }
                    arena.setLoc("cpspawn." + a[2], p.getLocation());
                    ok(s, "Respawn van checkpoint " + a[2] + " verplaatst.");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Gebruik: /" + label + " checkpoint remove <nummer>"); return; }
                    arena.remove("checkpoints." + a[2]);
                    arena.remove("cpspawn." + a[2]);
                    ok(s, "Checkpoint " + a[2] + " verwijderd (let op: de nummers moeten 1, 2, 3... blijven).");
                }
                default -> {
                    var cps = arena.regions("checkpoints");
                    if (cps.isEmpty()) s.sendMessage("§7Geen checkpoints.");
                    cps.forEach((id, r) -> s.sendMessage("§7- §f" + id + " §8(" + (int) r.sizeX() + "x" + (int) r.sizeZ() + ")"));
                }
            }
        }

        private int nextCheckpointNumber() {
            int max = 0;
            for (String id : arena.regions("checkpoints").keySet()) {
                try { max = Math.max(max, Integer.parseInt(id)); } catch (NumberFormatException ignored) { }
            }
            return max + 1;
        }

        private void zone(CommandSender s, String path, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    if (a.length < 3) { err(s, "Gebruik: /" + label + " " + (path.equals("shortcuts") ? "shortcut" : "bonus") + " add <id> [punten]"); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return; }
                    arena.setRegion(path + "." + a[2], sel[0], sel[1]);
                    int pts = 10;
                    if (a.length > 3) {
                        try { pts = Math.max(0, Integer.parseInt(a[3])); } catch (NumberFormatException e) { err(s, "De punten zijn geen getal."); return; }
                    }
                    getConfig().set("arena." + path + "." + a[2] + ".points", pts);
                    saveConfig();
                    ok(s, a[2] + " gezet (" + pts + " ptn, eenmalig per speler).");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Geef een id."); return; }
                    arena.remove(path + "." + a[2]);
                    ok(s, a[2] + " verwijderd.");
                }
                default -> {
                    var zs = arena.regions(path);
                    if (zs.isEmpty()) s.sendMessage("§7Geen zones.");
                    zs.forEach((id, r) -> s.sendMessage("§7- §f" + id + " §8(" + getConfig().getInt("arena." + path + "." + id + ".points", 10) + " ptn)"));
                }
            }
        }

        private void obstacle(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    Obstacle.Type type = a.length > 2 ? Obstacle.Type.parse(a[2]) : null;
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    if (type == null) { err(s, "Gebruik: /" + label + " obstacle add <sweeper|slider|blink>. Een sweeper draait om jouw plek; een slider gaat van pos1 naar pos2; blink laat de blokken tussen pos1 en pos2 verdwijnen."); return; }
                    Location[] sel = arena.selection(p);
                    if (type != Obstacle.Type.SWEEPER && sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return; }
                    int id = 1;
                    while (getConfig().isSet("arena.obstacles." + id)) id++;
                    String base = "arena.obstacles." + id + ".";
                    getConfig().set(base + "type", type.name().toLowerCase(Locale.ROOT));
                    Location from = type == Obstacle.Type.SWEEPER ? p.getLocation() : sel[0];
                    double half = type == Obstacle.Type.SLIDER ? 0.5 : 0;
                    getConfig().set(base + "x", from.getX() + half); getConfig().set(base + "y", from.getY()); getConfig().set(base + "z", from.getZ() + half);
                    if (type != Obstacle.Type.SWEEPER) {
                        getConfig().set(base + "x2", sel[1].getX() + half); getConfig().set(base + "y2", sel[1].getY()); getConfig().set(base + "z2", sel[1].getZ() + half);
                    }
                    saveConfig();
                    ok(s, "Obstakel " + id + " gemaakt. Stel het bij met /" + label + " obstacle set " + id + " <" + String.join("|", ObstacleField.KEYS) + "> <waarde>.");
                    problems().stream().filter(t -> t.startsWith("obstakel ")).forEach(t -> err(s, t));
                }
                case "set" -> {
                    if (a.length < 5 || !obstacleIds().contains(a[2]) || !ObstacleField.KEYS.contains(a[3].toLowerCase(Locale.ROOT))) {
                        err(s, "Gebruik: /" + label + " obstacle set <nummer> <" + String.join("|", ObstacleField.KEYS) + "> <waarde>"); return; }
                    String key = a[3].toLowerCase(Locale.ROOT);
                    Object v = ObstacleField.value(key, a[4]);
                    if (v == null) { err(s, "'" + a[4] + "' is geen goede waarde voor " + key + "."); return; }
                    getConfig().set("arena.obstacles." + a[2] + "." + key, v);
                    saveConfig();
                    ok(s, "Obstakel " + a[2] + ": " + key + " = " + v);
                    problems().stream().filter(t -> t.startsWith("obstakel ")).forEach(t -> err(s, t));
                }
                case "remove" -> {
                    if (a.length < 3 || !obstacleIds().contains(a[2])) { err(s, "Geef het nummer van een obstakel."); return; }
                    getConfig().set("arena.obstacles." + a[2], null);
                    saveConfig();
                    ok(s, "Obstakel " + a[2] + " verwijderd.");
                }
                default -> {
                    if (obstacleIds().isEmpty()) s.sendMessage("§7Geen obstakels.");
                    for (String id : obstacleIds()) {
                        ConfigurationSection o = getConfig().getConfigurationSection("arena.obstacles." + id);
                        if (o != null) s.sendMessage("§7- §f" + id + " §7" + o.getString("type") + " §8(" + Math.round(o.getDouble("x")) + ", " + Math.round(o.getDouble("y")) + ", " + Math.round(o.getDouble("z")) + ")");
                    }
                }
            }
        }

        private void pad(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    double h = 1.2, v = 0.9;
                    int cd = 20;
                    try {
                        if (a.length > 2) h = Double.parseDouble(a[2]);
                        if (a.length > 3) v = Double.parseDouble(a[3]);
                        if (a.length > 4) cd = Integer.parseInt(a[4]);
                    } catch (NumberFormatException e) { err(s, "Gebruik: /" + label + " pad add [horizontaal] [verticaal] [cooldown-ticks]"); return; }
                    if (h < 0 || h > 4 || v < 0 || v > 3 || (h == 0 && v == 0)) { err(s, "Kracht buiten bereik (horizontaal 0-4, verticaal 0-3)."); return; }
                    var b = p.getLocation().getBlock().getRelative(0, -1, 0);
                    if (b.isPassable()) { err(s, "Sta op het blok dat de launch pad wordt."); return; }
                    int id = 1;
                    while (getConfig().isSet("arena.pads." + id)) id++;
                    String base = "arena.pads." + id;
                    getConfig().set(base + ".x", b.getX()); getConfig().set(base + ".y", b.getY()); getConfig().set(base + ".z", b.getZ());
                    getConfig().set(base + ".yaw", (double) p.getLocation().getYaw());
                    getConfig().set(base + ".h", h); getConfig().set(base + ".v", v); getConfig().set(base + ".cooldown", cd);
                    saveConfig();
                    ok(s, "Launch pad " + id + " op dit blok: stuurt je de kant op waar jij nu kijkt (h=" + h + ", v=" + v + ").");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Geef een id."); return; }
                    getConfig().set("arena.pads." + a[2], null);
                    saveConfig();
                    ok(s, "Launch pad " + a[2] + " verwijderd.");
                }
                default -> {
                    ConfigurationSection pads = getConfig().getConfigurationSection("arena.pads");
                    if (pads == null || pads.getKeys(false).isEmpty()) { s.sendMessage("§7Geen launch pads."); return; }
                    for (String id : pads.getKeys(false)) {
                        ConfigurationSection p = pads.getConfigurationSection(id);
                        if (p != null) s.sendMessage("§7- §f" + id + " §8(" + p.getInt("x") + ", " + p.getInt("y") + ", " + p.getInt("z")
                                + ") h=" + p.getDouble("h") + " v=" + p.getDouble("v"));
                    }
                }
            }
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /**
     * A complete floating course along +X: start, CP1, a safe wide detour and a risky straight line of stepping
     * stones (the shortcut) to CP2, a rising climb to CP3, a launch pad over a big gap to CP4, a bridge with gaps
     * and the finish. A side platform holds a bonus zone.
     */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cz = a.getBlockZ(), y = a.getBlockY(), x0 = a.getBlockX() - 50;

        TestArenaKit.fill(w, x0 - 3, y - 14, cz - 18, x0 + 104, y + 14, cz + 10, Material.AIR);
        Material white = Material.WHITE_CONCRETE, grey = Material.LIGHT_GRAY_CONCRETE, stone = Material.CYAN_CONCRETE;

        // start
        TestArenaKit.fill(w, x0, y, cz - 3, x0 + 6, y, cz + 3, Material.LIME_CONCRETE);
        // CP1 and the two routes to CP2
        TestArenaKit.fill(w, x0 + 10, y, cz - 2, x0 + 15, y, cz + 2, white);
        TestArenaKit.fill(w, x0 + 16, y, cz - 9, x0 + 18, y, cz - 2, grey);          // safe: detour north
        TestArenaKit.fill(w, x0 + 16, y, cz - 9, x0 + 34, y, cz - 7, grey);
        TestArenaKit.fill(w, x0 + 32, y, cz - 9, x0 + 34, y, cz - 2, grey);
        for (int sx = x0 + 18; sx <= x0 + 33; sx += 3) TestArenaKit.fill(w, sx, y, cz, sx, y, cz, stone);   // risky: stepping stones
        TestArenaKit.fill(w, x0 + 35, y, cz - 3, x0 + 40, y, cz + 3, white);          // CP2
        TestArenaKit.fill(w, x0 + 24, y, cz - 14, x0 + 26, y, cz - 12, Material.YELLOW_CONCRETE);   // bonus platform
        // climb to CP3
        for (int i = 0; i < 4; i++) {
            int px = x0 + 43 + i * 3;
            TestArenaKit.fill(w, px, y + 1 + i, cz - 1, px + 1, y + 1 + i, cz, Material.ORANGE_CONCRETE);
        }
        int y3 = y + 5;
        TestArenaKit.fill(w, x0 + 56, y3, cz - 3, x0 + 61, y3, cz + 3, white);          // CP3 with the launch pad on its edge
        TestArenaKit.fill(w, x0 + 61, y3, cz, x0 + 61, y3, cz, Material.PURPLE_GLAZED_TERRACOTTA);
        TestArenaKit.fill(w, x0 + 73, y3, cz - 4, x0 + 79, y3, cz + 4, white);          // CP4, 11 blocks further
        // bridge with gaps and the finish
        for (int bx = x0 + 80; bx <= x0 + 90; bx++) if (bx != x0 + 84 && bx != x0 + 87) TestArenaKit.fill(w, bx, y3, cz, bx, y3, cz, grey);
        TestArenaKit.fill(w, x0 + 91, y3, cz - 3, x0 + 97, y3, cz + 3, Material.GOLD_BLOCK);

        // ── configuration ──
        arena.setWorld(w);
        for (String path : new String[]{"checkpoints", "cpspawn", "finish", "shortcuts", "bonuses", "pads", "obstacles", "void-y"}) arena.remove(path);
        arena.clearLocs("spawns");
        for (int dz : new int[]{-2, 2}) for (int dx : new int[]{2, 4}) arena.addLoc("spawns", TestArenaKit.stand(w, x0 + dx + 0.5, y + 1, cz + dz + 0.5, -90));

        int[][] cps = {{x0 + 10, x0 + 15, cz - 2, cz + 2, y}, {x0 + 35, x0 + 40, cz - 3, cz + 3, y},
                {x0 + 56, x0 + 61, cz - 3, cz + 3, y3}, {x0 + 73, x0 + 79, cz - 4, cz + 4, y3}};
        for (int i = 0; i < cps.length; i++) {
            int[] c = cps[i];
            arena.setRegion("checkpoints." + (i + 1), new Location(w, c[0], c[4] + 1, c[2]), new Location(w, c[1], c[4] + 4, c[3]));
            arena.setLoc("cpspawn." + (i + 1), TestArenaKit.stand(w, (c[0] + c[1]) / 2.0 + 0.5, c[4] + 1, (c[2] + c[3]) / 2.0 + 0.5, -90));
        }
        arena.setRegion("finish", new Location(w, x0 + 92, y3 + 1, cz - 2), new Location(w, x0 + 96, y3 + 4, cz + 2));
        arena.setRegion("shortcuts.stones", new Location(w, x0 + 23, y + 1, cz - 1), new Location(w, x0 + 25, y + 3, cz + 1));
        getConfig().set("arena.shortcuts.stones.points", 10);
        arena.setRegion("bonuses.side", new Location(w, x0 + 24, y + 1, cz - 14), new Location(w, x0 + 26, y + 3, cz - 12));
        getConfig().set("arena.bonuses.side.points", 10);
        String pad = "arena.pads.1";
        getConfig().set(pad + ".x", x0 + 61); getConfig().set(pad + ".y", y3); getConfig().set(pad + ".z", cz);
        getConfig().set(pad + ".yaw", -90.0); getConfig().set(pad + ".h", 1.4); getConfig().set(pad + ".v", 1.0); getConfig().set(pad + ".cooldown", 20);
        // moving obstacles: an arm on the safe detour, a block across the bridge and a bridge tile that comes and goes
        Object[][] obs = {{"1", "type", "sweeper", "x", x0 + 25.5, "y", y + 1.0, "z", cz - 7.5, "length", 1.6, "period", 3.0, "height", 0.5, "material", "red_concrete"},
                {"2", "type", "slider", "x", x0 + 82.5, "y", y3 + 1.0, "z", cz - 2.5, "x2", x0 + 82.5, "y2", y3 + 1.0, "z2", cz + 3.5, "width", 1.0, "depth", 1.0, "height", 1.5, "period", 4.0, "material", "orange_concrete"},
                {"3", "type", "blink", "x", x0 + 88.0, "y", (double) y3, "z", (double) cz, "x2", x0 + 88.0, "y2", (double) y3, "z2", (double) cz, "on", 3.0, "off", 1.0, "warn", 1.0}};
        for (Object[] o : obs) for (int i = 1; i < o.length; i += 2) getConfig().set("arena.obstacles." + o[0] + "." + o[i], o[i + 1]);
        getConfig().set("arena.void-y", (double) (y - 12));
        saveConfig();
        return TestArenaKit.stand(w, x0 + 3.5, y + 1, cz + 0.5, -90);
    }
}
