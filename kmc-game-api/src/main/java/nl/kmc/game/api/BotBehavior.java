package nl.kmc.game.api;

import nl.kmc.game.api.BotBrain.Mode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Makes {@link FakePlayerSpawner} bots do something: walk around, follow a real player, jump and hit whoever is close, so games like
 * TNT Tag, Quake or Knockout can be tested alone. A bot has no client, so it is moved by small teleports along the ground (it
 * will not walk into walls, and by default not off the edge) and a jump is an arc of teleports. {@code /kmcbot act <mode>} sets the mode.
 */
public final class BotBehavior {

    private static final class State {
        Mode mode = Mode.IDLE;
        double heading;
        int jumpT;
        double baseY = Double.NaN;
        final int offset;
        State(int offset) { this.offset = offset; }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Random RND = new Random();
    private static BukkitTask task;
    private static long tick;

    private BotBehavior() { }

    /** Sets the mode of one bot; {@code IDLE} stops it. */
    public static void set(JavaPlugin plugin, Player bot, Mode mode) {
        if (!FakePlayerSpawner.isBot(bot)) return;
        State s = STATES.computeIfAbsent(bot.getUniqueId(), id -> new State(RND.nextInt(20)));
        s.mode = mode;
        s.heading = RND.nextDouble() * Math.PI * 2;
        s.baseY = Double.NaN;
        s.jumpT = 0;
        if (mode == Mode.IDLE) STATES.remove(bot.getUniqueId());
        if (!STATES.isEmpty()) start(plugin); else stopIfIdle();
    }

    public static Mode modeOf(Player bot) {
        State s = bot == null ? null : STATES.get(bot.getUniqueId());
        return s == null ? Mode.IDLE : s.mode;
    }

    private static void start(JavaPlugin plugin) {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin, BotBehavior::run, 1L, 1L);
    }

    private static void stopIfIdle() {
        if (STATES.isEmpty() && task != null) { task.cancel(); task = null; }
    }

    private static void run() {
        tick++;
        for (var it = new ArrayList<>(STATES.entrySet()).iterator(); it.hasNext(); ) {
            var e = it.next();
            Player bot = Bukkit.getPlayer(e.getKey());
            if (bot == null || !FakePlayerSpawner.isBot(bot)) { STATES.remove(e.getKey()); continue; }
            if (bot.isDead() || nl.kmc.core.Ghosts.isOut(bot)) continue;               // out of the game: stays where it is
            try { act(bot, e.getValue()); } catch (RuntimeException ex) { /* a teleport a game cancels: try again next step */ }
        }
        stopIfIdle();
    }

    private static void act(Player bot, State s) {
        Location here = bot.getLocation();
        if (Double.isNaN(s.baseY)) s.baseY = here.getY();

        if (s.mode.jumps && s.jumpT == 0 && BotBrain.due(tick, 40, s.offset) && RND.nextInt(3) != 0) s.jumpT = 1;
        else if (s.jumpT > 0) s.jumpT = s.jumpT + 1 >= BotBrain.JUMP_TICKS ? 0 : s.jumpT + 1;

        double x = here.getX(), z = here.getZ();
        if (s.mode.walks && BotBrain.due(tick, BotBrain.STEP_TICKS, s.offset)) {
            if (s.mode == Mode.FOLLOW) {
                Player target = nearestReal(bot, 60);
                if (target != null) s.heading = BotBrain.headingTo(x, z, target.getLocation().getX(), target.getLocation().getZ());
            } else {
                s.heading = BotBrain.wander(s.heading, RND, 0.06);
            }
            boolean follow = s.mode == Mode.FOLLOW;
            Player t = follow ? nearestReal(bot, 60) : null;
            if (!(follow && t != null && t.getLocation().distanceSquared(here) < 4)) {       // close enough to the one it follows: stand still
                double[] n = BotBrain.step(x, z, s.heading, BotBrain.STEP_LENGTH);
                double ground = groundAt(here.getWorld(), n[0], n[1], s.baseY, s.mode.ignoresEdges);
                if (Double.isNaN(ground)) s.heading += Math.PI * (0.5 + RND.nextDouble() * 0.5);    // wall or edge: turn away
                else { x = n[0]; z = n[1]; s.baseY = ground; }
            }
        }

        double y = s.baseY + BotBrain.jumpOffset(s.jumpT);
        float yaw = s.mode.walks ? BotBrain.yawTo(Math.cos(s.heading), Math.sin(s.heading)) : here.getYaw();
        if (s.mode.hits && BotBrain.due(tick, 12, s.offset)) {
            Player victim = nearestOther(bot, 3.2);
            if (victim != null) {
                yaw = BotBrain.yawTo(victim.getLocation().getX() - x, victim.getLocation().getZ() - z);
                bot.swingMainHand();
                bot.attack(victim);
            }
        }
        if (s.mode.walks || s.jumpT > 0 || s.mode.hits) {
            Location to = new Location(here.getWorld(), x, y, z, yaw, here.getPitch());
            if (to.distanceSquared(here) > 1e-6 || Math.abs(to.getYaw() - here.getYaw()) > 0.5) bot.teleport(to);
        }
    }

    /** The y of the ground at (x, z) for a bot standing at {@code fromY}, or NaN when it cannot go there (a wall, or an edge when not ignored). */
    private static double groundAt(World w, double x, double z, double fromY, boolean ignoreEdges) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        for (int y = (int) Math.floor(fromY) + 1; y >= (int) Math.floor(fromY) - (ignoreEdges ? 40 : 1); y--) {
            Block b = w.getBlockAt(bx, y, bz);
            if (b.isPassable()) continue;
            double top = b.getBoundingBox().getMaxY();
            if (top - fromY > 1.25) return Double.NaN;                                   // too high to step up: a wall
            if (!w.getBlockAt(bx, (int) Math.floor(top + 0.01), bz).isPassable()
                    || !w.getBlockAt(bx, (int) Math.floor(top + 0.01) + 1, bz).isPassable()) return Double.NaN;   // no room for the bot
            return top;
        }
        return ignoreEdges ? fromY - 3 : Double.NaN;        // nothing below: for a bot that may fall, just let it step into the air
    }

    private static Player nearestReal(Player bot, double max) {
        Player best = null;
        double bd = max * max;
        for (Player p : bot.getWorld().getPlayers()) {
            if (p == bot || FakePlayerSpawner.isBot(p)) continue;
            double d = p.getLocation().distanceSquared(bot.getLocation());
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    private static Player nearestOther(Player bot, double max) {
        Player best = null;
        double bd = max * max;
        for (Entity en : bot.getNearbyEntities(max, max, max)) {
            if (!(en instanceof Player p) || p.isDead()) continue;
            double d = p.getLocation().distanceSquared(bot.getLocation());
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }
}
