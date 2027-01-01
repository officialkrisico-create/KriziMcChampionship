package nl.kmc.kmccore.show;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.lobby.living.Figure;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The way to the next game: the world folds shut around every player like a box, and in the arena it opens again. Everybody sees only his own
 * box, so the teleport itself is never seen. Every game has its own colours and its own way of closing ({@link GameStyle}).
 */
public final class WorldBox {

    static final int STEP = 2, CLOSE = 30, DARK = 8, OPEN = 30;
    /** So long the box waits for the teleport of a game, which may take a moment. */
    static final int WAIT = 50;

    private final class Box {
        final Player who;
        final List<BlockDisplay> parts = new ArrayList<>();
        Location at;

        Box(Player p) { who = p; }

        void build(double k) {
            remove();
            at = who.getLocation();
            for (int f = 0; f < BoxMath.FACES; f++) for (int s = 0; s < strips; s++) {
                BlockDisplay d = Boxes.block(at, material(f, s));
                d.setVisibleByDefault(false);
                d.addScoreboardTag(Figure.TAG);
                d.setTeleportDuration(2);
                who.showEntity(plugin, d);
                parts.add(d);
            }
            pose(k, 0);
        }

        void pose(double k, int ticks) {
            int i = 0;
            for (int f = 0; f < BoxMath.FACES; f++) for (int s = 0; s < strips; s++) {
                var q = BoxMath.pose(style.move(), f, s, strips, BoxMath.own(f, s, strips, k));
                Boxes.put(parts.get(i++), q.middle().x, q.middle().y, q.middle().z, q.turn(), q.sx(), q.sy(), q.sz(), ticks);
            }
        }

        /** The box goes along with who is in it. @return whether the player was somewhere else entirely */
        boolean follow(double k) {
            Location now = who.getLocation();
            if (now.getWorld() != at.getWorld() || now.distanceSquared(at) > 36) { build(k); return true; }
            if (now.distanceSquared(at) > 0.002) {
                at = now;
                Location flat = now.clone();
                flat.setYaw(0);
                flat.setPitch(0);
                for (BlockDisplay d : parts) d.teleport(flat);
            }
            return false;
        }

        void remove() { parts.forEach(BlockDisplay::remove); parts.clear(); }
    }

    private final KMCCore plugin;
    private final GameStyle style;
    private final int strips;
    private final List<Box> boxes = new ArrayList<>();
    private final Runnable launch, over;
    private BukkitTask task;
    private int t, opening = -1;
    private boolean launched;

    /**
     * @param launch starts the game (it teleports everybody); called when it is dark
     * @param closed what every player gets to see when his box has just closed
     */
    WorldBox(KMCCore plugin, GameStyle style, List<Player> who, Consumer<Player> closed, Runnable launch, Runnable over) {
        this.plugin = plugin;
        this.style = style;
        this.launch = launch;
        this.over = over;
        this.strips = who.size() > 16 ? 3 : 4;
        for (Player p : who) boxes.add(new Box(p));
        this.closed = closed;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, STEP);
    }

    private final Consumer<Player> closed;

    private Material material(int face, int strip) {
        if (face >= BoxMath.FLOOR) return strip % 2 == 0 ? style.dark() : Material.BLACK_CONCRETE;
        return (face + strip) % 3 == 0 ? style.light() : (face + strip) % 3 == 1 ? style.main() : style.dark();
    }

    private void tick() {
        try { step(); }
        catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "[Show] the box stopped", e);
            go();                                                  // the game always starts
            stop();
        }
    }

    private void go() { if (!launched) { launched = true; launch.run(); } }

    private void step() {
        boxes.removeIf(b -> { if (b.who.isOnline()) return false; b.remove(); return true; });
        t += STEP;
        double k = opening >= 0 ? 1 - Math.min(1, (t - opening) / (double) OPEN) : Math.min(1, t / (double) CLOSE);
        boolean moved = false;
        for (Box b : boxes) {
            if (b.parts.isEmpty()) b.build(0);
            moved |= b.follow(k);
            if (t <= CLOSE || opening >= 0) b.pose(k, STEP);
        }
        if (t <= CLOSE) { if (t % 6 == 0) sound(tap(), 0.7f, 0.6f + t * 0.02f); }
        if (t == CLOSE + STEP) for (Box b : boxes) { sound(b.who, Sound.BLOCK_IRON_DOOR_CLOSE, 1f, 0.5f); closed.accept(b.who); }
        if (t >= CLOSE + DARK && !launched) { go(); went = t; return; }
        if (!launched) return;
        if (moved) { arrived = true; went = t; }
        if (opening < 0 && (arrived && t - went >= DARK || t - went >= WAIT)) {
            opening = t;
            for (Box b : boxes) { sound(b.who, Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.7f); sound(b.who, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.5f, 1.2f); }
        }
        if (opening >= 0 && t - opening >= OPEN + STEP) stop();
    }

    private int went;
    private boolean arrived;

    private Sound tap() {
        return switch (style.move()) {
            case FOLD -> Sound.BLOCK_WOODEN_DOOR_CLOSE;
            case SLIDE -> Sound.BLOCK_PISTON_EXTEND;
            case RISE -> Sound.BLOCK_STONE_PLACE;
            case BLINDS -> Sound.BLOCK_IRON_TRAPDOOR_CLOSE;
            case DROP -> Sound.BLOCK_ANVIL_LAND;
            case SWIRL -> Sound.ENTITY_PHANTOM_FLAP;
        };
    }

    private void sound(Sound s, float volume, float pitch) { for (Box b : boxes) sound(b.who, s, volume * (s == Sound.BLOCK_ANVIL_LAND ? 0.3f : 1), Math.min(2, pitch)); }

    private static void sound(Player p, Sound s, float volume, float pitch) { p.playSound(p, s, volume, pitch); }

    public int size() { int n = 0; for (Box b : boxes) n += b.parts.size(); return n; }

    /** Everything away at once. A game that had not started yet is not started any more. */
    void stop() {
        launched = true;
        if (task == null) return;
        task.cancel();
        task = null;
        boxes.forEach(Box::remove);
        over.run();
    }
}
