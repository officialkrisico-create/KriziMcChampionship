package nl.kmc.blockball;

import nl.kmc.blockball.BallPhysics.Box;
import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.BiConsumer;

/** The match in small cars: look to steer, forwards is gas, jump is boost. */
final class Cars {

    /** The middle and the size of every part, seen from the floor under the car; it drives towards +z. */
    private static final double[][] SHAPE = {
            {0, 0.42, 0, 1.25, 0.42, 2.1}, {0, 0.72, 0.72, 1.1, 0.2, 0.6}, {0, 0.95, 0.28, 1.05, 0.45, 0.07}, {0, 0.98, -0.95, 1.35, 0.08, 0.35}, {0, 0.34, 1.07, 1.3, 0.16, 0.12},
            {-0.66, 0.28, 0.66, 0.22, 0.56, 0.56}, {0.66, 0.28, 0.66, 0.22, 0.56, 0.56}, {-0.66, 0.28, -0.66, 0.22, 0.56, 0.56}, {0.66, 0.28, -0.66, 0.22, 0.56, 0.56}};
    private static final double SEAT = 0.55;

    static final class Car {
        final Player driver;
        final CarPhysics body = new CarPhysics();
        ItemDisplay seat;
        final List<BlockDisplay> parts = new ArrayList<>();
        int age, hitAt = -100;
        Car(Player p) { driver = p; }
    }

    private final World w;
    private final Box field;
    private final List<Box> blockers;
    private final double floor;
    private final Map<UUID, Car> cars = new LinkedHashMap<>();

    Cars(World w, Box field, List<Box> blockers) { this.w = w; this.field = field; this.blockers = blockers; floor = field.minY(); }

    Collection<Car> all() { return cars.values(); }
    boolean has(UUID id) { return cars.containsKey(id); }

    void mount(Player p, Material paint, Location at) {
        remove(p.getUniqueId());
        Car c = new Car(p);
        c.body.place(at.getX(), at.getZ(), Math.toRadians(at.getYaw()));
        c.seat = w.spawn(new Location(w, c.body.x, floor + SEAT, c.body.z), ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Boxes.TAG); d.setTeleportDuration(3); });
        Material[] look = {paint, paint, Material.LIGHT_BLUE_STAINED_GLASS, Material.BLACK_CONCRETE, Material.SEA_LANTERN, Material.BLACK_CONCRETE, Material.BLACK_CONCRETE, Material.BLACK_CONCRETE, Material.BLACK_CONCRETE};
        for (Material m : look) { BlockDisplay d = Boxes.block(c.seat.getLocation(), m); c.parts.add(d); c.seat.addPassenger(d); }
        c.seat.addPassenger(p);
        cars.put(p.getUniqueId(), c);
        pose(c, 0);
    }

    /** Back to the place where he started, after a goal. */
    void home(UUID id, Location at) {
        Car c = cars.get(id);
        if (c == null) return;
        c.body.place(at.getX(), at.getZ(), Math.toRadians(at.getYaw()));
        c.driver.setRotation(at.getYaw(), 5);
    }

    void remove(UUID id) {
        Car c = cars.remove(id);
        if (c == null) return;
        c.seat.eject();
        c.seat.remove();
        c.parts.forEach(BlockDisplay::remove);
    }

    void clear() { for (UUID id : List.copyOf(cars.keySet())) remove(id); }

    /** @param drive they may drive, @param hit who touches the ball, and what that does (see {@link CarPhysics#hit}) */
    void tick(double dt, boolean drive, BallPhysics ball, BiConsumer<Player, double[]> hit) {
        for (Car c : List.copyOf(cars.values())) {
            Player p = c.driver;
            if (!p.isOnline() || nl.kmc.core.Ghosts.isOut(p) || p.getWorld() != w) { remove(p.getUniqueId()); continue; }
            c.age += 2;
            if (!c.seat.getPassengers().contains(p) && c.age % 4 == 0) c.seat.addPassenger(p);                  // you cannot get out
            var key = p.getCurrentInput();
            if (drive) c.body.step(Math.toRadians(p.getLocation().getYaw()), key.isForward() ? 1 : key.isBackward() ? -1 : 0, key.isJump(), dt, field, blockers);
            p.setExp((float) Math.max(0, Math.min(1, c.body.fuel)));
        }
        List<Car> l = List.copyOf(cars.values());
        for (int i = 0; i < l.size(); i++) for (int k = i + 1; k < l.size(); k++)
            if (CarPhysics.apart(l.get(i).body, l.get(k).body, field, blockers) > 9) { w.playSound(l.get(i).seat.getLocation(), Sound.ENTITY_IRON_GOLEM_HURT, 0.6f, 1.4f); w.spawnParticle(Particle.CRIT, l.get(i).seat.getLocation().add(0, 0.5, 0), 8, 0.4, 0.3, 0.4, 0.2); }
        for (Car c : l) {
            c.seat.teleport(new Location(w, c.body.x, floor + SEAT, c.body.z));
            pose(c, 2);
            double back = c.body.yaw, x = c.body.x + Math.sin(back) * 1.2, z = c.body.z - Math.cos(back) * 1.2;
            if (c.body.boosting) { w.spawnParticle(Particle.FLAME, x, floor + 0.45, z, 4, 0.12, 0.08, 0.12, 0.02); if (c.age % 6 == 0) w.playSound(c.seat.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.3f, 1.7f); }
            if (c.age % 10 == 0) w.playSound(c.seat.getLocation(), Sound.ENTITY_MINECART_RIDING, 0.12f, (float) (0.7 + Math.abs(c.body.speed) / 14));
            if (!drive || ball.frozen() || c.age - c.hitAt < 6) continue;
            double[] h = c.body.hit(ball.x, ball.y - floor, ball.z, ball.cfg.radius);
            if (h != null) { c.hitAt = c.age; hit.accept(c.driver, h); }
        }
    }

    private void pose(Car c, int ticks) {
        Quaternionf q = new Quaternionf().rotateY((float) -c.body.yaw);
        for (int i = 0; i < SHAPE.length; i++) {
            double[] s = SHAPE[i];
            Vector3f p = q.transform(new Vector3f((float) s[0], (float) (s[1] - SEAT), (float) s[2]));
            Boxes.put(c.parts.get(i), p.x, p.y, p.z, q, s[3], s[4], s[5], ticks);
        }
    }
}
