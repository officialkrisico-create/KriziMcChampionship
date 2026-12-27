package nl.kmc.hitw.wall;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Everything a {@link WallShapeBuilder} needs to know about the moment a wall is created.
 *
 * @param halfWidth      lateral half-extent of the wall (covers the whole platform)
 * @param anchorU        sideways position (in the wall's frame) the players are clustered around, or where
 *                       the previous gap is — new gaps are placed near it so every wall stays reachable
 * @param reach          how far (blocks) from {@code anchorU} the main gap may be placed — derived from how
 *                       long players get before the wall arrives
 * @param maxAbsU        gaps are kept inside {@code [-maxAbsU, +maxAbsU]} (the platform's usable width)
 * @param gapScale       multiplier on every gap width (events shrink holes with this)
 * @param spawnS         distance from the centre at which the wall appears (moving walls plan their motion between here and the platform)
 * @param platformRadius the platform edge: from this distance on the wall is over the players
 * @param teams          the teams that are playing, ordered from left to right by where their players stand (team gates)
 * @param teamMaterials  team id → the concrete block of its colour (team gates)
 * @param overlapWidth   width of the gap of the wall part right in front of this one in a series combo (0 = none): a sliding gap then never moves
 *                       further from that gap than leaves at least one block of both gaps open on top of each other
 */
public record WallBuildContext(double halfWidth, double anchorU, double reach, double maxAbsU,
                               double gapScale, Random rnd, double spawnS, double platformRadius,
                               List<String> teams, Map<String, String> teamMaterials, double overlapWidth) {

    public WallBuildContext(double halfWidth, double anchorU, double reach, double maxAbsU,
                            double gapScale, Random rnd, double spawnS, double platformRadius,
                            List<String> teams, Map<String, String> teamMaterials) {
        this(halfWidth, anchorU, reach, maxAbsU, gapScale, rnd, spawnS, platformRadius, teams, teamMaterials, 0);
    }

    public WallBuildContext(double halfWidth, double anchorU, double reach, double maxAbsU, double gapScale, Random rnd) {
        this(halfWidth, anchorU, reach, maxAbsU, gapScale, rnd, 42, 18, List.of(), Map.of());
    }

    /** 0 when the wall appears, 1 when it reaches the platform edge (clamped). */
    public double approach(double s) {
        double span = Math.max(1e-6, spawnS - platformRadius);
        return Math.max(0, Math.min(1, (spawnS - s) / span));
    }
}
