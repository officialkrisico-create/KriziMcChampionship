package nl.kmc.kmccore.presentation.opening;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DroneShapesTest {

    @Test void everyPictureUsesAllDronesAndHidesNoPartOfTheDrawing() {
        assertTrue(DroneShapes.DRONES > 150 && DroneShapes.DRONES <= 300, "" + DroneShapes.DRONES);
        for (int n = 0; n < DroneShapes.PICTURES.size(); n++) {
            List<DroneShapes.Dot> dots = DroneShapes.picture(n);
            assertEquals(DroneShapes.DRONES, dots.size());
            Set<DroneShapes.Dot> places = new HashSet<>(dots);
            assertEquals(DroneShapes.PICTURES.get(n).chars().filter(Character::isLetter).count(), places.size());
            for (var d : dots) assertTrue(Math.abs(d.x()) < 26 && Math.abs(d.y()) < 12, "fits in the shot and stays off the ground: " + d);
        }
    }

    @Test void thePicturesFitBetweenTheOpeningAndTheBuildUp() {
        assertEquals(ShowMusic.BUILD - ShowMusic.DRONES, 3 * DroneShapes.PICTURES.size());
    }
}
