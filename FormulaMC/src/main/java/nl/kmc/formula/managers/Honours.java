package nl.kmc.formula.managers;

import nl.kmc.core.Ghosts;
import nl.kmc.formula.FormulaMCPlugin;
import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Racer;
import nl.kmc.formula.models.Route;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;

/** After the race: the winner drives the last part of the road once more in an open car, then the best three stand on the podium and spray each other wet. */
final class Honours {

    private static final int STEP = 2, RIDE = 150, PODIUM = 170;
    private static final Material[] STEPS = {Material.GOLD_BLOCK, Material.IRON_BLOCK, Material.COPPER_BLOCK};

    private final RaceShow show;
    private final Route route;
    private final World w;
    private final Location podium;                                  // its yaw looks at the people
    private final List<Player> best = new ArrayList<>();
    private final List<Racer> names;
    private final Collection<Racer> all;
    private final RaceShow.Voice voice;
    private final Map<Block, BlockData> blocks = new LinkedHashMap<>();
    private final Map<UUID, Integer> shake = new HashMap<>();
    private final Random rnd = new Random();
    private RaceCar car;
    private int age, podiumFrom;
    private boolean over;

    Honours(FormulaMCPlugin plugin, RaceShow show, Circuit c, Route route, Location line, List<Racer> ranked, Collection<Racer> all, RaceShow.Voice voice) {
        this.show = show; this.route = route; this.all = all; this.voice = voice;
        w = c.getWorld();
        names = ranked.subList(0, Math.min(3, ranked.size()));
        Location at = c.getPodium();
        if (at == null) { at = line.clone().add(0, 1, 0); at.setYaw(line.getYaw() + 180); }             // on the line, looking at the grid
        podium = at;
        for (Racer r : names) { Player p = Bukkit.getPlayer(r.getUuid()); if (p != null && p.isOnline()) best.add(p); }
        for (Racer r : all) { Player p = Bukkit.getPlayer(r.getUuid()); if (p != null && !best.contains(p)) Ghosts.finished(p); }
        for (Player p : best) if (best.indexOf(p) > 0) Ghosts.finished(p);                                 // they watch the lap of honour too
        people();
        Player first = best.isEmpty() ? null : best.get(0);
        if (route != null && first != null && plugin.getConfig().getBoolean("show.honour-lap", true)) {
            Ghosts.clear(first);
            first.setGameMode(GameMode.ADVENTURE);
            first.getInventory().clear();
            Location from = place(-170);
            first.teleport(from);
            car = new RaceCar(from, names.get(0).getPaint());
            car.seat(first);
            voice.title("fmc.honour", names.get(0).getChat() + names.get(0).getName());
        } else age = RIDE;
    }

    private Location place(double blocks) {
        Route.Spot s = route.spot(blocks);
        Location l = new Location(w, s.x(), s.y() + 0.4, s.z());
        l.setYaw(Track.yaw(s.dx(), s.dz()));
        return l;
    }

    /** Everybody else hangs in the air in front of the podium, in rows, looking at it. */
    private void people() {
        double a = Math.toRadians(podium.getYaw()), fx = -Math.sin(a), fz = Math.cos(a);
        int i = 0;
        for (Racer r : all) {
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null || !best.isEmpty() && p == best.get(0)) continue;
            int row = i / 9, in = i++ % 9;
            double far = 9 + row * 2.2, side = (in - 4) * 2.1;
            Location l = podium.clone().add(fx * far - fz * side, 1.5 + row * 1.2, fz * far + fx * side);
            for (int up = 0; up < 12 && !l.getBlock().isPassable(); up++) l.add(0, 1, 0);
            l.setYaw(podium.getYaw() + 180);
            l.setPitch(8);
            p.teleport(l);
            p.setFlying(p.getAllowFlight());
        }
    }

    boolean show() {
        if (car != null) {
            if (age < RIDE) {
                double t = age / (double) RIDE, far = -170 + 168 * (t < 0.85 ? t * 1.07 : 0.9095 + (1 - Math.pow(1 - (t - 0.85) / 0.15, 2)) * 0.0905);
                car.move(place(far), age);
                if (age % 6 == 0) { Location l = car.at().add(0, 2, 0); w.spawnParticle(Particle.TOTEM_OF_UNDYING, l, 5, 1.2, 0.8, 1.2, 0.2); w.spawnParticle(Particle.FIREWORK, l, 3, 1.5, 1, 1.5, 0.05); }
                if (age % 40 == 0) w.playSound(car.at(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.4f, 1.2f);
            } else { car.remove(); car = null; }
        }
        if (age == RIDE) prizes();
        if (age > RIDE && podiumFrom > 0) {
            int t = age - RIDE;
            for (int i = 0; i < best.size(); i++) {
                Player p = best.get(i);
                if (!p.isOnline() || t < 24 + i * 8) continue;
                int more = shake.merge(p.getUniqueId(), -STEP, Integer::sum);
                if (t % 4 == 0 || more > 0) foam(p, more > 0 ? 14 : 5);
            }
            if (t == 24) for (Player p : best) w.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.5f, 1.7f);
            if (t % 24 == 0) w.spawnParticle(Particle.TOTEM_OF_UNDYING, podium.clone().add(0, 5, 0), 40, 3, 1, 3, 0.25);
        }
        age += STEP;
        if (age >= RIDE + PODIUM || best.isEmpty()) over = true;
        return !over;
    }

    /** The steps come out of the floor, the best three go up and get a bottle. */
    private void prizes() {
        podiumFrom = age;
        double a = Math.toRadians(podium.getYaw()), rx = -Math.cos(a), rz = -Math.sin(a);                   // to the right of who stands there
        double[] side = {0, 2, -2};
        int[] high = {3, 2, 1};
        for (int i = 0; i < names.size(); i++) {
            Location foot = podium.clone().add(rx * side[i], 0, rz * side[i]);
            for (int y = 0; y < high[i]; y++) put(foot.clone().add(0, y, 0).getBlock(), y == high[i] - 1 ? STEPS[i] : Material.QUARTZ_BLOCK);
            Player p = Bukkit.getPlayer(names.get(i).getUuid());
            if (p == null) continue;
            Ghosts.clear(p);
            p.setGameMode(GameMode.ADVENTURE);
            p.setFlying(false);
            p.setAllowFlight(false);
            p.leaveVehicle();
            Location top = foot.getBlock().getLocation().add(0.5, high[i], 0.5);
            top.setYaw(podium.getYaw());
            p.teleport(top);
            p.getInventory().clear();
            ItemStack bottle = new ItemStack(Material.HONEY_BOTTLE);
            bottle.editMeta(m -> m.setEnchantmentGlintOverride(true));
            p.getInventory().setItemInMainHand(bottle);
        }
        w.playSound(podium, Sound.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1f);
        Object[] n = new Object[3];
        for (int i = 0; i < 3; i++) n[i] = i < names.size() ? names.get(i).getChat() + names.get(i).getName() : "-";
        voice.title("fmc.podium", n);
        show.planes();
    }

    private void put(Block b, Material m) {
        if (!b.isPassable()) return;
        blocks.putIfAbsent(b, b.getBlockData());
        b.setType(m, false);
    }

    boolean spray(Player p) {
        if (podiumFrom == 0 || !best.contains(p)) return false;
        shake.put(p.getUniqueId(), 14);
        p.swingMainHand();
        return true;
    }

    /** A jet of foam, the way he looks. */
    private void foam(Player p, int much) {
        Location eye = p.getEyeLocation().subtract(0, 0.35, 0);
        Vector d = eye.getDirection();
        for (int i = 0; i < much; i++) {
            Vector v = d.clone().add(new Vector((rnd.nextDouble() - 0.5) * 0.35, 0.25 + rnd.nextDouble() * 0.3, (rnd.nextDouble() - 0.5) * 0.35));
            w.spawnParticle(i % 3 == 0 ? Particle.CLOUD : Particle.END_ROD, eye.clone().add(d.clone().multiply(0.8)), 0, v.getX(), v.getY(), v.getZ(), 0.28 + rnd.nextDouble() * 0.2);
        }
        w.spawnParticle(Particle.SPLASH, eye.clone().add(d.clone().multiply(2.5)), much * 2, 0.7, 0.4, 0.7, 0.2);
        if (age % 12 == 0) w.playSound(p.getLocation(), Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE, 1f, 1.5f);
    }

    boolean over() { return over; }

    void stop() {
        if (car != null) { car.remove(); car = null; }
        blocks.forEach((b, d) -> b.setBlockData(d, false));
        blocks.clear();
    }
}
