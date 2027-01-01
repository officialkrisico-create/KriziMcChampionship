package nl.kmc.laser;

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

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;

/**
 * Laser Logic: team puzzle boards where mirrors have to be turned until the beam reaches the receivers.
 * Setup: {@code /laser world}, {@code /laser board add} (stand on the corner with the lowest x and z of
 * every team's board, at the height of the components), then {@code /laser validate}.
 */
public final class LaserLogicPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "laser_logic";

    private ArenaConfig arena;
    private LaserLogicManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Laser Logic"; }
    @Override protected Material icon() { return Material.REDSTONE_LAMP; }
    @Override protected int minPlayers() { return 1; }
    @Override protected String description() { return "Draai de spiegels zo dat de laserstraal alle ontvangers bereikt."; }
    @Override protected String objective() { return "Los de meeste puzzels op als team."; }

    @Override
    protected List<String> scoringLines() {
        return List.of(actionLine("easy"), actionLine("hard"), actionLine("first"), actionLine("nohint"), actionLine("everyone"), teamPlacementLine());
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new LaserLogicManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new LaserCommand();
        var c = getCommand("laser");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    private final class LaserCommand extends ArcadeCommand {
        LaserCommand() {
            super(LaserLogicPlugin.this, LaserLogicPlugin.this.arena,
                    () -> (ArcadeGameManager) LaserLogicPlugin.this.manager, "laserlogic.admin", "Laser Logic");
        }

        @Override protected List<String> problems() {
            return manager != null ? manager.getArenaIssues() : List.of("game niet beschikbaar");
        }

        @Override protected List<String> extraSubs() { return List.of("board", "robot", "moon", "prism", "finale", "puzzle", "editor", "info", "test", "reload"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if ((sub.equals("board") || sub.equals("robot")) && a.length == 2) return List.of("add", "clear", "list");
            if (sub.equals("editor") && a.length == 2)
                return List.of("new", "place", "wall", "clear", "required", "time", "points", "view", "show", "check", "save", "load", "delete", "list", "cancel");
            if (sub.equals("editor") && a.length == 3 && a[1].equalsIgnoreCase("place")) return List.of("0");
            if (sub.equals("editor") && a.length == 3 && (a[1].equalsIgnoreCase("load") || a[1].equalsIgnoreCase("delete"))) {
                List<String> ids = new ArrayList<>();
                for (var m : CustomPuzzles.load(CustomPuzzles.file(getDataFolder()))) ids.add(String.valueOf(m.get("id")));
                return ids;
            }
            if (sub.equals("editor") && a.length == 4 && a[1].equalsIgnoreCase("new")) return List.of("EASY", "MEDIUM", "HARD", "EXPERT");
            if (sub.equals("puzzle") && a.length == 2) return List.of("list", "show");
            if (sub.equals("puzzle") && a.length == 3) {
                List<String> ids = new ArrayList<>();
                for (PuzzleDef d : manager.loadPuzzles(new ArrayList<>())) ids.add(d.id());
                return ids;
            }
            return List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "reload" -> { reloadConfig(); ok(s, "Config herladen."); return true; }
                case "board" -> { board(s, a); return true; }
                case "robot" -> {
                    String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
                    if (act.equals("clear")) { arena.clearLocs("robots"); ok(s, "Robotplekken gewist; elke robot staat weer links naast zijn bord."); }
                    else if (act.equals("add")) { if (s instanceof Player p) ok(s, "Plek voor robot #" + arena.addLoc("robots", p.getLocation()) + " gezet."); else err(s, "Alleen spelers."); }
                    else s.sendMessage("§7Eigen robotplekken: §f" + arena.locs("robots").size() + " §7(/" + label + " robot add|clear)");
                    return true;
                }
                case "moon", "prism" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    arena.clearLocs(sub);
                    arena.addLoc(sub, p.getLocation());
                    ok(s, sub.equals("moon") ? "Hier hangt de maan in de finale (houd 7 blokken rondom vrij)." : "Hier begint de reuzenstraal in de finale.");
                    return true;
                }
                case "finale" -> { if (manager != null && manager.skipToFinale()) ok(s, "De finale begint nu."); else err(s, "Er is geen game bezig."); return true; }
                case "puzzle" -> { puzzle(s, a); return true; }
                case "editor" -> { editor(s, a, label); return true; }
                case "info" -> { info(s); return true; }
                case "test" -> { test(s); return true; }
                default -> { return false; }
            }
        }

        private void info(CommandSender s) {
            List<String> problems = new ArrayList<>();
            List<PuzzleDef> defs = manager.loadPuzzles(problems);
            int e = 0, m = 0, h = 0;
            for (PuzzleDef d : defs) {
                switch (d.difficulty()) { case EASY -> e++; case MEDIUM -> m++; case HARD -> h++; }
            }
            s.sendMessage("§6Laser Logic §7— borden: §f" + arena.locs("boards").size() + " §7| puzzels: §f" + defs.size()
                    + " §7(makkelijk " + e + ", gemiddeld " + m + ", moeilijk " + h + ") §7| generator: §f"
                    + getConfig().getBoolean("generator.enabled", true));
        }

        /** Dry validation of every puzzle: solvable, not solved at the start, and what a generated one looks like. */
        private void test(CommandSender s) {
            List<String> problems = new ArrayList<>();
            List<PuzzleDef> defs = manager.loadPuzzles(problems);
            if (problems.isEmpty()) ok(s, defs.size() + " puzzels geldig en oplosbaar.");
            else problems.forEach(p -> err(s, p));
            PuzzleDef g = PuzzleGenerator.generate("test", PuzzleDef.Difficulty.MEDIUM, 11, 9, 4, 175, 120, new java.util.Random());
            s.sendMessage(g != null ? "§7Generator: §agelukt §7(een gegenereerde medium-puzzel is geldig)" : "§7Generator: §cmislukt");
        }

        private void board(CommandSender s, String[] a) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    Location at = p.getLocation().getBlock().getLocation();
                    int n = arena.addLoc("boards", at);
                    ok(s, "Bord #" + n + " (team " + n + " in alfabetische volgorde) staat op " + at.getBlockX() + ", "
                            + at.getBlockY() + ", " + at.getBlockZ() + " — dit is de hoek met de laagste x en z.");
                }
                case "clear" -> { arena.clearLocs("boards"); ok(s, "Borden gewist."); }
                default -> {
                    int i = 1;
                    for (Location l : arena.locs("boards"))
                        s.sendMessage("§7#" + (i++) + " §f" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ());
                    if (i == 1) s.sendMessage("§7Geen borden.");
                }
            }
        }

        // ── The puzzle editor ─────────────────────────────────────────────────

        private final Map<String, PuzzleDraft> drafts = new HashMap<>();

        private String who(CommandSender s) { return s instanceof Player p ? p.getUniqueId().toString() : "console"; }

        private void show(CommandSender s, PuzzleDraft d) {
            s.sendMessage("§6" + d.id() + " §7— " + d.width() + "x" + d.height()
                    + " (> emitter, / \\ spiegel, S splitter, F filter, X absorber, R ontvanger, M menger, T teleporter, P prisma, G zakkende muur, # muur)");
            for (String row : d.ascii()) s.sendMessage("§f" + row.replace(' ', ' '));
        }

        private void editor(CommandSender s, String[] a, String label) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "help";
            PuzzleDraft d = drafts.get(who(s));
            File store = CustomPuzzles.file(getDataFolder());
            if (act.equals("help") || (d == null && !act.equals("new") && !act.equals("load") && !act.equals("list") && !act.equals("delete"))) {
                s.sendMessage("§6=== /" + label + " editor ===");
                s.sendMessage("§e new <naam> <EASY|MEDIUM|HARD|EXPERT> <breedte> <hoogte> §7— een lege puzzel beginnen");
                s.sendMessage("§e place <x> <y> <emitter|mirror|splitter|absorber|filter|receiver|mixer|teleporter|prism|gate|wall> [dir=EAST color=RED orient=SLASH id=m1 unlocked-by=r1 rotatable=false need-color=RED need-dir=NORTH pair=a]");
                s.sendMessage("§e wall <x> <y> | clear <x> <y> §7— een muur zetten / een cel leegmaken (x naar het oosten, y naar het zuiden, vanaf 0)");
                s.sendMessage("§e required <id...> | time <sec> | points <n> | view <FLAT|WALL|FLOORS> §7— welke ontvangers moeten branden, tijdslimiet, punten, plat/rechtop/drie verdiepingen");
                s.sendMessage("§e show | check | save §7— tekening, de controle van het spel (oplosbaar, niet al opgelost), opslaan in puzzles-custom.yml");
                s.sendMessage("§e load <naam> | delete <naam> | list | cancel");
                if (d == null) s.sendMessage("§7Je hebt nog geen puzzel in bewerking: begin met §enew§7 of §eload§7.");
                return;
            }
            switch (act) {
                case "new" -> {
                    if (a.length < 6) { err(s, "Gebruik: /" + label + " editor new <naam> <moeilijkheid> <breedte> <hoogte>"); return; }
                    Object r;
                    try { r = PuzzleDraft.create(a[2], a[3], Integer.parseInt(a[4]), Integer.parseInt(a[5])); }
                    catch (NumberFormatException e) { err(s, "Breedte en hoogte moeten getallen zijn."); return; }
                    if (r instanceof String msg) { err(s, msg); return; }
                    drafts.put(who(s), (PuzzleDraft) r);
                    ok(s, "Nieuwe puzzel '" + a[2] + "'. Zet onderdelen met /" + label + " editor place ...; /" + label + " editor show toont het bord.");
                }
                case "load" -> {
                    if (a.length < 3) { err(s, "Gebruik: /" + label + " editor load <naam>"); return; }
                    for (var m : CustomPuzzles.load(store)) {
                        if (!String.valueOf(m.get("id")).equalsIgnoreCase(a[2])) continue;
                        drafts.put(who(s), PuzzleDraft.fromMap(m));
                        ok(s, "'" + m.get("id") + "' geladen om te bewerken.");
                        show(s, drafts.get(who(s)));
                        return;
                    }
                    for (Object o : getConfig().getList("puzzles", List.of())) {            // a puzzle from config.yml can be copied and changed
                        if (o instanceof Map<?, ?> m && String.valueOf(m.get("id")).equalsIgnoreCase(a[2])) {
                            drafts.put(who(s), PuzzleDraft.fromMap(m));
                            ok(s, "'" + m.get("id") + "' uit config.yml gekopieerd; sla hem onder een andere naam op met een nieuwe puzzel, of overschrijf hem met save (de custom-versie gaat voor).");
                            show(s, drafts.get(who(s)));
                            return;
                        }
                    }
                    err(s, "Geen puzzel '" + a[2] + "' (zie /" + label + " editor list).");
                }
                case "list" -> {
                    var saved = CustomPuzzles.load(store);
                    s.sendMessage("§6Eigen puzzels (" + saved.size() + "): §f" + (saved.isEmpty() ? "geen"
                            : String.join("§7, §f", saved.stream().map(m -> String.valueOf(m.get("id"))).toList())));
                }
                case "delete" -> {
                    if (a.length < 3) { err(s, "Gebruik: /" + label + " editor delete <naam>"); return; }
                    try { if (CustomPuzzles.delete(store, a[2])) ok(s, "'" + a[2] + "' verwijderd."); else err(s, "Geen eigen puzzel '" + a[2] + "'."); }
                    catch (java.io.IOException e) { err(s, "Verwijderen mislukt: " + e.getMessage()); }
                }
                case "cancel" -> { drafts.remove(who(s)); ok(s, "Bewerking gestopt (niets opgeslagen)."); }
                case "place" -> {
                    if (a.length < 5) { err(s, "Gebruik: /" + label + " editor place <x> <y> <onderdeel> [sleutel=waarde ...]"); return; }
                    try {
                        String e = d.place(Integer.parseInt(a[2]), Integer.parseInt(a[3]), a[4], List.of(a).subList(5, a.length));
                        if (e != null) err(s, e); else show(s, d);
                    } catch (NumberFormatException e) { err(s, "x en y moeten getallen zijn."); }
                }
                case "wall", "clear" -> {
                    if (a.length < 4) { err(s, "Gebruik: /" + label + " editor " + act + " <x> <y>"); return; }
                    try {
                        int x = Integer.parseInt(a[2]), y = Integer.parseInt(a[3]);
                        if (act.equals("wall")) { String e = d.place(x, y, "wall", List.of()); if (e != null) { err(s, e); return; } } else d.clear(x, y);
                        show(s, d);
                    } catch (NumberFormatException e) { err(s, "x en y moeten getallen zijn."); }
                }
                case "required" -> { d.setRequired(List.of(a).subList(2, a.length)); ok(s, a.length > 2 ? "Verplichte ontvangers gezet." : "Alle ontvangers zijn weer verplicht."); }
                case "time" -> {
                    try { d.setTimeLimit(Integer.parseInt(a[2])); ok(s, "Tijdslimiet gezet."); } catch (RuntimeException e) { err(s, "Gebruik: /" + label + " editor time <seconden>"); }
                }
                case "points" -> {
                    try { d.setPoints(Integer.parseInt(a[2])); ok(s, "Punten gezet."); } catch (RuntimeException e) { err(s, "Gebruik: /" + label + " editor points <aantal>"); }
                }
                case "view" -> { String e = a.length < 3 ? "Gebruik: /" + label + " editor view <FLAT|WALL|FLOORS|AUTO>" : d.setView(a[2]); if (e != null) err(s, e); else ok(s, "Weergave gezet."); }
                case "show" -> show(s, d);
                case "check" -> {
                    List<String> problems = d.check();
                    if (problems.isEmpty()) {
                        PuzzleDef def = d.toDef(new ArrayList<>());
                        var sol = def == null ? null : LaserSim.solve(def.board(), PuzzleDef.MAX_STEPS);
                        ok(s, "Geldig en oplosbaar." + (sol != null ? " Oplossing: " + sol : ""));
                    } else problems.forEach(p -> err(s, p));
                }
                case "save" -> {
                    List<String> problems = d.check();
                    if (!problems.isEmpty()) { problems.forEach(p -> err(s, p)); err(s, "Niet opgeslagen: los dit eerst op."); return; }
                    try {
                        CustomPuzzles.save(store, d.toMap());
                        ok(s, "'" + d.id() + "' opgeslagen in puzzles-custom.yml. Hij doet mee zodra de game puzzels laadt (bij de volgende start).");
                    } catch (java.io.IOException e) { err(s, "Opslaan mislukt: " + e.getMessage()); }
                }
                default -> err(s, "Onbekend: /" + label + " editor help");
            }
        }

        private void puzzle(CommandSender s, String[] a) {
            List<String> problems = new ArrayList<>();
            List<PuzzleDef> defs = manager.loadPuzzles(problems);
            if (a.length < 3 || !a[1].equalsIgnoreCase("show")) {
                for (PuzzleDef d : defs)
                    s.sendMessage("§7" + d.id() + " §8— §f" + d.difficulty() + " §7" + d.points() + " ptn, "
                            + d.timeLimitSeconds() + " s, " + d.board().width() + "x" + d.board().height());
                return;
            }
            for (PuzzleDef d : defs) {
                if (!d.id().equalsIgnoreCase(a[2])) continue;
                s.sendMessage("§6" + d.id() + " §7— " + d.difficulty() + " (> emitter, / \\ spiegel, R ontvanger, # muur)");
                for (String row : d.board().toAscii()) s.sendMessage("§f" + row);
                var sol = LaserSim.solve(d.board(), PuzzleDef.MAX_STEPS);
                s.sendMessage(sol != null ? "§7Oplossing: §f" + sol : "§cGeen oplossing!");
                return;
            }
            err(s, "Onbekende puzzel '" + a[2] + "'.");
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** Eight boards of 11 x 9 in the bays of a laboratory in space ({@link PrismLab}). */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        var s = new PrismLab(TestArenaKit.anchor(origin)).build();
        arena.setWorld(w);
        arena.clearLocs("boards");
        arena.clearLocs("spawns");
        for (int[] b : PrismLab.BOARDS) arena.addLoc("boards", s.block(b[0], 1, b[1]).getLocation());
        arena.clearLocs("robots");
        arena.clearLocs("moon");
        arena.clearLocs("prism");
        arena.addLoc("moon", s.block(-24, 25, 0).getLocation());
        arena.addLoc("prism", s.block(0, 23, 0).getLocation().add(0.5, 0, 0.5));
        w.setTime(18000);
        return arena.locs("boards").get(0).clone().add(-2, 0, 4);
    }
}
