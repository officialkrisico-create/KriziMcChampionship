package nl.kmc.kmccore.island;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.arena.ArenaNames;
import nl.kmc.kmccore.island.IslandPlan.Spot;
import nl.kmc.kmccore.lobby.living.LobbySpots;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The KMC island in a world of its own. It is the scene of the opening, and the test lobby of {@code /kmctest lobby}: a complete lobby with a
 * stage, the host, the ranking, camps, monuments and a clock. While it is the lobby the real one is only lent: nothing of it is changed or saved
 * and {@link #release} gives everything back.
 */
public final class Island {

    private static final int VERSION = 3;
    private static final String GAME = "lobby", ARENA = "eiland";

    private final KMCCore plugin;
    private final NamespacedKey built;
    private World world;
    private LobbySpots spots;
    private boolean building, lobby;
    private final List<Runnable> waiting = new ArrayList<>();

    public Island(KMCCore plugin) {
        this.plugin = plugin;
        this.built = new NamespacedKey(plugin, "island_version");
    }

    public static Location at(World w, Spot s) { return new Location(w, s.x(), s.y(), s.z(), s.yaw(), 0); }

    /** Makes the world and the island when they are not there yet; {@code then} runs as soon as it stands (at once when it did already). */
    public void prepare(boolean again, Runnable then) {
        if (building) { waiting.add(then); return; }
        World w = plugin.getArenas().worlds().ensureNamed(ArenaNames.worldName(GAME, ARENA), GAME, ARENA);
        if (world != w) { world = w; spots = null; }
        Integer v = w.getPersistentDataContainer().get(built, PersistentDataType.INTEGER);
        if (!again && v != null && v == VERSION) { then.run(); return; }
        building = true;
        waiting.add(then);
        w.getPersistentDataContainer().remove(built);
        IslandBuilder.build(plugin, w, () -> {
            building = false;
            w.getPersistentDataContainer().set(built, PersistentDataType.INTEGER, VERSION);
            List<Runnable> all = List.copyOf(waiting);
            waiting.clear();
            all.forEach(Runnable::run);
        });
    }

    public World world() { return world; }

    public boolean building() { return building; }

    public void light(int[] lamp, boolean on) { IslandBuilder.light(world, lamp[0], lamp[1], on); }

    public static int[][] lamps() { return IslandBuilder.lamps(); }

    /** Where the living lobby stands on the island. */
    public LobbySpots spots() {
        if (spots == null && world != null) {
            spots = new LobbySpots();
            for (int i = 0; i < IslandPlan.TEAMS; i++) spots.camps.add(at(world, IslandPlan.camp(i)));
            for (int i = 0; i < IslandPlan.MONUMENTS; i++) spots.monuments.add(at(world, IslandPlan.monument(i)));
            spots.clock = at(world, IslandPlan.CLOCK);
        }
        return spots;
    }

    /** True (with a message) when something of the lobby is being set up while the island stands in for it: that would change the wrong one. */
    public boolean refuses(org.bukkit.command.CommandSender sender) {
        if (!lobby) return false;
        sender.sendMessage("§cDe testlobby staat aan, dus dit zou niet je echte lobby veranderen. Eerst §f/kmctest lobby leave§c.");
        return true;
    }

    // ── As the lobby ──────────────────────────────────────────────────────────

    /** True while the island stands in for the lobby. */
    public boolean isLobby() { return lobby; }

    /** From now on everything that happens in the lobby happens here. Call after {@link #prepare}. */
    public void lend() {
        if (lobby || world == null) return;
        lobby = true;
        Location stage = at(world, IslandPlan.STAGE);
        plugin.getArenaManager().lend(at(world, IslandPlan.LOBBY));
        plugin.getPodium().lend(stage);
        plugin.getPresenter().lend(plugin.getPodium().hostSpot());
        plugin.getCeremonyFireworks().lend(true);
        Map<Integer, Location> ranks = new java.util.TreeMap<>();
        for (int i = 1; i <= 3; i++) ranks.put(i, new Location(world, -14.5 - i * 3, IslandPlan.FEET, -33.5 + i, -35, 0));
        plugin.getRankNpcManager().lend(ranks);
        List<Location> course = new ArrayList<>();
        for (int i : new int[]{0, 4, IslandBuilder.STEPS.length - 1}) { int[] s = IslandBuilder.STEPS[i]; course.add(new Location(world, s[0] + 0.5, s[1] + 1, s[2] + 0.5)); }
        plugin.getLobbyParkour().lend(course);
    }

    /** The real lobby is the lobby again. */
    public void release() {
        if (!lobby) return;
        lobby = false;
        plugin.getArenaManager().lend(null);
        plugin.getPodium().lend(null);
        plugin.getPresenter().lend(null);
        plugin.getCeremonyFireworks().lend(false);
        plugin.getRankNpcManager().lend(null);
        plugin.getLobbyParkour().lend(null);
    }
}
