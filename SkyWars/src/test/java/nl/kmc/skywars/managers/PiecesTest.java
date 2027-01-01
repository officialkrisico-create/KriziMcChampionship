package nl.kmc.skywars.managers;

import nl.kmc.skywars.managers.Pieces.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PiecesTest {

    private static Map<Pos, Integer> ball(int r, int kinds) {
        Map<Pos, Integer> m = new HashMap<>();
        Random rnd = new Random(5);
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) if (x * x + y * y + z * z <= r * r) m.put(new Pos(x, y, z), 1 + rnd.nextInt(kinds));
        return m;
    }

    @Test void theBoxesCoverEverythingYouSeeAndNothingElse() {
        for (int kinds : new int[]{1, 3}) {
            var all = ball(6, kinds);
            Set<Pos> covered = new HashSet<>();
            for (Box b : Pieces.boxes(all, 8)) for (int x = 0; x < b.w(); x++) for (int y = 0; y < b.h(); y++) for (int z = 0; z < b.d(); z++) {
                Pos p = new Pos(b.x() + x, b.y() + y, b.z() + z);
                assertTrue(covered.add(p), "twice " + p);
                assertTrue(all.containsKey(p), "a box in the air");
                boolean outside = false;
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) if (!all.containsKey(p.plus(d[0], d[1], d[2]))) outside = true;
                if (outside) assertEquals(all.get(p), b.what(), "the wrong block in sight");
            }
            for (Pos p : all.keySet()) if (!all.containsKey(p.plus(0, 1, 0))) assertTrue(covered.contains(p));
        }
    }

    @Test void fewBoxesAndBlocksWithAShapeStayAlone() {
        var all = ball(8, 1);
        assertTrue(Pieces.atMost(all, 170).size() <= 170);
        Map<Pos, Integer> stairs = new HashMap<>();
        for (int i = 0; i < 6; i++) stairs.put(new Pos(i, 0, 0), -2);
        assertEquals(6, Pieces.boxes(stairs, 8).size());
    }

    private static Set<Column> disc(int cx, int cz, double r) {
        Set<Column> s = new HashSet<>();
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) if (Math.hypot(x, z) <= r) s.add(new Column(cx + x, cz + z));
        return s;
    }

    @Test void islandsSlideTogetherWithoutOverlap() {
        var middle = disc(0, 0, 15);
        List<Set<Column>> p = new ArrayList<>();
        for (int i = 0; i < 8; i++) p.add(disc((int) Math.round(Math.cos(i * Math.PI / 4) * 48), (int) Math.round(Math.sin(i * Math.PI / 4) * 48), 8));
        for (int i = 0; i < 8; i++) p.add(disc((int) Math.round(Math.cos(i * Math.PI / 4 + .39) * 27), (int) Math.round(Math.sin(i * Math.PI / 4 + .39) * 27), 3));
        var go = Pieces.dock(middle, p, 0, 0);
        Set<Column> taken = new HashSet<>(middle);
        for (int i = 0; i < p.size(); i++) {
            for (Column c : p.get(i)) {
                Column n = new Column(c.x() + go.get(i).dx(), c.z() + go.get(i).dz());
                assertTrue(taken.add(n), "piece " + i + " lies on another");
            }
            double[] m = Pieces.mid(p.get(i));
            assertTrue(Math.hypot(m[0] + go.get(i).dx(), m[1] + go.get(i).dz()) < (i < 8 ? 25 : 40), "piece " + i + " is at " + Math.hypot(m[0] + go.get(i).dx(), m[1] + go.get(i).dz()));
        }
    }

    @Test void theMoonFallsBetweenTheIslands() {
        var taken = disc(0, 0, 15);
        for (int i = 0; i < 8; i++) taken.addAll(disc((int) Math.round(Math.cos(i * Math.PI / 4) * 48), (int) Math.round(Math.sin(i * Math.PI / 4) * 48), 8));
        var l = Pieces.spots(taken, 0, 0, 24, 48, 6, 8);
        assertEquals(8, l.size());
        for (Column c : l) for (Column t : taken) assertTrue(Math.hypot(c.x() - t.x(), c.z() - t.z()) >= 6);
    }
}
