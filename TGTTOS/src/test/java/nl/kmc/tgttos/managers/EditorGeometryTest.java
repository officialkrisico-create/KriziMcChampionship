package nl.kmc.tgttos.managers;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EditorGeometryTest {

    @Test
    void theFinishBoxIncludesTheBlockOfTheHighCorner() {
        double[] b = EditorGeometry.finishBox(5, 70, 9, 2, 72, 4);
        assertArrayEquals(new double[]{2, 70, 4, 6, 73, 10}, b, 1e-9);
    }

    @Test
    void edgePointsLieOnTheBoxAndIncludeAllEightCorners() {
        double[] box = {0, 0, 0, 4, 2, 6};
        List<double[]> pts = EditorGeometry.edgePoints(box, 1.0);
        for (double[] p : pts) {
            assertTrue(p[0] >= 0 && p[0] <= 4 && p[1] >= 0 && p[1] <= 2 && p[2] >= 0 && p[2] <= 6);
            int onFaces = (p[0] == 0 || p[0] == 4 ? 1 : 0) + (p[1] == 0 || p[1] == 2 ? 1 : 0) + (p[2] == 0 || p[2] == 6 ? 1 : 0);
            assertTrue(onFaces >= 2, "a point on an edge touches at least two faces");
        }
        long corners = pts.stream().filter(p -> (p[0] == 0 || p[0] == 4) && (p[1] == 0 || p[1] == 2) && (p[2] == 0 || p[2] == 6)).count();
        assertEquals(8, corners);
    }

    @Test
    void aTinyStepStillGivesAFiniteNumberOfPoints() {
        assertTrue(EditorGeometry.edgePoints(new double[]{0, 0, 0, 2, 2, 2}, 0.0).size() < 1000);
    }

    @Test
    void theSummaryShowsWhatIsMissing() {
        assertEquals("Spawns 3 | Checkpoints 0 | Finish 1- | Void uit", EditorGeometry.summary(3, 0, true, false, null));
        assertEquals("Spawns 0 | Checkpoints 2 | Finish -- | Void Y 40", EditorGeometry.summary(0, 2, false, false, 40));
    }
}
