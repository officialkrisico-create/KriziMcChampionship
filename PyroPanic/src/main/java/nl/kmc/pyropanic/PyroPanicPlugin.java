package nl.kmc.pyropanic;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.game.api.arcade.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Pyro Panic: dodge the shells on a shrinking roof. Setup with {@code /pyropanic}; {@code /kmctest pyro_panic} builds an arena. */
public final class PyroPanicPlugin extends AbstractGamePlugin {

    public static final String GAME_ID = "pyro_panic";

    private ArenaConfig arena;
    private PyroPanicManager manager;

    @Override protected String gameId() { return GAME_ID; }
    @Override protected String displayName() { return "Pyro Panic"; }
    @Override protected Material icon() { return Material.FIREWORK_ROCKET; }
    @Override protected int minPlayers() { return 2; }
    @Override protected String description() { return "Ontwijk inslaande shells op een krimpend dak. De kleur verraadt het patroon."; }
    @Override protected String objective() { return "Sta bij elke inslag op een veilige tegel en blijf als laatste over."; }
    @Override protected List<String> scoringLines() {
        return List.of(placementLine(), actionLine("round"), actionLine("gold"), actionLine("survivor"));
    }

    @Override protected BaseGameManager createGameManagerV2(StatisticsService stats, GameRegistration reg) {
        arena = new ArenaConfig(this);
        manager = new PyroPanicManager(this, reg, stats, arena);
        return manager;
    }

    /** The canal does not freeze over, also not when the lights of the city are out. */
    private final class NoFrost implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(ignoreCancelled = true) public void onForm(org.bukkit.event.block.BlockFormEvent e) {
            if (e.getNewState().getType() == Material.ICE && e.getBlock().getWorld().equals(arena.world())) e.setCancelled(true);
        }
    }

    @Override protected void onGameEnable() {
        getServer().getPluginManager().registerEvents(new NoFrost(), this);
        var cmd = new PanicCommand();
        var c = getCommand("pyropanic");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }
    }

    @Override protected void onGameDisable() {
        if (manager == null) return;
        if (manager.isRunning()) manager.end();
        manager.shutDown();
    }

    List<String> problems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld");
        var g = arena.region("roof");
        if (g == null) p.add("geen dak (/pyropanic pos1 + pos2 + roof)");
        else if (g.sizeX() < 9 || g.sizeZ() < 9) p.add("het dak is te klein (minstens 9x9)");
        PanicConfig c = new PanicConfig(getConfig());
        if (c.waves.isEmpty()) p.addAll(c.problems);
        return p;
    }

    private final class PanicCommand extends ArcadeCommand {
        PanicCommand() { super(PyroPanicPlugin.this, PyroPanicPlugin.this.arena, () -> PyroPanicPlugin.this.manager, "pyropanic.admin", "Pyro Panic"); }

        @Override protected List<String> problems() { return PyroPanicPlugin.this.problems(); }
        @Override protected List<String> extraSubs() { return List.of("roof", "wave", "preview"); }
        @Override protected List<String> extraTab(String sub, String[] a) { return sub.equals("wave") && a.length == 2 ? manager.waveNames().stream().filter(n -> n.startsWith(a[1].toLowerCase())).toList() : List.of(); }

        @Override protected boolean extra(CommandSender s, String sub, String[] a, String label) {
            switch (sub) {
                case "roof" -> {
                    if (!(s instanceof Player p)) { err(s, "Alleen spelers."); return true; }
                    Location[] sel = arena.selection(p);
                    if (sel == null) { err(s, "Ga op twee tegenoverliggende hoeken van het dak staan en typ daar /" + label + " pos1 en pos2."); return true; }
                    arena.setRegion("roof", sel[0], sel[1]);
                    var g = arena.region("roof");
                    int size = 2 * PyroPanicManager.halfOf((int) Math.round(Math.min(g.sizeX(), g.sizeZ()))) + 1;
                    ok(s, "Dak gezet: " + size + " bij " + size + " tegels (vierkant en oneven gemaakt, hoogstens 31).");
                }
                case "wave" -> {
                    if (a.length < 2) { err(s, "Gebruik: /" + label + " wave <" + String.join("|", manager.waveNames()) + "> [ronde]"); return true; }
                    int nr = a.length > 2 && a[2].matches("\\d{1,2}") ? Math.max(1, Integer.parseInt(a[2])) : 1;
                    String e = manager.demo(a[1], nr);
                    if (e == null) ok(s, "Golf " + a[1] + " zoals in ronde " + nr + "."); else err(s, e);
                }
                case "preview" -> {
                    int n = a.length > 1 && a[1].matches("\\d{1,2}") ? Math.max(1, Integer.parseInt(a[1])) : 12;
                    List<Director.Round> l = manager.preview(n, 24, System.nanoTime());
                    if (l.isEmpty()) { err(s, "Eerst een dak instellen: " + problems()); return true; }
                    boolean fair = true;
                    for (Director.Round r : l) {
                        boolean ok = manager.fair(r, 24);
                        fair &= ok;
                        StringBuilder b = new StringBuilder("§7" + r.number() + ". dak §f" + (2 * r.half() + 1) + "§7: ");
                        for (Director.Wave w : r.waves()) b.append("§e").append(w.name()).append("§8 (").append(w.impacts().get(0).hit()).append(" ticks, ").append(Math.round(Fairness.danger(w.impacts(), r.half()) * 100)).append("%) ");
                        if (r.special() != null) b.append("§d").append(r.special().name().toLowerCase());
                        s.sendMessage(b + (ok ? "" : " §cONEERLIJK"));
                    }
                    ok(s, fair ? "Alle golven zijn haalbaar vanaf elke tegel." : "Er zit een oneerlijke golf bij.");
                }
                default -> { return false; }
            }
            return true;
        }
    }

    // ── /kmctest ──────────────────────────────────────────────────────────────

    @Override protected boolean supportsTestArena() { return true; }

    /** The middle of the roof: the config has no places of its own, players are spread over the roof. */
    @Override protected Location lookAround() {
        var c = getConfig().getConfigurationSection("arena.roof");
        World w = org.bukkit.Bukkit.getWorld(getConfig().getString("arena.world", ""));
        return c == null || w == null ? null : new Location(w, (c.getDouble("x1") + c.getDouble("x2")) / 2 + 0.5, Math.max(c.getDouble("y1"), c.getDouble("y2")), (c.getDouble("z1") + c.getDouble("z2")) / 2 + 0.5);
    }

    /** A 31x31 roof (about 30 tiles per player with 32 players) above an old Dutch city on New Year's Eve, with four launchers around it; see {@link CanalCity}. */
    @Override protected Location buildTestArena(Player admin, Location origin) {
        World w = origin.getWorld();
        Location a = TestArenaKit.anchor(origin);
        int cx = a.getBlockX(), cz = a.getBlockZ(), y = a.getBlockY(), h = 15;
        new CanalCity(a, h).build();
        for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++) w.getBlockAt(cx + x, y, cz + z).setType((x + z & 1) == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE, false);
        w.setTime(18000);
        arena.setWorld(w);
        arena.setRegion("roof", new Location(w, cx - h, y + 1, cz - h), new Location(w, cx + h, y + 1, cz + h));
        return new Location(w, cx + 0.5, y + 1, cz + 0.5);
    }
}
