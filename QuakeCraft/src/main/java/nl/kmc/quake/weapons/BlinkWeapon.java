package nl.kmc.quake.weapons;

import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.PlayerState;
import nl.kmc.quake.util.Sfx;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Blink — teleports you forward to where you are looking, as far as the configured range allows. Stops in front of a
 * wall and never puts you inside a block. Pure movement: no damage, great for dodging a shot or taking a high spot.
 */
public final class BlinkWeapon {

    private BlinkWeapon() {}

    public static boolean fire(QuakeCraftPlugin plugin, Player p, PlayerState state) {
        long cd = plugin.getConfig().getLong("powerups.blink.cooldown-ms", 1000);
        if (!state.canShoot(cd)) return false;

        double range = plugin.getConfig().getDouble("powerups.blink.range", 14);
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        RayTraceResult hit = p.getWorld().rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        double dist = hit == null ? range : Math.max(0, hit.getHitPosition().distance(eye.toVector()) - 0.6);

        Location dest = null;
        for (double d = dist; d >= 1.5; d -= 0.5) {
            Location feet = eye.clone().add(dir.clone().multiply(d)).subtract(0, 1.62, 0);
            if (feet.getBlock().isPassable() && feet.clone().add(0, 1, 0).getBlock().isPassable()) { dest = feet; break; }
        }
        if (dest == null) {
            p.sendActionBar(net.kyori.adventure.text.Component.text(org.bukkit.ChatColor.GRAY + "Geen ruimte om te blinken!"));
            return false;                                    // don't waste a use
        }
        state.markShot();

        Location from = p.getLocation().add(0, 1, 0);
        dest.setYaw(eye.getYaw());
        dest.setPitch(eye.getPitch());
        p.teleport(dest);
        p.setFallDistance(0f);

        Sfx.play(plugin, from, "blink.out", Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.4f);
        Sfx.play(plugin, dest, "blink.in", Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.8f);
        p.getWorld().spawnParticle(Particle.PORTAL, from, 40, 0.3, 0.6, 0.3, 0.4);
        p.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.4);
        return true;
    }
}
