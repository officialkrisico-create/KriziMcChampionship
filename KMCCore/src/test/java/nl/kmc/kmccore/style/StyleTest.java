package nl.kmc.kmccore.style;

import nl.kmc.core.points.PointActions;
import nl.kmc.kmccore.managers.BreakPlan;
import nl.kmc.kmccore.music.KmcTune;
import nl.kmc.kmccore.scoring.PlayerStatsLog.Row;
import org.bukkit.ChatColor;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Logos, dances, titles, nicknames, the breaks and the tune. */
class StyleTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    private static YamlConfiguration lang(String code) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(StyleTest.class.getResourceAsStream("/lang/" + code + ".yml"), StandardCharsets.UTF_8));
    }

    @Test
    void aLogoIsDrawnAndReadBack() {
        Logo l = Logo.EMPTY.with(0, 0, 5).with(6, 4, 15).with(3, 2, 0);
        assertTrue(Logo.valid(l.cells()));
        assertEquals(DyeColor.RED, l.at(0, 0));
        assertEquals(DyeColor.PINK, l.at(6, 4));
        assertNull(l.at(1, 0));
        assertEquals(Material.BLUE_CONCRETE, l.block(1, 0, Material.BLUE_CONCRETE));
        assertEquals(Logo.EMPTY, l.with(0, 0, -1).with(6, 4, -1).with(3, 2, -1));
        assertFalse(Logo.valid("zz"));
        assertFalse(Logo.valid(null));
        assertEquals(16, Set.copyOf(Logo.COLOURS).size());
        List<String> lines = l.lines(ChatColor.BLUE);
        assertEquals(Logo.TALL, lines.size());
        for (String s : lines) assertEquals("█".repeat(Logo.WIDE), ChatColor.stripColor(s).replaceAll("§.", ""));
    }

    @Test
    void thePaintsDoNotCoverTheDrawingOrTheButtons() {
        Set<Integer> slots = new HashSet<>(List.of(51, 52, 53));
        for (int y = 0; y < Logo.TALL; y++) for (int x = 0; x < Logo.WIDE; x++) assertTrue(slots.add(y * 9 + x));
        for (int i = 0; i < Logo.COLOURS.size(); i++) { assertTrue(slots.add(LogoGui.paint(i)), "paint " + i); assertTrue(LogoGui.paint(i) < 54); }
    }

    @Test
    void dancersStayOnTheirFloorAndMove() {
        for (Dance d : Dance.values()) {
            Set<Dance.Step> seen = new HashSet<>();
            for (int t = 0; t < 200; t++) {
                Dance.Step s = d.at(t);
                assertTrue(s.up() >= 0 && s.up() <= 1.7 && Math.abs(s.side()) <= 1 && Math.abs(s.nod()) <= 90, d + " at " + t + ": " + s);
                seen.add(s);
            }
            assertTrue(seen.size() > 2, d + " hardly moves");
            assertSame(d, Dance.byId(d.name().toLowerCase()));
        }
        assertNull(Dance.byId(""));
    }

    private static Row row(int tournament, String game, int place, int points, int kills) {
        return new Row(tournament, tournament, 1, 1, game, A, "A", "Rood", place, 8, points, points, kills, 0);
    }

    @Test
    void titlesAreEarned() {
        assertEquals(List.of("newcomer"), Titles.earned(List.of(), false));
        assertEquals(List.of("newcomer"), Titles.earned(List.of(row(1, "tnt_tag", 1, 0, 0)), false), "first with nothing is no win");
        var t = Titles.earned(List.of(row(1, "tnt_tag", 1, 50, 0), row(2, "tgttos", 4, 20, 99), row(3, "tgttos", 3, 20, 1)), true);
        assertEquals(List.of("newcomer", "regular", "winner", "hunter", "record", "win-tnt_tag"), t);
        for (String code : List.of("nl", "en")) {
            var y = lang(code);
            for (String g : Titles.GENERAL) assertTrue(y.isString("style.title." + g), code + " " + g);
            for (String g : nl.kmc.kmccore.show.GameStyle.all().keySet()) assertTrue(y.isString("style.title." + Titles.ofGame(g)), code + " " + g);
        }
    }

    @Test
    void everyNicknameBelongsToSomethingThatCanBeDone() {
        Set<String> ids = new HashSet<>();
        var dutch = lang("nl");
        var english = lang("en");
        for (Nicknames.Kind k : Nicknames.all()) {
            assertTrue(ids.add(k.id()), k.id());
            if (!List.of("kill", "death").contains(k.action()))
                assertTrue(PointActions.all().stream().anyMatch(a -> a.id().equals(k.game() + "." + k.action())), "no action " + k.game() + "." + k.action());
            for (var y : List.of(dutch, english)) { assertTrue(y.isString("style.nick." + k.id()), k.id()); assertTrue(y.isString("style.nick-why." + k.id()), k.id()); }
        }
        for (String g : nl.kmc.kmccore.show.GameStyle.all().keySet()) assertTrue(Nicknames.all().stream().anyMatch(k -> k.game().equals(g)), "no nickname for " + g);
    }

    @Test
    void aNicknameIsForWhoStandsOut() {
        var got = Nicknames.pick("blockball", Map.of("goal", Map.of(A, 3, B, 1)), Map.of());
        assertEquals(new Nicknames.Given(A, "topscorer", 3), got);
        assertNull(Nicknames.pick("blockball", Map.of("goal", Map.of(A, 3, B, 3)), Map.of()), "equally good is not standing out");
        assertNull(Nicknames.pick("blockball", Map.of("goal", Map.of(A, 1)), Map.of()), "once is not enough");
        assertNull(Nicknames.pick("blockball", Map.of("goal", Map.of(A, 3)), Map.of(A, "wall")), "he has a name already");
        assertNull(Nicknames.pick("blockball", Map.of("goal", Map.of(A, 3)), Map.of(B, "topscorer")), "the name is taken");
        assertEquals("meteor", Nicknames.pick("tnt_tag", Map.of("death", Map.of(B, 7)), Map.of()).id());
        assertNull(Nicknames.pick("tnt_tag", Map.of(), Map.of()));
    }

    @Test
    void twoShortBreaksInsteadOfOneLong() {
        assertEquals(new BreakPlan(List.of(3, 5), 150), BreakPlan.of(8, 2, 300, 0));
        assertEquals(new BreakPlan(List.of(4), 300), BreakPlan.of(8, 1, 300, 0));
        assertEquals(new BreakPlan(List.of(4), 300), BreakPlan.of(8, 2, 300, 4), "an admin chose the round himself");
        assertEquals(new BreakPlan(List.of(1), 300), BreakPlan.of(2, 2, 300, 0), "two rounds have room for one");
        assertTrue(BreakPlan.of(1, 2, 300, 0).afterRounds().isEmpty());
        for (int r = 2; r < 20; r++) for (int n = 1; n < 5; n++) for (int at : BreakPlan.of(r, n, 300, 0).afterRounds()) assertTrue(at >= 1 && at < r, r + " rounds, break after " + at);
        BreakPlan p = BreakPlan.of(8, 2, 300, 0);
        assertEquals(1, p.after(3));
        assertEquals(2, p.after(5));
        assertEquals(0, p.after(4));
    }

    @Test
    void theTuneHasFiveNotes() {
        assertEquals(3, KmcTune.ALL.size());
        for (KmcTune.Tune t : KmcTune.ALL) {
            assertEquals(5, t.notes().length);
            assertEquals(5, t.at().length);
            for (int i = 0; i < 5; i++) { assertTrue(t.notes()[i] >= 0 && t.notes()[i] <= 24); assertTrue(i == 0 || t.at()[i] > t.at()[i - 1]); }
        }
    }
}
