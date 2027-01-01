package nl.kmc.blockball;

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
 * Blockball: team football with a logical ball. Setup per field:
 * {@code /blockball pos1}+{@code pos2} then {@code field add <id>}, the same for {@code goal <id> a|b},
 * then {@code ball <id>} and {@code fspawn <id> a|b}; {@code spawn add} sets the waiting spot.
 */
public final class BlockballPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "blockball";

    private ArenaConfig arena;
    private BlockballManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Blockball"; }
    @Override protected Material icon() { return Material.SLIME_BLOCK; }
    @Override protected int minPlayers() { return 2; }
    @Override protected String description() { return "Voetbal met een blokbal: schop de bal in het doel van de tegenstander."; }
    @Override protected String objective() { return "Win je wedstrijd door meer doelpunten te maken."; }

    @Override
    protected List<String> scoringLines() {
        return List.of(actionLine("win"), actionLine("goal"), actionLine("assist"), actionLine("save"), teamPlacementLine(),
                "Linksklik = schop, sneak + linksklik = schot, rechtsklik = pass");
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new BlockballManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new BallCommand();
        var c = getCommand("blockball");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    private final class BallCommand extends ArcadeCommand {
        BallCommand() {
            super(BlockballPlugin.this, BlockballPlugin.this.arena,
                    () -> (ArcadeGameManager) BlockballPlugin.this.manager, "blockball.admin", "Blockball");
        }

        @Override protected List<String> problems() {
            return manager != null ? manager.getArenaIssues() : List.of("game niet beschikbaar");
        }

        @Override protected List<String> extraSubs() { return List.of("field", "goal", "ball", "fspawn", "variant", "show", "info", "reload"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (sub.equals("field") && a.length == 2) return List.of("add", "remove", "list", "clear");
            if (sub.equals("variant") && a.length == 2) return List.of("normal", "mist", "cars", "random");
            if (sub.equals("show") && a.length == 2) return List.of("season", "dark", "slow", "crowd", "penalties");
            if ((sub.equals("goal") || sub.equals("fspawn")) && a.length == 3) return List.of("a", "b");
            if ((sub.equals("goal") || sub.equals("fspawn") || sub.equals("ball")) && a.length == 2)
                return new ArrayList<>(arena.regions("fields").keySet());
            return List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "reload" -> { reloadConfig(); ok(s, "Config herladen."); return true; }
                case "info" -> { info(s); return true; }
                case "field" -> { field(s, a); return true; }
                case "goal" -> { goal(s, a); return true; }
                case "ball" -> { ball(s, a); return true; }
                case "fspawn" -> { fspawn(s, a); return true; }
                case "variant" -> {
                    String v = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                    if (!List.of("normal", "mist", "cars", "random").contains(v)) { err(s, "Gebruik: /blockball variant normal|mist|cars|random"); return true; }
                    getConfig().set("variants.force", v.equals("random") ? "" : v);
                    saveConfig();
                    ok(s, v.equals("random") ? "Elke ronde wordt weer een gewone of een bijzondere ronde geloot." : "Vanaf de volgende ronde altijd: " + v + ".");
                    return true;
                }
                case "show" -> {
                    if (a.length < 2 || !manager.demo(a[1].toLowerCase(Locale.ROOT))) err(s, "Gebruik tijdens een wedstrijd: /blockball show season|dark|slow|crowd|penalties");
                    return true;
                }
                default -> { return false; }
            }
        }

        private void info(CommandSender s) {
            var fields = manager.loadFields(null);
            s.sendMessage("§6Blockball §7— velden (compleet): §f" + fields.size() + "§7/§f" + arena.regions("fields").size()
                    + " §7| wachtplekken: §f" + arena.locs("spawns").size());
            for (var f : fields)
                s.sendMessage("§7" + f.id() + " §8— §f" + (int) f.bounds().sizeX() + "x" + (int) f.bounds().sizeZ()
                        + " §7spawns A/B: " + f.spawnsA().size() + "/" + f.spawnsB().size());
        }

        private void field(CommandSender s, String[] a) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    if (a.length < 3) { err(s, "Gebruik: /blockball field add <id> (na pos1 en pos2)"); return; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst pos1 en pos2 (de hoeken van het veld, vloer tot plafond)."); return; }
                    arena.setRegion("fields." + a[2].toLowerCase(Locale.ROOT), sel[0], sel[1]);
                    ok(s, "Veld '" + a[2] + "' opgeslagen. Volgende: goal " + a[2] + " a|b, ball " + a[2] + ", fspawn " + a[2] + " a|b.");
                }
                case "remove" -> {
                    if (a.length < 3) { err(s, "Gebruik: /blockball field remove <id>"); return; }
                    String id = a[2].toLowerCase(Locale.ROOT);
                    arena.remove("fields." + id);
                    arena.remove("goal_a." + id);
                    arena.remove("goal_b." + id);
                    arena.remove("ball." + id);
                    arena.remove("spawns_a." + id);
                    arena.remove("spawns_b." + id);
                    ok(s, "Veld '" + id + "' verwijderd.");
                }
                case "clear" -> {
                    for (String k : List.of("fields", "goal_a", "goal_b", "ball", "spawns_a", "spawns_b")) arena.remove(k);
                    ok(s, "Alle velden gewist.");
                }
                default -> {
                    for (String id : arena.regions("fields").keySet()) s.sendMessage("§7- §f" + id);
                    if (arena.regions("fields").isEmpty()) s.sendMessage("§7Geen velden.");
                }
            }
        }

        private void goal(CommandSender s, String[] a) {
            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
            if (a.length < 3) { err(s, "Gebruik: /blockball goal <veld> a|b (na pos1 en pos2 om het doel)"); return; }
            Location[] sel = arena.selection(p);
            if (sel == null) { err(s, "Zet eerst pos1 en pos2 om het doel."); return; }
            String side = a[2].equalsIgnoreCase("b") ? "goal_b" : "goal_a";
            arena.setRegion(side + "." + a[1].toLowerCase(Locale.ROOT), sel[0], sel[1]);
            ok(s, "Doel " + a[2].toUpperCase(Locale.ROOT) + " van veld '" + a[1] + "' opgeslagen.");
        }

        private void ball(CommandSender s, String[] a) {
            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
            if (a.length < 2) { err(s, "Gebruik: /blockball ball <veld> (op de middenstip)"); return; }
            arena.setLoc("ball." + a[1].toLowerCase(Locale.ROOT), p.getLocation());
            ok(s, "Bal-spawn van veld '" + a[1] + "' gezet.");
        }

        private void fspawn(CommandSender s, String[] a) {
            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
            if (a.length < 3) { err(s, "Gebruik: /blockball fspawn <veld> a|b"); return; }
            String path = (a[2].equalsIgnoreCase("b") ? "spawns_b." : "spawns_a.") + a[1].toLowerCase(Locale.ROOT);
            ok(s, "Spawn #" + arena.addLoc(path, p.getLocation()) + " voor team " + a[2].toUpperCase(Locale.ROOT)
                    + " van veld '" + a[1] + "' toegevoegd.");
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** Four fields, each a world of its own, in one stadium ({@link WorldsStadium}); who does not play watches from the deck in the middle. */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        var stadium = new WorldsStadium(TestArenaKit.anchor(origin));
        var s = stadium.build();

        for (String k : List.of("fields", "goal_a", "goal_b", "ball", "spawns_a", "spawns_b")) arena.remove(k);
        arena.setWorld(w);
        arena.clearLocs("spawns");
        int hx = WorldsStadium.HALF_X, hz = WorldsStadium.HALF_Z;
        for (int i = 0; i < 4; i++) {
            int x = WorldsStadium.FIELDS[i][0], z = WorldsStadium.FIELDS[i][1];
            String id = "f" + (i + 1);
            arena.setRegion("fields." + id, corner(s, x - hx, 1, z - hz), corner(s, x + hx, 6, z + hz));
            arena.setRegion("goal_a." + id, corner(s, x - hx, 1, z - 4), corner(s, x - hx + 2, 3, z + 4));
            arena.setRegion("goal_b." + id, corner(s, x + hx - 2, 1, z - 4), corner(s, x + hx, 3, z + 4));
            arena.setLoc("ball." + id, s.at(x, 1.5, z));
            for (int k = 0; k < 4; k++) {
                arena.addLoc("spawns_a." + id, faced(s.at(x - 8, 1, z - 3 + k * 2), -90f));
                arena.addLoc("spawns_b." + id, faced(s.at(x + 8, 1, z - 3 + k * 2), 90f));
            }
        }
        for (Location l : s.spread(8, WorldsStadium.DECK + 1, 4, 6.5)) arena.addLoc("spawns", l);
        arena.clearLocs("crowd");
        for (Location l : stadium.seats()) arena.addLoc("crowd", l);
        w.setTime(18000);
        return arena.locs("spawns").get(0);
    }

    private static Location corner(nl.kmc.game.api.ArenaSketch s, int x, int h, int z) { return s.block(x, h, z).getLocation(); }

    private static Location faced(Location l, float yaw) { l.setYaw(yaw); return l; }
}
