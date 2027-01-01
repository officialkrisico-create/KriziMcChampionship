package nl.kmc.bingo.lands;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * The card of everybody, forty blocks high in the sky. It turns slowly, so every land can read it. A square that somebody has flips over and
 * comes back in the colours of the teams that have it; a full line shoots a beam across the sky.
 */
public final class SkyCard {

    private static final double STEP = 7.6, TILE = 6.6, TURN = Math.PI * 2 / (20 * 180);
    private static final int HOLD = 40, FLIP = 24;

    private final class Tile {
        final double x, y;
        final BlockDisplay frame;
        final ItemDisplay icon;
        final List<Material> teams = new ArrayList<>();
        final List<BlockDisplay> stripes = new ArrayList<>();
        final Deque<Material> next = new ArrayDeque<>();
        int flip = -1;                                                    // ticks into the turn, or -1

        Tile(int square, Material item) {
            x = (square % 5 - 2) * STEP; y = (2 - square / 5) * STEP;
            frame = Boxes.block(middle, Material.BLACK_CONCRETE);
            icon = Boxes.item(middle, item);
            icon.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            stripes.add(Boxes.block(middle, Material.LIGHT_GRAY_CONCRETE));
        }

        void show(double angle, double over, double size, int ticks) {
            Quaternionf q = new Quaternionf().rotateY((float) angle), t = new Quaternionf(q).rotateY((float) over);
            Vector3f p = q.transform(new Vector3f((float) x, (float) y, 0));
            Boxes.put(frame, p.x, p.y, p.z, t, (TILE + 0.6) * size, (TILE + 0.6) * size, 0.5, ticks);
            double wide = TILE / stripes.size();
            for (int i = 0; i < stripes.size(); i++) {
                Vector3f o = t.transform(new Vector3f((float) ((i + 0.5) * wide - TILE / 2), 0, 0));
                Boxes.put(stripes.get(i), p.x + o.x * size, p.y, p.z + o.z * size, t, wide * size, TILE * size, 0.8, ticks);
            }
            Boxes.put(icon, p.x, p.y, p.z, t, 5 * size, 5 * size, 5 * size * (icon.getItemStack().getType().isBlock() ? 1 : 5), ticks);
        }

        void colour(Material m) {
            if (teams.isEmpty()) { stripes.forEach(BlockDisplay::remove); stripes.clear(); }
            teams.add(m);
            stripes.add(Boxes.block(middle, m));
        }

        void remove() { frame.remove(); icon.remove(); stripes.forEach(BlockDisplay::remove); }
    }

    private final class Beam {
        final int[] line;
        final BlockDisplay core, glass;
        int age;
        Beam(int[] line, Material m) { this.line = line; core = Boxes.block(middle, Material.SEA_LANTERN); glass = Boxes.block(middle, glass(m)); }

        boolean run() {
            age += 2;
            if (age > 100) { core.remove(); glass.remove(); return false; }
            Tile a = tiles.get(line[0]), b = tiles.get(line[4]);
            double t = age / 100.0, far = 40 + 190 * Math.min(1, t * 5), w = 2.6 * Math.min(1, Math.min(t * 8, (1 - t) * 4)) + 0.01;
            double lean = Math.atan2(b.y - a.y, b.x - a.x);
            Quaternionf q = new Quaternionf().rotateY((float) angle(now + 2)), along = new Quaternionf(q).rotateZ((float) lean);
            Vector3f p = q.transform(new Vector3f((float) (a.x + b.x) / 2, (float) (a.y + b.y) / 2, 0));
            Boxes.put(core, p.x, p.y, p.z, along, far, w * 0.5, w * 0.5, 2);
            Boxes.put(glass, p.x, p.y, p.z, along, far, w, w, 2);
            return true;
        }
    }

    public final Location middle;
    private final List<Tile> tiles = new ArrayList<>();
    private final List<Beam> beams = new ArrayList<>();
    private int now;

    public SkyCard(Location middle, List<Material> items) {
        this.middle = middle;
        for (int i = 0; i < items.size(); i++) tiles.add(new Tile(i, items.get(i)));
        for (Tile t : tiles) t.show(0, 0, 1, 0);
    }

    static Material glass(Material concrete) { Material m = Material.matchMaterial(concrete.name().replace("CONCRETE", "STAINED_GLASS")); return m != null ? m : Material.WHITE_STAINED_GLASS; }

    private static double angle(int at) { return at * TURN; }

    /** Where this square hangs right now. */
    public Location at(int square) {
        Tile t = tiles.get(square);
        Vector3f p = new Quaternionf().rotateY((float) angle(now)).transform(new Vector3f((float) t.x, (float) t.y, 0));
        return middle.clone().add(p.x, p.y, p.z);
    }

    /** This team has the square from now on: it flips over with a thud. */
    public void got(int square, Material team) { tiles.get(square).next.add(team); }

    public void line(int[] squares, Material team) {
        beams.add(new Beam(squares, team));
        everybody(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.4f);
        everybody(Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.8f);
    }

    private void everybody(Sound s, float loud, float pitch) { for (var p : middle.getWorld().getPlayers()) p.playSound(p.getLocation(), s, loud, pitch); }

    /** Every two ticks. */
    public void tick() {
        now += 2;
        for (Tile t : tiles) {
            if (t.flip < 0 && !t.next.isEmpty()) t.flip = 0;
            if (t.flip < 0) { if (now % HOLD == 0) t.show(angle(now + HOLD), 0, 1, HOLD); continue; }
            t.flip += 2;
            if (t.flip == FLIP / 2) t.colour(t.next.poll());
            double k = t.flip / (double) FLIP;
            if (t.flip < FLIP) { t.show(angle(now + 2), Math.PI * (k - 1), 1 + 0.35 * Math.sin(k * Math.PI), 2); continue; }
            t.flip = -1;
            int rest = HOLD - now % HOLD;
            t.show(angle(now + rest), 0, 1, rest);
            everybody(Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 0.6f, 0.6f);
            middle.getWorld().spawnParticle(Particle.END_ROD, at(tiles.indexOf(t)), 40, 2.5, 2.5, 2.5, 0.12, null, true);
        }
        beams.removeIf(b -> !b.run());
    }

    public int teams(int square) { return tiles.get(square).teams.size(); }

    public void remove() { tiles.forEach(Tile::remove); tiles.clear(); beams.forEach(b -> { b.core.remove(); b.glass.remove(); }); beams.clear(); }
}
