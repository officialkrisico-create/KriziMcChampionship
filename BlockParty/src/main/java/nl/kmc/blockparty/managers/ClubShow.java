package nl.kmc.blockparty.managers;

import nl.kmc.blockparty.BlockPartyPlugin;
import nl.kmc.blockparty.models.Colors;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.fx.Sheet;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Everything that moves in the club: the DJ, the glitter ball, the walls of sound, the floor that rolls out, breaks off, turns or hangs
 * upside down, the lasers and the champagne. It is there from the start of a game to its end, and hangs still during a pause.
 */
public final class ClubShow {

    private final BlockPartyPlugin plugin;
    private final ArenaManager arena;
    private final FloorGenerator floor;
    private final BooleanSupplier paused;
    private final Supplier<List<Player>> alive;
    private final Random rnd = new Random();
    private final World world;
    private final double hx, hz;                                      // half the size of the floor
    final Location middle;                                            // on top of the floor
    final Effects fx;
    private final Dj dj;
    private final MirrorBall ball;
    private final List<BlockDisplay> sound = new ArrayList<>();
    private final List<double[]> soundAt = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>(), fresh = new ArrayList<>();
    private final Map<UUID, Integer> hit = new HashMap<>();
    private BukkitTask task;
    private int now;
    private boolean floorThere = true;

    /** Something that runs for a while; every two ticks, from age 0. */
    private abstract static class Step {
        final List<BlockDisplay> parts = new ArrayList<>();
        int age = -2;
        boolean stop;
        abstract boolean run();
        void end() { }
    }

    ClubShow(BlockPartyPlugin plugin, ArenaManager arena, FloorGenerator floor, Supplier<List<Player>> alive, BooleanSupplier paused) {
        this.plugin = plugin; this.arena = arena; this.floor = floor; this.alive = alive; this.paused = paused;
        world = arena.getWorld();
        hx = (arena.maxX() - arena.minX() + 1) / 2.0; hz = (arena.maxZ() - arena.minZ() + 1) / 2.0;
        middle = new Location(world, arena.minX() + hx, arena.floorY() + 1, arena.minZ() + hz);
        fx = new Effects(plugin, paused);
        var c = plugin.getConfig();
        String s = "block-party.show.";
        int side = switch (c.getString(s + "dj.side", "north").toLowerCase(Locale.ROOT)) { case "south" -> 2; case "east" -> 3; case "west" -> 1; default -> 0; };
        double away = c.getDouble(s + "dj.distance", 13), yaw = side * Math.PI / 2;        // 0 = he stands north and looks south
        Location stand = middle.clone().add(-Math.sin(yaw) * (hx + away), c.getDouble(s + "dj.height", 6), -Math.cos(yaw) * (hz + away));
        dj = c.getBoolean(s + "dj.enabled", true) ? new Dj(stand, yaw, c.getDouble(s + "dj.size", 10)) : null;
        ball = c.getBoolean(s + "ball.enabled", true) ? new MirrorBall(middle, c.getDouble(s + "ball.height", 16)) : null;
        if (c.getBoolean(s + "sound-walls.enabled", true)) soundWalls(c.getDouble(s + "sound-walls.distance", 6.5));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2, 2);
    }

    private void soundWalls(double away) {
        int n = 11;
        for (int side = 0; side < 4; side++) for (int i = 0; i < n; i++) {
            double k = (i - (n - 1) / 2.0) / n * 2, x = side == 0 ? k * hx : side == 1 ? hx + away : side == 2 ? -k * hx : -hx - away, z = side == 0 ? -hz - away : side == 1 ? k * hz : side == 2 ? hz + away : -k * hz;
            soundAt.add(new double[]{x, z, side % 2, i + side * n});
            sound.add(Boxes.block(middle, i % 2 == 0 ? Material.MAGENTA_CONCRETE : Material.LIGHT_BLUE_CONCRETE));
        }
    }

    private void tick() {
        if (paused.getAsBoolean()) return;
        now += 2;
        if (dj != null) dj.tick();
        if (ball != null) ballTick();
        if (now % 6 == 0) for (int i = 0; i < sound.size(); i++) {
            double[] a = soundAt.get(i);
            double beat = Math.pow(Math.abs(Math.cos(now * Math.PI / 20)), 2), wave = 0.5 + 0.5 * Math.sin(a[3] * 0.8 + now * 0.11) * Math.cos(a[3] * 0.33 - now * 0.07), high = 0.7 + 4.6 * wave * (0.45 + 0.55 * beat);
            double wide = 2 * (a[2] == 0 ? hx : hz) / 11 * 0.7;
            Boxes.put(sound.get(i), a[0], high / 2 - 0.5, a[1], new Quaternionf(), a[2] == 0 ? wide : 0.5, high, a[2] == 0 ? 0.5 : wide, 6);
        }
        steps.addAll(fresh);
        fresh.clear();
        for (Iterator<Step> it = steps.iterator(); it.hasNext(); ) {
            Step s = it.next();
            s.age += 2;
            boolean more = false;
            try { more = !s.stop && s.run(); } catch (RuntimeException e) { plugin.getLogger().warning("[BlockParty] show stopped: " + e); }
            if (more) continue;
            it.remove();
            s.parts.forEach(BlockDisplay::remove);
            s.end();
            if (task == null) return;                                         // the game ended in what came after
        }
    }

    // ── A round ───────────────────────────────────────────────────────────────

    /** The new floor rolls out like a carpet from one of the four sides; {@code done} runs when it lies there. */
    void carpet(Runnable done) {
        boolean alongX = rnd.nextBoolean(), back = rnd.nextBoolean();
        int lines = (int) Math.round(2 * (alongX ? hx : hz)), n = 13, perStep = Math.max(1, (int) Math.ceil(lines / 14.0));
        double across = alongX ? hz : hx, seg = 2 * across / n;
        floorThere = true;
        if (ball != null) ball.hang();
        world.playSound(middle, Sound.ITEM_BUNDLE_DROP_CONTENTS, 3f, 0.6f);
        Step s = new Step() {
            int line;
            @Override boolean run() {
                for (int k = 0; k < perStep && line < lines; k++, line++) floor.line(alongX, back ? lines - 1 - line : line);
                double done = line / (double) lines, r = 1.7 * Math.sqrt(1 - done) + 0.35, at = (done * 2 - 1) * (alongX ? hx : hz) * (back ? -1 : 1);
                float spin = (float) (age * 0.5 * (back ? -1 : 1));
                int row = Math.min(lines - 1, line);
                if (back) row = lines - 1 - row;
                for (int i = 0; i < n; i++) {
                    double side = -across + (i + 0.5) * seg;
                    Material m = alongX ? floor.at(arena.minX() + row, (int) Math.floor(middle.getZ() + side)) : floor.at((int) Math.floor(middle.getX() + side), arena.minZ() + row);
                    for (int k = 0; k < 2; k++) {
                        BlockDisplay d = parts.get(2 * i + k);
                        if (m != null) d.setBlock(m.createBlockData());
                        Quaternionf q = alongX ? new Quaternionf().rotateZ(-spin + k * 0.785f) : new Quaternionf().rotateX(spin + k * 0.785f);
                        Boxes.put(d, alongX ? at : side, r * 0.8, alongX ? side : at, q, alongX ? r * 1.5 : seg, r * 1.5, alongX ? seg : r * 1.5, 2);
                    }
                }
                if (age % 6 == 0) world.playSound(middle, Sound.BLOCK_WOOL_PLACE, 2f, 0.7f + age * 0.02f);
                return line < lines;
            }
            @Override void end() { done.run(); }
        };
        for (int i = 0; i < 2 * n; i++) s.parts.add(Boxes.block(middle, Material.WHITE_CONCRETE));
        fresh.add(s);
    }

    /** The colour of the round: smoke and light all around, the walls take it over, and the DJ holds it up and points at it. */
    void reveal(Material m, boolean point) {
        Color c = m.createBlockData().getMapColor();
        for (int i = 0; i < sound.size(); i++) sound.get(i).setBlock((i % 3 == 2 ? Material.WHITE_CONCRETE : m).createBlockData());
        FxMath.Slab patch = !point ? null : floor.slabs(x -> x == m).stream().max(Comparator.comparingInt(FxMath.Slab::area)).orElse(null);
        Location at = patch == null ? null : new Location(world, arena.minX() + patch.x() + patch.w() / 2.0, middle.getY(), arena.minZ() + patch.z() + patch.d() / 2.0);
        if (dj != null) dj.show(m, at);
        if (plugin.getConfig().getBoolean("block-party.show.smoke", true)) {
            world.playSound(middle, Sound.BLOCK_FIRE_EXTINGUISH, 3f, 0.6f);
            world.playSound(middle, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 2f, 0.5f);
            fresh.add(new Step() {
                @Override boolean run() {
                    for (int i = 0; i < 12; i++) {
                        double k = i % 3 - 1, x = i < 3 ? k * hx * 0.7 : i < 6 ? hx + 1 : i < 9 ? k * hx * 0.7 : -hx - 1, z = i < 3 ? -hz - 1 : i < 6 ? k * hz * 0.7 : i < 9 ? hz + 1 : k * hz * 0.7;
                        for (int h = 0; h < 4; h++) world.spawnParticle(Particle.DUST, middle.clone().add(x, Math.min(8, age * 0.6) * (h + 1) / 4, z), 3, 0.25 + h * 0.12, 0.6, 0.25 + h * 0.12, 0, new Particle.DustOptions(c, 4f), true);
                    }
                    return age < 14;
                }
            });
            Material glass = Material.matchMaterial(m.name().replace("_CONCRETE", "_STAINED_GLASS"));
            for (int i = 0; i < 4; i++) fx.beam(middle.clone().add((i % 2 * 2 - 1) * (hx + 2), -1, (i / 2 * 2 - 1) * (hz + 2)), 20, 1.1, 26, m, glass == null ? m : glass);
        }
        if (at != null && dj != null) {
            fresh.add(new Step() {                                            // the line from his finger to the floor
                @Override boolean run() {
                    Location from = dj.finger();
                    if (from == null) return false;
                    Vector d = at.toVector().subtract(from.toVector());
                    for (int i = 1; i <= 24; i++) world.spawnParticle(Particle.DUST, from.clone().add(d.clone().multiply(i / 24.0)), 1, 0, 0, 0, 0, new Particle.DustOptions(c, 1.4f), true);
                    return age < 24;
                }
            });
        }
    }

    /** The floor goes: every colour that does not survive breaks off in pieces and falls into the city. */
    void drop(Set<Material> keep) {
        fx.collapse(new Location(world, arena.minX(), arena.floorY(), arena.minZ()), floor.slabs(m -> !keep.contains(m)), Colors.ALL::get, 1);
        floorThere = false;
        world.playSound(middle, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
        world.playSound(middle, Sound.BLOCK_DEEPSLATE_BREAK, 3f, 0.5f);
        steps.forEach(s -> s.stop = true);
        fresh.forEach(s -> s.stop = true);
        if (dj != null) dj.rest();
    }

    /** Whether the floor is turning right now: nothing on it can be changed. */
    boolean turning;

    /** The floor turns a quarter under everybody's feet. */
    void quarter() {
        Sheet sheet = turner = new Sheet(middle.clone().add(0, -1, 0), floor.slabs(m -> true), Colors.ALL::get, 2 * hx, 2 * hz, 1);
        turning = true;
        world.playSound(middle, Sound.BLOCK_PISTON_EXTEND, 3f, 0.5f);
        fresh.add(new Step() {
            @Override boolean run() {
                if (age == 0) { sheet.show(0, 0, 0); return true; }
                if (age == 2) floor.cover(Material.BARRIER);
                double t = Math.min(1, (age - 2) / 34.0), k = t * t * (3 - 2 * t);
                sheet.show(k * Math.PI / 2, 0, 2);
                if (age % 6 == 0) world.playSound(middle, Sound.BLOCK_GRINDSTONE_USE, 1.5f, 0.6f);
                return age < 38;
            }
            @Override void end() {
                sheet.remove();
                turning = false;
                if (age < 38) { floor.paint(); return; }                      // cut short: it never turned
                floor.quarter();
                floor.paint();
                world.playSound(middle, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.6f);
            }
        });
    }

    private Sheet ceiling, turner;

    /** The colours are only to be seen in the floor that hangs upside down above everybody's head. */
    void ceiling(double up) {
        ceiling = new Sheet(middle, floor.slabs(m -> true), Colors.ALL::get, 2 * hx, 2 * hz, 0.4);
        ceiling.show(0, up + 14, 0);
        Sheet s = ceiling;
        fx.later(3, () -> { if (s == ceiling) s.show(0, up, 14); });
        floor.cover(Material.BLACK_CONCRETE);
        world.playSound(middle, Sound.BLOCK_PISTON_CONTRACT, 3f, 0.5f);
    }

    /** What hangs above comes down into the floor again. */
    void ceilingDown() {
        if (ceiling == null) return;
        ceiling.remove();
        ceiling = null;
        floor.paint();
    }

    // ── What gets in your way ─────────────────────────────────────────────────

    void breakBall() {
        if (ball == null) return;
        ball.breakLoose();
        world.playSound(ball.at(), Sound.BLOCK_CHAIN_BREAK, 3f, 0.5f);
    }

    private void ballTick() {
        if (now % 8 == 0 && ball.state == MirrorBall.State.HANGS && !alive.get().isEmpty()) {        // specks of light that wander over the floor
            for (int i = 0; i < 6; i++) { double a = now * 0.02 + i * 1.05, d = (0.25 + 0.7 * ((i * 37 % 10) / 10.0)) * hx; world.spawnParticle(Particle.END_ROD, middle.clone().add(Math.cos(a) * d, 0.15, Math.sin(a) * d), 1, 0, 0, 0, 0); }
        }
        boolean blow = ball.tick(floorThere);
        if (blow) {
            Location at = middle.clone().add(ball.x, 0, ball.z);
            world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.6f);
            world.playSound(at, Sound.BLOCK_GLASS_BREAK, 3f, 0.6f);
            fx.shockwave(at, 9, 18, Material.WHITE_CONCRETE);
            fx.crack(at, 5, 60, Material.SEA_LANTERN);
            fx.chunks(at, List.of(Material.WHITE_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS), 14, 1.4, 0.4);
            aim();
        }
        if (ball.state != MirrorBall.State.ROLLS) return;
        if (Math.abs(ball.x + ball.vx * 2) > hx - 1 || Math.abs(ball.z + ball.vz * 2) > hz - 1) { aim(); world.playSound(ball.at(), Sound.BLOCK_GLASS_HIT, 2f, 0.6f); }
        if (now % 6 == 0) world.playSound(ball.at(), Sound.ENTITY_IRON_GOLEM_STEP, 2f, 0.6f);
        for (Player p : alive.get()) {
            double dx = p.getX() - middle.getX() - ball.x, dz = p.getZ() - middle.getZ() - ball.z, d = Math.hypot(dx, dz), up = p.getY() - middle.getY();
            if (d > MirrorBall.RADIUS + 0.3 || up > MirrorBall.RADIUS * 2) continue;
            if (d < 0.1) { dx = ball.vx; dz = ball.vz; d = Math.max(0.01, Math.hypot(dx, dz)); }
            knock(p, dx / d * 0.7 + ball.vx, 0.45, dz / d * 0.7 + ball.vz);
        }
    }

    /** Towards a random player, or straight on through the middle. */
    private void aim() {
        List<Player> l = alive.get();
        Player p = l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
        double dx = p == null ? -ball.x : p.getX() - middle.getX() - ball.x, dz = p == null ? -ball.z : p.getZ() - middle.getZ() - ball.z;
        if (Math.abs(ball.x) > hx - 3 && dx * ball.x > 0 || Math.abs(ball.z) > hz - 3 && dz * ball.z > 0 || Math.hypot(dx, dz) < 1) { dx = -ball.x + rnd.nextDouble() - 0.5; dz = -ball.z + rnd.nextDouble() - 0.5; }
        ball.roll(dx, dz, plugin.getConfig().getDouble("block-party.show.ball.speed", 0.42));
    }

    /** A push, at most once in three quarters of a second. */
    private void knock(Player p, double x, double y, double z) {
        if (now - hit.getOrDefault(p.getUniqueId(), -100) < 15) return;
        hit.put(p.getUniqueId(), now);
        p.setVelocity(new Vector(x, y, z));
        world.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
        fx.sparks(p.getLocation().add(0, 1, 0), 10);
    }

    /** Two beams low over the floor that turn like the hands of a clock: jump, or you are thrown off your feet. */
    void lasers() {
        double far = Math.hypot(hx, hz), speed = plugin.getConfig().getDouble("block-party.show.laser-speed", 0.04) * (rnd.nextBoolean() ? 1 : -1), from = rnd.nextDouble() * Math.PI;
        Step s = new Step() {
            final Map<UUID, Double> side = new HashMap<>();
            double angle = from;
            @Override boolean run() {
                boolean on = age >= 24;
                if (on) angle += speed * 2;
                for (int i = 0; i < 2; i++) {
                    Quaternionf q = new Quaternionf().rotateY((float) (-angle - i * Math.PI / 2));
                    double w = on ? 0.16 : 0.03 + 0.03 * (age / 4 % 2);
                    Boxes.put(parts.get(2 * i), 0, 0.45, 0, q, far * 2, w, w, 2);
                    Boxes.put(parts.get(2 * i + 1), 0, 0.45, 0, q, far * 2, w * 2.6, w * 2.6, 2);
                    if (!on) continue;
                    double c = Math.cos(angle + i * Math.PI / 2), n = Math.sin(angle + i * Math.PI / 2);
                    for (Player p : alive.get()) {
                        double x = p.getX() - middle.getX(), z = p.getZ() - middle.getZ(), off = x * n - z * c;
                        UUID key = i == 0 ? p.getUniqueId() : new UUID(p.getUniqueId().getMostSignificantBits(), ~p.getUniqueId().getLeastSignificantBits());
                        Double was = side.put(key, off);
                        if (was == null || was * off > 0 || Math.abs(was - off) > 6 || p.getY() - middle.getY() > 0.55) continue;
                        double d = Math.max(0.5, Math.hypot(x, z)), t = Math.signum(speed);
                        knock(p, -z / d * t * 0.55, 0.42, x / d * t * 0.55);
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 1, false, false));
                    }
                }
                if (age == 24) world.playSound(middle, Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.8f);
                if (on && age % 10 == 0) world.playSound(middle, Sound.BLOCK_BEACON_AMBIENT, 2f, 2f);
                return true;
            }
        };
        for (int i = 0; i < 2; i++) { s.parts.add(Boxes.block(middle, Material.WHITE_CONCRETE)); s.parts.add(Boxes.block(middle, Material.RED_STAINED_GLASS)); }
        fresh.add(s);
    }

    /** A bottle of four metres shakes beside the floor and shoots its cork over it, time after time from another side. */
    void champagne() {
        int side = rnd.nextInt(4);
        double x = side == 1 ? hx + 4 : side == 3 ? -hx - 4 : (rnd.nextDouble() - 0.5) * hx, z = side == 0 ? -hz - 4 : side == 2 ? hz + 4 : (rnd.nextDouble() - 0.5) * hz;
        Material[] of = {Material.GREEN_CONCRETE, Material.GREEN_CONCRETE, Material.WHITE_CONCRETE, Material.GREEN_CONCRETE, Material.GOLD_BLOCK, Material.STRIPPED_OAK_WOOD};
        Step s = new Step() {
            Vector3f dir;
            @Override boolean run() {
                if (dir == null) {
                    List<Player> l = alive.get();
                    double tx = 0, tz = 0;
                    if (!l.isEmpty()) { Player p = l.get(rnd.nextInt(l.size())); tx = p.getX() - middle.getX(); tz = p.getZ() - middle.getZ(); }
                    dir = new Vector3f((float) (tx - x), 0, (float) (tz - z)).normalize();
                    world.playSound(middle, Sound.ITEM_BOTTLE_FILL, 3f, 0.6f);
                }
                boolean shot = age >= 26;
                double t = (age - 26) * 1.7, wobble = shot ? 0 : Math.sin(age * 1.9) * 0.05 * (age / 12.0), grow = Math.min(1, (age + 2) / 8.0) * (age > 66 ? Math.max(0.01, (76 - age) / 10.0) : 1);
                Quaternionf q = new Quaternionf().rotationTo(new Vector3f(1, 0, 0), dir).rotateZ((float) wobble).rotateY((float) wobble);
                double[][] box = {{-1.6, 3.4, 1.7}, {-1.6, 3.4, 1.7}, {-1.7, 1.5, 1.8}, {1, 2, 0.75}, {1.6, 0.9, 0.9}, {2.3, 0.9, 0.7}};
                for (int i = 0; i < 6; i++) {
                    double along = box[i][0] + (i == 5 && shot ? t : 0);
                    Vector3f p = q.transform(new Vector3f((float) (along * grow), 0, 0));
                    Quaternionf r = new Quaternionf(q).rotateX(i == 1 ? 0.785f : i == 5 && shot ? age * 0.4f : 0);
                    Boxes.put(parts.get(i), x + p.x, 1 + p.y, z + p.z, r, box[i][1] * grow, box[i][2] * grow, box[i][2] * grow, 2);
                }
                Location mouth = middle.clone().add(x + dir.x * 3, 1, z + dir.z * 3);
                if (!shot) {
                    if (age % 4 == 0) for (int i = 1; i < 26; i++) world.spawnParticle(Particle.DUST, mouth.clone().add(dir.x * i * 1.8, -0.8, dir.z * i * 1.8), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.ORANGE, 1.6f), true);
                    return true;
                }
                if (age == 26) { world.playSound(mouth, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 3f, 1.6f); world.playSound(mouth, Sound.ENTITY_CHICKEN_EGG, 3f, 0.5f); fx.shockwave(mouth, 3, 10, Material.WHITE_CONCRETE); }
                if (age < 60) world.spawnParticle(Particle.CLOUD, mouth, 0, dir.x + (rnd.nextDouble() - 0.5) * 0.3, 0.15, dir.z + (rnd.nextDouble() - 0.5) * 0.3, 0.9, null, true);
                double cx = x + dir.x * (2.3 + t), cz = z + dir.z * (2.3 + t);
                world.spawnParticle(Particle.POOF, middle.clone().add(cx, 1, cz), 2, 0.1, 0.1, 0.1, 0.01, null, true);
                for (Player p : alive.get()) {
                    double dx = p.getX() - middle.getX() - x, dz = p.getZ() - middle.getZ() - z, on = dx * dir.x + dz * dir.z, off = Math.abs(dx * dir.z - dz * dir.x);
                    if (off < 1 && on > t - 2.4 && on < t + 3.4 && p.getY() - middle.getY() < 1.4) knock(p, dir.x * 1.5, 0.4, dir.z * 1.5);
                }
                if (age == 50) champagne();
                return age < 74;
            }
        };
        for (Material m : of) s.parts.add(Boxes.block(middle, m));
        fresh.add(s);
    }

    // ── Everything else ───────────────────────────────────────────────────────

    void demonstrate(Dj.Move m, int ticks) { if (dj != null) dj.demonstrate(m, ticks); }

    /** A paint roller of a metre wide that runs ahead of a player; {@code strip} is called for every spot he passes. */
    void roller(Player p, Material m, int ticks, java.util.function.BiConsumer<Integer, Integer> strip) {
        Step s = new Step() {
            Location was = p.getLocation();
            @Override boolean run() {
                if (!p.isOnline() || !alive.get().contains(p)) return false;
                Location l = p.getLocation();
                double yaw = Math.toRadians(l.getYaw()), fx = -Math.sin(yaw), fz = Math.cos(yaw), far = was.distance(l);
                if (l.getY() - middle.getY() < 1.6 && far < 5) for (double k = 0; k <= 1.001; k += Math.min(1, 0.45 / Math.max(0.45, far))) {
                    double x = was.getX() + (l.getX() - was.getX()) * k, z = was.getZ() + (l.getZ() - was.getZ()) * k;
                    for (int i = 0; i < 9; i++) strip.accept((int) Math.floor(x + (i % 3 - 1) * 0.6), (int) Math.floor(z + (i / 3 - 1) * 0.6));
                }
                was = l;
                double x = l.getX() - middle.getX() + fx * 1.1, y = l.getY() - middle.getY(), z = l.getZ() - middle.getZ() + fz * 1.1;
                Quaternionf turn = new Quaternionf().rotateY((float) -yaw);
                for (int i = 0; i < 2; i++) Boxes.put(parts.get(i), x, y + 0.3, z, new Quaternionf(turn).rotateX(age * 0.3f + i * 0.785f), 1.6, 0.5, 0.5, 2);
                Boxes.put(parts.get(2), x - fx * 0.35, y + 0.65, z - fz * 0.35, new Quaternionf(turn).rotateX(0.9f), 0.12, 0.12, 1, 2);
                if (age % 6 == 0) world.playSound(l, Sound.ITEM_BRUSH_BRUSHING_GENERIC, 1f, 1.2f);
                return age < ticks;
            }
        };
        for (Material x : new Material[]{m, m, Material.IRON_BLOCK}) s.parts.add(Boxes.block(middle, x));
        fresh.add(s);
    }

    /** Gold and light for who is left. */
    void honour(Player p) {
        fx.beam(p.getLocation(), 24, 1.6, 36, Material.YELLOW_CONCRETE, Material.YELLOW_STAINED_GLASS);
        fx.shockwave(p.getLocation(), 6, 20, Material.GOLD_BLOCK);
        world.spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 2, 0), 80, 0.6, 1, 0.6, 0.2);
    }

    void clear() {
        if (task != null) { task.cancel(); task = null; }
        steps.addAll(fresh);
        fresh.clear();
        for (Step s : steps) s.parts.forEach(BlockDisplay::remove);
        steps.clear();
        if (turner != null) turner.remove();
        turning = false;
        if (ceiling != null) { ceiling.remove(); ceiling = null; }
        fx.clear();
        if (dj != null) dj.remove();
        if (ball != null) ball.remove();
        sound.forEach(BlockDisplay::remove);
        sound.clear();
    }
}
