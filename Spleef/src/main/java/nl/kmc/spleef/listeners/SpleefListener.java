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
import org.bukkit.event.player.PlayerInteractEvent;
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

        // Stronger kinds of floor (ice) need more than one hit
        if (!plugin.getFloorManager().hitBlock(event.getBlock())) {
            event.setCancelled(true);
            var at = event.getBlock().getLocation().add(0.5, 1.0, 0.5);
            event.getBlock().getWorld().spawnParticle(Particle.BLOCK, at, 8, 0.3, 0.1, 0.3, 0, event.getBlock().getBlockData());
            event.getBlock().getWorld().playSound(at, org.bukkit.Sound.BLOCK_GLASS_HIT, 0.7f, 1.4f);
            return;
        }

        // Allow the break — clear the block ourselves so we don't drop
        // a snow block item, then untrack it
        event.setDropItems(false);
        gm.undermined(p, event.getBlock());                 // who stands on it falls because of this player
        plugin.getFloorManager().unregisterBlock(event.getBlock());
        gm.onBlockBroken(p.getUniqueId());
        gm.specialDig(p, event.getBlock());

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
            case "bomb" -> {
                var it = new org.bukkit.inventory.ItemStack(Material.TNT);
                var meta = it.getItemMeta();
                meta.setDisplayName(lm.tr(p, "spleef.bomb-name"));
                meta.setLore(java.util.List.of(lm.tr(p, "spleef.bomb-use")));
                meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, BOMB_KEY),
                        org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                it.setItemMeta(meta);
                p.getInventory().addItem(it);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.bomb")));
            }
            case "cross_shovel", "line_shovel", "square_shovel" -> {
                var shape = nl.kmc.spleef.managers.ShovelShape.parse(kind.replace("_shovel", ""));
                int uses = Math.max(1, cfg.getInt("powerups.shovel-uses." + shape.name().toLowerCase(java.util.Locale.ROOT), 5));
                gm.giveSpecialShovel(p, shape, uses);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu." + kind, uses)));
            }
            case "drill", "flame" -> {
                boolean drill = kind.equals("drill");
                var it = new org.bukkit.inventory.ItemStack(drill ? Material.LIGHTNING_ROD : Material.BLAZE_ROD);
                var meta = it.getItemMeta();
                meta.setDisplayName(lm.tr(p, drill ? "spleef.drill-name" : "spleef.flame-name"));
                meta.setLore(java.util.List.of(lm.tr(p, drill ? "spleef.drill-use" : "spleef.flame-use")));
                meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, TOOL_KEY), org.bukkit.persistence.PersistentDataType.STRING, kind);
                it.setItemMeta(meta);
                p.getInventory().addItem(it);
                if (!drill && gm.show() != null) gm.show().fuel(p);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, drill ? "spleef.pu.drill" : "spleef.pu.flame")));
            }
            case "skates" -> {
                int s = cfg.getInt("powerups.skates-seconds", 10);
                if (gm.show() != null) gm.show().skates(p, s * 20);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.skates", s)));
            }
            case "jump" -> {
                int s = cfg.getInt("powerups.jump-seconds", 8);
                effect(p, "jump_boost", s, 2);
                p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.pu.jump", s)));
            }
            default -> { }
        }
    }

    private static final String BOMB_KEY = "spleef_bomb", TOOL_KEY = "spleef_tool";

    /** Right-click with the drill or the flamethrower. Holding the button sends this again and again. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onTool(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !event.getAction().isRightClick()) return;
        var item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;
        String kind = item.getItemMeta().getPersistentDataContainer().get(new org.bukkit.NamespacedKey(plugin, TOOL_KEY), org.bukkit.persistence.PersistentDataType.STRING);
        if (kind == null) return;
        event.setCancelled(true);
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame() || !gm.isActivePhase() || gm.show() == null) return;
        Player p = event.getPlayer();
        PlayerState ps = gm.getPlayersMap().get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) return;
        if (kind.equals("flame")) { if (!gm.show().burn(p)) item.setAmount(0); return; }
        if (gm.show().drill(p)) item.setAmount(item.getAmount() - 1);
        else p.sendActionBar(net.kyori.adventure.text.Component.text(plugin.getKmcCore().getLanguageManager().tr(p, "spleef.drill-no")));
    }

    /** Right-click with the floor bomb: the floor block you look at (and its neighbours, 3x3 by default) is gone, except right under you. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onBomb(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        var action = event.getAction();
        if (action != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && action != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        var item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;
        if (!item.getItemMeta().getPersistentDataContainer().has(new org.bukkit.NamespacedKey(plugin, BOMB_KEY), org.bukkit.persistence.PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        SpleefGameManagerV2 gm = gm(); if (gm == null || !gm.isRunningGame() || !gm.isActivePhase()) return;
        Player p = event.getPlayer();
        PlayerState ps = gm.getPlayersMap().get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) return;
        var cfg = plugin.getConfig();
        var lm = plugin.getKmcCore().getLanguageManager();
        var target = p.getTargetBlockExact(cfg.getInt("powerups.bomb-range", 14));
        if (target == null || !plugin.getFloorManager().isFloorBlock(target)) {
            p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "spleef.bomb-no-target")));
            return;
        }
        item.setAmount(item.getAmount() - 1);
        double safe = cfg.getDouble("powerups.bomb-safe-distance", 1.3);
        var cells = new java.util.ArrayList<org.bukkit.block.Block>();
        var world = target.getWorld();
        for (int[] c : nl.kmc.spleef.managers.FloorBomb.cells(target.getX(), target.getZ(), cfg.getInt("powerups.bomb-radius", 1))) {
            var b = world.getBlockAt(c[0], target.getY(), c[1]);
            if (!plugin.getFloorManager().isFloorBlock(b)) continue;
            if (nl.kmc.spleef.managers.FloorBomb.spares(c[0], c[1], p.getLocation().getX(), p.getLocation().getZ(), safe)
                    && Math.abs(p.getLocation().getY() - (target.getY() + 1)) < 2.5) continue;
            cells.add(b);
        }
        gm.breakCells(p, cells);                                                      // the same kill credit as digging
        var at = target.getLocation().add(0.5, 1.0, 0.5);
        world.spawnParticle(Particle.EXPLOSION, at, 2, 0.6, 0.1, 0.6, 0);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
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
