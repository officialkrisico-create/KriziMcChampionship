package nl.kmc.kmccore.spectator;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Spectator UX improvements.
 *
 * <p>When a player goes into spectator mode (during any game), this
 * manager gives them a special compass + tracking system:
 *
 * <ul>
 *   <li><b>Spectator Compass</b> — right-click to open a GUI of all
 *       alive players, click any to teleport to them</li>
 *   <li><b>Follow Mode</b> — sneak + right-click to enter "follow"
 *       mode, which auto-teleports you to follow a target. Sneak +
 *       right-click again to switch targets, drop the compass to exit.</li>
 *   <li><b>Leader Tracker</b> — a separate item that always points
 *       at the player currently leading the game (most kills /
 *       fastest progress, depending on game)</li>
 * </ul>
 *
 * <p>Game plugins call {@link #enableSpectatorMode(Player, SpectatorContext)}
 * on death and {@link #disableSpectatorMode(Player)} on cleanup. The
 * spectator manager handles all the UX from there.
 */
public class SpectatorManager implements Listener {

    public static final NamespacedKey COMPASS_KEY = NamespacedKey.minecraft("kmc_spec_compass");
    public static final NamespacedKey LEADER_KEY  = NamespacedKey.minecraft("kmc_spec_leader");

    /** Provides the spectator manager with game-specific info: who's alive, who's leading. */
    public interface SpectatorContext {
        /** Returns currently-alive players that this spectator can track. */
        List<Player> getAlivePlayers();
        /** Optional: returns the current "leader" (top player). Null if not applicable. */
        default Player getLeader() { return null; }
        /** Optional display name for this game (shown in GUI title). */
        default String getGameName() { return "Game"; }
    }

    private final KMCCore plugin;
    private final Map<UUID, SpectatorContext> active = new HashMap<>();
    private final Map<UUID, UUID> followTarget = new HashMap<>();
    private BukkitTask followTask;
    /** The third-person camera of a ghost that follows somebody: what it looks like, how far away, and where it is now. */
    private static final class Cam {
        ChaseCam.View view = ChaseCam.View.CHASE;
        double distance = -1;                    // -1: spectator.follow.distance from the config
        double orbit;
        ChaseCam.Pose pose;
    }
    private final Map<UUID, Cam> cams = new HashMap<>();

    private Cam camOf(Player p) { return cams.computeIfAbsent(p.getUniqueId(), k -> new Cam()); }

    /** Chase (behind the player) or orbit (circling him): how a ghost sees the one it follows. */
    public void setView(Player p, ChaseCam.View v) {
        camOf(p).view = v;
        p.sendMessage(tr(p, "spectator.view-set", v.name().toLowerCase(java.util.Locale.ROOT)));
    }

    /** How far behind the player the camera floats (2 to 14 blocks). */
    public void setDistance(Player p, double d) {
        camOf(p).distance = Math.max(2, Math.min(14, d));
        p.sendMessage(tr(p, "spectator.distance-set", String.format("%.0f", camOf(p).distance)));
    }

    public SpectatorManager(KMCCore plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        startFollowTask();
    }

    // ----------------------------------------------------------------
    // Public API
    // ----------------------------------------------------------------

    /**
     * Enables spectator UX for a player. Called by minigame plugins
     * when a player dies/spectates. Gives them the compass + leader tracker.
     */
    public void enableSpectatorMode(Player p, SpectatorContext ctx) {
        active.put(p.getUniqueId(), ctx);
        p.getInventory().clear();
        p.getInventory().setItem(0, buildSpectatorCompass(p));
        if (ctx.getLeader() != null) {
            p.getInventory().setItem(8, buildLeaderTracker(p));
        }
        // Right-clicking items does not reach the server in real spectator mode, so the hint is a clickable
        // command (/kmcspec) that opens the same menu.
        p.sendMessage(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize(tr(p, "spectator.hint"))
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/kmcspec")));
    }

    /** Opens the teleport menu for a spectator (the command form of right-clicking the compass). */
    public void openMenu(Player p) {
        if (isSpectating(p)) openTeleportMenu(p);
    }

    /** Switches follow mode to the next player (the command form of sneak + right-click). */
    public void cycleFollow(Player p) {
        if (isSpectating(p)) cycleFollowTarget(p);
    }

    /** Leaves follow mode. */
    public void stopFollow(Player p) {
        if (followTarget.remove(p.getUniqueId()) != null) { p.sendMessage(tr(p, "spectator.follow-off")); camOf(p).pose = null; }
    }

    /** Disables spectator mode — clears items, drops follow target. */
    public void disableSpectatorMode(Player p) {
        active.remove(p.getUniqueId());
        followTarget.remove(p.getUniqueId());
        cams.remove(p.getUniqueId());
        p.getInventory().clear();
    }

    public boolean isSpectating(Player p) {
        return active.containsKey(p.getUniqueId());
    }

    // ----------------------------------------------------------------
    // Item builders
    // ----------------------------------------------------------------

    private String tr(Player p, String key, Object... args) {
        return plugin.getLanguageManager().tr(p, key, args);
    }

    private ItemStack buildSpectatorCompass(Player p) {
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta m = compass.getItemMeta();
        m.displayName(net.kyori.adventure.text.Component.text(tr(p, "spectator.compass.name")));
        m.lore(java.util.List.of(
                net.kyori.adventure.text.Component.text(tr(p, "spectator.compass.lore1")),
                net.kyori.adventure.text.Component.text(tr(p, "spectator.compass.lore2")),
                net.kyori.adventure.text.Component.text(tr(p, "spectator.compass.lore3"))
        ));
        m.getPersistentDataContainer().set(COMPASS_KEY, PersistentDataType.BYTE, (byte) 1);
        compass.setItemMeta(m);
        return compass;
    }

    private ItemStack buildLeaderTracker(Player p) {
        ItemStack tracker = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta m = tracker.getItemMeta();
        m.displayName(net.kyori.adventure.text.Component.text(tr(p, "spectator.leader.name")));
        m.lore(java.util.List.of(
                net.kyori.adventure.text.Component.text(tr(p, "spectator.leader.lore1")),
                net.kyori.adventure.text.Component.text(tr(p, "spectator.leader.lore2"))
        ));
        m.getPersistentDataContainer().set(LEADER_KEY, PersistentDataType.BYTE, (byte) 1);
        tracker.setItemMeta(m);
        return tracker;
    }

    private boolean isCompass(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(COMPASS_KEY, PersistentDataType.BYTE);
    }

    private boolean isLeaderTracker(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(LEADER_KEY, PersistentDataType.BYTE);
    }

    // ----------------------------------------------------------------
    // Event handlers
    // ----------------------------------------------------------------

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        if (!isSpectating(p)) return;
        ItemStack item = event.getItem();
        if (item == null) return;

        if (isCompass(item)) {
            event.setCancelled(true);
            if (p.isSneaking()) {
                // Cycle to next alive player as follow target
                cycleFollowTarget(p);
            } else {
                openTeleportMenu(p);
            }
        } else if (isLeaderTracker(item)) {
            event.setCancelled(true);
            SpectatorContext ctx = active.get(p.getUniqueId());
            if (ctx == null) return;
            Player leader = ctx.getLeader();
            if (leader != null && leader.isOnline()) {
                p.teleport(leader.getLocation());
                p.sendMessage(tr(p, "spectator.to-leader", leader.getName()));
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1f);
            } else {
                p.sendMessage(tr(p, "spectator.no-leader"));
            }
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player p = event.getPlayer();
        if (!isSpectating(p)) return;
        ItemStack stack = event.getItemDrop().getItemStack();
        if (isCompass(stack) || isLeaderTracker(stack)) {
            event.setCancelled(true);
            // Treat drop as "exit follow mode"
            if (followTarget.remove(p.getUniqueId()) != null) {
                p.sendMessage(tr(p, "spectator.follow-off"));
            }
        }
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof TeleportMenu)) return;

        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;

        ItemMeta meta = clicked.getItemMeta();
        if (meta == null) return;
        // Use displayName to find player name
        String name = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(meta.displayName() != null
                        ? meta.displayName()
                        : net.kyori.adventure.text.Component.text(""));
        // Strip color codes
        name = ChatColor.stripColor(name);
        Player target = Bukkit.getPlayerExact(name);
        if (target != null && target.isOnline()) {
            p.closeInventory();
            p.teleport(target.getLocation());
            p.sendMessage(tr(p, "spectator.teleported", target.getName()));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1f);
        }
    }

    // ----------------------------------------------------------------
    // Teleport menu
    // ----------------------------------------------------------------

    /** Marks the teleport menu, so the click handler never depends on a (translated) title. */
    private static final class TeleportMenu implements org.bukkit.inventory.InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private void openTeleportMenu(Player viewer) {
        SpectatorContext ctx = active.get(viewer.getUniqueId());
        if (ctx == null) return;
        List<Player> alive = ctx.getAlivePlayers();
        int rows = Math.max(1, (alive.size() + 8) / 9);
        TeleportMenu holder = new TeleportMenu();
        Inventory inv = Bukkit.createInventory(holder, rows * 9,
                tr(viewer, "spectator.menu-title", ctx.getGameName()));
        holder.inv = inv;

        for (int i = 0; i < alive.size() && i < rows * 9; i++) {
            Player target = alive.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            org.bukkit.inventory.meta.SkullMeta sm = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(target);
            sm.displayName(net.kyori.adventure.text.Component.text(ChatColor.YELLOW + target.getName()));
            sm.lore(java.util.List.of(
                    net.kyori.adventure.text.Component.text(tr(viewer, "spectator.hp", (int) target.getHealth())),
                    net.kyori.adventure.text.Component.text(tr(viewer, "spectator.distance",
                            viewer.getWorld().equals(target.getWorld())
                                ? String.valueOf((int) viewer.getLocation().distance(target.getLocation()))
                                : tr(viewer, "spectator.other-world")))
            ));
            head.setItemMeta(sm);
            inv.setItem(i, head);
        }
        viewer.openInventory(inv);
    }

    // ----------------------------------------------------------------
    // Follow mode
    // ----------------------------------------------------------------

    private void cycleFollowTarget(Player viewer) {
        SpectatorContext ctx = active.get(viewer.getUniqueId());
        if (ctx == null) return;
        List<Player> alive = ctx.getAlivePlayers();
        if (alive.isEmpty()) {
            viewer.sendMessage(tr(viewer, "spectator.nobody"));
            return;
        }

        UUID currentTarget = followTarget.get(viewer.getUniqueId());
        Player nextTarget = null;
        boolean takeNext = currentTarget == null;
        for (Player p : alive) {
            if (takeNext) { nextTarget = p; break; }
            if (p.getUniqueId().equals(currentTarget)) takeNext = true;
        }
        if (nextTarget == null) nextTarget = alive.get(0);  // wrap

        followTarget.put(viewer.getUniqueId(), nextTarget.getUniqueId());
        viewer.sendMessage(tr(viewer, "spectator.following", nextTarget.getName()));
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.5f);
    }

    private long followTick;

    private void startFollowTask() {
        followTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            followTick++;
            for (var entry : new ArrayList<>(followTarget.entrySet())) {
                Player viewer = Bukkit.getPlayer(entry.getKey());
                Player target = Bukkit.getPlayer(entry.getValue());
                if (viewer == null || target == null || !target.isOnline()) {
                    followTarget.remove(entry.getKey());
                    continue;
                }
                if (!isSpectating(viewer)) {
                    followTarget.remove(entry.getKey());
                    continue;
                }
                // Spectate the target (vanilla spectator follow)
                if (viewer.getGameMode() == GameMode.SPECTATOR) {
                    if (followTick % 4 == 0) viewer.setSpectatorTarget(target);
                } else if (nl.kmc.core.Ghosts.isGhost(viewer)) {
                    chaseCamera(viewer, target);          // a ghost cannot ride along in spectator view: a third-person camera instead
                }
            }
        }, 1L, 1L);
    }

    /** The third-person camera of a ghost: eases towards a spot behind (or around) the followed player and never sits inside a wall. */
    private void chaseCamera(Player viewer, Player target) {
        var cfg = plugin.getConfig();
        Cam cam = camOf(viewer);
        if (viewer.getWorld() != target.getWorld()) { viewer.teleport(target.getLocation()); cam.pose = null; return; }
        double want = cam.distance > 0 ? cam.distance : cfg.getDouble("spectator.follow.distance", 5.0);
        double height = cfg.getDouble("spectator.follow.height", 2.0) * Math.max(0.6, want / 5.0);
        if (cam.view == ChaseCam.View.ORBIT) cam.orbit = (cam.orbit + cfg.getDouble("spectator.follow.orbit-degrees-per-tick", 1.5)) % 360;
        var tl = target.getLocation();
        var pose = ChaseCam.ideal(cam.view, tl.getX(), tl.getY(), tl.getZ(), tl.getYaw(), want, height, cam.orbit);
        // a wall between the player and the camera pulls the camera in
        var eye = target.getEyeLocation();
        var toCam = new org.bukkit.util.Vector(pose.x() - eye.getX(), pose.y() - eye.getY(), pose.z() - eye.getZ());
        double len = toCam.length();
        if (len > 0.1) {
            var hit = target.getWorld().rayTraceBlocks(eye, toCam.clone().normalize(), len, org.bukkit.FluidCollisionMode.NEVER, true);
            if (hit != null && hit.getHitPosition() != null) {
                double free = hit.getHitPosition().distance(eye.toVector());
                double k = ChaseCam.clearDistance(len, free) / len;
                pose = new ChaseCam.Pose(eye.getX() + toCam.getX() * k, eye.getY() + toCam.getY() * k, eye.getZ() + toCam.getZ() * k, pose.yaw(), pose.pitch());
            }
        }
        cam.pose = cam.pose == null ? pose : ChaseCam.ease(cam.pose, pose, cfg.getDouble("spectator.follow.smoothing", 0.35));
        viewer.teleport(new org.bukkit.Location(viewer.getWorld(), cam.pose.x(), cam.pose.y(), cam.pose.z(), cam.pose.yaw(), cam.pose.pitch()));
    }

    public void shutdown() {
        if (followTask != null) followTask.cancel();
        active.clear();
        followTarget.clear();
        cams.clear();
    }
}
