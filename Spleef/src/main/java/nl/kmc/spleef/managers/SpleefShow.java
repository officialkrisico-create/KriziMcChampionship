package nl.kmc.spleef.managers;

import net.kyori.adventure.text.Component;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.fx.Impulse;
import nl.kmc.spleef.SpleefPlugin;
import nl.kmc.spleef.models.Arena;
import nl.kmc.spleef.models.PlayerState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** What moves in a round of Spleef: a floor that turns, icicles that fall, the ice drill, the flamethrower and the skates. */
public final class SpleefShow {

    private static final int STEP = 2;
    private static final int MOST_SLABS = 300;

    private final SpleefPlugin plugin;
    private final SpleefGameManagerV2 game;
    private final Arena arena;
    private final World w;
    private final Effects fx;
    private final Random rnd = new Random();
    private final BukkitTask task;
    private int now, nextTurn, nextIcicles, wave;

    SpleefShow(SpleefPlugin plugin, SpleefGameManagerV2 game, Arena arena) {
        this.plugin = plugin;
        this.game = game;
        this.arena = arena;
        w = arena.getWorld();
        fx = new Effects(plugin, game::isPaused);
        Impulse.works(plugin.getLogger());
        nextTurn = plugin.getConfig().getInt("turning.first-seconds", 35) * 20;
        nextIcicles = plugin.getConfig().getInt("icicles.first-seconds", 25) * 20;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            try { tick(); } catch (RuntimeException e) { plugin.getLogger().log(java.util.logging.Level.SEVERE, "show", e); clear(); }
        }, 1, 1);
    }

    public void clear() {
        task.cancel();
        if (spin != null) { spin.stop(); spin = null; }
        for (Icicle i : falling) i.parts.forEach(BlockDisplay::remove);
        falling.clear();
        for (Drill d : drills) d.parts.forEach(BlockDisplay::remove);
        drills.clear();
        for (UUID id : Set.copyOf(skating.keySet())) offSkates(id);
        fx.clear();
    }

    private List<Player> alive() {
        List<Player> out = new ArrayList<>();
        for (PlayerState ps : game.getPlayersMap().values()) { Player p = ps.isAlive() ? Bukkit.getPlayer(ps.getUuid()) : null; if (p != null && p.getWorld() == w && !nl.kmc.core.Ghosts.isOut(p)) out.add(p); }
        return out;
    }

    private String tr(Player p, String key, Object... a) { return plugin.getKmcCore().getLanguageManager().tr(p, key, a); }

    private void tick() {
        if (!game.isRunningGame() || !game.isActivePhase() || game.isPaused()) return;
        now++;
        if (now >= nextTurn && spin == null) {
            nextTurn = now + Math.max(15, plugin.getConfig().getInt("turning.every-seconds", 40)) * 20;
            if (plugin.getConfig().getBoolean("turning.enabled", true)) turn();
        }
        if (now >= nextIcicles) {
            nextIcicles = now + Math.max(4, plugin.getConfig().getInt("icicles.every-seconds", 12)) * 20;
            if (plugin.getConfig().getBoolean("icicles.enabled", true)) icicles(Math.min(plugin.getConfig().getInt("icicles.max", 5), plugin.getConfig().getInt("icicles.start", 1) + wave++));
        }
        if (spin != null && !spin.tick()) spin = null;
        falling.removeIf(i -> !i.tick());
        drills.removeIf(d -> !d.tick());
        flames();
        skate();
    }

    // ── A floor that turns ────────────────────────────────────────────────────

    private Spin spin;

    /** The floor with the most people on it comes loose, in a second and a half. */
    public boolean turn() {
        if (spin != null) return false;
        var layers = arena.getLayers();
        int[] on = new int[layers.size()];
        for (Player p : alive()) for (int i = 0; i < on.length; i++) if (stands(p, layers.get(i))) { on[i]++; break; }
        int best = -1;
        for (int i = 0; i < on.length; i++) if (on[i] > 0 && (best < 0 || on[i] > on[best])) best = i;
        if (best < 0) return false;
        spin = new Spin(layers.get(best));
        for (Player p : alive()) {
            p.sendTitle(tr(p, "spleef.turn.title"), tr(p, "spleef.turn.sub"), 4, 40, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.5f);
        }
        return true;
    }

    private static boolean stands(Player p, Arena.Layer l) { double up = p.getLocation().getY() - l.getYLevel() - 1; return up > -0.6 && up < 2.5; }

    private final class Spin {
        final Arena.Layer l;
        final int time = Math.max(40, plugin.getConfig().getInt("turning.seconds", 6) * 20), before = 30;
        int age;
        Turn turn;
        Material[][] of;
        final List<BlockDisplay> shown = new ArrayList<>();
        final List<FxMath.Slab> slabs = new ArrayList<>();
        /** The cells that carry people now, and those outside the floor that were empty before. */
        final Set<Long> solid = new HashSet<>();

        Spin(Arena.Layer l) { this.l = l; }

        Block cell(int x, int z) { return w.getBlockAt(l.getMinX() + x, l.getYLevel(), l.getMinZ() + z); }
        static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }

        void loose() {
            int nx = l.getMaxX() - l.getMinX() + 1, nz = l.getMaxZ() - l.getMinZ() + 1;
            of = new Material[nx][nz];
            boolean[][] there = new boolean[nx][nz];
            List<Material> kinds = new ArrayList<>(List.of(Material.AIR));
            int[][] grid = new int[nx][nz];
            Material base = plugin.getFloorManager().materialForLayer(arena.getLayers().indexOf(l));
            for (int x = 0; x < nx; x++) for (int z = 0; z < nz; z++) {
                Block b = cell(x, z);
                there[x][z] = plugin.getFloorManager().isFloorBlock(b) && !b.isEmpty();
                grid[x][z] = there[x][z] ? 0 : -1;
                if (!there[x][z]) continue;
                of[x][z] = b.getType();
                plugin.getFloorManager().unregisterBlock(b);                  // nobody digs in a floor that moves
                b.setType(Material.BARRIER, false);
                solid.add(key(x, z));
            }
            turn = new Turn(there);
            Location mid = new Location(w, l.getMinX() + nx / 2.0, l.getYLevel(), l.getMinZ() + nz / 2.0);
            slabs.addAll(FxMath.merge(grid));
            slabs.sort(Comparator.comparingInt(FxMath.Slab::area).reversed());
            if (slabs.size() > MOST_SLABS) slabs.subList(MOST_SLABS, slabs.size()).clear();
            for (FxMath.Slab s : slabs) shown.add(Boxes.block(mid, base));
            // the stronger blocks shine through on top of it
            int extra = MOST_SLABS / 2;
            for (int x = 0; x < nx && extra > 0; x++) for (int z = 0; z < nz && extra > 0; z++) if (there[x][z] && of[x][z] != base) { slabs.add(new FxMath.Slab(x, z, 1, 1, 1)); shown.add(Boxes.block(mid, of[x][z])); extra--; }
            draw(0, 0);
            w.playSound(mid, Sound.BLOCK_PISTON_CONTRACT, 3f, 0.5f);
        }

        void draw(double turned, int ticks) {
            double c = Math.cos(turned), s = Math.sin(turned);
            Quaternionf q = new Quaternionf().rotateY((float) -turned);
            for (int i = 0; i < shown.size(); i++) {
                var b = slabs.get(i);
                double mx = b.x() + b.w() / 2.0 - turn.wide / 2.0, mz = b.z() + b.d() / 2.0 - turn.deep / 2.0, more = b.what() == 1 && i >= 1 ? 0.01 : 0;
                Boxes.put(shown.get(i), mx * c - mz * s, 0.5, mx * s + mz * c, q, b.w() + more, 1 + more, b.d() + more, ticks);
            }
        }

        /** The invisible floor follows, holes and all. */
        void carry(double turned) {
            int m = turn.margin();
            for (int x = -m; x < turn.wide + m; x++) for (int z = -m; z < turn.deep + m; z++) {
                boolean want = turn.covers(x, z, turned);
                long k = key(x, z);
                if (want == solid.contains(k)) continue;
                Block b = cell(x, z);
                if (want) { if (!b.isEmpty()) continue; b.setType(Material.BARRIER, false); solid.add(k); } else { b.setType(Material.AIR, false); solid.remove(k); }
            }
        }

        boolean tick() {
            age++;
            if (age < before) {
                if (age % 6 == 0) for (Player p : alive()) if (stands(p, l)) { p.playSound(p.getLocation(), Sound.BLOCK_GLASS_HIT, 1f, 0.5f + age * 0.02f); w.spawnParticle(Particle.BLOCK, p.getLocation(), 12, 1.5, 0, 1.5, 0, Material.PACKED_ICE.createBlockData()); }
                return true;
            }
            if (age == before) { loose(); return true; }
            int t = age - before;
            double a = turn.at((double) t / time), speed = a - turn.at((double) (t - 1) / time);
            if (t % STEP == 0) carry(a);
            if (t % 4 == 1) draw(turn.at((t + 3.0) / time), 4);
            double mx = l.getMinX() + turn.wide / 2.0, mz = l.getMinZ() + turn.deep / 2.0;
            for (Player p : alive()) {
                if (!stands(p, l) || !p.isOnGround()) continue;
                double x = p.getLocation().getX() - mx, z = p.getLocation().getZ() - mz;
                push(p, -z * speed, x * speed);
                if (t % 20 == 0) p.playSound(p.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.5f, 0.5f);
            }
            if (t < time) return true;
            stop();
            return false;
        }

        /** Real blocks again, a quarter further. */
        void stop() {
            if (turn == null) return;
            Set<Long> keep = new HashSet<>();
            boolean done = age - before >= time;
            for (int x = 0; x < turn.wide; x++) for (int z = 0; z < turn.deep; z++) {
                if (of[x][z] == null) continue;
                int[] e = done ? turn.end(x, z) : new int[]{x, z};
                Block b = cell(e[0], e[1]);
                b.setType(of[x][z], false);
                plugin.getFloorManager().register(b.getX(), b.getY(), b.getZ());
                keep.add(key(e[0], e[1]));
            }
            for (long k : solid) if (!keep.contains(k)) cell((int) (k >> 32), (int) k).setType(Material.AIR, false);
            solid.clear();
            shown.forEach(BlockDisplay::remove);
            shown.clear();
            if (done) for (Player p : alive()) if (stands(p, l)) p.playSound(p.getLocation(), Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
        }
    }

    /** Moves somebody who stands on something that moves, without stopping his own steps. */
    private void push(Player p, double x, double z) {
        if (p.getClientBrandName() == null) { p.teleport(p.getLocation().add(x, 0, z)); return; }       // a /kmcbot has no client
        double grip = p.getLocation().add(0, -0.3, 0).getBlock().getType().getSlipperiness() * 0.91;
        Impulse.send(p, x * (1 - grip), 0, z * (1 - grip));
    }

    // ── Icicles ───────────────────────────────────────────────────────────────

    private final List<Icicle> falling = new ArrayList<>();

    /** So many at once; half of them aim at somebody, the rest falls anywhere. */
    public int icicles(int count) {
        List<Player> people = alive();
        if (people.isEmpty()) return 0;
        Collections.shuffle(people, rnd);
        int made = 0;
        for (int i = 0; i < count; i++) {
            Block b = null;
            for (int tries = 0; tries < 12 && b == null; tries++) {
                var l = arena.getTopLayer();
                int x, z;
                if (i % 2 == 0) { Location at = people.get(i % people.size()).getLocation(); x = at.getBlockX() + rnd.nextInt(7) - 3; z = at.getBlockZ() + rnd.nextInt(7) - 3; }
                else { x = l.getMinX() + rnd.nextInt(l.getMaxX() - l.getMinX() + 1); z = l.getMinZ() + rnd.nextInt(l.getMaxZ() - l.getMinZ() + 1); }
                b = topFloor(x, z);
            }
            if (b != null) { falling.add(new Icicle(b.getLocation().add(0.5, 1, 0.5), i * 8)); made++; }
        }
        if (made > 0) for (Player p : people) { p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1f, 0.6f); p.sendActionBar(Component.text(tr(p, "spleef.icicles"))); }
        return made;
    }

    /** The highest floor block in this column. */
    private Block topFloor(int x, int z) {
        for (var l : arena.getLayers()) {
            if (x < l.getMinX() || x > l.getMaxX() || z < l.getMinZ() || z > l.getMaxZ()) continue;
            Block b = w.getBlockAt(x, l.getYLevel(), z);
            if (plugin.getFloorManager().isFloorBlock(b)) return b;
        }
        return null;
    }

    private final class Icicle {
        static final int HANG = 22, FALL = 16;
        final Location to;
        final double from = 11 + rnd.nextDouble() * 3;
        final List<BlockDisplay> parts = new ArrayList<>();
        int age;
        Icicle(Location to, int wait) { this.to = to; age = -wait; }

        boolean tick() {
            age++;
            if (age < 0) return true;
            if (age == 0) for (Material m : new Material[]{Material.BLACK_CONCRETE, Material.PACKED_ICE, Material.BLUE_ICE, Material.LIGHT_BLUE_STAINED_GLASS}) parts.add(Boxes.block(to, m));
            if (parts.isEmpty()) return false;
            if (age % STEP != 0) return true;
            int t = age - HANG;
            double k = Math.max(0, (double) (t + STEP) / FALL), high = from * FxMath.drop(k), shake = t < 0 ? Math.sin(age * 2.4) * 0.07 : 0, shade = 0.5 + 1.9 * Math.min(1, (age + STEP) / (double) (HANG + FALL));
            Boxes.put(parts.get(0), 0, 0.013, 0, new Quaternionf(), shade, 0.02, shade, STEP);
            double[][] shape = {{2.9, 1.5, 1.25}, {1.6, 1.5, 0.85}, {0.55, 1.1, 0.4}};                                  // three pieces, thinner and thinner
            for (int i = 0; i < 3; i++) Boxes.put(parts.get(i + 1), shake, high + shape[i][0], shake, new Quaternionf().rotateY(i * 0.5f), shape[i][2], shape[i][1], shape[i][2], STEP);
            if (t < 0 && age % 6 == 0) w.spawnParticle(Particle.SNOWFLAKE, to.clone().add(0, from + 2, 0), 6, 0.3, 0.4, 0.3, 0.01);
            if (t + STEP < FALL) return true;
            parts.forEach(BlockDisplay::remove);
            parts.clear();
            smash();
            return false;
        }

        void smash() {
            List<Block> cells = new ArrayList<>();
            Block mid = to.clone().add(0, -1, 0).getBlock();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (Math.abs(x) + Math.abs(z) < 2 || rnd.nextInt(3) == 0) cells.add(mid.getRelative(x, 0, z));
            game.breakCells(null, cells, true);
            fx.chunks(to, List.of(Material.PACKED_ICE, Material.BLUE_ICE, Material.LIGHT_BLUE_STAINED_GLASS), 14, 1.6, 0.4);
            fx.shockwave(to, 3.2, 12, Material.PACKED_ICE);
            w.playSound(to, Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
            w.playSound(to, Sound.ITEM_MACE_SMASH_GROUND, 1.2f, 0.8f);
            for (Player p : alive()) {
                Vector away = p.getLocation().toVector().subtract(to.toVector());
                if (Math.abs(away.getY()) > 2 || Math.hypot(away.getX(), away.getZ()) > 2.2) continue;
                away.setY(0);
                if (away.lengthSquared() < 0.01) away.setX(1);
                p.setVelocity(away.normalize().multiply(0.5).setY(0.35));
            }
        }
    }

    // ── The ice drill ─────────────────────────────────────────────────────────

    private final List<Drill> drills = new ArrayList<>();

    /** @return false when he does not stand on a floor */
    public boolean drill(Player p) {
        for (var l : arena.getLayers()) {
            double up = p.getLocation().getY() - l.getYLevel() - 1;
            if (up < -0.1 || up > 1.3) continue;
            drills.add(new Drill(p, l));
            return true;
        }
        return false;
    }

    private final class Drill {
        final UUID by;
        final Arena.Layer l;
        final double x, z, dx, dz;
        final float yaw;
        final int length = Math.max(4, plugin.getConfig().getInt("powerups.drill-length", 20));
        final Location from;
        final List<BlockDisplay> parts = new ArrayList<>();
        int age;

        Drill(Player p, Arena.Layer l) {
            by = p.getUniqueId();
            this.l = l;
            double a = Math.toRadians(p.getLocation().getYaw());
            dx = -Math.sin(a); dz = Math.cos(a);
            yaw = (float) Math.atan2(dx, dz);
            x = p.getLocation().getX() + dx * 2; z = p.getLocation().getZ() + dz * 2;          // not the block he stands on
            from = new Location(w, x, l.getYLevel() + 0.8, z);
            for (Material m : new Material[]{Material.IRON_BLOCK, Material.GOLD_BLOCK, Material.IRON_BLOCK, Material.ORANGE_CONCRETE}) parts.add(Boxes.block(from, m));
            w.playSound(from, Sound.BLOCK_GRINDSTONE_USE, 1.5f, 1.6f);
        }

        boolean tick() {
            age++;
            double far = age * 0.7;
            if (age % STEP == 0) {
                double[][] shape = {{0.1, 1.5, 0.8}, {0.9, 1.1, 0.7}, {1.6, 0.6, 0.7}, {-0.7, 1.1, 0.7}};              // along, thick, long
                for (int i = 0; i < 4; i++) {
                    Quaternionf q = new Quaternionf().rotateY(yaw).rotateZ((float) (age * 0.6 * (i < 3 ? 1 : 0) + i * 0.4));
                    Vector3f o = new Quaternionf().rotateY(yaw).transform(new Vector3f(0, 0, (float) (far + 0.7 * STEP + shape[i][0])));
                    Boxes.put(parts.get(i), o.x, 0, o.z, q, shape[i][1], shape[i][1], shape[i][2], STEP);
                }
            }
            Player p = Bukkit.getPlayer(by);
            List<Block> cells = new ArrayList<>();
            double cx = x + dx * far, cz = z + dz * far;
            for (int bx = (int) Math.floor(cx) - 1; bx <= Math.floor(cx) + 1; bx++) for (int bz = (int) Math.floor(cz) - 1; bz <= Math.floor(cz) + 1; bz++)
                if (trench(bx + 0.5 - x, bz + 0.5 - z, dx, dz, far)) cells.add(w.getBlockAt(bx, l.getYLevel(), bz));
            int gone = game.breakCells(p, cells, true);
            Location at = new Location(w, cx, l.getYLevel() + 1, cz);
            if (gone > 0) { w.spawnParticle(Particle.BLOCK, at, 14, 0.5, 0.2, 0.5, 0, Material.PACKED_ICE.createBlockData()); w.playSound(at, Sound.BLOCK_GLASS_BREAK, 0.7f, 1.2f); }
            if (age % 4 == 0) w.playSound(at, Sound.BLOCK_GRINDSTONE_USE, 0.8f, 1.8f);
            if (far < length && cx > l.getMinX() - 2 && cx < l.getMaxX() + 3 && cz > l.getMinZ() - 2 && cz < l.getMaxZ() + 3) return true;
            fx.sparks(at, 20);
            parts.forEach(BlockDisplay::remove);
            return false;
        }
    }

    /** Is a cell this far from the start part of the trench, which is now {@code far} long? It is about a block and a half wide. */
    static boolean trench(double x, double z, double dx, double dz, double far) {
        double along = x * dx + z * dz;
        return along >= -0.2 && along <= far + 0.8 && Math.abs(x * dz - z * dx) < 0.8;
    }

    // ── The flamethrower ──────────────────────────────────────────────────────

    /** Ticks of fuel that are left, and until when the button counts as held down. */
    private final Map<UUID, Integer> fuel = new HashMap<>(), burning = new HashMap<>();

    public void fuel(Player p) { fuel.merge(p.getUniqueId(), full(), Integer::sum); }
    private int full() { return Math.max(1, plugin.getConfig().getInt("powerups.flame-fuel-seconds", 4)) * 20; }

    /** @return false when it is empty */
    public boolean burn(Player p) {
        if (fuel.getOrDefault(p.getUniqueId(), 0) <= 0) return false;
        burning.put(p.getUniqueId(), now + 6);
        return true;
    }

    private void flames() {
        for (Iterator<Map.Entry<UUID, Integer>> it = burning.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            PlayerState ps = game.getPlayersMap().get(e.getKey());
            if (e.getValue() < now || p == null || ps == null || !ps.isAlive()) { it.remove(); continue; }
            int left = fuel.merge(e.getKey(), -1, Integer::sum);
            Location eye = p.getEyeLocation().add(0, -0.4, 0);
            Vector look = eye.getDirection();
            for (int i = 0; i < 5; i++) {
                Vector v = look.clone().add(new Vector(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()).multiply(0.07));
                w.spawnParticle(i == 0 ? Particle.SMOKE : Particle.FLAME, eye.clone().add(look.clone().multiply(0.6)), 0, v.getX(), v.getY(), v.getZ(), 0.42);
            }
            if (now % 4 == 0) w.playSound(eye, Sound.ITEM_FIRECHARGE_USE, 0.5f, 1.5f);
            if (now % 3 == 0) melt(p);
            if (now % 4 == 0) {
                int bars = (int) Math.ceil(left * 10.0 / full());
                p.sendActionBar(Component.text(tr(p, "spleef.fuel", "§6" + "▮".repeat(Math.max(0, Math.min(20, bars))) + "§8" + "▮".repeat(Math.max(0, 10 - bars)))));
            }
            if (left > 0) continue;
            it.remove();
            fuel.remove(e.getKey());
            for (int s = 0; s < p.getInventory().getSize(); s++) { ItemStack i = p.getInventory().getItem(s); if (i != null && i.getType() == Material.BLAZE_ROD) p.getInventory().setItem(s, null); }
            p.getInventory().setHeldItemSlot(0);
            p.playSound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 1f, 1f);
        }
    }

    /** One block of the floor in front of him turns into water drops. */
    private void melt(Player p) {
        Location l = p.getLocation();
        double a = Math.toRadians(l.getYaw()), dx = -Math.sin(a), dz = Math.cos(a);
        for (var layer : arena.getLayers()) {
            if (layer.getYLevel() > l.getY() - 0.5) continue;                       // the first floor below him
            List<Block> can = new ArrayList<>();
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
                Block b = w.getBlockAt(l.getBlockX() + x, layer.getYLevel(), l.getBlockZ() + z);
                if (inFlame(b.getX() + 0.5 - l.getX(), b.getZ() + 0.5 - l.getZ(), dx, dz) && plugin.getFloorManager().isFloorBlock(b)) can.add(b);
            }
            if (can.isEmpty()) return;
            Block b = can.get(rnd.nextInt(can.size()));
            game.breakCells(p, List.of(b), true);
            Location at = b.getLocation().add(0.5, 1, 0.5);
            w.spawnParticle(Particle.CLOUD, at, 6, 0.3, 0.1, 0.3, 0.03);
            w.spawnParticle(Particle.DRIPPING_WATER, at, 6, 0.4, 0, 0.4, 0);
            w.playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 0.4f, 1.6f);
            return;
        }
    }

    /** From a block and a half to five blocks away, in a beam that gets wider; never under his own feet. */
    static boolean inFlame(double x, double z, double dx, double dz) {
        double along = x * dx + z * dz;
        return along > 1.5 && along < 5 && Math.abs(x * dz - z * dx) < 0.4 + along * 0.22;
    }

    // ── Skates ────────────────────────────────────────────────────────────────

    private final Map<UUID, Integer> skating = new HashMap<>();
    private final Map<UUID, double[]> last = new HashMap<>();

    public void skates(Player p, int ticks) {
        skating.put(p.getUniqueId(), now + ticks);
        last.remove(p.getUniqueId());
        ItemStack own = p.getInventory().getBoots();
        if (own != null && own.getType() != Material.IRON_BOOTS) boots.put(p.getUniqueId(), own.clone());
        p.getInventory().setBoots(new ItemStack(Material.IRON_BOOTS));
    }

    /** What people wore before the skates: they may walk in the boots of their team. */
    private final Map<UUID, ItemStack> boots = new HashMap<>();

    private void offSkates(UUID id) {
        skating.remove(id);
        last.remove(id);
        Player p = Bukkit.getPlayer(id);
        ItemStack own = boots.remove(id);
        if (p == null) return;
        ItemStack b = p.getInventory().getBoots();
        if (b != null && b.getType() == Material.IRON_BOOTS) p.getInventory().setBoots(own);
    }

    private void skate() {
        for (UUID id : Set.copyOf(skating.keySet())) {
            Player p = Bukkit.getPlayer(id);
            PlayerState ps = game.getPlayersMap().get(id);
            if (p == null || ps == null || !ps.isAlive() || skating.get(id) < now) { offSkates(id); continue; }
            Location l = p.getLocation();
            double[] was = last.put(id, new double[]{l.getX(), l.getZ()});
            if (was == null || !p.isOnGround()) continue;
            double mx = l.getX() - was[0], mz = l.getZ() - was[1], v = Math.hypot(mx, mz);
            if (v > 2) continue;                                                     // he was moved
            double more = glide(v, l.clone().add(0, -0.3, 0).getBlock().getType().getSlipperiness());
            if (more <= 0) continue;
            Impulse.send(p, mx / v * more, 0, mz / v * more);
            if (now % 3 == 0) w.spawnParticle(Particle.SNOWFLAKE, l, 2, 0.1, 0, 0.1, 0.01);
            if (now % 8 == 0 && v > 0.15) w.playSound(l, Sound.BLOCK_POWDER_SNOW_STEP, 0.5f, 1.8f);
        }
    }

    /** What skates add to a speed of {@code v} blocks per tick: nearly everything the floor takes away, up to the top speed. */
    static double glide(double v, double slippery) {
        if (v < 0.03) return 0;
        double keep = slippery * 0.91;
        return Math.max(0, Math.min(v * (0.94 - keep), TOP - keep * v - 0.1));
    }
    static final double TOP = 0.5;
}
