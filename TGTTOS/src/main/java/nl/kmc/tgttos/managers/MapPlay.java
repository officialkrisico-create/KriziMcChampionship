package nl.kmc.tgttos.managers;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import nl.kmc.tgttos.TGTTOSPlugin;
import nl.kmc.tgttos.models.Map;
import nl.kmc.tgttos.models.MapKit;
import nl.kmc.tgttos.models.Obstacle;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.*;

/** What can be used and what moves on the map that is being played: the chickens at the finish, hammers, beams, rings and the kits. One map at a time. */
public final class MapPlay implements Listener {

    private static final int STEP = 2;                     // obstacles are drawn every 2 ticks and glide in between

    private final TGTTOSPlugin plugin;
    private final TGTTOSGameManagerV2 game;

    private Map map;
    private BukkitTask task;
    private long tick;
    private int top;                                       // nobody builds above this
    private final Set<Entity> chickens = new HashSet<>();
    private final List<Entity> spawned = new ArrayList<>();
    private final java.util.Map<Obstacle, List<BlockDisplay>> moving = new LinkedHashMap<>();
    private final Set<Block> placed = new HashSet<>();
    private final Set<Chunk> kept = new HashSet<>();
    private final java.util.Map<UUID, Boat> boats = new HashMap<>();
    private final java.util.Map<UUID, Location> riders = new HashMap<>();
    private final java.util.Map<UUID, Long> struck = new HashMap<>(), onFoot = new HashMap<>();

    MapPlay(TGTTOSPlugin plugin, TGTTOSGameManagerV2 game) { this.plugin = plugin; this.game = game; }

    MapKit kit() { return map == null ? MapKit.NONE : map.getKit(); }

    boolean hasChickens() { return !chickens.isEmpty(); }

    // ── A map begins and ends ─────────────────────────────────────────────────

    /** The map comes alive while everybody is still standing at the start; the kits come at {@link #go}. */
    void prepare(Map next, int runners) {
        clear();
        map = next;
        tick = 0;
        double high = map.getFinishPos1().getY();
        for (Location l : map.getStartSpawns()) high = Math.max(high, l.getY());
        for (Location l : map.getCheckpoints()) high = Math.max(high, l.getY());
        top = (int) high + 6;
        if (plugin.getConfig().getBoolean("game.finish-chickens", true)) spawnChickens(Math.clamp(runners / 2, 4, 14));
        for (Obstacle o : map.getObstacles()) draw(o);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    void go() { for (Player p : Bukkit.getOnlinePlayers()) if (game.racing(p)) equip(p); }

    void clear() {
        if (task != null) { task.cancel(); task = null; }
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getVehicle() != null && spawned.contains(p.getVehicle())) p.leaveVehicle();
        spawned.forEach(Entity::remove);
        for (Block b : placed) b.setType(Material.AIR, false);
        for (Chunk c : kept) c.removePluginChunkTicket(plugin);
        spawned.clear(); chickens.clear(); moving.clear(); placed.clear(); kept.clear(); boats.clear(); riders.clear(); struck.clear(); onFoot.clear();
        map = null;
    }

    /** What is spawned must not disappear when nobody is near it yet. */
    private Location keep(Location l) {
        Chunk c = l.getChunk();
        if (kept.add(c)) c.addPluginChunkTicket(plugin);
        return l;
    }

    private void spawnChickens(int count) {
        Location a = map.getFinishPos1(), b = map.getFinishPos2();
        World w = a.getWorld();
        int x1 = Math.min(a.getBlockX(), b.getBlockX()), x2 = Math.max(a.getBlockX(), b.getBlockX());
        int z1 = Math.min(a.getBlockZ(), b.getBlockZ()), z2 = Math.max(a.getBlockZ(), b.getBlockZ());
        int y1 = Math.min(a.getBlockY(), b.getBlockY()), y2 = Math.max(a.getBlockY(), b.getBlockY());
        List<Location> spots = new ArrayList<>();
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++)
            for (int y = y2; y >= y1 - 3; y--) {
                Block feet = w.getBlockAt(x, y, z);
                if (feet.getRelative(0, -1, 0).isPassable() || !feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) continue;
                spots.add(new Location(w, x + 0.5, y, z + 0.5));
                break;
            }
        Collections.shuffle(spots);
        List<Location> taken = new ArrayList<>();
        for (double apart = 3; apart >= 0 && taken.size() < count; apart -= 1)
            for (Location l : spots) {
                if (taken.size() >= count) break;
                double min = apart;
                if (!taken.contains(l) && taken.stream().noneMatch(t -> t.distance(l) < min)) taken.add(l);
            }
        for (Location l : taken) {
            l.setYaw((float) (Math.random() * 360));
            Chicken c = w.spawn(keep(l), Chicken.class, e -> {
                e.setAdult();
                e.setAI(false);
                e.setInvulnerable(true);
                e.setPersistent(false);
                e.setRemoveWhenFarAway(false);
                e.setCollidable(false);
                e.setGlowing(true);
                var scale = e.getAttribute(Attribute.SCALE);
                if (scale != null) scale.setBaseValue(1.7);
            });
            chickens.add(c);
            spawned.add(c);
        }
        if (taken.isEmpty()) plugin.getLogger().warning("Map " + map.getId() + ": there is no floor in the finish box, so no chickens; running into the box finishes.");
    }

    // ── Hammers, beams and rings ──────────────────────────────────────────────

    private BlockDisplay part(Location at, Material m) {
        BlockDisplay d = at.getWorld().spawn(keep(at), BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(2f);
            e.setInterpolationDuration(STEP);
        });
        spawned.add(d);
        return d;
    }

    private void draw(Obstacle o) {
        Location at = new Location(map.getWorld(), o.x(), o.y(), o.z());
        List<BlockDisplay> parts = new ArrayList<>();
        switch (o.kind()) {
            case SWING -> { for (Material m : new Material[]{Material.POLISHED_BLACKSTONE, Material.RED_CONCRETE, Material.GOLD_BLOCK}) parts.add(part(at, m)); }
            case SPIN -> { for (Material m : new Material[]{Material.WHITE_CONCRETE, Material.RED_CONCRETE, Material.RED_CONCRETE, Material.GOLD_BLOCK}) parts.add(part(at, m)); }
            case RING -> {
                int n = 16;
                double[] s = o.side();
                for (int i = 0; i < n; i++) {
                    double a = 2 * Math.PI * i / n, r = o.length();
                    BlockDisplay d = part(at, i % 2 == 0 ? Material.GOLD_BLOCK : Material.SEA_LANTERN);
                    float len = (float) (2 * Math.PI * r / n) + 0.1f;
                    d.setTransformationMatrix(new Matrix4f().translate((float) (s[0] * Math.cos(a) * r), (float) (Math.sin(a) * r), (float) (s[1] * Math.cos(a) * r))
                            .rotateY((float) -Math.toRadians(o.yaw())).rotateZ((float) (a + Math.PI / 2)).translate(-len / 2, -0.2f, -0.2f).scale(len, 0.4f, 0.4f));
                    d.setGlowing(true);
                }
                return;
            }
        }
        moving.put(o, parts);
        move(o, parts);
    }

    private void move(Obstacle o, List<BlockDisplay> parts) {
        float a = (float) o.angle(tick), l = (float) o.length();
        List<Matrix4f> m = new ArrayList<>();
        if (o.kind() == Obstacle.Kind.SWING) {
            double[] s = o.side();
            float h = (float) Obstacle.HEAD;
            Matrix4f arm = new Matrix4f().rotate(a, (float) -s[1], 0, (float) s[0]).rotateY((float) -Math.toRadians(o.yaw()));
            m.add(new Matrix4f(arm).translate(-0.2f, -l, -0.2f).scale(0.4f, l, 0.4f));
            m.add(new Matrix4f(arm).translate(-h, -l - h, -h).scale(2 * h));
            m.add(new Matrix4f(arm).translate(-h - 0.08f, -l - 0.3f, -h - 0.08f).scale(2 * h + 0.16f, 0.6f, 2 * h + 0.16f));
        } else {
            float b = (float) Obstacle.BEAM;
            Matrix4f beam = new Matrix4f().rotateY(-a);
            m.add(new Matrix4f(beam).translate(-l, -b, -b).scale(2 * l, 2 * b, 2 * b));
            for (int side = -1; side <= 1; side += 2)
                m.add(new Matrix4f(beam).translate(side * l * 0.7f - l * 0.12f, -b - 0.03f, -b - 0.03f).scale(l * 0.24f, 2 * b + 0.06f, 2 * b + 0.06f));
            m.add(new Matrix4f(beam).translate(-0.6f, -0.6f, -0.6f).scale(1.2f));
        }
        for (int i = 0; i < parts.size(); i++) {
            parts.get(i).setInterpolationDelay(0);
            parts.get(i).setTransformationMatrix(m.get(i));
        }
    }

    private void tick() {
        if (map == null || nl.kmc.game.api.BaseGameManager.tournamentPaused()) return;
        tick++;
        if (tick % STEP == 0) moving.forEach(this::move);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!game.racing(p) || p.getWorld() != map.getWorld()) continue;
            strike(p);
            if (kit() == MapKit.BOAT) ride(p);
            if (kit() == MapKit.WIND && tick % 5 == 0) refill(p);
        }
        if (tick % 10 == 0) for (Entity c : chickens) {
            c.setRotation(c.getLocation().getYaw() + 20, 0);
            if (Math.random() < 0.06) c.getWorld().playSound(c.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 1.4f, 0.8f);
        }
    }

    private void strike(Player p) {
        if (moving.isEmpty() || tick - struck.getOrDefault(p.getUniqueId(), -100L) < 12) return;
        Location l = p.getLocation();
        for (Obstacle o : moving.keySet()) {
            double[] way = o.hit(tick, l.getX(), l.getY(), l.getZ());
            if (way == null) continue;
            struck.put(p.getUniqueId(), tick);
            p.setVelocity(new Vector(way[0], 0, way[1]).multiply(plugin.getConfig().getDouble("game.hammer-strength", 1.3)).setY(0.45));
            l.getWorld().playSound(l, Sound.BLOCK_ANVIL_LAND, 0.7f, 1.3f);
            l.getWorld().spawnParticle(Particle.CRIT, l.add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.4);
            return;
        }
    }

    /** A step of a runner: gliding through a ring gives a push. */
    void moved(Player p, Location from, Location to) {
        if (map == null || !p.isGliding() || tick - struck.getOrDefault(p.getUniqueId(), -100L) < 15) return;
        double[] a = {from.getX(), from.getY(), from.getZ()}, b = {to.getX(), to.getY(), to.getZ()};
        for (Obstacle o : map.getObstacles()) {
            if (!o.through(a, b)) continue;
            struck.put(p.getUniqueId(), tick);
            p.setVelocity(to.getDirection().multiply(plugin.getConfig().getDouble("game.ring-boost", 1.7)));
            p.playSound(to, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.4f);
            to.getWorld().spawnParticle(Particle.FIREWORK, to, 25, 0.4, 0.4, 0.4, 0.1);
            return;
        }
    }

    // ── Kits ──────────────────────────────────────────────────────────────────

    private ItemStack named(Player p, Material m, int amount) {
        ItemStack i = new ItemStack(m, amount);
        i.editMeta(meta -> {
            meta.displayName(Component.text(nl.kmc.core.api.KMCApiProvider.get().tr(p.getUniqueId(), "tgttos.item." + kit().id)));
            meta.setUnbreakable(true);
        });
        return i;
    }

    private void equip(Player p) {
        var inv = p.getInventory();
        inv.clear();
        inv.setHeldItemSlot(0);
        switch (kit()) {
            case BRIDGE -> {
                p.setGameMode(GameMode.SURVIVAL);                         // in adventure mode nobody can place a block
                inv.setItem(0, named(p, wool(p), 64));
                inv.setItem(1, named(p, Material.SHEARS, 1));
            }
            case WIND -> refill(p);
            case ELYTRA -> inv.setChestplate(named(p, Material.ELYTRA, 1));
            case PUSH -> inv.setItem(0, named(p, Material.STICK, 1));
            case BOAT -> board(p);
            case NONE -> { }
        }
    }

    private void refill(Player p) {
        ItemStack now = p.getInventory().getItem(0);
        if (now == null || now.getType() != Material.WIND_CHARGE || now.getAmount() < 8) p.getInventory().setItem(0, named(p, Material.WIND_CHARGE, 16));
    }

    private Material wool(Player p) {
        var team = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
        if (team == null || team.getColor() == null) return Material.WHITE_WOOL;
        return switch (team.getColor().name()) {
            case "RED", "DARK_RED" -> Material.RED_WOOL;
            case "BLUE", "DARK_BLUE" -> Material.BLUE_WOOL;
            case "GREEN" -> Material.LIME_WOOL;
            case "DARK_GREEN" -> Material.GREEN_WOOL;
            case "YELLOW" -> Material.YELLOW_WOOL;
            case "GOLD" -> Material.ORANGE_WOOL;
            case "AQUA" -> Material.LIGHT_BLUE_WOOL;
            case "DARK_AQUA" -> Material.CYAN_WOOL;
            case "LIGHT_PURPLE" -> Material.PINK_WOOL;
            case "DARK_PURPLE" -> Material.PURPLE_WOOL;
            case "GRAY" -> Material.LIGHT_GRAY_WOOL;
            case "DARK_GRAY" -> Material.GRAY_WOOL;
            case "BLACK" -> Material.BLACK_WOOL;
            default -> Material.WHITE_WOOL;
        };
    }

    private void board(Player p) {
        Boat old = boats.remove(p.getUniqueId());
        if (old != null) { spawned.remove(old); old.remove(); }
        Boat b = p.getWorld().spawn(p.getLocation(), org.bukkit.entity.boat.OakBoat.class, e -> { e.setPersistent(false); e.setInvulnerable(true); });
        boats.put(p.getUniqueId(), b);
        spawned.add(b);
        b.addPassenger(p);
        onFoot.remove(p.getUniqueId());
    }

    /** Somebody in a boat does not send steps of his own, so his boat is followed. Two seconds without a boat and he gets a new one. */
    private void ride(Player p) {
        UUID id = p.getUniqueId();
        Location now = p.getLocation();
        if (p.isInsideVehicle()) {
            onFoot.remove(id);
            Location before = riders.put(id, now);
            if (before != null && before.distanceSquared(now) > 1e-6) game.onMoved(p, before, now);
        } else {
            riders.remove(id);
            if (tick - onFoot.computeIfAbsent(id, k -> tick) >= 40) board(p);
        }
    }

    /** Out of the boat before the teleport: a passenger can not be moved. */
    void beforeRespawn(Player p) {
        riders.remove(p.getUniqueId());
        if (p.isInsideVehicle()) p.leaveVehicle();
        p.setGliding(false);
        p.setVelocity(new Vector());
    }

    void afterRespawn(Player p) {
        p.setFallDistance(0);
        if (kit() == MapKit.BOAT && game.racing(p)) Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (kit() == MapKit.BOAT && game.racing(p) && !p.isInsideVehicle()) board(p);
        }, 2L);
    }

    void finished(Player p) {
        beforeRespawn(p);
        Boat b = boats.remove(p.getUniqueId());
        if (b != null) { spawned.remove(b); b.remove(); }
        p.getInventory().clear();
    }

    // ── What the players do ───────────────────────────────────────────────────

    private boolean chicken(Player p, Entity e) {
        if (!chickens.contains(e)) return false;
        if (!game.racing(p)) return true;
        Location l = e.getLocation().add(0, 0.8, 0);
        l.getWorld().spawnParticle(Particle.ITEM, l, 30, 0.3, 0.3, 0.3, 0.15, new ItemStack(Material.FEATHER));
        l.getWorld().spawnParticle(Particle.FIREWORK, l, 30, 0.2, 0.4, 0.2, 0.15);
        l.getWorld().playSound(l, Sound.ENTITY_CHICKEN_HURT, 1.5f, 0.8f);
        game.onCrossedFinish(p, 1);
        return true;
    }

    @EventHandler public void onAttack(PrePlayerAttackEntityEvent e) { if (chicken(e.getPlayer(), e.getAttacked())) e.setCancelled(true); }

    @EventHandler public void onClickEntity(PlayerInteractEntityEvent e) { if (chicken(e.getPlayer(), e.getRightClicked())) e.setCancelled(true); }

    @EventHandler public void onHurt(EntityDamageEvent e) { if (chickens.contains(e.getEntity())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (map == null || !game.getRunnersMap().containsKey(p.getUniqueId())) return;
        Block b = e.getBlock();
        if (kit() != MapKit.BRIDGE || !game.racing(p) || b.getY() > top || !e.getBlockReplacedState().getType().isAir()) { e.setCancelled(true); return; }
        placed.add(b);
        ItemStack full = e.getItemInHand().clone();
        full.setAmount(64);
        var hand = e.getHand();
        Bukkit.getScheduler().runTask(plugin, () -> { if (kit() == MapKit.BRIDGE && game.racing(p)) p.getInventory().setItem(hand, full); });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (map == null || !game.getRunnersMap().containsKey(e.getPlayer().getUniqueId())) return;
        e.setDropItems(false);
        if (!game.racing(e.getPlayer()) || !placed.remove(e.getBlock())) e.setCancelled(true);
    }

    /** Nobody takes off his wings or moves his kit about. */
    @EventHandler(ignoreCancelled = true)
    public void onInventory(InventoryClickEvent e) {
        if (map != null && kit() != MapKit.NONE && e.getWhoClicked() instanceof Player p && game.racing(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onThrow(PlayerLaunchProjectileEvent e) {
        if (map != null && kit() == MapKit.WIND && game.racing(e.getPlayer())) e.setShouldConsume(false);
    }
}
