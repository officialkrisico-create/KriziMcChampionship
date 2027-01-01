package nl.kmc.kmccore.island;

import nl.kmc.kmccore.island.IslandPlan.Spot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static nl.kmc.kmccore.island.IslandPlan.*;
import static org.junit.jupiter.api.Assertions.*;

class IslandPlanTest {

    private static void flat(Spot s, double around, String what) {
        for (double x = -around; x <= around; x++) for (double z = -around; z <= around; z++) {
            int bx = (int) Math.floor(s.x() + x), bz = (int) Math.floor(s.z() + z);
            assertEquals(GROUND, top(bx, bz), what + " at " + bx + " " + bz);
        }
    }

    @Test
    void whereSomethingStandsTheGroundIsFlat() {
        flat(STAGE, 6, "stage");
        for (int i = 0; i < TEAMS; i++) { flat(camp(i), 5, "camp " + i); flat(meet(i), 3, "meeting place " + i); flat(plate(i), 2, "plate " + i); }
        flat(new Spot(0.5, FEET, RULES_Z, 0), 11, "the clearing of the rules");
    }

    @Test
    void theHostCanWalkHisWholePath() {
        List<Spot> way = new ArrayList<>(List.of(PATH));
        for (int i = 0; i + 1 < way.size(); i++) for (double t = 0; t <= 1; t += 0.02) {
            int x = (int) Math.floor(way.get(i).x() + (way.get(i + 1).x() - way.get(i).x()) * t), z = (int) Math.floor(way.get(i).z() + (way.get(i + 1).z() - way.get(i).z()) * t);
            assertEquals(GROUND, top(x, z), "path at " + x + " " + z);
        }
        for (int z = 50; z > 2; z--) assertTrue(boardwalk(0, z) || top(0, z) == GROUND, "boardwalk at " + z);
    }

    @Test
    void theSmallIslandsLieInTheWaterAndNotInEachOther() {
        for (int i = 0; i < MONUMENTS; i++) {
            Spot a = monument(i);
            for (int x = -2; x <= 2; x++) assertTrue(lagoon((int) Math.floor(a.x()) + x, (int) Math.floor(a.z())), "monument " + i);
            for (int k = 0; k < i; k++) { Spot b = monument(k); assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) >= 3.7, i + " and " + k); }
            assertTrue(Math.abs(a.x()) - 1.9 > 3, "the boardwalk is free");
        }
    }

    @Test
    void everybodyCanWalkOutOfTheLagoon() {
        for (int x = -30; x <= 30; x++) for (int z = 0; z <= 52; z++) if (lagoon(x, z))
            for (int[] d : new int[][]{{1, 0}, {0, 1}}) assertTrue(Math.abs(top(x, z) - top(x + d[0], z + d[1])) <= 1, x + " " + z);
    }

    @Test
    void youWakeUpOnDryLand() {
        for (int i = 0; i < 40; i++) { Spot s = wake(i); assertTrue(s.y() > SEA + 1, i + ": " + s); assertTrue(open((int) Math.floor(s.x()), (int) Math.floor(s.z())), "no palm at " + s); }
    }

    @Test
    void theIslandEndsInsideItsWorld() {
        for (int x = WEST; x <= EAST; x++) { assertTrue(top(x, NORTH) < SEA); assertTrue(top(x, SOUTH) < SEA); }
        for (int z = NORTH; z <= SOUTH; z++) { assertTrue(top(WEST, z) < SEA); assertTrue(top(EAST, z) < SEA); }
    }
}
