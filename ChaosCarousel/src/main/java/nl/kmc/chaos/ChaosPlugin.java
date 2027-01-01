package nl.kmc.chaos;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.game.api.arcade.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

/** Chaos Carousel: a turning floor and a wheel that keeps changing the rules. Setup with {@code /chaos}; {@code /kmctest chaos_carousel} builds an arena. */
public final class ChaosPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "chaos_carousel";

    private ArenaConfig arena;
    private ChaosManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Chaos Carousel"; }
    @Override protected Material icon() { return Material.MUSIC_DISC_CAT; }
    @Override protected int minPlayers() { return 2; }
    @Override protected String description() { return "Een draaiende arena waarin een rad steeds de spelregels verandert."; }
    @Override protected String objective() { return "Val niet van de carrousel, welke regel er ook geldt."; }
    @Override protected List<String> scoringLines() {
        return List.of(placementLine(), actionLine("spin"), actionLine("push"), actionLine("survivor"));
    }

    @Override protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new ChaosManager(this, reg, stats, arena);
        return manager;
    }

    @Override protected void onGameEnable() {
        var cmd = new ChaosCommand();
        var c = getCommand("chaos");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
        for (String s : getConfig().getStringList("rules-off")) if (Rule.of(s) == null) getLogger().warning("config: rules-off: '" + s + "' bestaat niet");
    }

    @Override protected void onGameDisable() { if (manager != null && manager.isRunning()) manager.end(); }

    Set<Rule> enabledRules() {
        Set<Rule> l = EnumSet.allOf(Rule.class);
        for (String s : getConfig().getStringList("rules-off")) { Rule r = Rule.of(s); if (r != null) l.remove(r); }
        return l;
    }

    List<String> problems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld");
        var g = arena.region("disc");
        if (g == null) p.add("geen vloer (/chaos disc <straal>)");
        else if (Math.min(g.sizeX(), g.sizeZ()) < 25) p.add("de vloer is te klein (straal minstens 12)");
        if (enabledRules().stream().filter(r -> r.from == 1).count() < 8) p.add("te weinig regels aan (rules-off): er moeten er minstens 8 zijn die vanaf het begin mogen");
        return p;
    }

    private void disc(World w, int x, int feetY, int z, int radius) { arena.setRegion("disc", new Location(w, x - radius, feetY, z - radius), new Location(w, x + radius, feetY, z + radius)); }

    private final class ChaosCommand extends ArcadeCommand {
        ChaosCommand() { super(ChaosPlugin.this, ChaosPlugin.this.arena, () -> ChaosPlugin.this.manager, "chaos.admin", "Chaos Carousel"); }

        @Override protected List<String> problems() { return ChaosPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("disc", "rule", "rules"); }
        @Override protected List<String> extraTab(String sub, String[] a) {
            return sub.equals("rule") && a.length == 2 ? Arrays.stream(Rule.values()).map(Rule::id).filter(n -> n.startsWith(a[1].toLowerCase(Locale.ROOT))).toList() : List.of();
        }

        @Override protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "disc" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    if (manager.isRunning()) { err(s, "Er loopt een game."); return true; }
                    int r = a.length > 1 && a[1].matches("\\d{1,2}") ? Integer.parseInt(a[1]) : 16;
                    if (r < 12 || r > 24) { err(s, "De straal moet tussen 12 en 24 liggen; 16 is goed voor 16 tot 32 spelers."); return true; }
                    if (arena.world() == null) arena.setWorld(p.getWorld());
                    if (!p.getWorld().equals(arena.world())) { err(s, "Je staat niet in de arena-wereld."); return true; }
                    Location l = p.getLocation();
                    disc(p.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), r);
                    ok(s, "Midden gezet waar je staat, straal " + r + ". De vloer komt er bij de start van een game vanzelf; houd " + (r + 10) + " blokken rondom en 30 blokken erboven vrij.");
                }
                case "rule" -> {
                    Rule r = a.length > 1 ? Rule.of(a[1]) : null;
                    if (r == null) { err(s, "Gebruik: /" + label + " rule <naam>; zie /" + label + " rules"); return true; }
                    String e = manager.force(r);
                    if (e == null) ok(s, r.id() + " komt bij de volgende draai van het rad."); else err(s, e);
                }
                case "rules" -> {
                    Set<Rule> on = enabledRules();
                    StringBuilder b = new StringBuilder("§d" + on.size() + " regels: ");
                    for (Rule r : Rule.values()) b.append(on.contains(r) ? "§a" : "§8§m").append(r.id()).append("§r ");
                    s.sendMessage(b.toString());
                }
                default -> { return false; }
            }
            return true;
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** The floor itself is drawn by the game; round it comes a fair ({@link Funfair}) or the room of a giant child ({@link ToyRoom}). */
    @Override protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), y = a.getBlockY(), r = 19;   // about 35 blocks per player with 32 players
        boolean toys = getConfig().getString("arena-look.theme", "fair").equalsIgnoreCase("toys");
        if (toys) new ToyRoom(a).build(); else new Funfair(a).build();
        arena.setWorld(w);
        disc(w, cx, y + 1, cz, r);
        arena.setLoc("fair", toys ? null : new Location(w, cx + 0.5, y + 1, cz + 0.5));   // the rides move during a game
        manager.idleFloor();
        return new Location(w, cx + 0.5, y + 1, cz + 0.5);
    }

    /** The middle of the disc: the config has no places of its own, players are spread over the disc. */
    @Override protected org.bukkit.Location lookAround() {
        var c = getConfig().getConfigurationSection("arena.disc");
        var w = org.bukkit.Bukkit.getWorld(getConfig().getString("arena.world", ""));
        return c == null || w == null ? null : new org.bukkit.Location(w, (c.getDouble("x1") + c.getDouble("x2")) / 2 + 0.5, Math.max(c.getDouble("y1"), c.getDouble("y2")), (c.getDouble("z1") + c.getDouble("z2")) / 2 + 0.5);
    }
}
