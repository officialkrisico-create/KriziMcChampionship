package nl.kmc.quake.managers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.fx.Impulse;
import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.Circuits;
import nl.kmc.quake.models.RoundPlan;
import nl.kmc.quake.models.RoundPlan.Rule;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The hall as a living machine: beams that keep burning, names in neon, pulses through the floor, other colours and rules, a glitch, darkness and a train of light. */
public final class QuakeShow {

    private static final int STEP = 2;
    private static final Set<Material> LAMPS = Set.of(Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.GLOWSTONE, Material.REDSTONE_LAMP);
    private static final int MAX_BEAMS = 90, MAX_BODIES = 8, MAX_NAMES = 6, MAX_COLOURED = 20000, MAX_LAMPS = 14000;

    private interface Scene { /** @return false when it is over */ boolean show(); void stop(); }
    private record Painted(Block block, BlockData was, double far) { }

    private final QuakeCraftPlugin plugin;
    private final BooleanSupplier paused;
    private final Supplier<List<Player>> alive;
    private final World w;
    private final int x1, z1, x2, z2, low, high, floor;      // floor: the height where you stand on the ground floor
    private final Location mid;
    final Effects fx;
    private final Random rnd = new Random();
    private final List<Scene> scenes = new ArrayList<>(), fresh = new ArrayList<>();
    private final BukkitTask task;
    private final Circuits circuits = new Circuits();
    private final List<Painted> coloured = new ArrayList<>();
    private final List<Block> lamps = new ArrayList<>();
    private final List<Block> loose = new ArrayList<>();       // parts that may vanish in a glitch: nobody can stand on them
    private final int[] rows, columns;                         // how full the ground floor is, for the train
    private boolean scanned;
    private int beams, bodies, names;
    private Scene rule, dark;
    private int painted;                                       // how many of `coloured` have the other colour now
    private boolean isDark;
    private final Map<Block, Integer> glows = new HashMap<>(); // lights of shots, and until when
    private int clock;

    QuakeShow(QuakeCraftPlugin plugin, BooleanSupplier paused, Supplier<List<Player>> alive, List<Location> spawns) {
        this.plugin = plugin;
        this.paused = paused;
        this.alive = alive;
        w = spawns.get(0).getWorld();
        int a = Integer.MAX_VALUE, b = a, lo = a, c = Integer.MIN_VALUE, d = c, hi = c;
        for (Location l : spawns) {
            a = Math.min(a, l.getBlockX()); c = Math.max(c, l.getBlockX());
            b = Math.min(b, l.getBlockZ()); d = Math.max(d, l.getBlockZ());
            lo = Math.min(lo, l.getBlockY()); hi = Math.max(hi, l.getBlockY());
        }
        floor = lo;
        x1 = a - 5; x2 = Math.min(c + 5, x1 + 140); z1 = b - 5; z2 = Math.min(d + 5, z1 + 140);
        low = Math.max(w.getMinHeight(), lo - 3); high = Math.min(w.getMaxHeight() - 1, hi + 14);
        mid = new Location(w, (x1 + x2) / 2.0 + 0.5, floor, (z1 + z2) / 2.0 + 0.5);
        rows = new int[z2 - z1 + 1];
        columns = new int[x2 - x1 + 1];
        fx = new Effects(plugin, paused);
        Impulse.works(plugin.getLogger());
        scan();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
    }

    private boolean on(String key) { return plugin.getConfig().getBoolean("show." + key, true); }

    /** Everything back as it was, at once. */
    void clear() {
        task.cancel();
        scenes.forEach(Scene::stop);
        fresh.forEach(Scene::stop);
        scenes.clear();
        fresh.clear();
        fx.clear();
        glows.keySet().forEach(QuakeShow::unlight);
        glows.clear();
    }

    /** Between two rounds nothing may go on: the lights and the colours come back. */
    void endRound() { for (Scene s : new Scene[]{rule, dark}) if (s != null) { s.stop(); scenes.remove(s); fresh.remove(s); } rule = dark = null; }

    private void add(Scene s) { fresh.add(s); }

    private void tick() {
        if (paused.getAsBoolean()) return;
        clock += STEP;
        glows.entrySet().removeIf(e -> { if (e.getValue() > clock) return false; unlight(e.getKey()); return true; });
        scenes.addAll(fresh);
        fresh.clear();
        for (Scene s : List.copyOf(scenes)) {
            if (!scenes.contains(s)) continue;
            boolean more;
            try { more = s.show(); } catch (RuntimeException e) { plugin.getLogger().log(java.util.logging.Level.WARNING, "show", e); more = false; }
            if (!more) { s.stop(); scenes.remove(s); }
        }
    }

    /** Reads the arena, a few chunks at a time: the coloured parts, the lamps, the lines in the floor and how full every lane is. */
    private void scan() {
        List<int[]> chunks = new ArrayList<>();
        for (int x = x1 >> 4; x <= x2 >> 4; x++) for (int z = z1 >> 4; z <= z2 >> 4; z++) chunks.add(new int[]{x, z});
        add(new Scene() {
            @Override public boolean show() {
                for (int i = 0; i < 2 && !chunks.isEmpty(); i++) read(chunks.removeLast());
                if (!chunks.isEmpty()) return true;
                coloured.sort(Comparator.comparingDouble(Painted::far));
                scanned = true;
                return false;
            }
            @Override public void stop() { }
        });
    }

    private void read(int[] c) {
        if (!w.isChunkLoaded(c[0], c[1])) return;
        var snap = w.getChunkAt(c[0], c[1]).getChunkSnapshot(false, false, false);
        for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) {
            int x = (c[0] << 4) + i, z = (c[1] << 4) + k;
            if (x < x1 || x > x2 || z < z1 || z > z2) continue;
            for (int y = low; y <= high; y++) {
                Material m = snap.getBlockType(i, y, k);
                if (m.isAir()) continue;
                if (y >= floor && y < floor + 3 && m.isSolid()) { rows[z - z1]++; columns[x - x1]++; }
                boolean lamp = LAMPS.contains(m);
                if (lamp && lamps.size() < MAX_LAMPS) lamps.add(w.getBlockAt(x, y, z));
                if (y == floor - 1 && (lamp || m.name().endsWith("STAINED_GLASS") && LAMPS.contains(snap.getBlockType(i, y - 1, k)))) circuits.add(x, z);
                if (lamp || RoundPlan.colour(m.name(), Rule.MOON) == null) continue;
                Block b = w.getBlockAt(x, y, z);
                if (coloured.size() < MAX_COLOURED) coloured.add(new Painted(b, b.getBlockData(), Math.hypot(x - mid.getX(), z - mid.getZ()) + Math.abs(y - floor) * 0.5));
                if (y > floor + 2 && y < high && snap.getBlockType(i, y + 1, k).isSolid() && loose.size() < 4000) loose.add(b);
            }
        }
    }

    private static Material glass(Material concrete) { return Material.valueOf(concrete.name().replace("_CONCRETE", "_STAINED_GLASS")); }

    // ── A shot ────────────────────────────────────────────────────────────────

    /** The ray stays in the air for a moment and dies out from the gun to the wall. {@code from}: the eyes of the shooter, or null when it starts at {@code start}. */
    public void beam(Location start, Location end, boolean fromEyes, Material colour, double width, int ticks) {
        if (!on("beams") || beams >= MAX_BEAMS || start.getWorld() != w || start.distanceSquared(end) < 0.5) return;
        Location a = start.clone();
        if (fromEyes) {                                                              // from the gun in the right hand, not out of his forehead
            Vector dir = end.toVector().subtract(start.toVector()).normalize(), right = dir.clone().crossProduct(new Vector(0, 1, 0));
            if (right.lengthSquared() > 1e-4) a.add(right.normalize().multiply(0.28));
            a.add(dir.multiply(0.5)).subtract(0, 0.22, 0);
        }
        Vector d = end.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 0.5) return;
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f((float) d.getX(), (float) d.getY(), (float) d.getZ()).normalize());
        if (isDark) for (double k = 1; k < len; k += 5) light(a.clone().add(d.clone().multiply(k / len)).getBlock());
        beams++;
        add(new Scene() {
            final BlockDisplay core = Boxes.block(a, Material.WHITE_CONCRETE), glow = Boxes.block(a, glass(colour));
            int age;
            @Override public boolean show() {
                double t = age / (double) ticks, from = t < 0.35 ? 0 : len * (t - 0.35) / 0.65, size = len - from, at = from + size / 2;   // it burns out from behind
                double s = age == 0 ? 1.8 : 1 - 0.55 * t;
                Vector p = d.clone().multiply(at / len);
                Boxes.put(core, p.getX(), p.getY(), p.getZ(), q, width * 0.4 * s, width * 0.4 * s, Math.max(0.01, size), age == 0 ? 0 : STEP);
                Boxes.put(glow, p.getX(), p.getY(), p.getZ(), q, width * s, width * s, Math.max(0.01, size), age == 0 ? 0 : STEP);
                age += STEP;
                return age < ticks;
            }
            @Override public void stop() { core.remove(); glow.remove(); beams--; }
        });
    }

    private void light(Block b) {
        if (glows.size() > 150 || !b.isEmpty() && b.getType() != Material.LIGHT) return;
        if (glows.put(b, clock + 8) != null) return;
        Levelled l = (Levelled) Material.LIGHT.createBlockData();
        l.setLevel(13);
        b.setBlockData(l, false);
    }
    private static void unlight(Block b) { if (b.getType() == Material.LIGHT) b.setType(Material.AIR, false); }

    /** Somebody who is hit falls apart into cubes of light. */
    void shatter(Location feet, Material colour, Vector push) {
        if (!on("cubes") || bodies >= MAX_BODIES) return;
        double yaw = Math.toRadians(-feet.getYaw());
        // legs, body, arms and head of a player, in cubes of a quarter block
        double[][] body = {{-.13, .15}, {.13, .15}, {-.13, .42}, {.13, .42}, {-.13, .68}, {.13, .68}, {-.26, .95}, {0, .95}, {.26, .95}, {-.4, 1.2}, {-.13, 1.2}, {.13, 1.2}, {.4, 1.2}, {-.4, 1.42}, {0, 1.42}, {.4, 1.42}, {-.13, 1.7}, {.13, 1.7}};
        double[][] go = new double[body.length][];
        Vector p = push == null ? new Vector() : push.clone().normalize().multiply(0.16);
        for (int i = 0; i < go.length; i++) go[i] = new double[]{p.getX() + (rnd.nextDouble() - 0.5) * 0.2, 0.12 + rnd.nextDouble() * 0.16, p.getZ() + (rnd.nextDouble() - 0.5) * 0.2, rnd.nextDouble() * 0.3};
        bodies++;
        Location at = feet.clone();
        add(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < body.length; i++) parts.add(Boxes.block(at, i % 3 == 0 ? Material.WHITE_CONCRETE : i % 3 == 1 ? glass(colour) : colour));
                int t = Math.max(0, age - 4);                                        // he stands there as light for a moment, then he falls apart
                for (int i = 0; i < parts.size(); i++) {
                    double x = Math.cos(yaw) * body[i][0], z = -Math.sin(yaw) * body[i][0], s = 0.26 * Math.max(0.02, 1 - Math.max(0, age - 16) / 22.0);
                    double y = Math.max(s / 2, body[i][1] + go[i][1] * t - 0.014 * t * t);
                    Boxes.put(parts.get(i), x + go[i][0] * t, y, z + go[i][2] * t, new Quaternionf().rotateXYZ((float) (go[i][3] * t), (float) (yaw + go[i][3] * t), 0), s, s, s, age == 0 ? 0 : STEP);
                }
                age += STEP;
                return age < 38;
            }
            @Override public void stop() { parts.forEach(BlockDisplay::remove); bodies--; }
        });
        w.spawnParticle(Particle.END_ROD, feet.clone().add(0, 1, 0), 14, 0.3, 0.6, 0.3, 0.08);
        w.playSound(feet, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.6f, 0.7f);
    }

    /** The name of who scored lights up in neon on the wall behind the one he hit. */
    void neon(Location from, Location hit, String name, Material colour) {
        if (!on("neon") || names >= MAX_NAMES || from.getWorld() != w || hit.getWorld() != w) return;
        Vector dir = hit.toVector().subtract(from.toVector()).setY(0);
        if (dir.lengthSquared() < 0.01) return;
        Location eye = hit.clone().add(0, 2.2, 0);
        RayTraceResult r = w.rayTraceBlocks(eye, dir.normalize(), 70, FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlockFace() == null || r.getHitBlockFace().getModY() != 0) return;
        Vector out = r.getHitBlockFace().getDirection();
        Location wall = r.getHitPosition().add(out.clone().multiply(0.12)).toLocation(w);
        float yaw = (float) Math.atan2(out.getX(), out.getZ()), size = (float) Math.max(2.5, Math.min(7, r.getHitPosition().distance(eye.toVector()) * 0.35));
        TextColor tint = TextColor.color(rgb(colour));
        names++;
        add(new Scene() {
            TextDisplay text;
            int age;
            @Override public boolean show() {
                if (age == 0) text = w.spawn(wall, TextDisplay.class, d -> {
                    Boxes.common(d);
                    d.text(Component.text(name, tint, TextDecoration.BOLD));
                    d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    d.setShadowed(true);
                    d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(yaw), new Vector3f(size), new Quaternionf()));
                });
                boolean lit = age > 26 ? age < 84 || age % 8 < 4 : age % 6 < 2 + age / 8;              // neon that has to start, and gives up
                text.setTextOpacity((byte) (lit ? 255 : 40));
                if (age % 6 == 0 && age < 26) w.playSound(wall, Sound.BLOCK_BEACON_POWER_SELECT, 0.5f, 1.9f);
                age += STEP;
                return age < 100;
            }
            @Override public void stop() { if (text != null) text.remove(); names--; }
        });
    }

    static int rgb(Material concrete) {
        return switch (concrete) {
            case RED_CONCRETE -> 0xFF3B30; case ORANGE_CONCRETE -> 0xFF9500; case YELLOW_CONCRETE -> 0xFFE53B; case LIME_CONCRETE -> 0x5CFF5C; case GREEN_CONCRETE -> 0x2FBF4A;
            case LIGHT_BLUE_CONCRETE -> 0x5AD7FF; case CYAN_CONCRETE -> 0x20D6C7; case BLUE_CONCRETE -> 0x4A6BFF; case PURPLE_CONCRETE -> 0xB45CFF; case PINK_CONCRETE -> 0xFF7AC8;
            default -> 0xFFFFFF;
        };
    }

    // ── The floor and the suit ────────────────────────────────────────────────

    /** Light runs through the lines of the floor towards the place where something happens. */
    void pulse(Location to, Material colour) {
        if (!on("pulses") || fx.parts() > 300) return;
        Location at = new Location(w, 0, floor, 0).add(to.getBlockX(), 0, to.getBlockZ());
        var roads = circuits.to(to.getBlockX(), to.getBlockZ(), 10, 34, 6);
        List<List<double[]>> ways = new ArrayList<>();
        for (var road : roads) ways.add(road.stream().map(c -> new double[]{c.x() - to.getBlockX() + 0.5, c.z() - to.getBlockZ() + 0.5}).toList());
        if (ways.isEmpty()) return;
        int longest = ways.stream().mapToInt(List::size).max().orElse(0);
        add(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < ways.size() * 3; i++) parts.add(Boxes.block(at, i % 3 == 0 ? Material.WHITE_CONCRETE : colour));
                for (int i = 0; i < ways.size(); i++) for (int k = 0; k < 3; k++) {
                    var way = ways.get(i);
                    int step = age * 3 / 4 - (longest - way.size()) - k;                 // all of them arrive together
                    BlockDisplay d = parts.get(i * 3 + k);
                    if (step < 0 || step >= way.size()) { if (step == way.size()) Boxes.hide(d); continue; }
                    double[] c = way.get(step);
                    Boxes.put(d, c[0], 0.03, c[1], new Quaternionf(), 1 - k * 0.2, 0.04, 1 - k * 0.2, age == 0 ? 0 : STEP);
                }
                age += STEP;
                if (age * 3 / 4 <= longest + 3) return true;
                fx.shockwave(at.clone().add(0.5, 0.02, 0.5), 4, 12, colour);
                return false;
            }
            @Override public void stop() { parts.forEach(BlockDisplay::remove); }
        });
    }

    /** Somebody with five hits in a row: three rings of light turn around him as long as {@code still} holds. */
    void suit(Player p, Material colour, BooleanSupplier still) {
        if (!on("suit")) return;
        add(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                boolean seen = p.isOnline() && !p.isInvisible() && !nl.kmc.core.Ghosts.isOut(p) && p.getWorld() == w;
                if (!p.isOnline() || !still.getAsBoolean()) return false;
                if (parts.isEmpty()) for (int i = 0; i < 9; i++) {
                    BlockDisplay d = Boxes.block(p.getLocation(), i % 3 == 0 ? Material.WHITE_CONCRETE : colour);
                    d.setTeleportDuration(STEP);
                    p.hideEntity(plugin, d);                                               // he would only look through them
                    parts.add(d);
                }
                for (int i = 0; i < parts.size(); i++) {
                    BlockDisplay d = parts.get(i);
                    d.teleport(flat(p.getLocation()));
                    int ring = i / 3;
                    double a = age * (ring == 1 ? -0.16 : 0.16) + (i % 3) * Math.PI * 2 / 3, r = ring == 1 ? 0.75 : 0.6, h = 0.35 + ring * 0.65;
                    if (seen) Boxes.put(d, Math.cos(a) * r, h, Math.sin(a) * r, new Quaternionf().rotateY((float) -a), 0.07, 0.1, 0.62, STEP); else Boxes.hide(d);
                }
                age += STEP;
                return true;
            }
            @Override public void stop() { parts.forEach(BlockDisplay::remove); }
        });
    }
    private static Location flat(Location l) { Location f = l.clone(); f.setYaw(0); f.setPitch(0); return f; }

    // ── The hall changes ──────────────────────────────────────────────────────

    /** The whole hall takes another colour, from the middle outwards, and back after {@code ticks}. {@code over} runs when the rule no longer holds. */
    void rule(Rule r, int ticks, Runnable over) {
        rule = new Scene() {
            int age;
            boolean ended;
            @Override public boolean show() {
                int per = Math.max(60, coloured.size() / 22);
                if (age < ticks) for (int n = 0; n < per && painted < coloured.size(); n++) {
                    Painted p = coloured.get(painted++);
                    Material to = Material.getMaterial(RoundPlan.colour(p.was.getMaterial().name(), r));
                    if (to != null && p.block.getType() == p.was.getMaterial()) p.block.setType(to, false);
                } else {
                    if (!ended) { ended = true; over.run(); }
                    for (int n = 0; n < per && painted > 0; n++) back(coloured.get(--painted));
                }
                age += STEP;
                return age < ticks || painted > 0;
            }
            @Override public void stop() { while (painted > 0) back(coloured.get(--painted)); if (!ended) { ended = true; over.run(); } rule = null; }
            private void back(Painted p) { if (!p.block.isEmpty()) p.block.setBlockData(p.was, false); }
        };
        add(rule);
        fx.shockwave(mid.clone().add(0, 0.05, 0), 30, 44, Material.WHITE_CONCRETE);
        for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.5f);
    }

    /** The light goes out, one quarter of the hall after the other; the shots are then the only light. */
    void dark(int ticks) {
        List<List<Block>> zones = new ArrayList<>();
        for (int i = 0; i < 4; i++) zones.add(new ArrayList<>());
        for (Block b : lamps) zones.get((b.getX() > mid.getX() ? 1 : 0) ^ (b.getZ() > mid.getZ() ? 3 : 0)).add(b);
        Collections.rotate(zones, rnd.nextInt(4));
        dark = new Scene() {
            final Map<Block, BlockData> out = new LinkedHashMap<>();
            final List<Block> order = new ArrayList<>();
            int age, next;
            @Override public boolean show() {
                if (age % 30 == 0 && age < 120) {
                    List<Block> z = zones.get(age / 30);
                    order.addAll(z);
                    for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f + age / 30 * 0.1f);
                }
                if (age == 90) isDark = true;
                if (age < ticks) for (int n = 0; n < 260 && next < order.size(); n++) {
                    Block b = order.get(next++);
                    if (!LAMPS.contains(b.getType())) continue;
                    out.put(b, b.getBlockData());
                    b.setType(Material.BLACK_CONCRETE, false);
                } else {
                    if (isDark) { isDark = false; for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f); }
                    var it = out.entrySet().iterator();
                    for (int n = 0; n < 400 && it.hasNext(); n++) { var e = it.next(); e.getKey().setBlockData(e.getValue(), false); it.remove(); }
                }
                age += STEP;
                return age < ticks || !out.isEmpty();
            }
            @Override public void stop() { out.forEach((b, d) -> b.setBlockData(d, false)); out.clear(); isDark = false; dark = null; }
        };
        add(dark);
    }

    /** The world stutters: for the eyes of the players parts of the hall disappear or turn into missing pictures; nothing really changes. */
    void glitch(int ticks) {
        add(new Scene() {
            final Map<Block, Boolean> gone = new HashMap<>();
            final List<BlockDisplay> errors = new ArrayList<>();
            final List<Player> touched = new ArrayList<>(w.getPlayers());
            int age;
            @Override public boolean show() {
                int beat = age % 16;
                if (beat == 0) {
                    for (int k = 0; k < 7 && !loose.isEmpty(); k++) tear();
                    send(false);
                    for (Player p : touched) if (p.isOnline()) {
                        p.setPlayerTime(rnd.nextBoolean() ? 6000 : 18000, false);
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 1f, 0.5f + rnd.nextFloat());
                        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 0.5f, 2f);
                    }
                }
                if (beat == 10) mend();
                age += STEP;
                return age < ticks;
            }
            private void tear() {
                Block b = loose.get(rnd.nextInt(loose.size()));
                for (Player p : alive.get()) if (p.getLocation().distanceSquared(b.getLocation()) < 36) return;      // not where somebody can walk into it
                int r = 1 + rnd.nextInt(3);
                for (int x = -r; x <= r; x++) for (int y = -1; y <= 2; y++) for (int z = -r; z <= r; z++) {
                    Block c = b.getRelative(x, y, z);
                    if (c.getY() > floor + 2 && !c.isEmpty() && c.getRelative(0, 1, 0).getType().isSolid()) gone.put(c, true);
                }
                for (int i = 0; i < 2; i++) {
                    BlockDisplay d = Boxes.block(b.getLocation().add(0.5, 0.5, 0.5), i == 0 ? Material.MAGENTA_CONCRETE : Material.BLACK_CONCRETE);
                    Boxes.put(d, i * 0.9 - 0.4, 0, 0, new Quaternionf(), 0.9, 1.8, 2 * r, 0);
                    errors.add(d);
                }
            }
            /** {@code real}: as it is, otherwise as air. */
            private void send(boolean real) {
                Map<io.papermc.paper.math.Position, BlockData> m = new HashMap<>();
                BlockData air = Material.AIR.createBlockData();
                for (Block b : gone.keySet()) m.put(io.papermc.paper.math.Position.block(b.getLocation()), real ? b.getBlockData() : air);
                if (!m.isEmpty()) for (Player p : touched) if (p.isOnline() && p.getWorld() == w) p.sendMultiBlockChange(m);
            }
            private void mend() { send(true); gone.clear(); errors.forEach(BlockDisplay::remove); errors.clear(); }
            @Override public void stop() { mend(); for (Player p : touched) if (p.isOnline()) p.resetPlayerTime(); }
        });
    }

    // ── The train ─────────────────────────────────────────────────────────────

    /** A train of light comes out of one wall and disappears in the other. Whoever is in its lane flies. */
    void train() {
        if (!scanned) return;
        int row = RoundPlan.lane(rows, rows.length / 2, 6), column = RoundPlan.lane(columns, columns.length / 2, 6);
        boolean alongX = column < 0 || row >= 0 && rows[row - 1] + rows[row] + rows[row + 1] <= columns[column - 1] + columns[column] + columns[column + 1];
        if ((alongX ? row : column) < 0) return;
        double half = (alongX ? x2 - x1 : z2 - z1) / 2.0, side = alongX ? z1 + row + 0.5 : x1 + column + 0.5;
        int way = rnd.nextBoolean() ? 1 : -1;
        Location at = alongX ? new Location(w, mid.getX(), floor, side) : new Location(w, side, floor, mid.getZ());
        Quaternionf turn = new Quaternionf().rotateY((float) (alongX ? Math.PI / 2 : 0));      // its length is its own z
        add(new Scene() {
            final List<BlockDisplay> all = new ArrayList<>(), rails = new ArrayList<>(), wagons = new ArrayList<>();
            final List<double[]> shape = new ArrayList<>();                                // side, height, along, and the three sizes
            final Map<UUID, Integer> hit = new HashMap<>();
            final double speed = 1.5, longest = 38;
            final int warn = 70;
            double pos = -half - longest - 2;
            int age;
            private BlockDisplay put(Material m, double s, double y, double along, double wide, double high, double deep, int ticks, BlockDisplay d) {
                if (d == null) { d = Boxes.block(at, m); d.setViewRange(4); all.add(d); }
                Vector3f p = turn.transform(new Vector3f((float) s, (float) y, (float) along));
                Boxes.put(d, p.x, p.y, p.z, turn, wide, high, deep, ticks);
                return d;
            }
            private void part(Material m, double s, double y, double along, double wide, double high, double deep) { BlockDisplay d = Boxes.block(at, m); d.setViewRange(4); all.add(d); wagons.add(d); shape.add(new double[]{s, y, along, wide, high, deep}); }
            @Override public boolean show() {
                if (age == 0) {
                    for (int s = -1; s <= 1; s += 2) rails.add(put(Material.YELLOW_CONCRETE, s * 1.1, 0.03, 0, 0.25, 0.05, half * 2, 0, null));
                    for (int e = -1; e <= 1; e += 2) {                                      // the gates in the walls
                        put(Material.BLACK_CONCRETE, 0, 2, e * (half + 0.4), 4.2, 4, 0.3, 8, null);
                        for (int s = -1; s <= 1; s += 2) put(Material.YELLOW_CONCRETE, s * 2.2, 2.1, e * (half + 0.3), 0.3, 4.4, 0.6, 8, null);
                        put(Material.YELLOW_CONCRETE, 0, 4.3, e * (half + 0.3), 4.7, 0.3, 0.6, 8, null);
                    }
                }
                if (age < warn) {
                    if (age % 10 == 0) for (BlockDisplay d : rails) d.setBlock((age % 20 == 0 ? Material.RED_CONCRETE : Material.YELLOW_CONCRETE).createBlockData());
                    if (age % 20 == 0) for (Player p : w.getPlayers()) p.playSound(at, Sound.BLOCK_NOTE_BLOCK_BELL, 4f, age % 40 == 0 ? 1f : 0.8f);
                    age += STEP;
                    return true;
                }
                if (age == warn) {
                    build();
                    for (Player p : w.getPlayers()) p.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 4f, 1.6f);
                }
                pos += speed * STEP;
                for (int i = 0; i < wagons.size(); i++) {
                    double[] s = shape.get(i);
                    double along = pos + s[2], far = Math.max(0, Math.abs(along) - half - 0.5);
                    boolean in = far < s[5] / 2;                                            // only the part inside the hall is there
                    if (!in) { if (wagons.get(i).getTransformation().getScale().x > 0.01f) Boxes.hide(wagons.get(i)); continue; }
                    put(null, s[0], s[1], way * along, s[3], s[4], s[5], wagons.get(i).getTransformation().getScale().x > 0.01f ? STEP : 0, wagons.get(i));
                }
                if (age % 8 == 0) w.playSound(at.clone().add(alongX ? way * pos : 0, 1, alongX ? 0 : way * pos), Sound.ENTITY_MINECART_RIDING, 2f, 1.4f);
                for (Player p : alive.get()) {
                    Location l = p.getLocation();
                    if (l.getWorld() != w) continue;
                    double along = way * (alongX ? l.getX() - at.getX() : l.getZ() - at.getZ()), off = alongX ? l.getZ() - at.getZ() : l.getX() - at.getX(), up = l.getY() - floor;
                    if (Math.abs(off) > 1.9 || up > 3.6 || up < -1 || along < pos - 1 || along > pos + longest + 2 || hit.getOrDefault(p.getUniqueId(), -99) > age - 30) continue;
                    hit.put(p.getUniqueId(), age);
                    double s = off >= 0 ? 0.9 : -0.9, f = way * 0.9;
                    plugin.getGameManagerV2().launch(p, alongX ? f : s, 0.85, alongX ? s : f);
                    w.playSound(l, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.5f, 0.6f);
                    fx.sparks(l.add(0, 1, 0), 20);
                }
                age += STEP;
                return pos < half + 4;
            }
            private void build() {
                for (int k = 0; k < 4; k++) {
                    double z = longest - 4.5 - k * 9.5;                                     // the first wagon is in front
                    Material glow = k % 2 == 0 ? Material.LIGHT_BLUE_CONCRETE : Material.ORANGE_CONCRETE;
                    part(Material.BLACK_CONCRETE, 0, 1.7, z, 2.8, 2.6, 8.6);
                    part(glow, 0, 0.45, z, 3, 0.2, 8.8);
                    part(glow, 0, 3.1, z, 2.2, 0.2, 8.8);
                    part(Material.WHITE_CONCRETE, 0, 2.2, z, 2.9, 0.7, 7.4);
                }
                part(Material.LIGHT_BLUE_CONCRETE, 0, 1.3, longest, 2.4, 1.6, 1.4);
                part(Material.WHITE_CONCRETE, 0, 1.1, longest + 0.8, 1.6, 0.5, 0.3);
            }
            @Override public void stop() { all.forEach(Display::remove); }
        });
    }

    // For the checks.
    int lampsNow() { return lamps.size(); }
    int colouredNow() { return coloured.size(); }
    int paintedNow() { return painted; }
    int linesNow() { return circuits.size(); }
    int looseNow() { return loose.size(); }
    int glowsNow() { return glows.size(); }
}
