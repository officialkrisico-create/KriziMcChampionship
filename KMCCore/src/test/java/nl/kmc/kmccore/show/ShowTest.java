package nl.kmc.kmccore.show;

import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.lobby.living.Miniatures;
import nl.kmc.kmccore.scoring.PlayerStatsLog.Row;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The poster, the box that the world folds into, the facts and the distance to the next place. */
class ShowTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);

    private static Row row(long tournament, int game, UUID id, int place, int points) {
        return new Row(tournament, (int) tournament, game, tournament * 1000 + game, "tnt_tag", id, name(id), "Rood", place, 3, points, points, 0, 0);
    }

    private static String name(UUID id) { return "P" + id.getLeastSignificantBits(); }

    @Test
    void everyGameHasItsOwnPoster() {
        assertEquals(17, GameStyle.all().size());
        Set<String> lines = new HashSet<>();
        for (GameStyle s : GameStyle.all().values()) {
            assertTrue(lines.add(s.line()), s.line());
            assertFalse(Miniatures.of(s.game()).isEmpty(), s.game());
            int[][] g = GamePoster.grid(s);
            Set<Integer> used = new HashSet<>();
            for (int[] c : g) for (int k : c) { assertTrue(k >= 0 && k <= 3); used.add(k); }
            assertTrue(used.size() >= 3, s.game() + " is more than one plain colour: " + used);
            assertTrue(FxMath.merge(g).size() <= 90, s.game() + " " + FxMath.merge(g).size());
        }
        assertEquals(EnumSet.allOf(GameStyle.Move.class), EnumSet.copyOf(GameStyle.all().values().stream().map(GameStyle::move).toList()));
    }

    /** Whatever way it closes: when it is closed there is no direction left in which you can look out. */
    @Test
    void theClosedBoxHasNoHoles() {
        Random rnd = new Random(5);
        for (GameStyle.Move m : GameStyle.Move.values()) for (int strips : new int[]{3, 4}) for (int n = 0; n < 3000; n++) {
            Vector3f eye = new Vector3f(0, 1.62f, 0), way = new Vector3f(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f).normalize();
            boolean hit = false;
            for (int f = 0; f < BoxMath.FACES && !hit; f++) for (int s = 0; s < strips && !hit; s++) hit = hits(BoxMath.pose(m, f, s, strips, BoxMath.own(f, s, strips, 1)), eye, way);
            assertTrue(hit, m + " with " + strips + " strips is open towards " + way);
        }
    }

    private static boolean hits(BoxMath.Pose p, Vector3f eye, Vector3f way) {
        var back = new org.joml.Quaternionf(p.turn()).conjugate();
        Vector3f o = back.transform(new Vector3f(eye).sub(p.middle())), d = back.transform(new Vector3f(way));
        double lo = 0, hi = 1e9;
        double[] h = {p.sx() / 2, p.sy() / 2, p.sz() / 2};
        for (int i = 0; i < 3; i++) {
            double a = (-h[i] - o.get(i)) / d.get(i), b = (h[i] - o.get(i)) / d.get(i);
            lo = Math.max(lo, Math.min(a, b));
            hi = Math.min(hi, Math.max(a, b));
        }
        return lo <= hi;
    }

    @Test
    void theBoxStartsOutOfSightAndHasRealNumbers() {
        for (GameStyle.Move m : GameStyle.Move.values()) for (double k = 0; k <= 1.0001; k += 0.05) for (int f = 0; f < BoxMath.FACES; f++) for (int s = 0; s < 4; s++) {
            double t = BoxMath.own(f, s, 4, k);
            assertTrue(t >= 0 && t <= 1);
            var p = BoxMath.pose(m, f, s, 4, t);
            assertTrue(p.middle().isFinite() && p.turn().isFinite() && p.sx() > 0 && p.sy() > 0 && p.sz() > 0, m + " " + f);
        }
        for (int f = 0; f < BoxMath.FACES; f++) for (int s = 0; s < 4; s++) { assertEquals(0, BoxMath.own(f, s, 4, 0)); assertEquals(1, BoxMath.own(f, s, 4, 1), 1e-9); }
    }

    private static List<String> keys(List<Row> rows, Map<UUID, String> here) { return GameFacts.before(rows, "tnt_tag", here).stream().map(GameFacts.Fact::key).toList(); }

    @Test
    void factsAreTrue() {
        Map<UUID, String> here = new LinkedHashMap<>();
        for (UUID id : List.of(A, B, C)) here.put(id, name(id));
        assertEquals(List.of("new"), keys(List.of(), here));
        List<Row> rows = new ArrayList<>(List.of(row(1, 1, A, 1, 30), row(1, 1, B, 2, 27)));
        assertEquals(List.of("holder", "close"), keys(rows, here));
        rows.addAll(List.of(row(2, 1, A, 1, 40), row(2, 1, B, 2, 10)));
        assertEquals(List.of("streak", "never"), keys(rows, here));
        assertArrayEquals(new Object[]{"P2", 2}, GameFacts.before(rows, "tnt_tag", here).get(1).args());
        assertEquals("after-streak", GameFacts.after(rows, "tnt_tag").key());
        rows.addAll(List.of(row(3, 1, B, 1, 40), row(3, 1, A, 2, 10)));
        GameFacts.Fact f = GameFacts.after(rows, "tnt_tag");
        assertEquals("after-first", f.key());
        assertArrayEquals(new Object[]{"P2", 3}, f.args());
        assertNull(GameFacts.after(rows, "spleef_teams"));
        // a shared first place is nobody's first win
        rows.addAll(List.of(row(4, 1, C, 1, 40), row(4, 1, A, 1, 40)));
        assertNull(GameFacts.after(rows, "tnt_tag"));
    }

    @Test
    void theDistanceToTheNextPlace() {
        assertEquals(new GameFacts.Gap(2, 20, 30), GameFacts.gap(List.of(100, 70, 50, 20), 50));
        assertEquals(new GameFacts.Gap(0, 0, 30), GameFacts.gap(List.of(100, 70, 50, 20), 100));
        assertEquals(new GameFacts.Gap(1, 30, 50), GameFacts.gap(List.of(100, 100, 70, 20), 70), "two share the first place");
        assertEquals(new GameFacts.Gap(0, 0, 80), GameFacts.gap(List.of(100, 100, 20), 100));
        assertEquals(new GameFacts.Gap(1, 10, 0), GameFacts.gap(List.of(10, 0, 0), 0));
        assertNull(GameFacts.gap(List.of(0, 0), 0), "nobody has anything yet");
    }

    @Test
    void biggerNumbersLookBigger() {
        float was = 0;
        for (int n : new int[]{1, 3, 8, 15}) { assertTrue(FloatingPoints.size(n) > was); was = FloatingPoints.size(n); }
    }
}
