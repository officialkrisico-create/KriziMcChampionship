package nl.kmc.kmccore.platform;

import nl.kmc.core.Ghosts;
import nl.kmc.core.RunningGames;
import nl.kmc.core.event.GameEndEvent;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The death system: nobody really dies in a game any more. A player who is out becomes a {@link Ghosts ghost}
 * (invisible, flying, creative mode) after a short death screen ("JE BENT DOOD"), without ever seeing the
 * respawn button, and cannot touch anything: no blocks, items, chests, players, mobs, projectiles or vehicles.
 *
 * <p>Real deaths (damage that kills) are respawned at once so the respawn screen never shows; the game decides
 * what happens next (most games turn the player into a ghost).
 */
public final class GhostListener implements Listener {

    private final KMCCore plugin;
    /** The last death screen per player, so a death plus its respawn show the screen once. */
    private final Map<UUID, Long> lastScreen = new HashMap<>();

    public GhostListener(KMCCore plugin) {
        this.plugin = plugin;
        // a ghost must stay invisible, flying and non-solid whatever a cut-scene or an effect clear did to it
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) if (Ghosts.isGhost(p)) Ghosts.reassert(p);
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::hideGhosts, 10L, 10L);
    }

    /** Ghosts this system hid from the other players (so it can show them again when they are players again). */
    private final java.util.Set<UUID> hiddenGhosts = new java.util.HashSet<>();

    /**
     * An invisibility potion hides the body but NOT what the ghost holds or wears — a spectator with the teleport compass
     * showed up as a floating compass. So a ghost is hidden from everybody who is still playing altogether; a camera
     * cut-scene that shows everybody to everybody again is corrected within half a second.
     */
    private void hideGhosts() {
        for (Player g : Bukkit.getOnlinePlayers()) {
            if (!Ghosts.isGhost(g)) continue;
            hiddenGhosts.add(g.getUniqueId());
            for (Player v : Bukkit.getOnlinePlayers()) {
                if (v.equals(g) || Ghosts.isGhost(v)) continue;     // ghosts see each other
                if (v.canSee(g)) v.hidePlayer(plugin, g);
            }
        }
        for (UUID id : new java.util.ArrayList<>(hiddenGhosts)) {
            Player g = Bukkit.getPlayer(id);
            if (g != null && Ghosts.isGhost(g)) continue;
            hiddenGhosts.remove(id);
            if (g == null) continue;                                  // gone: nothing to show
            for (Player v : Bukkit.getOnlinePlayers()) if (!v.equals(g) && !v.canSee(g)) v.showPlayer(plugin, g);
        }
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("death-screen.enabled", true); }

    private static boolean ghost(Entity e) { return e instanceof Player p && Ghosts.isGhost(p); }

    // ── Becoming a ghost / leaving it ─────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMode(PlayerGameModeChangeEvent e) {
        Player p = e.getPlayer();
        if (!Ghosts.isGhost(p)) return;
        GameMode to = e.getNewGameMode();
        if (to == GameMode.CREATIVE) {
            if (Ghosts.consumeFresh(p.getUniqueId()) && enabled()) deathScreen(p);
        } else if (to != GameMode.SPECTATOR) {
            Ghosts.clear(p);                       // survival / adventure: a normal player again
        }
        // spectator mode (a camera cut-scene) keeps the ghost, it is creative again afterwards
    }

    /** The death screen: a big title, a puff of souls and a low sound — no respawn button involved. */
    private void deathScreen(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastScreen.get(p.getUniqueId());
        if (last != null && now - last < 3000) return;
        lastScreen.put(p.getUniqueId(), now);
        var lm = plugin.getLanguageManager();
        p.sendTitle(lm.tr(p, "ghost.title"), lm.tr(p, "ghost.sub"), 5, 55, 20);
        var at = p.getLocation().add(0, 1, 0);
        var w = p.getWorld();
        w.spawnParticle(Particle.SOUL, at, 40, 0.4, 0.7, 0.4, 0.06);
        w.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 14, 0.3, 0.5, 0.3, 0.03);
        w.playSound(at, Sound.ENTITY_PLAYER_DEATH, 0.8f, 0.9f);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 0.6f);
    }

    /** A real death inside a game: respawn at once, the respawn button is never shown. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (!plugin.getConfig().getBoolean("death-screen.instant-respawn", true)) return;
        if (!(RunningGames.anyRunning() || plugin.getGameManager().isGameActive())) return;
        Player p = e.getEntity();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && p.isDead()) {
                try { p.spigot().respawn(); } catch (Throwable ignored) { }
            }
        });
    }

    /** Safety net: when a game is over nobody stays a ghost in the lobby. */
    @EventHandler
    public void onGameEnd(GameEndEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (RunningGames.anyRunning()) return;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!Ghosts.isGhost(p)) continue;
                p.setGameMode(GameMode.ADVENTURE);          // the listener above clears the ghost
                p.setFlying(false);
                p.setAllowFlight(false);
            }
        }, 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastScreen.remove(e.getPlayer().getUniqueId());
        Ghosts.clear(e.getPlayer());
    }

    // ── A ghost touches nothing ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    /** Doors, chests, buttons and pressure plates stay untouched; only the spectator compasses still work. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (!ghost(e.getPlayer())) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        Material m = e.getItem() == null ? Material.AIR : e.getItem().getType();
        boolean spectatorItem = m == Material.COMPASS || m == Material.RECOVERY_COMPASS;
        e.setUseItemInHand(spectatorItem ? Event.Result.ALLOW : Event.Result.DENY);
        // a game's weapon, tool or ability must not react to a ghost either: the event is cancelled (the compasses
        // of the spectator menu are the only thing that still works)
        if (!spectatorItem) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteractEntity(PlayerInteractEntityEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    /**
     * First of all, so every game handler that skips cancelled events never sees a hit from a ghost (an arcade game
     * handled the hit itself before this listener ran, and a ghost still knocked people off the platform).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
        if (ghost(d)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamaged(EntityDamageEvent e) { if (ghost(e.getEntity())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onTarget(EntityTargetEvent e) { if (ghost(e.getTarget())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPickup(EntityPickupItemEvent e) { if (ghost(e.getEntity())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwap(PlayerSwapHandItemsEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Entity s && ghost(s)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketFill(PlayerBucketFillEvent e) { if (ghost(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onVehicle(VehicleEnterEvent e) { if (ghost(e.getEntered())) e.setCancelled(true); }

    /** The creative inventory must not hand out items; the spectator menus (other inventories) keep working. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCreativeSlot(InventoryCreativeEvent e) { if (ghost(e.getWhoClicked())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!ghost(e.getWhoClicked())) return;
        var clicked = e.getClickedInventory();
        if (clicked != null && clicked.getType() == InventoryType.PLAYER) e.setCancelled(true);
    }
}
