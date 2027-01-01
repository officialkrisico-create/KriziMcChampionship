package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.*;

/** The big things that hit you: arms, a hammer, a rolling ball and meteors. They only throw you; falling is what ends it. */
abstract class Danger {

    /** What the game does when somebody is hit: a push of this strength along (x, z), and up. */
    interface Hit { void on(Player p, double x, double z, double strength, double up); }

    protected final Stage s;
    protected final Random rnd;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final Map<UUID, Integer> last = new HashMap<>();
    protected int t;
    protected RuleEngine.Game game;

    Danger(Stage s, Random rnd) { this.s = s; this.rnd = rnd; }

    static Danger of(Rule r, Stage s, Random rnd) {
        return switch (r) { case ARMS -> new Arms(s, rnd); case HAMMER -> new Hammer(s, rnd); case BALL -> new Ball(s, rnd); case METEORS -> new Meteors(s, rnd); case FLIPPERS -> new Toys.Flippers(s, rnd); case CANNONS -> new Toys.Cannons(s, rnd); case BOWLING -> new Toys.Bowling(s, rnd); default -> null; };
    }

    /** One tick; {@code players} are the ones still in the game. */
    final void tick(List<Player> players, Hit hit) { t++; move(players, (p, x, z, st, up) -> {
        if (t - last.getOrDefault(p.getUniqueId(), -100) < 12) return;
        last.put(p.getUniqueId(), t);
        hit.on(p, x, z, st, up);
    }); }

    protected abstract void move(List<Player> players, Hit hit);
    /** Is it dangerous at this point of the edge now? The lamps there go red. */
    boolean threatens(double x, double z) { return false; }
    void clear() { parts.forEach(BlockDisplay::remove); parts.clear(); }

    protected BlockDisplay part(Material m) { BlockDisplay d = s.box(m); parts.add(d); hide(d); return d; }
    protected static void hide(BlockDisplay d) { Stage.put(d, 0, -40, 0, new Quaternionf(), 0.001, 0.001, 0.001, 0); }
    protected double x(Player p) { return p.getLocation().getX() - s.cx; }
    protected double z(Player p) { return p.getLocation().getZ() - s.cz; }
    protected double height(Player p) { return p.getLocation().getY() - s.floorY - 1; }

    /** Away from a point; from exactly the middle it goes anywhere. */
    protected void away(Player p, double x, double z, double strength, double up, Hit hit) {
        double dx = x(p) - x, dz = z(p) - z, d = Math.hypot(dx, dz);
        if (d < 0.05) { double a = rnd.nextDouble() * Math.PI * 2; dx = Math.cos(a); dz = Math.sin(a); d = 1; }
        hit.on(p, dx / d, dz / d, strength, up);
    }

    protected double[] target(List<Player> players, double chance) {
        double r = s.disc.reach() - 1.5;
        if (!players.isEmpty() && rnd.nextDouble() < chance) {
            Player p = players.get(rnd.nextInt(players.size()));
            double x = x(p), z = z(p), d = Math.hypot(x, z);
            if (d < r) return new double[]{x, z};
        }
        double a = rnd.nextDouble() * Math.PI * 2, m = Math.sqrt(rnd.nextDouble()) * r;
        return new double[]{Math.cos(a) * m, Math.sin(a) * m};
    }

    /** Two arms that sweep low over the floor, against the way it turns: jump. */
    static final class Arms extends Danger {
        private final BlockDisplay bar = part(Material.RED_CONCRETE), bar2 = part(Material.WHITE_CONCRETE);
        private double a, w;
        Arms(Stage s, Random rnd) { super(s, rnd); a = rnd.nextDouble() * Math.PI; }
        @Override boolean threatens(double x, double z) { return Math.abs(Math.cos(a) * z - Math.sin(a) * x) < 3.5; }
        @Override protected void move(List<Player> players, Hit hit) {
            double way = s.disc.speed[1] >= 0 ? -1 : 1;
            w = way * Math.min(0.03, t * 0.0005);
            a += w;
            if (t % 2 == 0) {
                double len = 2 * s.disc.reach() + 2, rise = Math.min(1, t / 20.0);
                Quaternionf q = new Quaternionf().rotateY((float) -(a + 2 * w));
                Stage.put(bar, 0, 0.35 * rise - 0.6 * (1 - rise), 0, q, len, 0.5, 0.5, 2);
                Stage.put(bar2, 0, 0.35 * rise - 0.6 * (1 - rise), 0, new Quaternionf(q), len * 0.6, 0.54, 0.54, 2);
            }
            if (t < 20) return;
            for (Player p : players) {
                double x = x(p), z = z(p), r = Math.hypot(x, z), h = height(p);
                if (h > 0.6 || h < -1 || r < 0.5) continue;
                double side = Math.cos(a) * z - Math.sin(a) * x;                 // how far beside the bar
                if (Math.abs(side) < 0.55 + Math.abs(w) * r) { double k = Math.signum(x * Math.cos(a) + z * Math.sin(a)) * way; hit.on(p, -Math.sin(a) * k, Math.cos(a) * k, 0.45 + 0.03 * r, 0.42); }
            }
        }
    }

    /** A giant hammer; its shadow turns with the floor. */
    static final class Hammer extends Danger {
        private static final int EVERY = 58, WARN = 34;
        private final BlockDisplay shadow = part(Material.BLACK_CONCRETE), head = part(Material.IRON_BLOCK), handle = part(Material.STRIPPED_OAK_LOG);
        private double angle, r;
        Hammer(Stage s, Random rnd) { super(s, rnd); }
        @Override boolean threatens(double x, double z) { return (t - 1) % EVERY < WARN && Math.hypot(x - Math.cos(angle) * r, z - Math.sin(angle) * r) < Math.max(6, s.disc.reach() - r + 3); }
        @Override protected void move(List<Player> players, Hit hit) {
            int k = (t - 1) % EVERY;
            if (k == 0) { double[] g = target(players, 0.75); angle = Math.atan2(g[1], g[0]); r = Math.hypot(g[0], g[1]); s.world.playSound(s.at(g[0], 2, g[1]), Sound.BLOCK_PISTON_EXTEND, 2f, 0.5f); }
            double w = s.disc.speed[2];
            if (k < WARN) angle += w;
            double x = Math.cos(angle) * r, z = Math.sin(angle) * r;
            if (t % 2 == 0) {
                double f = (k + 2) / (double) WARN, y = f < 1 ? 13 - 11.5 * Math.pow(f, 7) : 1.5 + Math.max(0, (k - WARN - 8) * 0.8);
                double a = angle + (k < WARN ? 2 * w : 0), px = Math.cos(a) * r, pz = Math.sin(a) * r;
                Quaternionf q = new Quaternionf().rotateY((float) -a);
                if (k < WARN) Stage.put(shadow, px, 0.06, pz, q, 6 * Math.min(1, f), 0.06, 6 * Math.min(1, f), 2); else hide(shadow);
                Stage.put(head, px, y, pz, q, 4, 3, 5.5, 2);
                Stage.put(handle, px + Math.cos(a) * 6, y + 0.2, pz + Math.sin(a) * 6, new Quaternionf(q), 9, 0.9, 0.9, 2);
            }
            if (k != WARN) return;
            s.world.playSound(s.at(x, 0, z), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.7f);
            s.world.playSound(s.at(x, 0, z), Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f);
            s.world.spawnParticle(Particle.BLOCK, s.at(x, 0.3, z), 120, 2.5, 0.2, 2.5, Material.IRON_BLOCK.createBlockData());
            for (Player p : players) if (Math.hypot(x(p) - x, z(p) - z) < 4 && height(p) < 3) away(p, x, z, 1.0, 0.55, hit);
        }
    }

    /** A ball as big as a house rolls straight across; the line shows where. */
    static final class Ball extends Danger {
        private static final int WARN = 30;
        private static final double SPEED = 0.42;
        private final BlockDisplay line = part(Material.RED_STAINED_GLASS);
        private final BlockDisplay[] ball = {part(Material.MAGMA_BLOCK), part(Material.BLACKSTONE), part(Material.MAGMA_BLOCK)};
        private double a, side;
        private int since;
        Ball(Stage s, Random rnd) { super(s, rnd); }
        @Override boolean threatens(double x, double z) { return Math.abs(-Math.sin(a) * x + Math.cos(a) * z - side) < 2.6; }
        @Override protected void move(List<Player> players, Hit hit) {
            double far = s.disc.radius + 7;
            if (since == 0) { a = rnd.nextDouble() * Math.PI * 2; side = (rnd.nextDouble() - 0.5) * s.disc.reach(); s.world.playSound(s.at(0, 2, 0), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.6f); }
            since++;
            double go = -far + Math.max(0, since - WARN) * SPEED, ca = Math.cos(a), sa = Math.sin(a), x = ca * go - sa * side, z = sa * go + ca * side;
            if (t % 2 == 0) {
                Stage.put(line, -sa * side, 0.07, ca * side, new Quaternionf().rotateY((float) -a), 2 * s.disc.reach(), 0.05, since < WARN ? 3.6 * Math.min(1, since / 12.0) : 3.6, 2);
                double ahead = since < WARN ? 0 : 2 * SPEED, roll = (go + ahead) / 1.9;
                for (int i = 0; i < 3; i++) Stage.put(ball[i], x + ca * ahead, 1.9, z + sa * ahead, new Quaternionf().rotateY((float) -a).rotateZ((float) (-roll + i * Math.PI / 6)).rotateX((float) (i * Math.PI / 6)), 2.9, 2.9, 2.9, since <= 2 ? 0 : 2);
            }
            if (since > WARN && since % 8 == 0) s.world.playSound(s.at(x, 1, z), Sound.BLOCK_BASALT_STEP, 2f, 0.5f);
            if (since > WARN) for (Player p : players) if (Math.hypot(x(p) - x, z(p) - z) < 2.4 && height(p) < 3.9) {
                double k = Math.signum(-sa * x(p) + ca * z(p) - side);                 // off to the side you are on, and along
                hit.on(p, ca * 0.8 - sa * k * 0.6, sa * 0.8 + ca * k * 0.6, 0.95, 0.45);
            }
            if (go > far) since = 0;
        }
    }

    /** Fireballs from the sky; a dark spot that grows is where one lands. */
    static final class Meteors extends Danger {
        private static final int FLIGHT = 40, EVERY = 14;
        private static final class One { BlockDisplay rock, spot; double x, z; int at = -1; }
        private final List<One> all = new ArrayList<>();
        Meteors(Stage s, Random rnd) { super(s, rnd); for (int i = 0; i < 4; i++) { One o = new One(); o.rock = part(Material.MAGMA_BLOCK); o.spot = part(Material.BLACK_CONCRETE); all.add(o); } }
        @Override boolean threatens(double x, double z) { for (One o : all) if (o.at >= 0 && Math.hypot(x - o.x, z - o.z) < 6) return true; return false; }
        @Override protected void move(List<Player> players, Hit hit) {
            if (t % EVERY == 1) for (One o : all) if (o.at < 0) { double[] g = target(players, 0.4); o.x = g[0]; o.z = g[1]; o.at = 0; s.world.playSound(s.at(o.x, 6, o.z), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.5f); break; }
            for (One o : all) {
                if (o.at < 0) continue;
                o.at++;
                if (o.at >= FLIGHT) {
                    o.at = -1;
                    hide(o.rock); hide(o.spot);
                    s.world.spawnParticle(Particle.EXPLOSION, s.at(o.x, 0.5, o.z), 3, 0.8, 0.2, 0.8, 0);
                    s.world.spawnParticle(Particle.LAVA, s.at(o.x, 0.4, o.z), 14, 1, 0.2, 1, 0);
                    s.world.playSound(s.at(o.x, 0, o.z), Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 1.2f);
                    for (Player p : players) if (Math.hypot(x(p) - o.x, z(p) - o.z) < 2.9 && height(p) < 2.5) away(p, o.x, o.z, 0.85, 0.5, hit);
                } else if (t % 2 == 0) {
                    double f = Math.min(1, (o.at + 2) / (double) FLIGHT), up = (1 - f) * 26;
                    Stage.put(o.rock, o.x + up * 0.45, up + 0.8, o.z + up * 0.2, new Quaternionf().rotateXYZ(o.at * 0.2f, o.at * 0.13f, 0), 1.9, 1.9, 1.9, o.at <= 2 ? 0 : 2);
                    Stage.put(o.spot, o.x, 0.08, o.z, new Quaternionf().rotateY(0.785f), 0.6 + 3.4 * f, 0.05, 0.6 + 3.4 * f, o.at <= 2 ? 0 : 2);
                    s.world.spawnParticle(Particle.FLAME, s.at(o.x + up * 0.45, up + 1.6, o.z + up * 0.2), 4, 0.4, 0.4, 0.4, 0.02);
                }
            }
        }
    }
}
