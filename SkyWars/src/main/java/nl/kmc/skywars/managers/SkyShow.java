package nl.kmc.skywars.managers;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.fx.Impulse;
import nl.kmc.skywars.SkyWarsPlugin;
import nl.kmc.skywars.managers.Pieces.Column;
import nl.kmc.skywars.managers.Pieces.Pos;
import nl.kmc.skywars.managers.Pieces.Shift;
import nl.kmc.skywars.models.Island;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.joml.Quaternionf;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The sky of SkyWars: a storm that clears, a ring of rocks that turns, a moon that comes down and breaks, islands that collide and shooting stars. */
public final class SkyShow {

    private static final int STEP = 2, MAX_MOVING = 1700;

    private interface Scene { /** @return false when it is over */ boolean show(); void stop(); }

    /** A floating piece of the arena: its blocks when it was last looked at. */
    private static final class Piece {
        final String id;                 // of a team island or a rock, or null for a piece of the moon
        Set<Pos> blocks;
        int dx, dz;                      // how far it has gone since the start
        Piece(String id, Set<Pos> blocks) { this.id = id; this.blocks = blocks; }
        Set<Column> columns() { Set<Column> s = new HashSet<>(); for (Pos p : blocks) s.add(new Column(p.x(), p.z())); return s; }
    }

    private final SkyWarsPlugin plugin;
    private final BooleanSupplier paused;
    private final Supplier<List<Player>> alive;
    private final Location mid;
    private final World w;
    private final Effects fx;
    private final Random rnd = new Random();
    private final List<Scene> scenes = new ArrayList<>(), fresh = new ArrayList<>();
    private final BukkitTask task;
    private final Set<Column> middle = new HashSet<>();
    private final List<Piece> islands = new ArrayList<>(), rocks = new ArrayList<>(), moonPieces = new ArrayList<>();
    private boolean ready;                                   // every island was found as a piece of its own
    private Moon moon;
    private boolean revealed;
    private int moving;

    SkyShow(SkyWarsPlugin plugin, BooleanSupplier paused, Supplier<List<Player>> alive) {
        this.plugin = plugin;
        this.paused = paused;
        this.alive = alive;
        mid = plugin.getArenaManager().getMiddleSpawn();
        w = mid.getWorld();
        fx = new Effects(plugin, paused);
        Impulse.works(plugin.getLogger());
        find();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
    }

    private boolean on(String key) { return plugin.getConfig().getBoolean("show." + key, true); }

    void clear() {
        task.cancel();
        List.copyOf(scenes).forEach(Scene::stop);
        List.copyOf(fresh).forEach(Scene::stop);
        scenes.clear();
        fresh.clear();
        if (moon != null) { moon.remove(); moon = null; }
        fx.clear();
    }

    private void add(Scene s) { fresh.add(s); }

    private void tick() {
        if (paused.getAsBoolean()) return;
        scenes.addAll(fresh);
        fresh.clear();
        for (Scene s : List.copyOf(scenes)) {
            boolean more;
            try { more = s.show(); } catch (RuntimeException e) { plugin.getLogger().log(java.util.logging.Level.WARNING, "show", e); more = false; }
            if (!more) { s.stop(); scenes.remove(s); }
        }
    }

    // ── What floats where ─────────────────────────────────────────────────────

    private void find() {
        var am = plugin.getArenaManager();
        Set<Pos> temple = flood(mid, 16000);
        if (temple == null) return;
        for (Pos p : temple) middle.add(new Column(p.x(), p.z()));
        boolean all = true;
        for (Island i : am.getIslands().values()) { Set<Pos> b = flood(i.getSpawn(), 9000); if (b == null || b.stream().anyMatch(temple::contains)) all = false; else islands.add(new Piece(i.getId(), b)); }
        for (Island i : am.getMidRingIslands().values()) { Set<Pos> b = flood(i.getSpawn(), 1500); if (b != null && b.stream().noneMatch(temple::contains)) rocks.add(new Piece(i.getId(), b)); }
        ready = all && islands.size() >= 2;
        if (!ready) plugin.getLogger().info("De eilanden zitten aan elkaar vast of zijn te groot: ze kunnen niet botsen.");
    }

    /** Everything that hangs together with the ground at this spot, also over a corner, or null when it is too much. */
    private Set<Pos> flood(Location at, int most) {
        if (at == null || at.getWorld() != w) return null;
        Block b = at.getBlock();
        for (int k = 0; k < 4 && b.isPassable(); k++) b = b.getRelative(0, -1, 0);
        if (b.isEmpty()) return null;
        Set<Pos> seen = new HashSet<>();
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        Pos s = new Pos(b.getX(), b.getY(), b.getZ());
        seen.add(s);
        queue.add(s);
        while (!queue.isEmpty()) {
            Pos p = queue.poll();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                Pos n = p.plus(x, y, z);
                if (n.y() < w.getMinHeight() || n.y() >= w.getMaxHeight() || seen.contains(n) || w.getBlockAt(n.x(), n.y(), n.z()).isEmpty()) continue;
                if (seen.size() >= most) return null;
                seen.add(n);
                queue.add(n);
            }
        }
        return seen;
    }

    boolean canCollide() { return ready && on("collide"); }

    /** Where the spawn of an island is now. */
    Location now(Island i) {
        Location l = i.getSpawn();
        for (Piece p : islands) if (i.getId().equals(p.id)) return l.add(p.dx, 0, p.dz);
        return l;
    }

    // ── The storm ─────────────────────────────────────────────────────────────

    /** Dark clouds hide the islands until {@link #reveal}. */
    void storm() {
        if (!on("storm")) return;
        double out = 0;
        for (Piece p : islands) { double[] m = Pieces.mid(p.columns()); out = Math.max(out, Math.hypot(m[0] - mid.getX(), m[1] - mid.getZ())); }
        double far = out < 20 ? 40 : out;
        add(new Scene() {
            final List<BlockDisplay> clouds = new ArrayList<>();
            final List<double[]> at = new ArrayList<>();
            final List<Player> wet = new ArrayList<>();
            int age, leaving = -1;
            @Override public boolean show() {
                if (age == 0) {
                    for (int i = 0; i < 120; i++) {
                        double a = i * 2.39996, r = far * (0.42 + 0.8 * ((i * 7) % 12) / 12.0);
                        at.add(new double[]{Math.cos(a) * r, -4 + (i * 5) % 20, Math.sin(a) * r, 11 + i % 4 * 2, 4 + i % 3, 8 + i % 5, i * 0.7});
                        BlockDisplay d = Boxes.block(mid, i % 3 == 0 ? Material.GRAY_WOOL : i % 3 == 1 ? Material.LIGHT_GRAY_WOOL : Material.GRAY_CONCRETE_POWDER);
                        d.setBrightness(new Display.Brightness(5, 9));
                        d.setViewRange(4);
                        clouds.add(d);
                        place(i, 0, 0);
                    }
                }
                if (age % 20 == 0) for (Player p : w.getPlayers()) if (!wet.contains(p)) { wet.add(p); p.setPlayerWeather(org.bukkit.WeatherType.DOWNFALL); p.setPlayerTime(14500, false); }
                if (leaving < 0) {
                    if (age % 40 == 0) for (int i = 0; i < clouds.size(); i++) place(i, 0, 40);
                    if (age % 70 == 30) { double a = rnd.nextDouble() * 7; w.strikeLightningEffect(mid.clone().add(Math.cos(a) * far * 0.8, 6, Math.sin(a) * far * 0.8)); }
                } else {
                    if (leaving == 0) {
                        for (int i = 0; i < clouds.size(); i++) place(i, 1, 70);
                        for (Player p : w.getPlayers()) { p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 0.5f); p.playSound(p.getLocation(), Sound.ITEM_ELYTRA_FLYING, 0.5f, 0.8f); }
                        fx.shockwave(mid.clone().add(0, 0.05, 0), 40, 50, Material.WHITE_CONCRETE);
                    }
                    if (leaving == 24) dry();
                    leaving += STEP;
                }
                if (revealed && leaving < 0) leaving = 0;
                age += STEP;
                return leaving < 74;
            }
            /** {@code gone} 1: blown away. */
            private void place(int i, int gone, int ticks) {
                double[] c = at.get(i);
                double sway = Math.sin(age * 0.02 + i) * 1.5, k = gone == 0 ? 1 : 2.9, s = gone == 0 ? 1 : 0.05;
                Boxes.put(clouds.get(i), c[0] * k + sway, c[1] + gone * 22, c[2] * k, new Quaternionf().rotateY((float) (c[6] + gone * 1.5)), c[3] * s, c[4] * s, c[5] * s, ticks);
            }
            private void dry() { for (Player p : wet) { p.resetPlayerWeather(); p.resetPlayerTime(); } wet.clear(); }
            @Override public void stop() { clouds.forEach(Display::remove); dry(); }
        });
    }

    /** The sky breaks open. */
    void reveal() { revealed = true; }

    // ── Pieces that move ──────────────────────────────────────────────────────

    /** Lifts a piece, lets it glide and puts it down again. Who stands on it rides along. */
    private final class Glide implements Scene {
        final Piece piece;
        final Shift go;
        final int ticks, budget;
        final Runnable after;
        int age, wait;
        final Map<Pos, BlockData> was = new LinkedHashMap<>();
        final Map<Pos, ItemStack[]> chests = new HashMap<>();
        final List<Display> parts = new ArrayList<>();
        final List<Pieces.Box> boxes = new ArrayList<>();
        final Map<Player, ItemDisplay> riders = new LinkedHashMap<>();
        final Map<Player, Location> from = new HashMap<>();
        Location corner;
        boolean lifted, landed;

        Glide(Piece piece, Shift go, int ticks, int wait, int budget, Runnable after) { this.piece = piece; this.go = go; this.ticks = ticks; this.wait = wait; this.budget = budget; this.after = after; }

        @Override public boolean show() {
            if (wait > 0) { wait -= STEP; return true; }
            if (age == 0) draw();
            if (age == STEP) lift();
            if (age > STEP && age <= STEP + ticks) ride((age - STEP) / (double) ticks);
            if (age == STEP + ticks + STEP) land();
            age += STEP;
            return age <= ticks + STEP * 4;
        }

        /** The blocks of the piece as they are now, with what was built on it. */
        private void look() {
            int x1 = Integer.MAX_VALUE, y1 = x1, z1 = x1, x2 = Integer.MIN_VALUE, y2 = x2, z2 = x2;
            for (Pos p : piece.blocks) { x1 = Math.min(x1, p.x()); x2 = Math.max(x2, p.x()); y1 = Math.min(y1, p.y()); y2 = Math.max(y2, p.y()); z1 = Math.min(z1, p.z()); z2 = Math.max(z2, p.z()); }
            Set<Column> own = piece.columns();
            for (Pos p : piece.blocks) keep(p);
            for (Column c : own) for (int y = y1; y <= y2 + 3; y++) { Pos p = new Pos(c.x(), y, c.z()); if (!was.containsKey(p)) keep(p); }
            corner = new Location(w, x1, y1, z1);
        }
        private void keep(Pos p) {
            Block b = w.getBlockAt(p.x(), p.y(), p.z());
            if (b.isEmpty() || b.isLiquid()) return;
            was.put(p, b.getBlockData());
            if (b.getState(false) instanceof Container c) chests.put(p, Arrays.stream(c.getInventory().getContents()).map(i -> i == null ? null : i.clone()).toArray(ItemStack[]::new));
        }

        private void draw() {
            look();
            List<BlockData> kinds = new ArrayList<>();
            Map<String, Integer> known = new HashMap<>();
            Map<Pos, Integer> all = new HashMap<>();
            was.forEach((p, d) -> {
                int k = known.computeIfAbsent(d.getAsString(), s -> { kinds.add(d); return kinds.size(); });
                all.put(new Pos(p.x() - corner.getBlockX(), p.y() - corner.getBlockY(), p.z() - corner.getBlockZ()), d.getMaterial().isOccluding() || d.getMaterial().name().endsWith("LEAVES") || d.getMaterial().name().endsWith("GLASS") ? k : -k);
            });
            boxes.addAll(Pieces.atMost(all, Math.max(20, Math.min(budget, MAX_MOVING - moving))));
            moving += boxes.size();
            for (Pieces.Box b : boxes) {
                BlockDisplay d = w.spawn(corner, BlockDisplay.class, q -> { q.setPersistent(false); q.addScoreboardTag(Boxes.TAG); q.setViewRange(4); q.setBlock(kinds.get(Math.abs(b.what()) - 1)); });
                parts.add(d);
                place(d, b, 0, 0, 0);
            }
        }
        private void place(Display d, Pieces.Box b, double x, double z, int ticks) {
            double in = 0.002;                                                            // nothing shines through the edge of another box
            Boxes.put(d, b.x() + b.w() / 2.0 + x, b.y() + b.h() / 2.0, b.z() + b.d() / 2.0 + z, new Quaternionf(), b.w() - in, b.h() - in, b.d() - in, ticks);
        }

        private void lift() {
            Set<Column> own = piece.columns();
            int top = was.keySet().stream().mapToInt(Pos::y).max().orElse(0);
            for (Player p : alive.get()) {
                Location l = p.getLocation();
                if (l.getWorld() != w || p.isInsideVehicle() || !own.contains(new Column(l.getBlockX(), l.getBlockZ())) || l.getY() < corner.getY() || l.getY() > top + 4) continue;
                ItemDisplay seat = w.spawn(flat(l), ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Boxes.TAG); d.setTeleportDuration(STEP); });
                seat.addPassenger(p);
                riders.put(p, seat);
                from.put(p, l);
            }
            // chests first: a block that is attached or a chest that is opened may not drop anything
            for (Pos p : chests.keySet()) if (w.getBlockAt(p.x(), p.y(), p.z()).getState(false) instanceof Container c) { List.copyOf(c.getInventory().getViewers()).forEach(v -> v.closeInventory()); c.getInventory().clear(); }
            for (Pos p : was.keySet()) { Block b = w.getBlockAt(p.x(), p.y(), p.z()); plugin.getMapMemory().remember(b); b.setType(Material.AIR, false); }
            lifted = true;
            for (int i = 0; i < parts.size(); i++) place(parts.get(i), boxes.get(i), go.dx(), go.dz(), ticks);
            w.playSound(corner, Sound.ENTITY_WARDEN_DIG, 3f, 0.5f);
        }

        private void ride(double t) {
            riders.forEach((p, seat) -> {
                if (!p.isOnline() || nl.kmc.core.Ghosts.isOut(p)) { seat.eject(); return; }
                if (!seat.getPassengers().contains(p)) seat.addPassenger(p);
                seat.teleport(flat(from.get(p)).add(go.dx() * t, 0, go.dz() * t));
            });
            if (age % 20 == 0) w.playSound(corner.clone().add(go.dx() * t, 0, go.dz() * t), Sound.BLOCK_GRINDSTONE_USE, 2f, 0.5f);
        }
        private Location flat(Location l) { Location f = l.clone(); f.setYaw(0); f.setPitch(0); return f; }

        private void land() {
            if (!lifted || landed) return;
            landed = true;
            Map<Long, Long> moved = new HashMap<>();
            Set<Pos> blocks = new HashSet<>();
            for (int pass = 0; pass < 2; pass++) for (var e : was.entrySet()) {
                boolean full = e.getValue().getMaterial().isOccluding();
                if (full != (pass == 0)) continue;                                        // what stands on something comes second
                Pos p = e.getKey();
                Block b = w.getBlockAt(p.x() + go.dx(), p.y(), p.z() + go.dz());
                if (!b.isPassable() && !b.isEmpty()) continue;
                plugin.getMapMemory().remember(b);
                b.setBlockData(e.getValue(), false);
                blocks.add(new Pos(b.getX(), b.getY(), b.getZ()));
                ItemStack[] in = chests.get(p);
                if (in != null && b.getState(false) instanceof Container c) { c.getInventory().setContents(in); plugin.getChestStocker().moved(w.getBlockAt(p.x(), p.y(), p.z()), b); }
            }
            piece.blocks = blocks;
            piece.dx += go.dx();
            piece.dz += go.dz();
            riders.forEach((p, seat) -> {
                seat.eject();
                seat.remove();
                if (!p.isOnline() || nl.kmc.core.Ghosts.isOut(p)) return;
                Location l = from.get(p).clone().add(go.dx(), 0.05, go.dz());
                l.setYaw(p.getLocation().getYaw());
                l.setPitch(p.getLocation().getPitch());
                for (int k = 0; k < 6 && !l.getBlock().isPassable(); k++) l.add(0, 1, 0);
                p.teleport(l);
                p.setFallDistance(0);
            });
            riders.clear();
            if (after != null) after.run();
        }

        @Override public void stop() {
            if (lifted && !landed) land();                                         // never leave a hole behind
            riders.values().forEach(ItemDisplay::remove);
            parts.forEach(Display::remove);
            moving -= boxes.size();
            boxes.clear();
        }
    }

    /** Every rock of the ring takes the place of the next one. @return false when this arena has no ring that can turn */
    boolean turnRing() {
        if (!on("ring") || rocks.size() < 3 || moving > 0) return false;
        rocks.sort(Comparator.comparingDouble(p -> { double[] m = Pieces.mid(p.columns()); return Math.atan2(m[1] - mid.getZ(), m[0] - mid.getX()); }));
        Set<Column> others = new HashSet<>(middle);
        for (Piece p : islands) others.addAll(p.columns());
        for (Piece p : moonPieces) others.addAll(p.columns());
        List<Shift> go = new ArrayList<>();
        for (int i = 0; i < rocks.size(); i++) {
            double[] a = Pieces.mid(rocks.get(i).columns()), b = Pieces.mid(rocks.get((i + 1) % rocks.size()).columns());
            Shift s = new Shift((int) Math.round(b[0] - a[0]), (int) Math.round(b[1] - a[1]));
            if (!Pieces.free(others, rocks.get(i).columns(), s)) return false;
            go.add(s);
        }
        for (int i = 0; i < go.size(); i++) warn(rocks.get(i));
        for (int i = 0; i < go.size(); i++) { Piece p = rocks.get(i); add(new Glide(p, go.get(i), 120, 60, 200, () -> dust(p))); }
        return true;
    }

    /** All islands slide together until they touch; {@code after} gets the radius of the battlefield. */
    boolean collide(java.util.function.DoubleConsumer after) {
        if (!canCollide() || moving > 0) return false;
        List<Piece> all = new ArrayList<>(rocks);
        all.addAll(islands);
        all.addAll(moonPieces);
        List<Shift> go = Pieces.dock(middle, all.stream().map(Piece::columns).toList(), mid.getBlockX(), mid.getBlockZ());
        int longest = 130;
        for (int i = 0; i < all.size(); i++) {
            Piece p = all.get(i);
            if (go.get(i).dx() == 0 && go.get(i).dz() == 0) continue;
            warn(p);
            add(new Glide(p, go.get(i), longest, 60 + i * STEP, p.blocks.size() > 800 ? 170 : 40, () -> crash(p)));
        }
        fx.later(60 + all.size() * STEP + longest + 20, () -> {
            double far = 0;
            for (Piece p : all) for (Pos b : p.blocks) far = Math.max(far, Math.hypot(b.x() - mid.getX(), b.z() - mid.getZ()));
            after.accept(far);
        });
        return true;
    }

    private void warn(Piece p) {
        for (int k = 0; k < 3; k++) fx.later(k * 20 + 2, () -> {
            double[] m = Pieces.mid(p.columns());
            Location l = new Location(w, m[0] + 0.5, mid.getY(), m[1] + 0.5);
            w.playSound(l, Sound.BLOCK_ROOTED_DIRT_BREAK, 2f, 0.5f);
            int n = 0;
            for (Pos b : p.blocks) if (b.y() == mid.getBlockY() - 1 && n++ % 6 == 0) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.x() + 0.5, b.y() - 1, b.z() + 0.5, 1, 0.2, 0.4, 0.2, 0.01);
        });
    }

    private Location near(Piece p) {
        double[] m = Pieces.mid(p.columns());
        double x = mid.getX() - m[0], z = mid.getZ() - m[1], d = Math.max(1, Math.hypot(x, z)), r = Math.min(d, Math.sqrt(p.columns().size() / Math.PI));
        return new Location(w, m[0] + x / d * r, mid.getY(), m[1] + z / d * r);
    }

    private void dust(Piece p) {
        double[] m = Pieces.mid(p.columns());
        Location l = new Location(w, m[0] + 0.5, mid.getY(), m[1] + 0.5);
        fx.shockwave(l, 5, 14, Material.STONE);
        w.playSound(l, Sound.ITEM_MACE_SMASH_GROUND, 1.5f, 0.7f);
    }

    private void crash(Piece p) {
        Location l = near(p);
        fx.chunks(l, List.of(Material.STONE, Material.DIRT, Material.COBBLESTONE), 12, 1.7, 0.5);
        fx.shockwave(l, 9, 18, Material.LIGHT_GRAY_CONCRETE);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, l, 1);
        w.playSound(l, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 4f, 0.5f);
        w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.5f);
        for (Player q : alive.get()) if (q.getWorld() == w && q.getLocation().distanceSquared(l) < 100) Impulse.send(q, 0, 0.35, 0);
    }

    // ── The moon ──────────────────────────────────────────────────────────────

    private final class Moon {
        static final double R = 11;
        final Location at = mid.clone().add(0, 40, 0);
        final List<BlockDisplay> parts = new ArrayList<>(), cracks = new ArrayList<>();
        final List<double[]> strips = new ArrayList<>();          // height, half turn, length, width, thickness

        Moon() {
            int layers = 11;
            for (int i = 0; i < layers; i++) {
                double h = -R + (i + 0.5) * 2 * R / layers, r = Math.sqrt(R * R - h * h);
                for (int k = 0; k < 6; k++) { strips.add(new double[]{h, k * Math.PI / 6, 2 * r, 2 * r * Math.tan(Math.PI / 12), 2 * R / layers + 0.02}); part(i % 4 == 1 ? Material.LIGHT_GRAY_CONCRETE : Material.SMOOTH_QUARTZ, parts); }
            }
            for (int k = 0; k < 14; k++) part(k % 3 == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE, parts);       // craters
            for (int k = 0; k < 7; k++) part(Material.MAGMA_BLOCK, cracks);
            show(0, 0);
        }
        private void part(Material m, List<BlockDisplay> to) { BlockDisplay d = Boxes.block(at, m); d.setViewRange(5); to.add(d); }

        /** {@code t}: 0 far away in the sky, 1 right above the middle and about to break. */
        void show(double t, int ticks) {
            double k = Math.max(0, Math.min(1, t)), s = 0.45 + 0.55 * k, x = -75 * (1 - k), y = 50 * (1 - k) + Math.sin(k * 9) * 0.5, z = -45 * (1 - k);
            for (int i = 0; i < strips.size(); i++) { double[] c = strips.get(i); Boxes.put(parts.get(i), x, y + c[0] * s, z, new Quaternionf().rotateY((float) (c[1] + k * 2.5)), c[2] * s, c[4] * s, c[3] * s, ticks); }
            for (int i = 0; i < 14; i++) {
                Quaternionf q = new Quaternionf().rotateY((float) (i * 2.4 + k * 2.5)).rotateX((float) (Math.sin(i * 1.7) * 0.9));
                var p = q.transform(new org.joml.Vector3f(0, 0, (float) (R * 0.985 * s)));
                double size = (1.6 + i % 4 * 0.9) * s;
                Boxes.put(parts.get(strips.size() + i), x + p.x, y + p.y, z + p.z, q, size, size, 0.5 * s, ticks);
            }
            double open = Math.max(0, (k - 0.6) / 0.4);                                       // it cracks on the way down
            for (int i = 0; i < cracks.size(); i++) {
                Quaternionf q = new Quaternionf().rotateY((float) (i * 0.9 + k * 2.5)).rotateX((float) (0.5 + Math.sin(i * 2.3) * 0.5)).rotateZ(i * 1.1f);
                var p = q.transform(new org.joml.Vector3f(0, 0, (float) (R * s)));
                if (open <= 0) Boxes.hide(cracks.get(i)); else Boxes.put(cracks.get(i), x + p.x, y + p.y, z + p.z, q, 0.5 * open, 11 * s * open, 0.5, ticks);
            }
        }
        void remove() { parts.forEach(Display::remove); cracks.forEach(Display::remove); }
    }

    /** Once a second: how far the moon is on its way down. */
    void moon(double t) {
        if (!on("moon") || t >= 1) return;
        if (moon == null) moon = new Moon();
        moon.show(t, 20);
    }

    boolean moonThere() { return moon != null; }

    /** The moon bursts; its chunks come down between the islands and are islands themselves from then on. */
    void breakMoon() {
        if (moon == null) return;
        Moon m = moon;
        moon = null;
        m.show(1, 20);
        Set<Column> taken = new HashSet<>(middle);
        double out = 0;
        for (List<Piece> l : List.of(islands, rocks)) for (Piece p : l) { taken.addAll(p.columns()); double[] c = Pieces.mid(p.columns()); out = Math.max(out, Math.hypot(c[0] - mid.getX(), c[1] - mid.getZ())); }
        List<Column> spots = Pieces.spots(taken, mid.getBlockX(), mid.getBlockZ(), Math.max(14, out * 0.5), Math.max(20, out), 6, 8);
        add(new Scene() {
            int age;
            @Override public boolean show() {
                if (age % 6 == 0 && age < 40) for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_DEEPSLATE_BREAK, 1f, 0.5f + age * 0.01f);
                if (age == 40) {
                    for (Player p : w.getPlayers()) { p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.5f); p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.5f); }
                    for (int i = 0; i < 4; i++) w.spawnParticle(Particle.EXPLOSION_EMITTER, m.at, 6, 7, 7, 7, 0);
                    List<BlockDisplay> all = new ArrayList<>(m.parts);
                    all.addAll(m.cracks);
                    for (BlockDisplay d : all) {                                            // the shell flies apart and shrinks
                        var t = d.getTransformation().getTranslation();
                        double a = rnd.nextDouble() * 7, far = 25 + rnd.nextDouble() * 40, s = 1.2 + rnd.nextDouble() * 2.5;
                        Boxes.put(d, t.x + Math.cos(a) * far, t.y + (rnd.nextDouble() - 0.4) * 30, t.z + Math.sin(a) * far, new Quaternionf().rotateXYZ(rnd.nextFloat() * 6, rnd.nextFloat() * 6, rnd.nextFloat() * 6), s, s, s, 34);
                    }
                    for (int i = 0; i < spots.size(); i++) drop(spots.get(i), m.at, 50 + i * 7);
                }
                if (age == 74) for (BlockDisplay d : m.parts) { var t = d.getTransformation().getTranslation(); Boxes.put(d, t.x * 1.3, t.y - 40, t.z * 1.3, new Quaternionf(), 0.01, 0.01, 0.01, 36); }
                age += STEP;
                return age < 112;
            }
            @Override public void stop() { m.remove(); }
        });
    }

    /** One chunk on its way down. */
    private void drop(Column c, Location from, int ticks) {
        Location to = new Location(w, c.x() + 0.5, mid.getY(), c.z() + 0.5);
        double[] a = {from.getX() - to.getX(), from.getY() - to.getY(), from.getZ() - to.getZ()}, b = {0, -1.5, 0};
        add(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < 4; i++) parts.add(Boxes.block(to, i == 3 ? Material.MAGMA_BLOCK : i == 0 ? Material.SMOOTH_QUARTZ : Material.END_STONE));
                double t = Math.min(1, (age + STEP) / (double) ticks);
                double[] p = FxMath.arc(a, b, 12, t * t);
                for (int i = 0; i < 4; i++) Boxes.put(parts.get(i), p[0], p[1], p[2], new Quaternionf().rotateXYZ((float) (age * 0.06 + i), (float) (age * 0.05), i), 5 - i * 0.5, 5 - i * 0.5, 5 - i * 0.5, age == 0 ? 0 : STEP);
                w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, to.clone().add(p[0], p[1], p[2]), 2, 1, 1, 1, 0.02);
                age += STEP;
                if (age < ticks) return true;
                land(to);
                return false;
            }
            @Override public void stop() { parts.forEach(Display::remove); }
        });
    }

    private void land(Location to) {
        Set<Pos> blocks = new HashSet<>();
        Material[] of = {Material.END_STONE, Material.SMOOTH_QUARTZ, Material.END_STONE, Material.END_STONE_BRICKS, Material.LIGHT_GRAY_CONCRETE};
        int bx = to.getBlockX(), by = to.getBlockY() - 1, bz = to.getBlockZ();
        for (int y = 0; y > -5; y--) {
            double r = 4.3 + y * 0.9 + (y == 0 ? 0 : 0.4);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (Math.hypot(x, z) <= r + (Math.floorMod(x * 7 + z * 13 + y, 5) - 2) * 0.16) set(bx + x, by + y, bz + z, y == 0 && x * x + z * z == 9 ? Material.GLOWSTONE : of[Math.floorMod(x * 31 + z * 17 + y * 7, of.length)], blocks);
        }
        set(bx, by + 1, bz, Material.CHEST, blocks);
        if (blocks.contains(new Pos(bx, by + 1, bz))) plugin.getChestStocker().fillOne(w.getBlockAt(bx, by + 1, bz), ChestStocker.Tier.MIDDLE);
        if (!blocks.isEmpty()) moonPieces.add(new Piece(null, blocks));
        w.playSound(to, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 4f, 0.5f);
        fx.shockwave(to, 9, 18, Material.SMOOTH_QUARTZ);
        fx.chunks(to, List.of(Material.END_STONE, Material.SMOOTH_QUARTZ), 10, 1.5, 0.5);
        for (Player p : alive.get()) {
            if (p.getWorld() != w || p.getLocation().distanceSquared(to) > 64) continue;
            double x = p.getLocation().getX() - to.getX(), z = p.getLocation().getZ() - to.getZ(), d = Math.max(0.3, Math.hypot(x, z));
            Impulse.send(p, x / d * 0.5, 0.5, z / d * 0.5);
        }
    }
    private void set(int x, int y, int z, Material m, Set<Pos> to) {
        Block b = w.getBlockAt(x, y, z);
        if (!b.isEmpty()) return;
        plugin.getMapMemory().remember(b);
        b.setType(m, false);
        to.add(new Pos(x, y, z));
    }

    // ── A shooting star ───────────────────────────────────────────────────────

    /** Somebody fell: everybody sees him pass as a shooting star in the colour of his team. */
    void star(Location fell, Material colour) {
        if (!on("stars")) return;
        double a = Math.atan2(fell.getZ() - mid.getZ(), fell.getX() - mid.getX()) + 0.6 + rnd.nextDouble() * 0.6;
        double[] from = {Math.cos(a) * 75, 62, Math.sin(a) * 75}, to = {-Math.cos(a + 0.5) * 75, 20, -Math.sin(a + 0.5) * 75};
        Material glass = Material.valueOf(colour.name().replace("_CONCRETE", "_STAINED_GLASS"));
        add(new Scene() {
            static final int TAIL = 9, TICKS = 50;
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                if (age == 0) {
                    for (int i = 0; i < TAIL; i++) { BlockDisplay d = Boxes.block(mid, i == 0 ? Material.WHITE_CONCRETE : i < 5 ? colour : glass); d.setViewRange(5); parts.add(d); }
                    for (Player p : w.getPlayers()) { p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 0.5f); p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.6f); }
                }
                for (int i = 0; i < TAIL; i++) {
                    double t = (age - i * 1.5) / TICKS;
                    if (t < 0 || t > 1) { Boxes.hide(parts.get(i)); continue; }
                    double[] p = FxMath.arc(from, to, 8, t), q = FxMath.arc(from, to, 8, t + 0.02);
                    double s = (i == 0 ? 2.4 : 2 * (1 - i / (double) TAIL)) * (t > 0.85 ? (1 - t) / 0.15 + 0.01 : 1);
                    Boxes.put(parts.get(i), p[0], p[1], p[2], new Quaternionf().rotationTo(new org.joml.Vector3f(0, 0, 1), new org.joml.Vector3f((float) (q[0] - p[0]), (float) (q[1] - p[1]), (float) (q[2] - p[2])).normalize()), s, s, i == 0 ? s : 5, age == 0 ? 0 : STEP);
                    if (i == 0) w.spawnParticle(Particle.END_ROD, mid.clone().add(p[0], p[1], p[2]), 4, 0.5, 0.5, 0.5, 0.02, null, true);
                }
                age += STEP;
                return age < TICKS + TAIL * 1.5;
            }
            @Override public void stop() { parts.forEach(Display::remove); }
        });
    }

    // For the checks.
    int islandsNow() { return islands.size(); }
    int rocksNow() { return rocks.size(); }
    int moonsNow() { return moonPieces.size(); }
    int movingNow() { return moving; }
    boolean busy() { return moving > 0; }
}
