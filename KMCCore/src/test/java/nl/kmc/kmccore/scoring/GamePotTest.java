package nl.kmc.kmccore.scoring;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GamePotTest {

    private static final PointPlan PLAN = PointPlanTest.PLAN;

    private static UUID id(int i) { return new UUID(7, i); }

    /** {@code teams} teams of {@code size}: player number = team * size + member. */
    private static Map<String, List<UUID>> members(int teams, int size) {
        Map<String, List<UUID>> m = new LinkedHashMap<>();
        for (int t = 0; t < teams; t++) { List<UUID> l = new ArrayList<>(); for (int i = 0; i < size; i++) l.add(id(t * size + i)); m.put("t" + t, l); }
        return m;
    }

    private static List<UUID> order(int n) { List<UUID> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(id(i)); return l; }

    private static int sum(GamePot.Result r, String team) { return r.lines().stream().filter(l -> team == null || team.equals(l.team())).mapToInt(GamePot.Line::points).sum(); }

    private static int of(GamePot.Result r, UUID who, String reason) {
        return r.lines().stream().filter(l -> who.equals(l.player()) && l.reason().equals(reason)).mapToInt(GamePot.Line::points).sum();
    }

    @Test
    void aSoloGameOf32HandsOutAbout8000HoweverMuchHappened() {
        for (int often : new int[]{1, 400}) {
            GamePot pot = new GamePot("spleef_teams", false);
            pot.round(order(32));
            for (int i = 0; i < 32; i++) pot.add(id(i), "spleef_teams.drop", often * (32 - i));
            var r = pot.settle(PLAN, members(8, 4));
            assertEquals(8000, sum(r, null), 250, "actions x" + often);
            assertEquals(1, r.places().get(id(0)));
            assertEquals(32, r.places().get(id(31)));
            assertEquals("t0", r.teams().get(0));
        }
    }

    @Test
    void aTeamGameHandsOutAboutTheSame() {
        GamePot pot = new GamePot("blockball", true);
        for (int i = 0; i < 32; i++) pot.add(id(i), "blockball.goal", 1 + i % 5);
        pot.teams(List.of("t3", "t1", "t0", "t2", "t4", "t5", "t6", "t7"));
        var r = pot.settle(PLAN, members(8, 4));
        assertEquals(8000, sum(r, null), 250);
        assertEquals("t3", r.teams().get(0));
        assertTrue(r.places().isEmpty());
        assertEquals(1140, r.lines().stream().filter(l -> l.reason().equals(GamePot.TEAM_PLACEMENT) && "t3".equals(l.team())).mapToInt(GamePot.Line::points).sum());
        assertTrue(r.lines().stream().allMatch(l -> l.player() != null), "the members share it");
    }

    @Test
    void theRoundsOfASeriesCountEqually() {
        GamePot pot = new GamePot("tnt_tag", false);
        pot.round(List.of(id(0), id(1), id(2), id(3)));
        pot.round(List.of(id(3), id(2), id(1), id(0)));
        var r = pot.settle(PLAN, Map.of());
        assertEquals(185, of(r, id(0), GamePot.PLACEMENT));
        assertEquals(185, of(r, id(3), GamePot.PLACEMENT));
        assertEquals(740, sum(r, null));
    }

    @Test
    void aSmallerTeamIsMadeUpFor() {
        var m = members(2, 4);
        m.put("t1", List.of(id(4), id(5)));                                        // two players against four
        GamePot pot = new GamePot("block_party", false);
        pot.round(List.of(id(0), id(4), id(1), id(5), id(2), id(3)));
        var r = pot.settle(PLAN, m);
        int size = r.lines().stream().filter(l -> l.reason().equals(GamePot.TEAM_SIZE)).mapToInt(GamePot.Line::points).sum();
        assertEquals(of(r, id(4), GamePot.PLACEMENT) + of(r, id(5), GamePot.PLACEMENT), size);
        assertEquals("t1", r.teams().get(0));
    }

    @Test
    void whoDidNothingInATeamGameStillSharesTheEndPlace() {
        GamePot pot = new GamePot("laser_logic", true);
        pot.add(id(0), "laser_logic.easy", 20);
        pot.teams(List.of("t0", "t1"));
        var r = pot.settle(PLAN, members(2, 2));
        assertEquals(570, of(r, id(1), GamePot.TEAM_PLACEMENT));
        assertTrue(pot.took(id(0)));
        assertFalse(pot.took(id(1)));
    }

    @Test
    void anEmptyGamePaysNothing() {
        assertTrue(new GamePot("spleef_teams", false).isEmpty());
        assertEquals(0, sum(new GamePot("spleef_teams", false).settle(PLAN, members(2, 2)), null));
    }
}
