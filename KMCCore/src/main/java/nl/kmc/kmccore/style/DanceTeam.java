package nl.kmc.kmccore.style;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.lobby.living.Figure;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.scheduler.BukkitTask;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A team that dances on a floor of lights: doubles of the players, each with his own victory dance. Doubles, because the winners themselves are
 * watching it through the camera like everybody else.
 */
public final class DanceTeam {

    private static final int STEP = 2, TILES = 5;
    private static final double TILE = 1.15;

    private record Dancer(Mannequin body, Dance dance, double side, double front, int start) { }

    private final Location middle;
    private final float yaw;
    private final List<Dancer> dancers = new ArrayList<>();
    private final List<BlockDisplay> floor = new ArrayList<>();
    private final Material[] lights;
    private final Random rnd = new Random();
    private final int length;
    private final BukkitTask task;
    private int t;

    /**
     * @param star  who stands in front; the rest of the team stands beside and behind
     * @param only  who may see it, or null for everybody
     */
    public DanceTeam(KMCCore plugin, Location middle, Player star, List<Player> team, KMCTeam of, int ticks, Player only) {
        this.middle = ground(middle);
        this.yaw = middle.getYaw();
        this.length = ticks;
        Material mine = of == null ? Material.YELLOW_CONCRETE : Boxes.concrete(of.getColor());
        lights = new Material[]{mine, Material.WHITE_CONCRETE, mine, Material.BLACK_CONCRETE};
        if (only == null) for (int i = 0; i < TILES * TILES; i++) {
            BlockDisplay d = Boxes.block(this.middle, lights[i % 2]);
            d.addScoreboardTag(Figure.TAG);
            floor.add(d);
        }
        List<Player> all = new ArrayList<>(team);
        all.remove(star);
        all.add(0, star);
        for (int i = 0; i < Math.min(9, all.size()); i++) {
            double side = i == 0 ? 0 : (i % 2 == 1 ? -1 : 1) * (1.35 + (i - 1) / 2 % 2 * 0.75), front = i == 0 ? 0.8 : -0.2 - (i - 1) / 2 * 0.9;
            Player p = all.get(i);
            Dance dance = plugin.getPlayerStyles().dance(p.getUniqueId());
            Mannequin body = body(plugin, p, of, spot(side, front, 0), only);
            if (body != null) dancers.add(new Dancer(body, dance, side, front, i * 2));
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, STEP);
    }

    /** On the ground under it; somebody who hung in the air dances on the lights there. */
    private static Location ground(Location at) {
        Location l = at.clone();
        l.setPitch(0);
        for (int i = 0; i < 6; i++) if (!l.clone().subtract(0, i + 0.05, 0).getBlock().isPassable()) { l.setY(Math.floor(l.getY() - i - 0.05) + 1); return l; }
        return l;
    }

    private Location spot(double side, double front, double up) {
        double a = Math.toRadians(yaw);
        return middle.clone().add(Math.cos(a) * side - Math.sin(a) * front, up, Math.sin(a) * side + Math.cos(a) * front);
    }

    private static Mannequin body(KMCCore plugin, Player p, KMCTeam of, Location at, Player only) {
        try {
            Mannequin body = at.getWorld().spawn(at, Mannequin.class, m -> {
                m.setPersistent(false);
                m.addScoreboardTag(Figure.TAG);
                m.setGravity(false);
                m.setImmovable(true);
                m.setSilent(true);
                m.setCollidable(false);
                m.setInvulnerable(true);
                m.setDescription(null);
                m.customName(LegacyComponentSerializer.legacySection().deserialize((of == null ? "§f" : of.getColor().toString()) + p.getName()));
                m.setCustomNameVisible(true);
                if (only != null) m.setVisibleByDefault(false);
                try { m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile())); } catch (Throwable ignored) { }
                if (m.getEquipment() != null) m.getEquipment().setArmorContents(p.getInventory().getArmorContents());
            });
            if (only != null) only.showEntity(plugin, body);
            return body;
        } catch (Throwable e) { plugin.getLogger().warning("[Dance] no double of " + p.getName() + ": " + e); return null; }
    }

    private void tick() {
        World w = middle.getWorld();
        if (t >= length || w == null) { stop(); return; }
        for (Dancer d : dancers) {
            int at = Math.max(0, t - d.start);
            Dance.Step s = d.dance.at(at);
            Location l = spot(d.side + s.side(), d.front, s.up() + (floor.isEmpty() ? 0 : 0.07));
            l.setYaw(Location.normalizeYaw((float) (yaw + s.turn())));
            l.setPitch(s.nod());
            d.body.teleport(l);
            d.body.setBodyYaw(l.getYaw());
            Pose pose = switch (s.body()) { case STAND -> Pose.STANDING; case DUCK -> Pose.SNEAKING; case LIE -> Pose.SWIMMING; };
            if (d.body.getPose() != pose) d.body.setPose(pose, true);
            Dance.Step next = d.dance.at(at + 1);
            if (s.right() || next.right()) d.body.swingMainHand();
            if (s.left() || next.left()) d.body.swingOffHand();
        }
        if (t % 10 == 0 && !floor.isEmpty()) {
            for (int i = 0; i < floor.size(); i++) {
                int x = i % TILES - TILES / 2, z = i / TILES - TILES / 2;
                floor.get(i).setBlock(lights[rnd.nextInt(lights.length)].createBlockData());
                if (t == 0) Boxes.put(floor.get(i), x * TILE, 0.02, z * TILE, new Quaternionf(), TILE * 0.94, 0.06, TILE * 0.94, 8);
            }
            w.playSound(middle, t % 20 == 0 ? Sound.BLOCK_NOTE_BLOCK_BASEDRUM : Sound.BLOCK_NOTE_BLOCK_HAT, 1.2f, 1f);
        }
        t += STEP;
    }

    public boolean over() { return task.isCancelled(); }

    public int size() { return dancers.size() + floor.size(); }

    public void stop() {
        task.cancel();
        dancers.forEach(d -> d.body.remove());
        dancers.clear();
        floor.forEach(BlockDisplay::remove);
        floor.clear();
    }

    /** The players themselves dance where they stand: what a player can do without his own view turning. */
    public static BukkitTask live(KMCCore plugin, List<Player> who, int ticks) {
        int[] t = {0};
        BukkitTask[] self = new BukkitTask[1];
        return self[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            boolean end = t[0] >= ticks;
            for (int i = 0; i < who.size(); i++) {
                Player p = who.get(i);
                if (!p.isOnline() || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
                int at = Math.max(0, t[0] - i * 2);
                Dance.Step s = plugin.getPlayerStyles().dance(p.getUniqueId()).at(at);
                boolean duck = !end && s.body() != Dance.Body.STAND;
                if (p.isSneaking() != duck) p.setSneaking(duck);
                if (end) continue;
                if (s.right()) p.swingMainHand();
                if (s.left()) p.swingOffHand();
                if (s.up() > 0 && at % 10 == 1 && p.isOnGround()) p.setVelocity(p.getVelocity().setY(0.3));
            }
            if (end) self[0].cancel();
            t[0]++;
        }, 1, 1);
    }
}
