package nl.kmc.blockball;

import nl.kmc.blockball.BallPhysics.Box;

import java.util.List;

/** A small car on the field: it turns to where the driver looks, and it hits the ball harder the faster it goes. Seconds and blocks. */
public final class CarPhysics {

    public static final double RADIUS = 1.0, TOP = 11, BOOST_TOP = 18;

    public double x, z, yaw, speed;
    /** What is left in the tank for a boost, 0 to 1. */
    public double fuel = 1;
    public boolean boosting;

    public void place(double x, double z, double yaw) { this.x = x; this.z = z; this.yaw = yaw; speed = 0; fuel = 1; boosting = false; }

    public double vx() { return -Math.sin(yaw) * speed; }
    public double vz() { return Math.cos(yaw) * speed; }

    /** @param want the way he looks (radians), @param gas -1, 0 or 1 */
    public void step(double want, int gas, boolean boost, double dt, Box field, List<Box> blockers) {
        boosting = boost && fuel > 0 && gas >= 0;
        fuel = boosting ? Math.max(0, fuel - dt / 1.4) : Math.min(1, fuel + dt / 6);
        double grip = Math.min(1, 0.3 + Math.abs(speed) / 6), most = 4.2 * dt * grip, d = Math.IEEEremainder(want - yaw, Math.PI * 2);
        yaw += Math.max(-most, Math.min(most, d));
        double top = boosting ? BOOST_TOP : gas > 0 ? TOP : gas < 0 ? -5 : 0, rate = (boosting ? 30 : gas == 0 ? 9 : 17) * dt;
        if (speed < top) speed = Math.min(top, speed + rate); else speed = Math.max(top, speed - Math.min(rate, 14 * dt));
        x += vx() * dt;
        z += vz() * dt;
        double ox = x, oz = z;
        inside(field, blockers);
        double off = Math.hypot(x - ox, z - oz);
        if (off > 1e-6) speed *= Math.max(0.4, 1 - off * 1.2);          // a wall takes speed, but you slide along it
    }

    private void inside(Box f, List<Box> blockers) {
        x = Math.max(f.minX() + RADIUS, Math.min(f.maxX() - RADIUS, x));
        z = Math.max(f.minZ() + RADIUS, Math.min(f.maxZ() - RADIUS, z));
        for (Box b : blockers) {
            double left = x + RADIUS - b.minX(), right = b.maxX() - x + RADIUS, front = z + RADIUS - b.minZ(), back = b.maxZ() - z + RADIUS;
            if (left <= 0 || right <= 0 || front <= 0 || back <= 0) continue;
            double min = Math.min(Math.min(left, right), Math.min(front, back));
            if (min == left) x -= left; else if (min == right) x += right; else if (min == front) z -= front; else z += back;
        }
        x = Math.max(f.minX() + RADIUS, Math.min(f.maxX() - RADIUS, x));
        z = Math.max(f.minZ() + RADIUS, Math.min(f.maxZ() - RADIUS, z));
    }

    /** Two cars never stand in each other. @return how hard they met, or 0 */
    public static double apart(CarPhysics a, CarPhysics b, Box field, List<Box> blockers) {
        double dx = b.x - a.x, dz = b.z - a.z, d = Math.hypot(dx, dz), need = RADIUS * 1.9;
        if (d >= need) return 0;
        if (d < 1e-6) { dx = 1; dz = 0; d = 1; }
        double push = (need - Math.hypot(b.x - a.x, b.z - a.z)) / 2, hard = Math.hypot(a.vx() - b.vx(), a.vz() - b.vz());
        a.x -= dx / d * push; a.z -= dz / d * push; b.x += dx / d * push; b.z += dz / d * push;
        a.inside(field, blockers); b.inside(field, blockers);
        a.speed *= 0.9; b.speed *= 0.9;
        return hard;
    }

    /** What the car does with a ball (its middle {@code high} above the floor): direction x, direction z, power, lift; or null when it does not touch it. */
    public double[] hit(double bx, double high, double bz, double radius) {
        double dx = bx - x, dz = bz - z, d = Math.hypot(dx, dz);
        if (d > RADIUS + radius + 0.25 || high > 1.7 + radius) return null;
        if (d < 1e-6) { dx = -Math.sin(yaw); dz = Math.cos(yaw); d = 1; }
        dx /= d; dz /= d;
        double to = dx * vx() + dz * vz();                                 // how fast he drives at the ball
        if (to <= 0.5) return new double[]{dx, dz, 3, 0.6};
        double gx = dx + 0.9 * -Math.sin(yaw) * Math.signum(speed), gz = dz + 0.9 * Math.cos(yaw) * Math.signum(speed);
        return new double[]{gx, gz, 5 + to * 1.25, 1.2 + to * 0.3};
    }
}
