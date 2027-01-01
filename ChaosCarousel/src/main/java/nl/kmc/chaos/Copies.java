package nl.kmc.chaos;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.util.Vector;

import java.util.*;

/** A copy of every player walks about on the floor and bumps into people. One hit and it goes up in smoke. */
final class Copies {

    private static final int MOST = 24;

    private static final class One { Mannequin body; double x, z, wx, wz, fall, hop; int turn, bump; }

    private final Stage s;
    private final Random rnd;
    private final RuleEngine.Game game;
    private final List<One> all = new ArrayList<>();

    Copies(Stage s, Random rnd, RuleEngine.Game game) {
        this.s = s; this.rnd = rnd; this.game = game;
        List<Player> l = new ArrayList<>(game.alive());
        Collections.shuffle(l, rnd);
        for (Player p : l.subList(0, Math.min(MOST, l.size()))) {
            One o = new One();
            double a = rnd.nextDouble() * Math.PI * 2, r = 2 + rnd.nextDouble() * (s.disc.reach() - 3.5);
            o.x = Math.cos(a) * r; o.z = Math.sin(a) * r;
            o.body = s.world.spawn(s.at(o.x, 0, o.z), Mannequin.class, m -> {
                m.setPersistent(false); m.addScoreboardTag(Stage.TAG); m.setGravity(false); m.setImmovable(true); m.setSilent(true); m.setCollidable(false);
                m.setDescription(null);
                m.customName(game.label(p));
                m.setCustomNameVisible(true);
                try { m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile())); } catch (Throwable ignored) { }
                if (m.getEquipment() != null) m.getEquipment().setHelmet(p.getInventory().getHelmet());
            });
            s.world.spawnParticle(Particle.POOF, s.at(o.x, 1, o.z), 12, 0.3, 0.6, 0.3, 0.03);
            all.add(o);
        }
    }

    int size() { return all.size(); }

    /** @return whether this was one of the copies; then it is gone */
    boolean hit(Entity e) {
        for (One o : all) if (o.body.getUniqueId().equals(e.getUniqueId())) { pop(o); all.remove(o); return true; }
        return false;
    }

    private void pop(One o) {
        Location l = o.body.getLocation().add(0, 1, 0);
        s.world.spawnParticle(Particle.CLOUD, l, 25, 0.3, 0.6, 0.3, 0.06);
        s.world.playSound(l, Sound.ENTITY_CHICKEN_EGG, 1.5f, 0.7f);
        o.body.remove();
    }

    /** Every tick; they move every other tick. */
    void tick(int t, List<Player> players) {
        if (t % 2 != 0) return;
        Disc d = s.disc;
        for (Iterator<One> it = all.iterator(); it.hasNext(); ) {
            One o = it.next();
            if (!o.body.isValid()) { it.remove(); continue; }
            int k = d.tileAt(o.x, o.z);
            if (k < 0 || !d.holds(k) || o.fall > 0) {                         // he falls too
                o.fall += 1.1;
                if (o.fall > 14) { pop(o); it.remove(); continue; }
            } else {
                double w = 2 * d.turn(Disc.ring(k)), x = o.x - o.z * w, z = o.z + o.x * w;
                if (--o.turn <= 0) { o.turn = 8 + rnd.nextInt(22); double a = rnd.nextDouble() * Math.PI * 2, v = rnd.nextInt(5) == 0 ? 0 : rnd.nextInt(3) == 0 ? 0.5 : 0.38; o.wx = Math.cos(a) * v; o.wz = Math.sin(a) * v; if (rnd.nextInt(3) == 0) o.hop = 1; }
                if (d.solid(x + o.wx * 4, z + o.wz * 4)) { x += o.wx; z += o.wz; } else o.turn = 0;
                o.x = x; o.z = z;
                o.hop = o.hop > 0 ? o.hop - 1 / 6.0 : 0;
            }
            double up = o.hop > 0 ? 1.25 * 4 * o.hop * (1 - o.hop) : 0;
            Location l = s.at(o.x, (k >= 0 ? d.level[k] : 0) + up - o.fall, o.z);
            if (o.wx != 0 || o.wz != 0) l.setDirection(new Vector(o.wx, 0, o.wz)); else l.setYaw(o.body.getLocation().getYaw());
            o.body.teleport(l);
            if (--o.bump > 0 || o.fall > 0) continue;
            for (Player p : players) {
                double dx = p.getLocation().getX() - l.getX(), dz = p.getLocation().getZ() - l.getZ(), far = Math.hypot(dx, dz);
                if (far > 1 || far < 0.01 || Math.abs(p.getLocation().getY() - l.getY()) > 1.5) continue;
                game.shove(p, Rule.COPIES, dx / far * 0.4, 0.25, dz / far * 0.4);
                o.bump = 12;
                break;
            }
        }
    }

    void clear() { for (One o : all) if (o.body.isValid()) pop(o); all.clear(); }
}
