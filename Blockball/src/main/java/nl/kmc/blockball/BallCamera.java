package nl.kmc.blockball;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.*;

/** The camera behind the ball in a penalty shoot-out. Who looks through it is a spectator for that moment, and gets his own place back. */
final class BallCamera {

    private static final int GLIDE = 3;
    /** Tells the core that this spectator is not out of the game (SpectatorAutoHook). */
    private static final String TAG = "kmc_camera";

    private final ItemDisplay eye;
    private final Map<UUID, Location> back = new HashMap<>();

    BallCamera(Location at) { eye = at.getWorld().spawn(at, ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Boxes.TAG); d.setTeleportDuration(GLIDE); }); }

    boolean has(UUID id) { return back.containsKey(id); }
    int size() { return back.size(); }

    /** @param home where he stands when he is back */
    void add(Player p, Location home) {
        if (back.put(p.getUniqueId(), home) != null) return;
        p.leaveVehicle();
        p.addScoreboardTag(TAG);
        p.setGameMode(GameMode.SPECTATOR);
        p.setFlySpeed(0f);
        p.teleport(eye.getLocation());
    }

    /** From behind and a little above, looking along the way to the goal. */
    void move(double x, double y, double z, Vector way, double behind, double up) {
        World w = eye.getWorld();
        Location l = new Location(w, x - way.getX() * behind, y + up, z - way.getZ() * behind);
        l.setDirection(new Vector(way.getX() * (behind + 5), -up, way.getZ() * (behind + 5)));
        eye.teleport(l);
        for (UUID id : back.keySet()) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p == null || p.getGameMode() != GameMode.SPECTATOR) continue;
            if (!eye.equals(p.getSpectatorTarget())) { if (p.getLocation().distanceSquared(l) > 400) p.teleport(l); p.setSpectatorTarget(eye); }
        }
    }

    void remove(Player p) {
        Location home = back.remove(p.getUniqueId());
        if (home == null) return;
        if (p.getGameMode() == GameMode.SPECTATOR) { p.setSpectatorTarget(null); p.setGameMode(GameMode.ADVENTURE); }
        p.removeScoreboardTag(TAG);
        p.setFlySpeed(0.1f);
        p.teleport(home);
    }

    void clear() {
        for (UUID id : List.copyOf(back.keySet())) { Player p = org.bukkit.Bukkit.getPlayer(id); if (p != null) remove(p); }
        back.clear();
        eye.remove();
    }
}
