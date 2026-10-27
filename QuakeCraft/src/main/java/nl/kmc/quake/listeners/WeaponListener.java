package nl.kmc.quake.listeners;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.managers.PowerupSpawner;
import nl.kmc.quake.managers.QuakeCraftGameManagerV2;
import nl.kmc.quake.models.ActivePowerup;
import nl.kmc.quake.models.PlayerState;
import nl.kmc.quake.models.PowerupType;
import nl.kmc.quake.util.WeaponFactory;
import nl.kmc.quake.weapons.GrenadeWeapon;
import nl.kmc.quake.weapons.RailgunWeapon;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Handles all in-game player interaction.
 */
public class WeaponListener implements Listener {

    private final QuakeCraftPlugin plugin;

    public WeaponListener(QuakeCraftPlugin plugin) { this.plugin = plugin; }

    private QuakeCraftGameManagerV2 gm() { return plugin.getGameManagerV2(); }

    // ----------------------------------------------------------------
    // Right-click → fire weapon
    // ----------------------------------------------------------------

    @EventHandler   // ← no ignoreCancelled=true so we always run
    public void onInteract(PlayerInteractEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        if (gm == null || !gm.isCombatEnabled()) return;

        Player p = event.getPlayer();
        PlayerState state = gm.getPlayersMap().get(p.getUniqueId());
        if (state == null) return;
        if (nl.kmc.core.Ghosts.isOut(p)) return;               // somebody who is out fires nothing

        // Right- AND left-clicks (in air or on a block) fire the weapon in hand.
        var act = event.getAction();
        if (act != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
            && act != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
            && act != org.bukkit.event.block.Action.LEFT_CLICK_AIR
            && act != org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (item == null) return;

        String weaponId = WeaponFactory.getWeaponId(plugin, item);
        if (weaponId == null) return;

        // Cancel default behavior (block placement, food eating, etc.)
        event.setCancelled(true);

        switch (weaponId) {
            case "RAILGUN" -> RailgunWeapon.fireBase(plugin, p, state);
            case "SHOTGUN" -> {
                if (RailgunWeapon.fireShotgun(plugin, p, state)) consumeUse(p, state, item);
            }
            case "SNIPER" -> {
                if (RailgunWeapon.fireSniper(plugin, p, state)) consumeUse(p, state, item);
            }
            case "MACHINE_GUN" -> {
                if (RailgunWeapon.fireMachineGun(plugin, p, state)) consumeUse(p, state, item);
            }
            case "BAZOOKA" -> {
                if (nl.kmc.quake.weapons.BazookaWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "GRAPPLE" -> {
                if (nl.kmc.quake.weapons.GrappleWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "PROXIMITY_MINE" -> {
                plugin.getMineManager().place(p);
                consumeUse(p, state, item);
            }
            case "SMOKE_BOMB" -> {
                if (nl.kmc.quake.weapons.SmokeBombWeapon.throwBomb(plugin, p)) consumeUse(p, state, item);
            }
            case "IMPULSE_CANNON" -> {
                if (nl.kmc.quake.weapons.ImpulseCannonWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "JUMP_PAD_GRENADE" -> {
                if (nl.kmc.quake.weapons.JumpPadGrenadeWeapon.throwPad(plugin, p)) consumeUse(p, state, item);
            }
            case "RECON_DART" -> {
                if (nl.kmc.quake.weapons.ReconDartWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "FREEZE_GRENADE" -> {
                if (nl.kmc.quake.weapons.FreezeGrenadeWeapon.throwBomb(plugin, p)) consumeUse(p, state, item);
            }
            case "FLASHBANG" -> {
                if (nl.kmc.quake.weapons.FlashbangWeapon.throwBang(plugin, p)) consumeUse(p, state, item);
            }
            case "AIRSTRIKE" -> {
                if (nl.kmc.quake.weapons.AirstrikeWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "HOLOGRAM_DECOY" -> {
                plugin.getDecoyManager().deploy(p);
                consumeUse(p, state, item);
            }
            case "BLINK" -> {
                if (nl.kmc.quake.weapons.BlinkWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "SWITCHEROO" -> {
                if (nl.kmc.quake.weapons.SwitcherooWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "GRAVITY_WELL" -> {
                if (nl.kmc.quake.weapons.GravityWellWeapon.fire(plugin, p, state)) consumeUse(p, state, item);
            }
            case "GRENADE" -> {
                GrenadeWeapon.throwGrenade(plugin, p);
                p.getInventory().remove(item);
                state.clearPowerup();
            }
        }
    }

    private void consumeUse(Player p, PlayerState state, ItemStack stack) {
        boolean stillActive = state.consumePowerupUse();
        if (!stillActive) {
            int slot = p.getInventory().getHeldItemSlot();
            p.getInventory().setItem(slot, null);
            p.sendActionBar(net.kyori.adventure.text.Component.text(
                    org.bukkit.ChatColor.GRAY + "Powerup leeg!"));
            return;
        }
        ActivePowerup ap = state.getActivePowerup();
        if (ap != null) {
            ItemStack updated = WeaponFactory.buildPowerup(plugin, ap.getType(), ap.getRemainingUses());
            int slot = p.getInventory().getHeldItemSlot();
            p.getInventory().setItem(slot, updated);
        }
    }

    // ----------------------------------------------------------------
    // Powerup pickup
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        if (gm == null || !gm.isCombatEnabled()) return;
        if (!(event.getEntity() instanceof Player p)) return;

        PlayerState state = gm.getPlayersMap().get(p.getUniqueId());
        if (state == null) {
            event.setCancelled(true);
            return;
        }

        Item item = event.getItem();
        PowerupType type = PowerupSpawner.getPowerupType(plugin, item);
        if (type == null) {
            event.setCancelled(true);
            return;
        }

        event.setCancelled(true);
        plugin.getPowerupSpawner().onPickedUp(item);
        item.remove();

        applyPowerup(p, state, type);
    }

    private void applyPowerup(Player p, PlayerState state, PowerupType type) {
        int bonus = plugin.getConfig().getInt(
                "powerups." + type.getConfigKey() + ".bonus-coins", 0);
        if (bonus > 0) {
            plugin.getKmcCore().getApi().givePoints(p.getUniqueId(), bonus, nl.kmc.core.domain.PointAward.Reason.BONUS, "quake_craft");
        }

        if (type == PowerupType.SPEED) {
            PotionEffectType speedType = speed();
            if (speedType != null) {
                int seconds = plugin.getConfig().getInt(
                        "powerups.speed.duration-seconds", 15);
                int amp = plugin.getConfig().getInt("powerups.speed.amplifier", 2);          // 2 = Speed III
                p.addPotionEffect(new PotionEffect(speedType, seconds * 20, amp, true, false, false));
            }
            p.sendActionBar(net.kyori.adventure.text.Component.text(
                    org.bukkit.ChatColor.GREEN + "✦ Speed III Boost!"));
            p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
            return;
        }

        if (type.isBuff()) {                      // the other buffs: shield, high jump, cloak, rapid fire
            applyBuff(p, state, type);
            return;
        }

        int uses = plugin.getConfig().getInt("powerups." + type.getConfigKey() + ".uses", 1);
        state.setActivePowerup(new ActivePowerup(type, uses));

        ItemStack weapon = WeaponFactory.buildPowerup(plugin, type, uses);
        p.getInventory().setItem(1, weapon);
        p.getInventory().setHeldItemSlot(1);

        p.sendActionBar(net.kyori.adventure.text.Component.text(
                org.bukkit.ChatColor.YELLOW + "✦ " + type.name() + " (" + uses + " uses)"));
        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.0f);
    }

    private void applyBuff(Player p, PlayerState state, PowerupType type) {
        String key = type.getConfigKey();
        int seconds = plugin.getConfig().getInt("powerups." + key + ".duration-seconds", 15);
        String label;
        switch (type) {
            case SHIELD -> { state.giveShield(seconds * 1000L); label = "§b✦ Shield — vangt je volgende treffer op!"; }
            case RAPID_FIRE -> { state.giveRapidFire(seconds * 1000L); label = "§c✦ Rapid Fire — dubbele vuursnelheid voor " + seconds + "s!"; }
            case HIGH_JUMP -> {
                int amp = plugin.getConfig().getInt("powerups.high_jump.amplifier", 3);
                potion(p, "jump_boost", seconds, amp);
                label = "§a✦ High Jump voor " + seconds + "s!";
            }
            case CLOAK -> {
                potion(p, "invisibility", seconds, 0);
                hideGear(p, seconds);
                label = "§3✦ Cloak — onzichtbaar voor " + seconds + "s!";
            }
            default -> { return; }
        }
        p.sendActionBar(net.kyori.adventure.text.Component.text(label));
        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.3f);
    }

    /**
     * Invisibility hides the body but not what is held or worn, so a cloaked player showed a floating railgun. For the
     * length of the cloak the other players are sent empty hands and armor; at the end they get the real gear back.
     */
    private void hideGear(Player p, int seconds) {
        final long until = System.currentTimeMillis() + seconds * 1000L;
        final java.util.Map<org.bukkit.inventory.EquipmentSlot, ItemStack> empty = new java.util.EnumMap<>(org.bukkit.inventory.EquipmentSlot.class);
        for (var slot : new org.bukkit.inventory.EquipmentSlot[]{org.bukkit.inventory.EquipmentSlot.HAND, org.bukkit.inventory.EquipmentSlot.OFF_HAND,
                org.bukkit.inventory.EquipmentSlot.HEAD, org.bukkit.inventory.EquipmentSlot.CHEST, org.bukkit.inventory.EquipmentSlot.LEGS,
                org.bukkit.inventory.EquipmentSlot.FEET})
            empty.put(slot, new ItemStack(org.bukkit.Material.AIR));
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                boolean over = !p.isOnline() || System.currentTimeMillis() >= until || p.isDead();
                for (Player v : p.getWorld().getPlayers()) {
                    if (v.equals(p)) continue;
                    if (!over) v.sendEquipmentChange(p, empty);
                    else if (p.isOnline()) {
                        java.util.Map<org.bukkit.inventory.EquipmentSlot, ItemStack> real = new java.util.EnumMap<>(org.bukkit.inventory.EquipmentSlot.class);
                        var eq = p.getEquipment();
                        real.put(org.bukkit.inventory.EquipmentSlot.HAND, eq.getItemInMainHand());
                        real.put(org.bukkit.inventory.EquipmentSlot.OFF_HAND, eq.getItemInOffHand());
                        real.put(org.bukkit.inventory.EquipmentSlot.HEAD, eq.getHelmet() == null ? new ItemStack(org.bukkit.Material.AIR) : eq.getHelmet());
                        real.put(org.bukkit.inventory.EquipmentSlot.CHEST, eq.getChestplate() == null ? new ItemStack(org.bukkit.Material.AIR) : eq.getChestplate());
                        real.put(org.bukkit.inventory.EquipmentSlot.LEGS, eq.getLeggings() == null ? new ItemStack(org.bukkit.Material.AIR) : eq.getLeggings());
                        real.put(org.bukkit.inventory.EquipmentSlot.FEET, eq.getBoots() == null ? new ItemStack(org.bukkit.Material.AIR) : eq.getBoots());
                        v.sendEquipmentChange(p, real);
                    }
                }
                if (over) cancel();
            }
        }.runTaskTimer(plugin, 0L, 4L);
    }

    private void potion(Player p, String effectKey, int seconds, int amplifier) {
        try {
            PotionEffectType t = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                    .get(NamespacedKey.minecraft(effectKey));
            if (t != null) p.addPotionEffect(new PotionEffect(t, seconds * 20, amplifier, true, false, true));
        } catch (Exception ignored) { }
    }

    private PotionEffectType speed() {
        try { return RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft("speed")); }
        catch (Exception e) { return null; }
    }

    // ----------------------------------------------------------------
    // Protection
    // ----------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        if (gm == null || !gm.getState().isRunning()) return;
        if (gm.getPlayersMap().get(event.getPlayer().getUniqueId()) == null) return;
        if (WeaponFactory.isQuakeWeapon(plugin, event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        if (gm == null || !gm.getState().isRunning()) return;
        if (gm.getPlayersMap().get(event.getPlayer().getUniqueId()) == null) return;
        event.setCancelled(true);
    }

    /**
     * Blocks PURELY environmental damage — fall, lava, drown, suffocation,
     * etc. — to participants. PvP damage IS allowed (you specifically want
     * it enabled in QuakeCraft). The railgun kills via {@code setHealth(0)}
     * which doesn't fire this event anyway.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        // Protective cancel — keep HP full for the whole match, incl. the
        // frozen start presentation, not just once combat is live.
        if (gm == null || !gm.getState().isRunning()) return;
        if (!(event.getEntity() instanceof Player p)) return;
        if (gm.getPlayersMap().get(p.getUniqueId()) == null) return;

        // Nothing deals vanilla damage in QuakeCraft: not a fist, a sword or anything else a player holds — only the
        // weapons kill (through handleHit). Environmental damage is blocked too, so HP stays full.
        event.setCancelled(true);
    }

    /** Hunger is off: the food bar stays full for everybody who takes part. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHunger(org.bukkit.event.entity.FoodLevelChangeEvent event) {
        QuakeCraftGameManagerV2 gm = gm();
        if (gm == null || !gm.getState().isRunning()) return;
        if (!(event.getEntity() instanceof Player p) || gm.getPlayersMap().get(p.getUniqueId()) == null) return;
        event.setCancelled(true);
        p.setFoodLevel(20);
    }

}
