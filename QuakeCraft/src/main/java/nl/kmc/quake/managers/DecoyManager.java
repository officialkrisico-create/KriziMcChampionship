package nl.kmc.quake.managers;

import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.util.Sfx;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Hologram Decoy — spawns a mannequin NPC with the deployer's skin and armor that runs around a 3 x 3 square on the
 * spot where it was dropped, so it looks like a player who is dodging. Enemies who shoot it waste their shot: the
 * railgun's ray-trace pops the decoy instead of killing, since a decoy is not a real player.
 *
 * <p>Decoys auto-despawn after a configurable lifetime and are cleared when the
 * game ends.
 */
public final class DecoyManager {

    private static final String DECOY_KEY = "quake_decoy";

    private final QuakeCraftPlugin plugin;
    private final Set<UUID> decoys = new HashSet<>();
    private BukkitTask cleanupTask;

    public DecoyManager(QuakeCraftPlugin plugin) { this.plugin = plugin; }

    public void start() { stop(); }

    public void stop() {
        if (cleanupTask != null) { cleanupTask.cancel(); cleanupTask = null; }
        for (UUID id : new HashSet<>(decoys)) {
            Entity e = plugin.getServer().getEntity(id);
            if (e != null) e.remove();
        }
        decoys.clear();
    }

    /** Deploys a decoy at the player's location, facing the same way; it runs around a 3 x 3 square for its lifetime. */
    public void deploy(Player owner) {
        Location loc = owner.getLocation().clone();
        Mannequin npc;
        try {
            npc = owner.getWorld().spawn(loc, Mannequin.class, m -> {
                m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(owner.getPlayerProfile()));
                m.setImmovable(false);
                m.setDescription(null);                      // no "NPC" line under the name
                m.setInvulnerable(true);
                m.setPersistent(false);
                m.customName(net.kyori.adventure.text.Component.text(owner.getName(), net.kyori.adventure.text.format.NamedTextColor.GRAY));
                m.setCustomNameVisible(true);
                m.getEquipment().setHelmet(owner.getInventory().getHelmet());
                m.getEquipment().setChestplate(owner.getInventory().getChestplate());
                m.getEquipment().setLeggings(owner.getInventory().getLeggings());
                m.getEquipment().setBoots(owner.getInventory().getBoots());
                m.getPersistentDataContainer().set(
                        new org.bukkit.NamespacedKey(plugin, DECOY_KEY), PersistentDataType.BYTE, (byte) 1);
            });
        } catch (Throwable t) {
            plugin.getLogger().warning("[Quake] Mannequin decoy unavailable: " + t);
            return;
        }
        decoys.add(npc.getUniqueId());

        Sfx.play(plugin, loc, "decoy.deploy", Sound.ENTITY_ALLAY_ITEM_GIVEN, 1f, 0.8f);
        loc.getWorld().spawnParticle(Particle.END_ROD, loc.clone().add(0, 1, 0), 25, 0.3, 0.8, 0.3, 0.02);

        int lifetimeTicks = plugin.getConfig().getInt("powerups.hologram_decoy.lifetime-seconds", 10) * 20;
        final Location origin = loc.clone();
        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = 0, retarget = 0;
            double tx = origin.getX(), tz = origin.getZ();

            @Override public void run() {
                if (!npc.isValid() || !decoys.contains(npc.getUniqueId()) || ticks++ > lifetimeTicks) { remove(npc); cancel(); return; }
                Location cur = npc.getLocation();
                double dx = tx - cur.getX(), dz = tz - cur.getZ();
                double dist = Math.hypot(dx, dz);
                if (dist < 0.25 || retarget-- <= 0) {
                    var r = java.util.concurrent.ThreadLocalRandom.current();
                    tx = origin.getX() + r.nextDouble(-1.5, 1.5);
                    tz = origin.getZ() + r.nextDouble(-1.5, 1.5);
                    retarget = 10 + r.nextInt(10);
                    return;
                }
                double step = Math.min(0.3, dist);
                Location next = cur.clone().add(dx / dist * step, 0, dz / dist * step);
                next.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
                if (next.getBlock().getType().isSolid()) { retarget = 0; return; }          // never into a wall: pick another corner
                npc.teleport(next);
            }
        }.runTaskTimer(plugin, 2L, 1L);
    }

    public boolean isDecoy(Entity e) {
        return e != null && decoys.contains(e.getUniqueId());
    }

    /** Pops a decoy that was shot — particles, sound, removal. */
    public void popDecoy(Entity decoy, Player shooter) {
        if (decoy == null) return;
        Location loc = decoy.getLocation();
        loc.getWorld().spawnParticle(Particle.CLOUD, loc.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        Sfx.play(plugin, loc, "decoy.pop", Sound.ENTITY_ALLAY_DEATH, 1f, 1.2f);
        if (shooter != null) shooter.sendActionBar(net.kyori.adventure.text.Component.text(
                org.bukkit.ChatColor.GRAY + "Het was een decoy!"));
        remove(decoy);
    }

    private void remove(Entity decoy) {
        if (decoy == null) return;
        decoys.remove(decoy.getUniqueId());
        if (!decoy.isDead()) decoy.remove();
    }
}
