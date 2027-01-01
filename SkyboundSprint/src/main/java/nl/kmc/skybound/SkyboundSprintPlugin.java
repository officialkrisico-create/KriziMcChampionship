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
    @Override protected String description() { return "Race over een knotsgekke stormbaan boven de modder: stuiterballen, vuisten, nepdeuren, ringen en een glijbaan van honderd blokken."; }
    @Override protected String objective() { return "Haal alle checkpoints in volgorde en finish zo snel mogelijk."; }
    @Override protected List<String> scoringLines() {
        return List.of(actionLine("checkpoint"), actionLine("shortcut"), actionLine("bonus"), actionLine("split"), placementLine(),
                "Vallen kost " + getConfig().getInt("penalty.void-seconds", 5) + " s");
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
        @Override protected List<String> extraSubs() { return List.of("finish", "checkpoint", "shortcut", "bonus", "pad", "obstacle", "voidy", "info", "event"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (a.length == 2) {
                switch (sub) {
                    case "checkpoint": return List.of("add", "remove", "respawn", "list");
                    case "shortcut", "bonus": return List.of("add", "remove", "list");
                    case "pad": return List.of("add", "remove", "list");
                    case "obstacle": return List.of("add", "set", "remove", "list");
                    case "voidy": return List.of("clear");
                    case "event": return List.of("turn", "foam");
                    default: return List.of();
                }
            }
            if (sub.equals("obstacle")) {
                if (a.length == 3) return a[1].equalsIgnoreCase("add") ? ObstacleField.TYPE_NAMES : obstacleIds();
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
                case "event" -> {
                    if (manager != null && manager.event(act)) ok(s, "Gestart: " + act + "."); else err(s, "Gebruik tijdens een spel: /" + label + " event <turn|foam>");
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
                    if (a.length < 3) { err(s, "Gebruik: /" + label + " " + (path.equals("shortcuts") ? "shortcut" : "bonus") + " add <id>"); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return; }
                    arena.setRegion(path + "." + a[2], sel[0], sel[1]);
                    saveConfig();
                    ok(s, a[2] + " gezet (telt één keer per speler).");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Geef een id."); return; }
                    arena.remove(path + "." + a[2]);
                    ok(s, a[2] + " verwijderd.");
                }
                default -> {
                    var zs = arena.regions(path);
                    if (zs.isEmpty()) s.sendMessage("§7Geen zones.");
                    zs.forEach((id, r) -> s.sendMessage("§7- §f" + id));
                }
            }
        }

        /** Is it set between pos1 and pos2? The others stand where you are. */
        private boolean blocks(Obstacle.Type t) { return switch (t) { case SWEEPER, BALL, HAMMER, RING -> false; default -> true; }; }

        private void obstacle(CommandSender s, String act, String[] a, String label) {
            switch (act) {
                case "add" -> {
                    Obstacle.Type type = a.length > 2 ? Obstacle.Type.parse(a[2]) : null;
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    if (type == null) { err(s, "Gebruik: /" + label + " obstacle add <" + String.join("|", ObstacleField.TYPE_NAMES) + ">. Een sweeper draait om jouw plek, een ball staat op jouw plek en een hammer hangt eraan; een slider en een punch gaan van pos1 naar pos2; blink laat de blokken tussen pos1 en pos2 verdwijnen."); return; }
                    Location[] sel = arena.selection(p);
                    if (blocks(type) && sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return; }
                    int id = 1;
                    while (getConfig().isSet("arena.obstacles." + id)) id++;
                    String base = "arena.obstacles." + id + ".";
                    getConfig().set(base + "type", type.name().toLowerCase(Locale.ROOT));
                    Location from = blocks(type) ? sel[0] : p.getLocation();
                    boolean whole = type == Obstacle.Type.BLINK || type == Obstacle.Type.STONE || type == Obstacle.Type.BELT || type == Obstacle.Type.DOOR;
                    double half = blocks(type) && !whole ? 0.5 : 0;
                    getConfig().set(base + "x", from.getX() + half); getConfig().set(base + "y", from.getY()); getConfig().set(base + "z", from.getZ() + half);
                    if (blocks(type)) {
                        getConfig().set(base + "x2", sel[1].getX() + half); getConfig().set(base + "y2", sel[1].getY()); getConfig().set(base + "z2", sel[1].getZ() + half);
                    }
                    lineUp(type, base, p);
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

        /** The new kinds lie along pos1 and pos2 and go the way you look. */
        private void lineUp(Obstacle.Type type, String base, Player p) {
            var c = getConfig();
            double yaw = Math.floorMod(-Math.round(p.getLocation().getYaw() / 90f) * 90, 360);          // the yaw of the config: 0 = +z, 90 = +x
            switch (type) {
                case BELT -> {                                                          // pos1 and pos2 are blocks of the floor: the whole blocks count
                    for (String k : new String[]{"x", "z"}) { double a = c.getDouble(base + k), b = c.getDouble(base + k + "2"); c.set(base + k, Math.min(a, b)); c.set(base + k + "2", Math.max(a, b) + 1); }
                    c.set(base + "y", c.getDouble(base + "y") + 1); c.set(base + "y2", c.getDouble(base + "y2") + 1);
                }
                case LOG, BRIDGE, SEESAW -> {                                           // pos1 and pos2 are the first and the last block of its middle
                    boolean z = Math.abs(c.getDouble(base + "z2") - c.getDouble(base + "z")) > Math.abs(c.getDouble(base + "x2") - c.getDouble(base + "x"));
                    String k = z ? "z" : "x";
                    double a = c.getDouble(base + k), b = c.getDouble(base + k + "2");
                    c.set(base + k, Math.min(a, b) - 0.5); c.set(base + k + "2", Math.max(a, b) + 0.5);
                    c.set(base + "y", c.getDouble(base + "y") + 1); c.set(base + "y2", c.getDouble(base + "y"));
                }
                case TRAMPOLINE -> { c.set(base + "y", c.getDouble(base + "y") + 1); c.set(base + "y2", c.getDouble(base + "y")); }
                case DOOR, STONE, RING -> { }
                default -> { return; }
            }
            c.set(base + "yaw", yaw);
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
     * The obstacle course above the mud ({@link WipeoutPark}): out over the balls, the fists and the sweepers, round the corner under the
     * wrecking balls, back over the tiles, the slide and the rings; then the doors, the logs, the belt, the long arm and the bridges, the seesaw,
     * the climbing wall, the trampolines and the slide of a hundred blocks. Sixteen checkpoints, two shortcuts and two bonuses.
     */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        var s = new WipeoutPark(a).build();
        int ax = a.getBlockX(), y = a.getBlockY(), az = a.getBlockZ(), up = WipeoutPark.UP, back = WipeoutPark.BACK;

        arena.setWorld(w);
        for (String path : new String[]{"checkpoints", "cpspawn", "finish", "shortcuts", "bonuses", "pads", "obstacles", "void-y"}) arena.remove(path);
        arena.clearLocs("spawns");
        for (int x : new int[]{-62, -65, -68, -71}) for (int dz : new int[]{-1, 1, -3, 3, -5, 5, -7, 7}) arena.addLoc("spawns", TestArenaKit.stand(w, ax + x, y + 1, az + dz, -90));

        for (int i = 0; i < WipeoutPark.CHECKPOINTS.length; i++) {
            int[] c = WipeoutPark.CHECKPOINTS[i];
            arena.setRegion("checkpoints." + (i + 1), new Location(w, ax + c[0], y + c[4] + 1, az + c[2]), new Location(w, ax + c[1], y + c[4] + 5, az + c[3]));
            arena.setLoc("cpspawn." + (i + 1), TestArenaKit.stand(w, ax + Math.floorDiv(c[0] + c[1], 2), y + c[4] + 1, az + Math.floorDiv(c[2] + c[3], 2), i < 2 ? -90 : i == 2 ? 0 : i < 7 ? 90 : i == 7 ? 0 : i < 12 ? -90 : i < 14 ? 0 : 90));
        }
        int[] f = WipeoutPark.FINISH;
        zone("finish", w, a, f[0], f[1], f[2], f[3], 1);
        zone("shortcuts.wall", w, a, -17, -14, -1, 1, up + 1);
        zone("shortcuts.posts", w, a, -1, 1, 46, 48, up + 1);
        zone("bonuses.hub", w, a, WipeoutPark.DISC - 1, WipeoutPark.DISC + 1, -1, 1, 2);
        zone("bonuses.raft", w, a, -32, -29, 46, 49, 2);
        pad("1", ax - 28, y, az, -90, 0.6, 1.05);
        for (int i = 0; i < 3; i++) pad("" + (i + 2), ax + 30, y, az + back - 2 + i * 2, 90, 1.4, 1.05);

        int n = 0;
        for (double x : WipeoutPark.BALLS_OUT) for (double z : WipeoutPark.LANES_OUT) ball("ball" + ++n, ax + x, y, az + z);
        for (int i = 0; i < WipeoutPark.FISTS.length; i++) {
            double side = i % 2 == 0 ? 1 : -1;
            for (int both = 0; both < 2; both++, side = -side)                    // one on each side of the wall, never at the same moment
                set("obstacles.fist" + (2 * i + both + 1), "type", "punch", "x", ax + WipeoutPark.FISTS[i], "y", y + 1.1, "z", az + 0.5 + side * 0.6,
                        "x2", ax + WipeoutPark.FISTS[i], "y2", y + 1.1, "z2", az + 0.5 + side * 3.5, "width", 1.6, "height", 1.6, "depth", 1.6,
                        "period", 3.2, "phase", i * 0.23 + both * 0.5, "strength", 0.8, "material", "red_concrete", "stripe", "white_concrete");
        }
        slider("roller1", ax - 19.5, y + up + 1, az - 0.9, ax - 19.5, az + 1.9, 2.6, 0.8, 0.8, 1.2, "magenta_concrete");
        slider("roller2", ax - 11.5, y + up + 1, az + 1.9, ax - 11.5, az - 0.9, 2.2, 0.8, 0.8, 1.2, "magenta_concrete");
        double disc = ax + WipeoutPark.DISC + 0.5;
        set("obstacles.sweeper", "type", "sweeper", "x", disc, "y", y + 1.05, "z", az + 0.5, "length", 9.8, "arms", 2, "width", 0.7, "height", 0.55, "period", 5.0, "strength", 0.9, "material", "red_concrete", "stripe", "white_concrete");
        set("obstacles.topper", "type", "sweeper", "x", disc, "y", y + 3.05, "z", az + 0.5, "length", 9.8, "arms", 1, "width", 0.7, "height", 0.7, "period", -7.0, "strength", 0.9, "material", "blue_concrete", "stripe", "yellow_concrete");
        for (int i = 0; i < WipeoutPark.HAMMERS.length; i++)
            set("obstacles.hammer" + (i + 1), "type", "hammer", "x", ax + 34.5, "y", y + 11.0, "z", az + WipeoutPark.HAMMERS[i], "length", 8.6, "radius", 1.4, "swing", 52, "yaw", 90,
                    "period", 3.8 + 0.2 * i, "phase", i * 0.27, "strength", 1.1, "material", i % 2 == 0 ? "black_concrete" : "red_concrete", "stripe", "light_gray_concrete");
        n = 0;
        for (int i = 0; i < WipeoutPark.TILES_X.length; i++) for (int j = 0; j < WipeoutPark.TILES_Z.length; j++)
            set("obstacles.tile" + ++n, "type", "blink", "x", ax + WipeoutPark.TILES_X[i], "y", y + up, "z", az + WipeoutPark.TILES_Z[j], "x2", ax + WipeoutPark.TILES_X[i] + 2, "y2", y + up, "z2", az + WipeoutPark.TILES_Z[j] + 2,
                    "on", 3.0, "off", 1.5, "warn", 1.0, "phase", (i + j) % 2 * 0.5 + i * 0.1);
        for (int i = 0; i < 4; i++) {
            int x = WipeoutPark.SLIDE_FROM - 2 - i * 4;
            double z1 = az + 34.5, z2 = az + 40.5;
            slider("foam" + (i + 1), ax + x + 0.5, y + WipeoutPark.slide(x) + 1, i % 2 == 0 ? z1 : z2, ax + x + 0.5, i % 2 == 0 ? z2 : z1, 3.6 - i * 0.2, 1.0, 3.0, 1.5, i % 2 == 0 ? "orange_concrete" : "lime_concrete");
        }
        second(ax, y, az);
        getConfig().set("arena.void-y", y + WipeoutPark.WATER + 2.05);
        saveConfig();
        return s.at(-65, 1, 0);
    }

    /** What moves on the second half of the course. */
    private void second(int ax, int y, int az) {
        int n = 0;
        for (double x : WipeoutPark.RINGS) for (double z : WipeoutPark.LANES_BACK)
            set("obstacles.ring" + ++n, "type", "ring", "x", ax + x, "y", y + WipeoutPark.RING_TOP, "z", az + z, "length", RING_ROPE, "swing", RING_SWING, "yaw", 270, "period", RING_PERIOD,
                    "phase", (n % 3) * 0.33, "strength", RING_ON, "up", RING_UP, "radius", 0.55, "material", "yellow_concrete", "stripe", "red_concrete");
        for (int i = 0; i < WipeoutPark.DOORS.length; i++)
            set("obstacles.doors" + (i + 1), "type", "door", "x", ax + WipeoutPark.DOORS_X, "y", y + 1, "z", az + WipeoutPark.DOORS[i], "x2", ax + WipeoutPark.DOORS_X + 11, "y2", y + 1, "z2", az + WipeoutPark.DOORS[i],
                    "arms", 4, "yaw", 0, "material", new String[]{"yellow_concrete", "orange_concrete", "red_concrete"}[i], "stripe", "white_concrete");
        for (int i = 0; i < 3; i++) {
            double z = az + WipeoutPark.LANES[i] + 0.5;
            set("obstacles.log" + (i + 1), "type", "log", "x", ax + WipeoutPark.LOG_X1, "y", y + 1, "z", z, "x2", ax + WipeoutPark.LOG_X2, "y2", y + 1, "z2", z, "radius", 1.5,
                    "period", i % 2 == 0 ? 6.5 : -6.5, "material", "stripped_spruce_wood", "stripe", "stripped_oak_wood");
            set("obstacles.bridge" + (i + 1), "type", "bridge", "x", ax + WipeoutPark.BRIDGE_X1, "y", y + 1, "z", z, "x2", ax + WipeoutPark.BRIDGE_X2, "y2", y + 1, "z2", z, "width", 3, "swing", 16,
                    "period", 4.4 + 0.3 * i, "phase", i * 0.3, "strength", 0.1, "material", "oak_planks", "stripe", "spruce_planks");
        }
        set("obstacles.belt", "type", "belt", "x", ax + WipeoutPark.BELT_X1, "y", y + 1, "z", az + WipeoutPark.BELT_Z1, "x2", ax + WipeoutPark.BELT_X2, "y2", y + 1, "z2", az + WipeoutPark.BELT_Z2,
                "yaw", 270, "strength", 0.11, "arms", 9, "material", "orange_concrete", "stripe", "white_concrete");
        set("obstacles.arm", "type", "sweeper", "x", ax + WipeoutPark.ARM + 0.5, "y", y + 1.05, "z", az + WipeoutPark.THIRD + 0.5, "length", 15, "arms", 2, "width", 0.8, "height", 0.55, "period", 9.0, "strength", 1.0,
                "material", "red_concrete", "stripe", "yellow_concrete");
        set("obstacles.seesaw", "type", "seesaw", "x", ax + WipeoutPark.SEESAW_X + 0.5, "y", y + 1, "z", az + WipeoutPark.SEESAW_Z1, "x2", ax + WipeoutPark.SEESAW_X + 0.5, "y2", y + 1, "z2", az + WipeoutPark.SEESAW_Z2,
                "width", 7, "swing", 9, "strength", 0.1, "material", "red_concrete", "stripe", "yellow_concrete");
        for (int lane = 0; lane < WipeoutPark.STONES_X.length; lane++) for (int i = 0; i < WipeoutPark.STONES; i++) {
            int x = ax + WipeoutPark.STONES_X[lane], z = az + WipeoutPark.STONES_Z + 3 * i;
            set("obstacles.stone" + (lane * WipeoutPark.STONES + i + 1), "type", "stone", "x", x, "y", y + 1 + i, "z", z, "x2", x + 2, "y2", y + 1 + i, "z2", z + 1, "yaw", 90,
                    "on", STONE_ON, "off", STONE_OFF, "warn", 0.8, "phase", (i * 0.37 + lane * 0.2) % 1, "material", new String[]{"lime_concrete", "yellow_concrete", "orange_concrete", "magenta_concrete", "light_blue_concrete"}[(i + lane * 2) % 5], "stripe", "red_concrete");
        }
        for (int i = 0; i < 2; i++)
            set("obstacles.jump" + (i + 1), "type", "trampoline", "x", ax + WipeoutPark.JUMPS_X[i], "y", y + WipeoutPark.JUMPS_H[i], "z", az + WipeoutPark.JUMPS_Z[0], "x2", ax + WipeoutPark.JUMPS_X[i], "y2", y + WipeoutPark.JUMPS_H[i],
                    "z2", az + WipeoutPark.JUMPS_Z[1], "width", 2.8, "arms", 4, "yaw", 270, "strength", JUMP_ON, "up", JUMP_UP, "on", 12, "material", "black_concrete", "stripe", i == 0 ? "lime_concrete" : "magenta_concrete");
        set("obstacles.slide", "type", "belt", "x", ax + WipeoutPark.LAST_X - WipeoutPark.LAST + 1, "y", y + 1, "z", az + WipeoutPark.LAST_Z - 9, "x2", ax + WipeoutPark.LAST_X + 1, "y2", y + 24.5, "z2", az + WipeoutPark.LAST_Z + 10,
                "yaw", 270, "strength", 0.42, "arms", 0);
    }

    static final double RING_ROPE = 5, RING_SWING = 38, RING_PERIOD = 3.2, RING_ON = 0.3, RING_UP = 0.5, STONE_ON = 3.4, STONE_OFF = 1.2, JUMP_ON = 0.3, JUMP_UP = 1.45;

    private void zone(String path, World w, Location a, int x1, int x2, int z1, int z2, int h) {
        arena.setRegion(path, a.clone().add(x1, h, z1).toBlockLocation(), a.clone().add(x2, h + 3, z2).toBlockLocation());
    }

    private void pad(String id, int x, int y, int z, double yaw, double h, double v) {
        set("pads." + id, "x", x, "y", y, "z", z, "yaw", yaw, "h", h, "v", v, "cooldown", 20);
    }

    private void ball(String id, double x, double y, double z) {
        set("obstacles." + id, "type", "ball", "x", x, "y", y - 0.8, "z", z, "radius", 2.0, "strength", BOUNCE_ON, "up", BOUNCE_UP, "material", "red_concrete");
    }

    /** What a ball does with whoever lands on it (the test runs the course with these). */
    static final double BOUNCE_ON = 0.32, BOUNCE_UP = 0.8;

    private void slider(String id, double x, double y, double z, double x2, double z2, double period, double width, double depth, double height, String material) {
        set("obstacles." + id, "type", "slider", "x", x, "y", y, "z", z, "x2", x2, "y2", y, "z2", z2, "width", width, "depth", depth, "height", height, "period", period, "material", material);
    }

    private void set(String path, Object... values) {
        for (int i = 0; i < values.length; i += 2) getConfig().set("arena." + path + "." + values[i], values[i + 1]);
    }
}
