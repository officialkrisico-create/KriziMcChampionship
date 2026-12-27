package nl.kmc.game.api;

import nl.kmc.core.Ghosts;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * "Boots mode" for the race-like games: everybody wears boots in the colour of their team, and as soon as another player is
 * close (default 5 blocks) his body is gone for you and you only see his boots. Far away he is a normal player again.
 *
 * <p>How: a nearby player is hidden from the viewer (per viewer, with {@code hideEntity}) and an invisible armor stand with
 * his boots on is shown to that viewer instead; the stand follows the player every tick. Ghosts are left to the ghost system.
 * Switch it on per game with {@code boots-mode.enabled: true} (and {@code boots-mode.radius}).
 */
public final class BootsMode {

    private final JavaPlugin plugin;
    private final Supplier<Collection<Player>> players;
    private final double radiusSq;

    private final Map<UUID, ArmorStand> stands = new HashMap<>();
    /** Where each player stood the previous tick: the boots turn only when he moves. */
    private final Map<UUID, Location> lastSpot = new HashMap<>();
    private static final double MOVE_EPS = 0.03;
    /** viewer -> the players he does not see right now (their boots stand in for them). */
    private final Map<UUID, Set<UUID>> hiddenFrom = new HashMap<>();
    private BukkitTask followTask, checkTask;
    private int ticks;

    private BootsMode(JavaPlugin plugin, Supplier<Collection<Player>> players, double radius) {
        this.plugin = plugin;
        this.players = players;
        this.radiusSq = radius * radius;
    }

    /** Starts the mode when the game's config switches it on, else returns null. */
    public static BootsMode startIfEnabled(JavaPlugin plugin, Supplier<Collection<Player>> players) {
        if (!plugin.getConfig().getBoolean("boots-mode.enabled", false)) return null;
        BootsMode m = new BootsMode(plugin, players, Math.max(3, plugin.getConfig().getDouble("boots-mode.radius", 5)));
        m.start();
        return m;
    }

    private void start() {
        for (Player p : players.get()) wearBoots(p);
        followTask = Bukkit.getScheduler().runTaskTimer(plugin, this::follow, 1L, 1L);
        checkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::check, 2L, 4L);
    }

    /** Stops the mode: everybody sees everybody again, the stands are gone. */
    public void stop() {
        if (followTask != null) { followTask.cancel(); followTask = null; }
        if (checkTask != null) { checkTask.cancel(); checkTask = null; }
        for (var en : hiddenFrom.entrySet()) {
            Player viewer = Bukkit.getPlayer(en.getKey());
            if (viewer == null) continue;
            for (UUID t : en.getValue()) {
                Player target = Bukkit.getPlayer(t);
                if (target != null) viewer.showEntity(plugin, target);
            }
        }
        hiddenFrom.clear();
        for (ArmorStand s : stands.values()) if (s.isValid()) s.remove();
        stands.clear();
        lastSpot.clear();
    }

    private void wearBoots(Player p) {
        try {
            var boots = p.getInventory().getBoots();
            if (boots == null || boots.getType().isAir()) nl.kmc.kmccore.util.TeamArmor.applyBoots(p);
        } catch (Throwable ignored) { }
    }

    /** The stands follow their player; the boots only turn while the player really walks, so a player who stands still (and looks around) does not turn his boots. */
    private void follow() {
        for (var it = stands.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            ArmorStand s = en.getValue();
            if (p == null || !p.isOnline() || !s.isValid()) { if (s.isValid()) s.remove(); it.remove(); lastSpot.remove(en.getKey()); continue; }
            Location l = p.getLocation();
            Location prev = lastSpot.get(en.getKey());
            float yaw = s.getLocation().getYaw();
            if (prev != null && prev.getWorld() == l.getWorld()) {
                double dx = l.getX() - prev.getX(), dz = l.getZ() - prev.getZ();
                if (dx * dx + dz * dz > MOVE_EPS * MOVE_EPS) yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));   // walking: the boots point the way he goes
            } else {
                yaw = l.getYaw();
            }
            lastSpot.put(en.getKey(), l.clone());
            l.setYaw(yaw);
            l.setPitch(0);
            s.teleport(l);
        }
    }

    private ArmorStand standFor(Player p) {
        ArmorStand s = stands.get(p.getUniqueId());
        if (s != null && s.isValid()) return s;
        ItemStack boots = p.getInventory().getBoots();
        s = p.getWorld().spawn(p.getLocation(), ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setGravity(false);
            as.setMarker(true);
            as.setBasePlate(false);
            as.setArms(false);
            as.setSilent(true);
            as.setPersistent(false);
            as.setInvulnerable(true);
            as.setCollidable(false);
            as.setVisibleByDefault(false);                // only the viewers who need it are shown it
            as.addScoreboardTag("kmc_boots_stand");
        });
        if (boots != null) s.getEquipment().setItem(EquipmentSlot.FEET, boots);
        stands.put(p.getUniqueId(), s);
        return s;
    }

    /** Who is near whom: hide the body and show the boots, or the other way round. */
    private void check() {
        Collection<Player> all = players.get();
        if ((++ticks % 5) == 0) for (Player p : all) wearBoots(p);
        Set<UUID> seen = new HashSet<>();
        for (Player viewer : all) {
            if (!viewer.isOnline() || Ghosts.isOut(viewer)) continue;
            Set<UUID> hidden = hiddenFrom.computeIfAbsent(viewer.getUniqueId(), k -> new HashSet<>());
            for (Player target : all) {
                if (target.equals(viewer) || !target.isOnline()) continue;
                boolean near = !Ghosts.isOut(target) && viewer.getWorld() == target.getWorld()
                        && viewer.getLocation().distanceSquared(target.getLocation()) <= radiusSq;
                boolean isHidden = hidden.contains(target.getUniqueId());
                if (near && !isHidden) {
                    ArmorStand s = standFor(target);
                    viewer.hideEntity(plugin, target);
                    viewer.showEntity(plugin, s);
                    hidden.add(target.getUniqueId());
                } else if (!near && isHidden) {
                    viewer.showEntity(plugin, target);
                    ArmorStand s = stands.get(target.getUniqueId());
                    if (s != null) viewer.hideEntity(plugin, s);
                    hidden.remove(target.getUniqueId());
                }
                if (near) seen.add(target.getUniqueId());
            }
        }
        // a stand nobody needs any more goes away
        for (Iterator<Map.Entry<UUID, ArmorStand>> it = stands.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (seen.contains(en.getKey())) continue;
            boolean used = false;
            for (Set<UUID> h : hiddenFrom.values()) if (h.contains(en.getKey())) { used = true; break; }
            if (!used) { if (en.getValue().isValid()) en.getValue().remove(); it.remove(); }
        }
    }
}
