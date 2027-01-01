package nl.kmc.kmccore.presentation.opening;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import nl.kmc.kmccore.presentation.NightSky;
import nl.kmc.kmccore.presentation.opening.ShowMusic.Part;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What happens around the fireworks of the official start: night, searchlights, a few hundred light drones that tell the story of the KMC in four
 * pictures, and music. The fireworks are the show {@code kmc-start} of the Pyro Engine; both are written on the bars of {@link ShowMusic}:
 *
 * <pre>
 *   0  zero: everything opens        7  the drones          19  the build-up
 *  27  darkness and a heartbeat     28  the finale          37  the last gold comes down
 * </pre>
 */
public final class GrandShow {

    /** The countdown, and the show after it. */
    public static final int COUNTDOWN = 200, TICKS = ShowMusic.END * ShowMusic.BAR;

    private static final int PICTURE_BARS = 3, FLY = 32, BEAMS = 8;
    private static final double HEIGHT = 27;
    private static final float SIZE = 0.8f, BEAM = 70;

    private final KMCCore plugin;
    private final Location middle;
    private final List<BlockDisplay> drones = new ArrayList<>(), beams = new ArrayList<>();
    private final Random rnd = new Random(5);
    private NightSky night;
    private BukkitTask task;
    private int tick;
    private List<DroneShapes.Dot> picture;

    private GrandShow(KMCCore plugin, Location middle) {
        this.plugin = plugin;
        this.middle = middle.clone();
        this.middle.setPitch(0);
    }

    /** Starts together with the countdown. @param middle where the fireworks stand, looking at the audience; null = nothing to see */
    public static GrandShow start(KMCCore plugin, Location middle) {
        if (middle == null || middle.getWorld() == null || !plugin.getConfig().getBoolean("opening-show.enabled", true)) return null;
        GrandShow s = new GrandShow(plugin, middle);
        if (s.on("night")) s.night = NightSky.fall(plugin, middle.getWorld());
        s.task = Bukkit.getScheduler().runTaskTimer(plugin, s::step, 1, 1);
        return s;
    }

    private boolean on(String part) { return plugin.getConfig().getBoolean("opening-show." + part, true); }

    /** Over, or skipped: nothing stays behind. */
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        drones.forEach(BlockDisplay::remove);
        beams.forEach(BlockDisplay::remove);
        drones.clear();
        beams.clear();
        if (night != null) night.day();
        night = null;
    }

    private void step() {
        int t = tick++ - COUNTDOWN;
        if (t >= TICKS) { stop(); return; }
        if (t == -40 && on("beams")) for (int i = 0; i < BEAMS; i++) beams.add(beam(i));
        if (t < 0) return;
        int bar = t / ShowMusic.BAR, in = t % ShowMusic.BAR;
        if (t % ShowMusic.STEP == 0 && on("music")) {
            List<ShowMusic.Note> notes = ShowMusic.at(t / ShowMusic.STEP);
            for (Player p : middle.getWorld().getPlayers()) for (ShowMusic.Note n : notes) p.playSound(p.getLocation(), n.sound(), n.volume(), n.pitch());
        }
        if (in == 0 && !beams.isEmpty()) sweep(bar);
        else if (in == ShowMusic.BAR / 2 && !beams.isEmpty() && ShowMusic.part(bar) == Part.FINALE) sweep(bar);
        if (t == ShowMusic.OVER * ShowMusic.BAR + ShowMusic.BAR / 2) nl.kmc.kmccore.music.KmcTune.play(plugin, nl.kmc.kmccore.music.KmcTune.Way.FULL, 1);
        if (on("drones")) drones(t - ShowMusic.DRONES * ShowMusic.BAR);
    }

    // ── Searchlights ──────────────────────────────────────────────────────────

    private static final Material[] LIGHT = {Material.WHITE_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS, Material.YELLOW_STAINED_GLASS, Material.MAGENTA_STAINED_GLASS};

    private BlockDisplay beam(int i) {
        double x = (i - (BEAMS - 1) / 2.0) * 8;
        return CeremonyCameras.ahead(middle, -4, x).getWorld().spawn(flat(CeremonyCameras.ahead(middle, -4, x)), BlockDisplay.class, d -> {
            base(d);
            d.setBlock(LIGHT[0].createBlockData());
            d.setTransformation(ray(0, 0, 0.01f));
        });
    }

    /** Every bar the lights swing to a new place: gathered under the drones, crossing in the build-up, gone in the silence. */
    private void sweep(int bar) {
        Part part = ShowMusic.part(bar);
        for (int i = 0; i < beams.size(); i++) {
            double side = (i - (BEAMS - 1) / 2.0) / ((BEAMS - 1) / 2.0), wave = bar % 2 == 0 ? 1 : -1;
            double lean = switch (part) {
                case OPEN -> side * 40 + wave * 12;
                case DRONES -> side * (bar % 4 < 2 ? 55 : 68);
                case BUILD -> -side * 30 + wave * (i % 2 == 0 ? 22 : -22);
                case FINALE -> side * 25 + (rnd.nextDouble() - 0.5) * 70;
                default -> side * 60;
            };
            boolean lit = part != Part.SILENCE && part != Part.OVER;
            BlockDisplay d = beams.get(i);
            Material m = part == Part.DRONES ? LIGHT[1] : part == Part.OPEN ? LIGHT[0] : LIGHT[(i + bar) % LIGHT.length];
            if (d.getBlock().getMaterial() != m) d.setBlock(m.createBlockData());
            move(d, ray(lean, part == Part.DRONES ? -25 : -8 - 10 * Math.abs(side), lit ? BEAM : 0.01f), part == Part.FINALE ? ShowMusic.BAR / 2 : lit ? ShowMusic.BAR - 4 : 4);
        }
    }

    /** A thin ray from the ground: {@code lean} degrees to the right (for the audience), {@code tilt} degrees towards them. */
    private Transformation ray(double lean, double tilt, float length) {
        double yaw = Math.toRadians(middle.getYaw());
        // the axes as the audience sees them: right and towards them
        Vector3f right = new Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw)), near = new Vector3f((float) -Math.sin(yaw), 0, (float) Math.cos(yaw));
        double a = Math.toRadians(lean), b = Math.toRadians(tilt);
        Vector3f way = new Vector3f(0, (float) Math.cos(a), 0).add(new Vector3f(right).mul((float) Math.sin(a))).add(new Vector3f(near).mul((float) Math.tan(b) * (float) Math.cos(a))).normalize();
        Quaternionf turn = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way);
        float w = length < 1 ? 0.01f : 0.45f;
        return new Transformation(turn.transform(new Vector3f(-w / 2, 0, -w / 2)), turn, new Vector3f(w, length, w), new Quaternionf());
    }

    // ── Drones ────────────────────────────────────────────────────────────────

    private void drones(int t) {
        int length = PICTURE_BARS * ShowMusic.BAR, last = DroneShapes.PICTURES.size() * length;
        if (t == -20) launch();
        if (drones.isEmpty()) return;
        if (t >= 0 && t < last) {
            int in = t % length;
            if (in == 0) picture = DroneShapes.picture(t / length);
            if (in < 8) form(in, 0, FLY, true);                                        // a few at a time, so they stream to their places
            else if (in >= 40 && (in - 40) % 40 == 0) for (int i = 0; i < 8; i++) form(i, (in / 40) % 2 == 1 ? 0.3 : -0.3, 40, false);      // the picture turns
        } else if (t >= last && t < last + 8) scatter(t - last);
        else if (t == last + 60) { drones.forEach(BlockDisplay::remove); drones.clear(); }
    }

    private void launch() {
        for (int i = 0; i < DroneShapes.DRONES; i++) {
            double x = (i / (double) (DroneShapes.DRONES - 1) - 0.5) * 50;
            float z = (i % 5) * 1.2f;
            drones.add(middle.getWorld().spawn(flat(middle), BlockDisplay.class, d -> {
                base(d);
                d.setBlock(Material.WHITE_CONCRETE.createBlockData());
                d.setTransformation(cube(offset(x, 0.3, -z), 0.25f));
            }));
        }
    }

    /** One eighth of the drones goes to its place in the picture, which is turned {@code angle} radians. */
    private void form(int part, double angle, int ticks, boolean color) {
        for (int i = part; i < drones.size(); i += 8) {
            DroneShapes.Dot dot = picture.get(i);
            BlockDisplay d = drones.get(i);
            if (color) d.setBlock(color(dot.color()).createBlockData());
            move(d, cube(offset(dot.x() * Math.cos(angle), HEIGHT + dot.y(), dot.x() * Math.sin(angle)), SIZE), ticks);
        }
    }

    /** The end of the pictures: like a firework, in all directions. */
    private void scatter(int part) {
        for (int i = part; i < drones.size(); i += 8) {
            double a = rnd.nextDouble() * Math.PI * 2, up = rnd.nextDouble() * 2 - 1, r = 45 + rnd.nextDouble() * 20, flat = Math.sqrt(1 - up * up);
            move(drones.get(i), cube(offset(Math.cos(a) * flat * r, HEIGHT + up * r * 0.6, Math.sin(a) * flat * r * 0.6), 0.02f), 34);
        }
    }

    /** From blocks to the right (for the audience), up and towards them, to blocks in the world. */
    private Vector3f offset(double x, double y, double near) {
        double yaw = Math.toRadians(middle.getYaw());
        return new Vector3f((float) (Math.cos(yaw) * x - Math.sin(yaw) * near), (float) y, (float) (Math.sin(yaw) * x + Math.cos(yaw) * near));
    }

    private static Material color(char c) {
        return switch (c) {
            case 'R' -> Material.RED_CONCRETE;
            case 'B' -> Material.LIGHT_BLUE_CONCRETE;
            case 'G' -> Material.LIME_CONCRETE;
            case 'N' -> Material.BROWN_CONCRETE;
            case 'Y' -> Material.YELLOW_CONCRETE;
            case 'O' -> Material.ORANGE_CONCRETE;
            default -> Material.WHITE_CONCRETE;
        };
    }

    // ── Displays ──────────────────────────────────────────────────────────────

    private static Location flat(Location l) { Location c = l.clone(); c.setYaw(0); c.setPitch(0); return c; }

    private static Transformation cube(Vector3f at, float size) {
        return new Transformation(at.sub(size / 2, size / 2, size / 2), new Quaternionf(), new Vector3f(size), new Quaternionf());
    }

    private static void base(Display d) {
        d.setPersistent(false);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setViewRange(6);
        d.setShadowRadius(0);
    }

    private static void move(BlockDisplay d, Transformation to, int ticks) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(to);
    }
}
