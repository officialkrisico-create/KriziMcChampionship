package nl.kmc.kmccore.lobby.living;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LivingLobbyTest {

    private static String draw(String text) {
        StringBuilder s = new StringBuilder();
        var cells = Pixels.cells(text);
        for (int y = 0; y < 5; y++) { for (int x = 0; x < Pixels.width(text); x++) s.append(cells.contains(new Pixels.Cell(x, y)) ? '#' : '.'); s.append('\n'); }
        return s.toString();
    }

    @Test
    void lettersLookLikeLetters() {
        assertEquals("#.#\n#.#\n###\n..#\n..#\n", draw("4"));
        assertEquals("##.\n#.#\n##.\n#.#\n#.#\n", draw("R"));
        assertEquals("###..\n#.#.#\n#.#..\n#.#.#\n###..\n", draw("0:"));
        for (char c = 'A'; c <= 'Z'; c++) assertFalse(Pixels.cells("" + c).isEmpty(), "" + c);
        for (char c = '0'; c <= '9'; c++) assertFalse(Pixels.cells("" + c).isEmpty(), "" + c);
    }

    @Test
    void theClockFitsOnItsBoard() {
        assertEquals("01:05", BlockClock.time(65));
        assertEquals("99:59", BlockClock.time(99 * 60 + 59));
        for (String t : List.of("88:88", "KMC")) {
            assertEquals(Pixels.cells(t).size(), BlockClock.cells(t).size(), t);
            assertTrue(Pixels.width(t) <= BlockClock.COLUMNS);
        }
    }

    @Test
    void theClothHasEveryCellOnce() {
        for (char c : "RAPW8".toCharArray()) {
            int n = 0, lit = 0;
            for (var r : TeamFlag.runs(nl.kmc.kmccore.style.Logo.letter(c, false))) { n += r.cells(); if (r.colour() != null) lit += r.cells(); }
            assertEquals(TeamFlag.WIDE * TeamFlag.TALL, n);
            assertEquals(Pixels.cells("" + c).size(), lit);
        }
    }

    @Test
    void campsGrowWithPointsAndNeverAllAtOnce() {
        assertEquals(0, CampMath.level(0, 0, 0, 12));
        assertEquals(0, CampMath.level(0, 900, 1, 12));
        assertEquals(CampMath.TOP, CampMath.level(9000, 9000, 12, 12));
        assertTrue(CampMath.level(750, 750, 1, 12) <= 1, "one game is not a whole camp");
        int had = 0;
        for (int g = 1; g <= 12; g++) { int l = CampMath.level(700 * g, 700 * g, g, 12); assertTrue(l >= had); had = l; }
        assertTrue(CampMath.level(4500, 9000, 12, 12) < CampMath.TOP);
    }

    @Test
    void theLeaderHangsHighest() {
        for (int r = 1; r < 8; r++) assertTrue(CampMath.flag(r, 8, true) > CampMath.flag(r + 1, 8, true));
        assertEquals(CampMath.flag(1, 8, false), CampMath.flag(8, 8, false), "nobody leads without points");
    }

    @Test
    void everyGameHasItsOwnModel() {
        for (String g : List.of("team_skywars", "tgttos", "quake_craft", "adventure_escape", "skybound_sprint", "spleef_teams", "bingo_teams", "tnt_tag", "block_party", "hole_in_the_wall",
                "formula_mc", "knockout_kings", "crafting_countdown", "chaos_carousel", "pyro_panic", "laser_logic", "blockball")) assertTrue(Miniatures.games().contains(g), g);
        for (String g : Miniatures.games()) for (Piece p : Miniatures.of(g)) {
            assertTrue(p.y() >= 0 && p.y() + p.h() < 4, g + " " + p);
            double a = Math.toRadians(p.ry()), c = Math.abs(Math.cos(a)), s = Math.abs(Math.sin(a));       // the turned piece
            assertTrue(Math.abs(p.x()) + (p.w() * c + p.d() * s) / 2 <= 1.75 && Math.abs(p.z()) + (p.w() * s + p.d() * c) / 2 <= 1.75, g + " " + p);
        }
    }
}
