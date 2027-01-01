package nl.kmc.knockout;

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

public final class KnockoutKingsPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "knockout_kings";

    private ArenaConfig arena;
    private KnockoutKingsManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Knockout Kings"; }
    @Override protected Material icon() { return Material.STICK; }
    @Override protected int minPlayers() { return 2; }
    @Override protected String description() { return "Sla je tegenstanders van het platform — drie rondes."; }
    @Override protected String objective() { return "Behaal de meeste punten met eliminaties en overleven."; }
    @Override protected List<String> scoringLines() {
        return List.of(placementLine(), actionLine("knockout"), actionLine("hill"), actionLine("win"));
    }

    @Override
    protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new KnockoutKingsManager(this, reg, stats, arena);
        return manager;
    }

    @Override
    protected void onGameEnable() {
        var cmd = new KnockoutCommand();
        var c = getCommand("knockout");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    List<String> problems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld");
        if (arena.region("platform") == null) p.add("geen platform");
        if (arena.locs("spawns").isEmpty()) p.add("geen startposities");
        return p;
    }

    private final class KnockoutCommand extends ArcadeCommand {
        KnockoutCommand() {
            super(KnockoutKingsPlugin.this, KnockoutKingsPlugin.this.arena, () -> (ArcadeGameManager) KnockoutKingsPlugin.this.manager, "knockout.admin", "Knockout Kings");
        }

        @Override protected List<String> problems() { return KnockoutKingsPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("platform", "hill", "respawn", "killy", "chaos", "event"); }

        @Override
        protected List<String> extraTab(String sub, String[] a) {
            if (sub.equals("chaos") && a.length == 2)
                return KnockoutKingsManager.MODIFIERS.stream().map(String::toLowerCase).filter(n -> n.startsWith(a[1].toLowerCase())).toList();
            if (sub.equals("event") && a.length == 2)
                return KnockoutKingsManager.EVENTS.stream().map(String::toLowerCase).filter(n -> n.startsWith(a[1].toLowerCase())).toList();
            return (sub.equals("respawn") || sub.equals("hill")) && a.length == 2 ? List.of("add", "clear") : List.of();
        }

        @Override
        protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            if (sub.equals("chaos")) {
                s.sendMessage(KnockoutKingsPlugin.this.manager == null ? "§cNiet beschikbaar."
                        : KnockoutKingsPlugin.this.manager.forceModifier(a.length > 1 ? a[1] : ""));
                return true;
            }
            if (sub.equals("event")) {
                s.sendMessage(KnockoutKingsPlugin.this.manager == null ? "§cNiet beschikbaar."
                        : KnockoutKingsPlugin.this.manager.forceEvent(a.length > 1 ? a[1] : ""));
                return true;
            }
            if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
            switch (sub) {
                case "platform" -> {
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2."); return true; }
                    arena.setRegion("platform", sel[0], sel[1]);
                    ok(s, "Platform gezet.");
                }
                case "hill" -> {
                    if (a.length > 1 && a[1].equalsIgnoreCase("clear")) { arena.remove("hill"); ok(s, "Heuvel gewist: het midden van het platform wordt gebruikt."); return true; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Zet eerst /" + label + " pos1 en pos2 (de heuvel; geef hem wat hoogte)."); return true; }
                    arena.setRegion("hill", sel[0], sel[1]);
                    ok(s, "Heuvel gezet: wie er alleen op staat krijgt punten per seconde.");
                }
                case "respawn" -> {
                    if (a.length > 1 && a[1].equalsIgnoreCase("clear")) { arena.clearLocs("respawns"); ok(s, "Respawns gewist."); }
                    else ok(s, "Respawn #" + arena.addLoc("respawns", p.getLocation()) + " toegevoegd.");
                }
                case "killy" -> {
                    getConfig().set("arena.kill-y", p.getLocation().getBlockY());
                    saveConfig();
                    ok(s, "Spelers onder Y=" + p.getLocation().getBlockY() + " zijn eruit.");
                }
                default -> { return false; }
            }
            return true;
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** The platform in the crater of a volcano ({@link VolcanoRing}) with 32 start positions on two rings. */
    @Override
    protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), y = a.getBlockY();
        int half = VolcanoRing.HALF;
        new VolcanoRing(a).build();
        w.setTime(18000);                                                 // the lava gives the light

        arena.setWorld(w);
        arena.setRegion("platform", new Location(w, cx - half, y, cz - half), new Location(w, cx + half, y, cz + half));
        arena.setRegion("hill", new Location(w, cx - 3, y, cz - 3), new Location(w, cx + 3, y + 3, cz + 3));   // the golden middle
        arena.clearLocs("spawns");
        List<Location> outer = TestArenaKit.ring(w, cx, y + 1, cz, 16, 16), inner = TestArenaKit.ring(w, cx, y + 1, cz, 10, 16);
        for (int i = 0; i < 16; i++) { arena.addLoc("spawns", outer.get(i)); arena.addLoc("spawns", inner.get((i + 8) % 16)); }
        arena.clearLocs("respawns");
        for (Location s : TestArenaKit.ring(w, cx, y + 1, cz, 7, 8)) arena.addLoc("respawns", s);
        getConfig().set("arena.kill-y", y - 8);
        saveConfig();
        return arena.locs("spawns").get(0);
    }
}
