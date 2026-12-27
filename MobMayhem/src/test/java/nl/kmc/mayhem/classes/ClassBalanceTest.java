package nl.kmc.mayhem.classes;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClassBalanceTest {

    private static List<UUID> ids(int n) {
        UUID[] out = new UUID[n];
        for (int i = 0; i < n; i++) out[i] = new UUID(0, i + 1);
        return List.of(out);
    }

    private static long count(Map<UUID, PlayerClass> m, PlayerClass c) { return m.values().stream().filter(x -> x == c).count(); }

    @Test
    void whatPlayersPickedIsKept() {
        var members = ids(4);
        var chosen = new HashMap<UUID, PlayerClass>();
        chosen.put(members.get(0), PlayerClass.GUNNER);
        chosen.put(members.get(1), PlayerClass.GUNNER);
        var out = ClassBalance.fill(members, chosen);
        assertEquals(PlayerClass.GUNNER, out.get(members.get(0)));
        assertEquals(PlayerClass.GUNNER, out.get(members.get(1)));
        assertEquals(4, out.size());
    }

    @Test
    void aTeamThatPickedNothingGetsATankAHealerAndAGunner() {
        var out = ClassBalance.fill(ids(4), Map.of());
        assertTrue(count(out, PlayerClass.TANK) >= 1 && count(out, PlayerClass.HEALER) >= 1 && count(out, PlayerClass.GUNNER) >= 1);
    }

    @Test
    void unpickedPlayersFillTheMissingRoles() {
        var members = ids(3);
        var chosen = Map.of(members.get(0), PlayerClass.GUNNER);
        var out = ClassBalance.fill(members, chosen);
        assertEquals(PlayerClass.TANK, out.get(members.get(1)), "the tank comes first");
        assertEquals(PlayerClass.HEALER, out.get(members.get(2)));
    }

    @Test
    void aSmallTeamGetsNoHealer() {
        var out = ClassBalance.fill(ids(2), Map.of());
        assertEquals(1, count(out, PlayerClass.TANK));
        assertEquals(1, count(out, PlayerClass.GUNNER));
        assertEquals(0, count(out, PlayerClass.HEALER));
    }

    @Test
    void aSoloPlayerBecomesATank() {
        var out = ClassBalance.fill(ids(1), Map.of());
        assertEquals(PlayerClass.TANK, out.values().iterator().next());
    }

    @Test
    void aBigTeamStillHasEveryRole() {
        var out = ClassBalance.fill(ids(8), Map.of());
        assertEquals(8, out.size());
        assertTrue(count(out, PlayerClass.TANK) >= 1 && count(out, PlayerClass.HEALER) >= 1 && count(out, PlayerClass.GUNNER) >= 1);
    }

    @Test
    void classesParseByName() {
        assertEquals(PlayerClass.HEALER, PlayerClass.parse(" Healer "));
        assertNull(PlayerClass.parse("mage"));
        assertNull(PlayerClass.parse(null));
    }
}
