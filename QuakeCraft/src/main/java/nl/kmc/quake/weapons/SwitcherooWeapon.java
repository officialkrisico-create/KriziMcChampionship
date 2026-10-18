package nl.kmc.quake.weapons;

import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.PlayerState;
import nl.kmc.quake.util.Sfx;
import nl.kmc.quake.util.TeamUtil;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

/**
 * Switcheroo — swap places with the enemy you aim at. Each keeps their own view direction, so the target ends up
 * where you stood (often in your teammates' line of fire) and you end up where they stood. No damage.
 */
public final class SwitcherooWeapon {

    private SwitcherooWeapon() {}

    public static boolean fire(QuakeCraftPlugin plugin, Player shooter, PlayerState state) {
        long cd = plugin.getConfig().getLong("powerups.switcheroo.cooldown-ms", 1000);
        if (!state.canShoot(cd)) return false;

        double range = plugin.getConfig().getDouble("powerups.switcheroo.max-range", 40);
        Location eye = shooter.getEyeLocation();
        RayTraceResult hit = shooter.getWorld().rayTraceEntities(eye, eye.getDirection(), range, 0.6,
                e -> e instanceof Player p && !p.equals(shooter) && !p.isDead() && !nl.kmc.core.Ghosts.isOut(p));

        if (hit == null || !(hit.getHitEntity() instanceof Player target) || TeamUtil.areTeammates(plugin, shooter, target)) {
            shooter.sendActionBar(net.kyori.adventure.text.Component.text(org.bukkit.ChatColor.GRAY + "Switcheroo miste!"));
            return false;                                    // don't waste a use on a miss
        }
        state.markShot();

        Location a = shooter.getLocation().clone();
        Location b = target.getLocation().clone();
        Location toShooter = b.clone();
        toShooter.setYaw(a.getYaw());
        toShooter.setPitch(a.getPitch());
        Location toTarget = a.clone();
        toTarget.setYaw(b.getYaw());
        toTarget.setPitch(b.getPitch());
        shooter.teleport(toShooter);
        target.teleport(toTarget);
        shooter.setFallDistance(0f);
        target.setFallDistance(0f);

        Sfx.play(plugin, a, "switcheroo.swap", Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
        Sfx.play(plugin, b, "switcheroo.swap", Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.6f);
        shooter.getWorld().spawnParticle(Particle.REVERSE_PORTAL, a.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.2);
        shooter.getWorld().spawnParticle(Particle.REVERSE_PORTAL, b.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.2);
        shooter.sendActionBar(net.kyori.adventure.text.Component.text(org.bukkit.ChatColor.LIGHT_PURPLE + "⇄ Gewisseld met " + target.getName()));
        target.sendActionBar(net.kyori.adventure.text.Component.text(org.bukkit.ChatColor.LIGHT_PURPLE + "⇄ " + shooter.getName() + " wisselde met je!"));
        return true;
    }
}
