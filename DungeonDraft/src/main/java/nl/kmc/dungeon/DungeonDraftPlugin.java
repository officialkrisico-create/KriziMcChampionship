package nl.kmc.dungeon;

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

import java.util.List;
import java.util.Locale;

/**
 * Dungeon Draft: every team runs its own dungeon lane and drafts its route room by room. Setup:
 * {@code /dungeon world}, then stand on the origin block of every team's lane and run
 * {@code /dungeon lane add}. The rooms lie relative to that origin (config.yml {@code rooms[].at}).
 */
public final class DungeonDraftPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "dungeon_draft";

    private ArenaConfig arena;
    private DungeonDraftManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Dungeon Draft"; }
    @Override protected Material icon() { return Material.WITHER_SKELETON_SKULL; }
    @Override protected int minPlayers() { return 1; }
    @Override protected String description() { return "Kies kamer voor kamer je eigen route door een dungeon en versla de eindbaas."; }
    @Override protected String objective() { return "Kom met je team zo ver mogelijk door de dungeon."; }

    @Override
    protected List<String> scoringLines() {
        return List.of(
                actionLine("room"), actionLine("heavy"), actionLine("boss"), actionLine("route"), actionLine("chest"), teamPlacementLine());
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new DungeonDraftManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new DungeonCommand();
        var c = getCommand("dungeon");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    private final class DungeonCommand extends ArcadeCommand {
        DungeonCommand() {
            super(DungeonDraftPlugin.this, DungeonDraftPlugin.this.arena,
                    () -> (ArcadeGameManager) DungeonDraftPlugin.this.manager, "dungeondraft.admin", "Dungeon Draft");
        }

        @Override protected List<String> problems() {
            return manager != null ? manager.getArenaIssues() : List.of("game niet beschikbaar");
        }

        @Override protected List<String> extraSubs() { return List.of("lane", "room", "info", "test", "reload"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (sub.equals("lane") && a.length == 2) return List.of("add", "clear", "list");
            if (sub.equals("room") && a.length == 2) return List.of("list", "info");
            return List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "reload" -> { reloadConfig(); ok(s, "Config herladen."); return true; }
                case "lane" -> { lane(s, a); return true; }
                case "room" -> { room(s, a); return true; }
                case "info", "test" -> { info(s); return true; }
                default -> { return false; }
            }
        }

        private void info(CommandSender s) {
            var parsed = manager.loadRooms();
            s.sendMessage("§5Dungeon Draft §7— banen: §f" + arena.locs("lanes").size() + " §7| kamers: §f" + parsed.rooms.size());
            var problems = new java.util.ArrayList<>(parsed.problems);
            problems.addAll(DungeonLogic.validate(parsed.rooms, getConfig().getInt("dungeon.length", 5),
                    getConfig().getInt("dungeon.route-choices", 3), getConfig().getBoolean("dungeon.boss-last", true)));
            if (problems.isEmpty()) ok(s, "De kamers zijn geldig en genoeg voor een run.");
            else problems.forEach(p -> err(s, p));
        }

        private void room(CommandSender s, String[] a) {
            var rooms = manager.loadRooms().rooms;
            if (a.length > 2) {
                for (var r : rooms) {
                    if (!r.id().equalsIgnoreCase(a[2])) continue;
                    s.sendMessage("§e" + r.name() + " §7(" + r.id() + ") §8— §f" + r.type() + " §7moeilijkheid §f" + r.difficulty()
                            + " §7munten §f" + r.purse() + " §7tijdslimiet §f" + r.timeLimitSeconds() + "s");
                    return;
                }
                err(s, "Onbekende kamer " + a[2]);
                return;
            }
            for (var r : rooms)
                s.sendMessage("§7- §f" + r.id() + " §8| §e" + r.type() + " §8| §7★" + r.difficulty() + " §8| §7" + r.purse() + " munten");
            if (rooms.isEmpty()) s.sendMessage("§7Geen kamers.");
        }

        private void lane(CommandSender s, String[] a) {
            String act = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
            switch (act) {
                case "add" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return; }
                    Location at = p.getLocation().getBlock().getLocation();
                    int n = arena.addLoc("lanes", at);
                    ok(s, "Baan #" + n + " (team " + n + " in alfabetische volgorde) heeft zijn oorsprong op " + at.getBlockX()
                            + ", " + at.getBlockY() + ", " + at.getBlockZ() + ".");
                }
                case "clear" -> { arena.clearLocs("lanes"); ok(s, "Banen gewist."); }
                default -> {
                    int i = 1;
                    for (Location l : arena.locs("lanes"))
                        s.sendMessage("§7#" + (i++) + " §f" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ());
                    if (i == 1) s.sendMessage("§7Geen banen.");
                }
            }
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** Eight lanes side by side in a castle ({@link DragonCastle}); every room is built at its {@code at} offset, so a full run can be played. */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        var castle = new DragonCastle(TestArenaKit.anchor(origin), manager.loadRooms().rooms);
        castle.build();
        arena.setWorld(w);
        arena.clearLocs("lanes");
        arena.clearLocs("spawns");
        for (int i = 0; i < DragonCastle.LANES; i++) arena.addLoc("lanes", castle.corner(i));
        w.setTime(18000);
        return arena.locs("lanes").get(0).clone().add(6.5, 0, 0.5);
    }
}
