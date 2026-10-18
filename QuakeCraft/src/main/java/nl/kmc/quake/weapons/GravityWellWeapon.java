package nl.kmc.quake.weapons;

import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.PlayerState;
import nl.kmc.quake.util.Sfx;
import nl.kmc.quake.util.TeamUtil;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Gravity Well — drops a small black hole where you aim. For a few seconds it pulls every enemy within its radius
 * towards its centre, bunching them up for a shot (or a grenade). Teammates and the owner are not pulled. No damage.
 */
public final class GravityWellWeapon {

    private GravityWellWeapon() {}

    public static boolean fire(QuakeCraftPlugin plugin, Player owner, PlayerState state) {
        long cd = plugin.getConfig().getLong("powerups.gravity_well.cooldown-ms", 1500);
        if (!state.canShoot(cd)) return false;

        double range    = plugin.getConfig().getDouble("powerups.gravity_well.max-range", 30);
        double radius   = plugin.getConfig().getDouble("powerups.gravity_well.radius", 8);
        double strength = plugin.getConfig().getDouble("powerups.gravity_well.pull-strength", 0.22);
        int duration    = plugin.getConfig().getInt("powerups.gravity_well.duration-seconds", 4) * 20;

        Location eye = owner.getEyeLocation();
        RayTraceResult hit = owner.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
        final Location center = hit == null
                ? eye.clone().add(eye.getDirection().multiply(range))
                : hit.getHitPosition().toLocation(owner.getWorld()).add(hit.getHitBlockFace() != null
                        ? hit.getHitBlockFace().getDirection().multiply(1.2) : new Vector(0, 0, 0));
        state.markShot();

        Sfx.play(plugin, center, "gravity_well.open", Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.6f);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= duration || owner.getWorld() != center.getWorld()) { cancel(); return; }
                var w = center.getWorld();
                w.spawnParticle(Particle.REVERSE_PORTAL, center, 25, radius / 3, radius / 3, radius / 3, 0.05);
                w.spawnParticle(Particle.SMOKE, center, 6, 0.2, 0.2, 0.2, 0.01);
                if (t % 10 == 0) Sfx.play(plugin, center, "gravity_well.hum", Sound.BLOCK_BEACON_AMBIENT, 0.6f, 0.6f);
                double rSq = radius * radius;
                for (Player pl : w.getPlayers()) {
                    if (pl.equals(owner) || pl.isDead() || nl.kmc.core.Ghosts.isOut(pl) || TeamUtil.areTeammates(plugin, owner, pl)) continue;
                    Location at = pl.getLocation().add(0, 1, 0);
                    if (at.distanceSquared(center) > rSq || at.distanceSquared(center) < 1) continue;
                    Vector pull = center.toVector().subtract(at.toVector()).normalize().multiply(strength);
                    pl.setVelocity(pl.getVelocity().multiply(0.8).add(pull));
                }
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }
}
