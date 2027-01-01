package nl.kmc.formula.managers;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** A car of blocks that glides along the road: the safety car with its flashing lights, or the open car of the winner. A picture only. */
final class RaceCar {

    private final ItemDisplay seat;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final boolean safety;
    private Player driver;

    /** @param paint the colour of the winner's team, or null for the safety car */
    RaceCar(Location at, Material paint) {
        safety = paint == null;
        seat = at.getWorld().spawn(at, ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Boxes.TAG); d.setTeleportDuration(3); });
        Material body = safety ? Material.WHITE_CONCRETE : paint, black = Material.BLACK_CONCRETE;
        // x beside, y up, z forward, and the three sizes
        if (safety) {
            part(body, 0, 0.5, 0, 1.7, 0.5, 3.6); part(Material.ORANGE_CONCRETE, 0, 0.42, 0, 1.74, 0.16, 3.64);
            part(Material.BLACK_STAINED_GLASS, 0, 0.98, -0.25, 1.45, 0.5, 1.9); part(body, 0, 1.25, -0.3, 1.4, 0.08, 1.6);
            part(Material.YELLOW_CONCRETE, -0.35, 1.38, -0.3, 0.55, 0.2, 0.3); part(Material.ORANGE_CONCRETE, 0.35, 1.38, -0.3, 0.55, 0.2, 0.3);
            part(Material.SEA_LANTERN, -0.55, 0.55, 1.8, 0.35, 0.2, 0.06); part(Material.SEA_LANTERN, 0.55, 0.55, 1.8, 0.35, 0.2, 0.06); part(Material.REDSTONE_BLOCK, 0, 0.6, -1.81, 1.4, 0.14, 0.06);
        } else {
            part(body, 0, 0.35, -0.3, 0.9, 0.45, 2.6); part(body, 0, 0.28, 1.5, 0.45, 0.25, 1.5); part(Material.WHITE_CONCRETE, 0, 0.18, 2.25, 1.9, 0.08, 0.45);
            part(body, 0, 1.05, -1.7, 1.5, 0.3, 0.1); part(black, -0.7, 0.8, -1.65, 0.07, 0.7, 0.5); part(black, 0.7, 0.8, -1.65, 0.07, 0.7, 0.5);
            part(body, -0.72, 0.35, -0.5, 0.5, 0.35, 1.5); part(body, 0.72, 0.35, -0.5, 0.5, 0.35, 1.5); part(Material.WHITE_CONCRETE, 0, 0.6, -0.9, 0.3, 0.4, 0.9);
        }
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) part(black, x * (safety ? 0.82 : 0.95), 0.32, z * 1.2, 0.34, 0.64, 0.64);
    }

    private void part(Material m, double x, double y, double z, double sx, double sy, double sz) {
        BlockDisplay d = Boxes.block(seat.getLocation(), m);
        Boxes.put(d, x, y, z, new Quaternionf(), sx, sy, sz, 0);
        d.setTeleportDuration(3);
        d.setRotation(seat.getLocation().getYaw(), 0);
        parts.add(d);
    }

    void seat(Player p) { driver = p; seat.addPassenger(p); }

    /** To this place, looking the way of its yaw. Call every second tick. */
    void move(Location to, int age) {
        Location l = to.clone();
        l.setPitch(0);
        seat.teleport(l);
        if (driver != null && driver.isOnline() && !seat.getPassengers().contains(driver)) seat.addPassenger(driver);
        for (BlockDisplay d : parts) d.teleport(l);
        if (safety && age % 8 == 0) {
            boolean left = age % 16 == 0;
            parts.get(4).setBlock((left ? Material.OCHRE_FROGLIGHT : Material.GRAY_CONCRETE).createBlockData());
            parts.get(5).setBlock((left ? Material.GRAY_CONCRETE : Material.ORANGE_CONCRETE).createBlockData());
        }
    }

    Location at() { return seat.getLocation(); }

    void remove() { seat.eject(); seat.remove(); parts.forEach(BlockDisplay::remove); }
}
