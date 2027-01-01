package nl.kmc.formula.boat;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything about who sees whom during a race, in one place.
 *
 * <p>The client of a driver lets its boat bump into every boat and player it knows about, and the server cannot
 * switch that off. So a racer never gets the real boats and players of others, but a stand-in car of display
 * entities, which are never solid. Everybody who is not racing sees the real thing. What a player should see is
 * worked out again on every {@link #update}, so rejoining, a new boat or finishing needs no bookkeeping.
 */
public final class RaceView {

    /** One racer as this class needs it. */
    public record Entry(UUID id, String name, Color team, Material paint, Boat boat) { }

    private record Car(BlockDisplay root, List<Entity> parts, float[] yaw) {
        Iterable<Entity> all() { List<Entity> l = new ArrayList<>(); l.add(root); l.addAll(parts); return l; }
        boolean valid() { return root.isValid() && parts.stream().allMatch(Entity::isValid); }
    }

    /** The car hangs this much lower than the boat so that the driver, who stands on it, seems to sit. */
    private static final double DROP = 0.55;

    private final Plugin plugin;
    private final Map<UUID, Car> cars = new HashMap<>();

    public RaceView(Plugin plugin) { this.plugin = plugin; }

    /** Every tick: the cars follow their boats. */
    public void follow(Collection<Entry> racers, Material hull) {
        for (Entry e : racers) {
            if (e.boat() == null) { remove(e.id()); continue; }
            Location at = e.boat().getLocation().subtract(0, DROP, 0);
            at.setPitch(0f);
            Car car = cars.get(e.id());
            if (car != null && (!car.valid() || car.root().getWorld() != at.getWorld())) { remove(e.id()); car = null; }
            if (car == null) { cars.put(e.id(), build(e, at, hull)); continue; }
            boolean turned = Math.abs(car.yaw()[0] - at.getYaw()) > 1.5f;
            if (!turned) at.setYaw(car.yaw()[0]);
            if (turned || car.root().getLocation().distanceSquared(at) > 1.0e-4)
                car.root().teleport(at, PlayerTeleportEvent.TeleportCause.PLUGIN);
            if (turned) {
                car.yaw()[0] = at.getYaw();
                for (Entity part : car.parts()) if (!(part instanceof TextDisplay)) part.setRotation(at.getYaw(), 0f);
            }
        }
        cars.keySet().stream().filter(id -> racers.stream().noneMatch(e -> e.id().equals(id))).toList().forEach(this::remove);
    }

    /**
     * Gives every online player what he should see now.
     *
     * @param racers  everybody who still races
     * @param solo    qualifying: racers see no other cars at all
     * @param limited only cars within {@code radius} blocks
     */
    public void update(Collection<Entry> racers, boolean solo, boolean limited, double radius) {
        Map<UUID, Entry> racing = new HashMap<>();
        racers.forEach(e -> racing.put(e.id(), e));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            boolean drives = racing.containsKey(viewer.getUniqueId());
            for (Player other : Bukkit.getOnlinePlayers()) if (other != viewer) show(viewer, other, !drives);
            for (Entry e : racers) {
                boolean own = e.id().equals(viewer.getUniqueId());
                if (e.boat() != null) show(viewer, e.boat(), own || !drives);
                Car car = cars.get(e.id());
                if (car == null) continue;
                Location l = car.root().getLocation(), v = viewer.getLocation();
                boolean sees = drives && !own && l.getWorld() == v.getWorld()
                        && RaceRules.seesCar(solo, limited, l.distanceSquared(v), radius);
                for (Entity part : car.all()) show(viewer, part, sees);
            }
        }
    }

    /** The race is over: the cars go and everybody sees everybody again. */
    public void clear() {
        List.copyOf(cars.keySet()).forEach(this::remove);
        for (Player a : Bukkit.getOnlinePlayers())
            for (Player b : Bukkit.getOnlinePlayers()) if (a != b) a.showEntity(plugin, b);
    }

    public int cars() { return cars.size(); }

    private void show(Player viewer, Entity e, boolean visible) {
        if (visible) viewer.showEntity(plugin, e);       // both do nothing when it is already so
        else viewer.hideEntity(plugin, e);
    }

    private void remove(UUID id) {
        Car car = cars.remove(id);
        if (car != null) car.all().forEach(Entity::remove);
    }

    // ── Building a car ────────────────────────────────────────────────────────

    private Car build(Entry e, Location at, Material hull) {
        BlockData wood = hull.createBlockData();
        float y = (float) DROP;
        BlockDisplay root = panel(at, wood, -0.55f, y + 0.03f, -0.85f, 1.1f, 0.12f, 1.7f);
        List<Entity> parts = new ArrayList<>();
        parts.add(panel(at, wood, -0.67f, y + 0.08f, -0.9f, 0.12f, 0.42f, 1.8f));
        parts.add(panel(at, wood, 0.55f, y + 0.08f, -0.9f, 0.12f, 0.42f, 1.8f));
        parts.add(panel(at, wood, -0.55f, y + 0.08f, 0.8f, 1.1f, 0.42f, 0.12f));
        parts.add(panel(at, wood, -0.55f, y + 0.08f, -0.92f, 1.1f, 0.42f, 0.12f));
        BlockDisplay glow = panel(at, e.paint().createBlockData(), -0.95f, y - 0.03f, -1.3f, 1.9f, 0.03f, 2.6f);      // light in the colour of the team under the car
        glow.setBrightness(new Display.Brightness(15, 15));
        parts.add(glow);
        parts.add(at.getWorld().spawn(at, ArmorStand.class, s -> {
            common(s);
            s.setMarker(true);
            s.setArms(true);
            s.setBasePlate(false);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setLeftLegPose(new EulerAngle(-1.45, -0.2, 0));
            s.setRightLegPose(new EulerAngle(-1.45, 0.2, 0));
            s.setLeftArmPose(new EulerAngle(-0.9, 0, 0));
            s.setRightArmPose(new EulerAngle(-0.9, 0, 0));
            var eq = s.getEquipment();
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(SkullMeta.class, m -> m.setOwningPlayer(Bukkit.getOfflinePlayer(e.id())));
            eq.setHelmet(head);
            eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, e.team()));
            eq.setLeggings(dyed(Material.LEATHER_LEGGINGS, e.team()));
        }));
        parts.add(at.getWorld().spawn(at, TextDisplay.class, t -> {
            common(t);
            t.text(Component.text(e.name(), net.kyori.adventure.text.format.TextColor.color(e.team().asRGB())));
            t.setBillboard(Display.Billboard.CENTER);
            t.setTransformation(at(0, y + 2.0f, 0, 0.8f, 0.8f, 0.8f));
        }));
        for (Entity part : parts) root.addPassenger(part);
        return new Car(root, parts, new float[]{at.getYaw()});
    }

    private BlockDisplay panel(Location at, BlockData block, float x, float y, float z, float w, float h, float l) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            common(d);
            d.setBlock(block);
            d.setTeleportDuration(2);
            d.setTransformation(at(x, y, z, w, h, l));
        });
    }

    private static Transformation at(float x, float y, float z, float w, float h, float l) {
        return new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(w, h, l), new Quaternionf());
    }

    private static void common(Entity e) {
        e.setPersistent(false);
        e.setVisibleByDefault(false);
    }

    private static ItemStack dyed(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        it.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(c));
        return it;
    }
}
