package nl.kmc.spleef.listeners;

import nl.kmc.spleef.SpleefPlugin;
import nl.kmc.spleef.managers.SpleefGameManagerV2;
import nl.kmc.spleef.models.PlayerState;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.util.Vector;

/**
 * Spleef event handling.
 *
 * <ul>
 *   <li>Block break: only floor blocks can be broken, only by living
 *       participants. Other breaks cancelled.</li>
 *   <li>Block place: cancelled (no resealing the floor).</li>
 *   <li>Item drop / off-hand swap: cancelled (don't lose your shovel).</li>
 *   <li>Snowball pickup: routes to PowerupSpawner for tracking.</li>
 *   <li>Snowball hit: knocks the target around.</li>
 *   <li>Damage: cancel everything except void — snowballs shouldn't
 *       hurt, only knock back.</li>
 * </ul>
 */
public class SpleefListener implements Listener {

    private final SpleefPlugin plugin;

    public SpleefListener(SpleefPlugin plugin) { this.plugin = plugin; }

    private SpleefGameManagerV2 gm() { return plugin.getSpleefGameManagerV2(); }

    // ----------------------------------------------------------------
    // Block break — only floor blocks, only by alive participants
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        Player p = event.getPlayer();

        // No digging until the game is truly live (blocks breaks during countdown/grace).
        if (!gm.isActivePhase()) { event.setCancelled(true); return; }

        PlayerState ps = gm.getPlayersMap().get(p.getUniqueId());
        if (ps == null) {
            // Non-participant — no breaking during a game
            event.setCancelled(true);
            return;
        }
        if (!ps.isAlive()) {
            event.setCancelled(true);
            return;
        }

        // Only floor blocks, only with shovel
        if (!plugin.getFloorManager().isFloorBlock(event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        var held = p.getInventory().getItemInMainHand();
        if (held == null || !held.getType().name().endsWith("_SHOVEL")) {
            event.setCancelled(true);
            return;
        }

        // Digging costs hunger; too hungry = too tired to dig until it comes back
        if (!gm.trySpendStamina(p)) { event.setCancelled(true); return; }

        // Allow the break — clear the block ourselves so we don't drop
        // a snow block item, then untrack it
        event.setDropItems(false);
        plugin.getFloorManager().unregisterBlock(event.getBlock());
        gm.onBlockBroken(p.getUniqueId());

        // Track this break for kill-credit attribution
        gm.recordBreak(p.getUniqueId(), p.getUniqueId()); // self-track; victim determined on eliminate

        // Subtle visual at the broken block
        event.getBlock().getWorld().spawnParticle(Particle.SNOWFLAKE,
                event.getBlock().getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0.02);
    }

    // ----------------------------------------------------------------
    // Block place — never allowed
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        if (gm.getPlayersMap().get(event.getPlayer().getUniqueId()) == null) return;
        event.setCancelled(true);
    }

    // ----------------------------------------------------------------
    // Don't lose your shovel
    // ----------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        if (gm.getPlayersMap().get(event.getPlayer().getUniqueId()) == null) return;
        Material type = event.getItemDrop().getItemStack().getType();
        if (type.name().endsWith("_SHOVEL")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        if (gm.getPlayersMap().get(event.getPlayer().getUniqueId()) == null) return;
        event.setCancelled(true);
    }

    // ----------------------------------------------------------------
    // Snowball powerup pickup
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        if (!(event.getEntity() instanceof Player p)) return;
        PlayerState ps = gm.getPlayersMap().get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) {
            event.setCancelled(true);
            return;
        }

        Item item = event.getItem();
        String special = item.getPersistentDataContainer().get(
                new org.bukkit.NamespacedKey(plugin, nl.kmc.spleef.managers.PowerupSpawner.TYPE_KEY), org.bukkit.persistence.PersistentDataType.STRING);
        if (special != null) {                                   // a one-use powerup: applied on the spot, never enters the inventory
            event.setCancelled(true);
            plugin.getPowerupSpawner().unregisterPickedUp(item.getUniqueId());
            item.remove();
            applySpecial(p, gm, special);
            return;
        }
        if (plugin.getPowerupSpawner().isPowerupItem(item.getUniqueId())) {
            plugin.getPowerupSpawner().unregisterPickedUp(item.getUniqueId());
            // Let the pickup proceed — player gets the snowballs in inventory
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.8f);
            p.sendActionBar(net.kyori.adventure.text.Component.text(
                    plugin.getKmcCore().getLanguageManager().tr(p, "spleef.snowballs")));
        }
    }

    private void applySpecial(Player p, SpleefGameManagerV2 gm, String kind) {
        var cfg = plugin.getConfig();
        var lm = plugin.getKmcCore().getLanguageManager();
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.6f);
        switch (kind) {
            case "stamina" -> {
                gm.refillStamina(p);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.stamina")));
            }
            case "free_dig" -> {
                int s = cfg.getInt("powerups.free-dig-seconds", 8);
                gm.freeDig(p, s * 1000L);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.free_dig", s)));
            }
            case "speed" -> {
                int s = cfg.getInt("powerups.speed-seconds", 8);
                effect(p, "speed", s, 1);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.speed", s)));
            }
            case "jump" -> {
                int s = cfg.getInt("powerups.jump-seconds", 8);
                effect(p, "jump_boost", s, 2);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.jump", s)));
            }
            default -> { }
        }
    }

    private void effect(Player p, String key, int seconds, int amplifier) {
        try {
            var t = io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry(io.papermc.paper.registry.RegistryKey.MOB_EFFECT)
                    .get(org.bukkit.NamespacedKey.minecraft(key));
            if (t != null) p.addPotionEffect(new org.bukkit.potion.PotionEffect(t, seconds * 20, amplifier, true, false, true));
        } catch (Throwable ignored) { }
    }

    // ----------------------------------------------------------------
    // Snowball impact — boost knockback
    // ----------------------------------------------------------------

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        Projectile proj = event.getEntity();
        if (!(proj instanceof Snowball)) return;
        if (!(event.getHitEntity() instanceof Player target)) return;
        PlayerState ps = gm.getPlayersMap().get(target.getUniqueId());
        if (ps == null || !ps.isAlive()) return;

        // Boosted knockback in the projectile's direction
        double power = plugin.getConfig().getDouble("powerups.snowball-knockback", 1.5);
        Vector dir = proj.getVelocity().normalize().multiply(power);
        // Add a bit of upward component so they go off the floor
        dir.setY(0.4);
        target.setVelocity(target.getVelocity().add(dir));
        target.getWorld().spawnParticle(Particle.SNOWFLAKE,
                target.getLocation().add(0, 1, 0), 15, 0.3, 0.3, 0.3, 0.05);
        target.getWorld().playSound(target.getLocation(),
                Sound.BLOCK_SNOW_BREAK, 1f, 1.5f);
    }

    // ----------------------------------------------------------------
    // Damage — block all environmental damage; void check handles falls
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame()) return;
        if (!(event.getEntity() instanceof Player p)) return;
        PlayerState ps = gm.getPlayersMap().get(p.getUniqueId());
        if (ps == null) return;
        // Block ALL damage — players are eliminated only by void fall
        event.setCancelled(true);
    }
}
