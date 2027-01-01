package nl.kmc.tnttag.managers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import nl.kmc.game.api.arcade.TemporaryBlocks;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.fx.Impulse;
import nl.kmc.tnttag.TNTTagPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The pictures of TNT Tag: the clock above the city, mushroom clouds, names of smoke, breaking windows, the siren and the thunderstorm. */
final class TagShow {

    private static final int STEP = 2;
    private static final Set<Material> LAMPS = Set.of(Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.GLOWSTONE, Material.REDSTONE_LAMP);
    private static final Material[] FIRE = {Material.ORANGE_CONCRETE, Material.YELLOW_CONCRETE, Material.MAGMA_BLOCK, Material.SHROOMLIGHT}, SMOKE = {Material.GRAY_CONCRETE, Material.LIGHT_GRAY_CONCRETE, Material.GRAY_WOOL, Material.LIGHT_GRAY_WOOL};

    private interface Scene { /** @return false when it is over */ boolean show(); void stop(); }

    private final TNTTagPlugin plugin;
    private final BooleanSupplier paused;
    private final Supplier<List<Player>> alive;
    private final Location mid;
    private final World w;
    final Effects fx;
    private final Random rnd = new Random();
    private final List<Scene> scenes = new ArrayList<>(), fresh = new ArrayList<>();
    private final TemporaryBlocks broken = new TemporaryBlocks(), dark = new TemporaryBlocks();
    private final List<Block> lamps = new ArrayList<>();
    private final BukkitTask task;
    private final Clock clock;

    TagShow(TNTTagPlugin plugin, BooleanSupplier paused, Supplier<List<Player>> alive, Location middle) {
        this.plugin = plugin;
        this.paused = paused;
        this.alive = alive;
        mid = middle.clone();
        w = mid.getWorld();
        fx = new Effects(plugin, paused);
        Impulse.works(plugin.getLogger());
        clock = plugin.getConfig().getBoolean("show.clock", true) ? new Clock() : null;
        findLamps();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
    }

    void clear() {
        task.cancel();
        scenes.forEach(Scene::stop);
        fresh.forEach(Scene::stop);
        scenes.clear();
        fresh.clear();
        if (clock != null) clock.all.forEach(BlockDisplay::remove);
        fx.clear();
        dark.restoreAll();
        broken.restoreAll();
    }

    private void tick() {
        if (paused.getAsBoolean()) return;
        scenes.addAll(fresh);
        fresh.clear();
        scenes.removeIf(s -> {
            boolean more;
            try { more = s.show(); } catch (RuntimeException e) { plugin.getLogger().log(java.util.logging.Level.WARNING, "show", e); more = false; }
            if (!more) s.stop();
            return !more;
        });
    }

    // ── The clock ─────────────────────────────────────────────────────────────

    /** Four dials round a dark box, high above the middle. The hand goes round once in a round; in the last ten counts the dials turn red. */
    private final class Clock {
        final Location at = mid.clone().add(0, plugin.getConfig().getDouble("show.clock-height", 34), 0);
        final List<BlockDisplay> all = new ArrayList<>(), dials = new ArrayList<>(), hands = new ArrayList<>();
        boolean red;

        Clock() {
            BlockDisplay box = add(Material.BLACK_CONCRETE);
            Boxes.put(box, 0, 0, 0, new Quaternionf(), 11, 11.6, 11, 0);
            for (int top = -1; top <= 1; top += 2) Boxes.put(add(Material.GOLD_BLOCK), 0, top * 6.1, 0, new Quaternionf(), 12, 0.7, 12, 0);
            for (int i = 0; i < 4; i++) Boxes.put(add(i % 2 == 0 ? Material.GOLD_BLOCK : Material.RED_CONCRETE), 0, 7 + i, 0, new Quaternionf().rotateY((float) Math.PI / 4 * i), 7.5 - i * 1.8, 1.2, 7.5 - i * 1.8, 0);
            for (int f = 0; f < 4; f++) {
                double side = Math.tan(Math.PI / 12);
                for (int k = 0; k < 6; k++) {                                         // six strips make a round dial of twelve sides
                    face(add(Material.GOLD_BLOCK), f, k * Math.PI / 6, 0, 0, 5.53 + k * 0.01, 10.6, 10.6 * side, 0.2, 0);
                    BlockDisplay d = add(Material.WHITE_CONCRETE);
                    dials.add(d);
                    face(d, f, k * Math.PI / 6, 0, 0, 5.62 + k * 0.01, 9.6, 9.6 * side, 0.2, 0);
                }
                for (int h = 0; h < 12; h++) { double a = h * Math.PI / 6; boolean big = h % 3 == 0; face(add(big ? Material.RED_CONCRETE : Material.BLACK_CONCRETE), f, a, 0, 3.85, 5.78, big ? 0.55 : 0.3, big ? 1.1 : 0.7, 0.14, 0); }
                BlockDisplay hand = add(Material.BLACK_CONCRETE);
                hands.add(hand);
                face(hand, f, 0, 0, 1.4, 5.9, 0.4, 4.4, 0.16, 0);
                face(add(Material.GOLD_BLOCK), f, 0, 0, 0, 5.95, 1, 1, 0.25, 0);
            }
        }

        private BlockDisplay add(Material m) { BlockDisplay d = Boxes.block(at, m); d.setViewRange(4); all.add(d); return d; }

        /** A flat box on dial {@code f}, turned {@code a} clockwise round its middle; (x, y) is its place before that turn. */
        private void face(BlockDisplay d, int f, double a, double x, double y, double out, double sx, double sy, double thick, int ticks) {
            Quaternionf q = new Quaternionf().rotateY((float) (f * Math.PI / 2)).rotateZ((float) -a);
            Vector3f p = q.transform(new Vector3f((float) x, (float) y, (float) out));
            Boxes.put(d, p.x, p.y, p.z, q, sx, sy, thick, ticks);
        }

        void second(int left, int total) {
            double a = Math.PI * 2 * (1 - Math.max(0, left) / (double) Math.max(1, total));
            for (int f = 0; f < 4; f++) face(hands.get(f), f, a, 0, 1.4, 5.9, 0.4, 4.4, 0.16, 3);
            boolean now = left <= 10;
            if (now != red) { red = now; for (BlockDisplay d : dials) d.setBlock((red ? Material.RED_CONCRETE : Material.WHITE_CONCRETE).createBlockData()); for (BlockDisplay d : hands) d.setBlock((red ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE).createBlockData()); }
        }
    }

    /** Once a second in a round. */
    void second(int left, int total) {
        if (clock == null) return;
        clock.second(left, total);
        for (Player p : w.getPlayers()) {
            p.playSound(p.getLocation().add(0, 6, 0), left % 2 == 0 ? Sound.BLOCK_WOODEN_BUTTON_CLICK_ON : Sound.BLOCK_WOODEN_BUTTON_CLICK_OFF, left <= 10 ? 1f : 0.5f, 0.6f);
            if (left == 10 || left <= 0) p.playSound(p.getLocation().add(0, 6, 0), Sound.BLOCK_BELL_USE, 1f, left <= 0 ? 0.5f : 0.8f);
        }
    }

    // ── A bomb that goes off ──────────────────────────────────────────────────

    /** The mushroom cloud, the wave that pushes people away, the windows and the name in the sky. */
    void blast(Location at, String name) {
        Location foot = at.clone();
        scenes(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            final boolean[] smoke = new boolean[Mushroom.PARTS];
            int age;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < Mushroom.PARTS; i++) parts.add(Boxes.block(foot, FIRE[i % FIRE.length]));
                double t = (age + STEP) / 76.0;
                for (int i = 0; i < parts.size(); i++) {
                    double[] p = Mushroom.part(i, t);
                    if (!smoke[i] && t > Mushroom.cools(i)) { smoke[i] = true; parts.get(i).setBlock(SMOKE[i % SMOKE.length].createBlockData()); }
                    Boxes.put(parts.get(i), p[0], p[1], p[2], new Quaternionf().rotateXYZ(i + age * 0.03f, i * 2f, age * 0.02f), p[3], p[3], p[3], STEP);
                }
                if (age % 6 == 0 && age < 40) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, foot.clone().add(0, Mushroom.HIGH * Mushroom.grow(t), 0), 6, 2, 0.6, 2, 0.01);
                age += STEP;
                return age < 76;
            }
            @Override public void stop() { parts.forEach(BlockDisplay::remove); }
        });
        fx.shockwave(foot, 15, 18, Material.WHITE_CONCRETE);
        fx.shockwave(foot, 9, 16, Material.ORANGE_CONCRETE);
        fx.crack(foot, 4, 90, Material.MAGMA_BLOCK);
        fx.chunks(foot, List.of(Material.BRICKS, Material.GRAY_CONCRETE, Material.TNT), 16, 2.2, 0.5);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, foot, 1);
        w.playSound(foot, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.6f);
        w.playSound(foot, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.5f);
        double power = plugin.getConfig().getDouble("show.blast-push", 0.6);
        if (power > 0) for (int k = 1; k <= 5; k++) {                                // the wave reaches those far away later
            double from = (k - 1) * 3, to = k * 3;
            fx.later(k * 3, () -> {
                for (Player p : alive.get()) {
                    if (p.getWorld() != w) continue;
                    double x = p.getLocation().getX() - foot.getX(), z = p.getLocation().getZ() - foot.getZ(), d = Math.hypot(x, z);
                    if (d < from || d >= to || d < 0.1 || Math.abs(p.getLocation().getY() - foot.getY()) > 6) continue;
                    double f = power * (1 - d / 18);
                    Impulse.send(p, x / d * f, 0.25 * f + 0.1, z / d * f);
                }
            });
        }
        if (plugin.getConfig().getBoolean("show.windows", true)) windows(foot);
        write(foot.clone().add(0, 17, 0), name);
    }

    /** The glass around the bang breaks from near to far, until the game is over. */
    private void windows(Location at) {
        int reach = 20;
        List<Block> glass = new ArrayList<>();
        Block b = at.getBlock();
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            if (x * x + z * z > reach * reach || !w.isChunkLoaded((b.getX() + x) >> 4, (b.getZ() + z) >> 4)) continue;
            for (int y = -2; y <= 14; y++) {
                Block g = b.getRelative(x, y, z);
                if (isGlass(g.getType()) && !g.getRelative(0, 1, 0).isPassable()) glass.add(g);      // never a pane somebody can stand on
            }
        }
        glass.sort(Comparator.comparingDouble(g -> g.getLocation().distanceSquared(at)));
        if (glass.size() > 160) glass.subList(160, glass.size()).clear();
        if (glass.isEmpty()) return;
        scenes(new Scene() {
            int next, age;
            @Override public boolean show() {
                age += STEP;
                boolean heard = false;
                while (next < glass.size() && glass.get(next).getLocation().distance(at) < age * 1.1) {
                    Block g = glass.get(next++);
                    var data = g.getBlockData();
                    broken.set(g, Material.AIR);
                    Location l = g.getLocation().add(0.5, 0.5, 0.5);
                    w.spawnParticle(Particle.BLOCK, l, 14, 0.4, 0.4, 0.4, 0.1, data);
                    if (next % 14 == 1) fx.chunks(l, List.of(data.getMaterial()), 5, 0.9, 0.25);
                    if (!heard) { heard = true; w.playSound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.7f + rnd.nextFloat() * 0.5f); }
                }
                return next < glass.size();
            }
            @Override public void stop() { }
        });
    }

    static boolean isGlass(Material m) { return m.name().endsWith("GLASS") || m.name().endsWith("GLASS_PANE"); }

    /** Letters of smoke that come up one by one, sway, drift apart and fade. They turn towards everybody who looks. */
    private void write(Location at, String name) {
        int n = name.length();
        if (n == 0) return;
        float size = (float) Math.min(11, 26 / (0.16 * n));
        scenes(new Scene() {
            final List<TextDisplay> letters = new ArrayList<>();
            final double[] sway = new double[n];
            int age;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < n; i++) {
                    String c = name.substring(i, i + 1);
                    sway[i] = rnd.nextDouble() * 6;
                    letters.add(w.spawn(at, TextDisplay.class, d -> {
                        Boxes.common(d);
                        d.setBillboard(Display.Billboard.VERTICAL);
                        d.text(Component.text(c, TextColor.color(0xC4C4C4)));
                        d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                        d.setTextOpacity((byte) 5);
                        Boxes.hide(d);
                    }));
                }
                if (age % 4 == 0) for (int i = 0; i < n; i++) {
                    double own = age - 14 - i * 2;
                    if (own < 0) continue;
                    double in = Math.min(1, own / 12), out = Math.max(0, (age - 74) / 26.0), apart = 1 + out * 0.25;
                    float s = (float) (size * (0.4 + 0.6 * in) * (1 + out * 0.4));
                    TextDisplay d = letters.get(i);
                    d.setInterpolationDelay(0);
                    d.setInterpolationDuration(4);
                    d.setTransformation(new Transformation(new Vector3f((float) ((i - (n - 1) / 2.0) * 0.16 * size * apart), (float) (-2 + 2 * in + age * 0.02 + Math.sin(age * 0.06 + sway[i]) * 0.25), 0),
                            new Quaternionf().rotateZ((float) (Math.sin(age * 0.04 + sway[i]) * 0.08 * (1 + out * 4))), new Vector3f(s), new Quaternionf()));
                    d.setTextOpacity((byte) (int) Math.max(5, 235 * in * (1 - out)));
                }
                if (age == 14) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at, 14, 3, 0.4, 3, 0.005);
                age += STEP;
                return age < 100;
            }
            @Override public void stop() { letters.forEach(TextDisplay::remove); }
        });
    }

    /** A fake bomb: a bang of colour and nobody hurt. */
    void confetti(Location at) {
        Location l = at.clone().add(0, 1, 0);
        List<Material> colours = List.of(Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.MAGENTA_CONCRETE, Material.ORANGE_CONCRETE);
        for (int i = 0; i < 3; i++) fx.chunks(l, colours, 22, 1.8 + i * 0.7, 0.22);
        for (Color c : new Color[]{Color.RED, Color.YELLOW, Color.LIME, Color.AQUA, Color.FUCHSIA, Color.ORANGE}) w.spawnParticle(Particle.DUST, l, 40, 1.6, 1.4, 1.6, 0, new Particle.DustOptions(c, 1.6f));
        w.spawnParticle(Particle.TOTEM_OF_UNDYING, l, 80, 0.4, 0.6, 0.4, 0.5);
        w.playSound(l, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 3f, 1f);
        w.playSound(l, Sound.ENTITY_PLAYER_BURP, 2f, 0.7f);
        fx.shockwave(at, 5, 14, Material.MAGENTA_CONCRETE);
    }

    // ── The siren ─────────────────────────────────────────────────────────────

    /** Two red search lights go round from under the clock. */
    void siren(int ticks) {
        Location at = clock != null ? clock.at.clone().add(0, -7, 0) : mid.clone().add(0, 14, 0);
        scenes(new Scene() {
            final List<BlockDisplay> parts = new ArrayList<>();
            int age;
            @Override public boolean show() {
                if (age == 0) { for (int i = 0; i < 2; i++) { parts.add(Boxes.block(at, Material.RED_STAINED_GLASS)); parts.add(Boxes.block(at, Material.RED_CONCRETE)); } parts.add(Boxes.block(at, Material.REDSTONE_BLOCK)); }
                for (int i = 0; i < 2; i++) {
                    Quaternionf q = new Quaternionf().rotateY((float) (age * 0.09 + i * Math.PI)).rotateX(0.5f);
                    Vector3f p = q.transform(new Vector3f(0, 0, 21));
                    Boxes.put(parts.get(i * 2), p.x, p.y, p.z, q, 3, 3, 42, STEP);
                    Boxes.put(parts.get(i * 2 + 1), p.x, p.y, p.z, q, 0.6, 0.6, 42, STEP);
                }
                Boxes.put(parts.get(4), 0, 0, 0, new Quaternionf().rotateY(age * 0.09f), 2.4, 1.4, 2.4, STEP);
                if (age % 10 == 0) for (Player p : w.getPlayers()) p.playSound(p.getLocation().add(0, 5, 0), Sound.BLOCK_NOTE_BLOCK_BIT, 1f, age % 20 == 0 ? 0.9f : 1.35f);
                age += STEP;
                return age < ticks;
            }
            @Override public void stop() { parts.forEach(BlockDisplay::remove); }
        });
    }

    // ── The thunderstorm ──────────────────────────────────────────────────────

    /** Looks for the lamps of the arena, a few chunks at a time, so they are known when the storm comes. */
    private void findLamps() {
        int reach = (int) Math.min(64, Math.max(30, plugin.getArenaManager().getArena().getBorderRadius() + 16));
        List<int[]> chunks = new ArrayList<>();
        for (int x = (mid.getBlockX() - reach) >> 4; x <= (mid.getBlockX() + reach) >> 4; x++) for (int z = (mid.getBlockZ() - reach) >> 4; z <= (mid.getBlockZ() + reach) >> 4; z++) chunks.add(new int[]{x, z});
        int low = Math.max(w.getMinHeight(), mid.getBlockY() - 8), high = Math.min(w.getMaxHeight() - 1, mid.getBlockY() + 50);
        scenes(new Scene() {
            @Override public boolean show() {
                for (int i = 0; i < 2 && !chunks.isEmpty(); i++) {
                    int[] c = chunks.removeLast();
                    if (!w.isChunkLoaded(c[0], c[1])) continue;
                    var snap = w.getChunkAt(c[0], c[1]).getChunkSnapshot(false, false, false);
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = low; y <= high; y++)
                        if (lamps.size() < 14000 && LAMPS.contains(snap.getBlockType(x, y, z))) lamps.add(w.getBlockAt((c[0] << 4) + x, y, (c[1] << 4) + z));
                }
                return !chunks.isEmpty();
            }
            @Override public void stop() { }
        });
    }

    /** Night, rain and lightning; the lamps go out from one side to the other and come back at the end. */
    void storm(int ticks) {
        lamps.sort(Comparator.comparingInt(Block::getX));
        scenes(new Scene() {
            final List<Player> wet = new ArrayList<>();
            int age, out, strike = 20;
            @Override public boolean show() {
                if (age == 0) for (Player p : w.getPlayers()) { p.setPlayerTime(18000, false); p.setPlayerWeather(org.bukkit.WeatherType.DOWNFALL); wet.add(p); p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f); }
                int want = (int) (lamps.size() * Math.min(1, (age + STEP) / 40.0));
                for (; out < want; out++) { Block b = lamps.get(out); if (LAMPS.contains(b.getType())) dark.set(b, Material.GRAY_CONCRETE); }
                if (age >= strike) {
                    strike = age + 30 + rnd.nextInt(50);
                    double a = rnd.nextDouble() * Math.PI * 2, far = 24 + rnd.nextInt(20);
                    w.strikeLightningEffect(mid.clone().add(Math.cos(a) * far, 16, Math.sin(a) * far));
                }
                age += STEP;
                return age < ticks;
            }
            @Override public void stop() {
                dark.restoreAll();
                for (Player p : wet) { p.resetPlayerTime(); p.resetPlayerWeather(); if (p.isOnline()) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f); }
            }
        });
    }

    private void scenes(Scene s) { fresh.add(s); }
    /** For the checks: what stands or is changed now. */
    int lamps() { return lamps.size(); }
    int darkNow() { return dark.size(); }
    int brokenNow() { return broken.size(); }
}
