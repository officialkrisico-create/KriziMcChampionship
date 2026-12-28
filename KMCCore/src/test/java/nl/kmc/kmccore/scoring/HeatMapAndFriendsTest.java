package nl.kmc.kmccore.scoring;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HeatMapAndFriendsTest {

    @Test
    void levelsGoFromNothingToTheMaximum() {
        assertEquals(0, HeatMap.level(0, 100, 6));
        assertEquals(0, HeatMap.level(50, 0, 6));
        assertEquals(1, HeatMap.level(1, 100, 6));
        assertEquals(6, HeatMap.level(100, 100, 6));
        assertEquals(3, HeatMap.level(50, 100, 6));
        assertEquals(6, HeatMap.level(500, 100, 6));
    }

    @Test
    void theChatMapHasAHeaderAndARowPerTeam() {
        int[][] v = {{100, 0, 50}, {10, 20, 0}};
        var lines = HeatMap.chat(List.of("Rood", "Blauw"), v);
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).endsWith("123"));
        assertTrue(lines.get(1).contains("Rood") && lines.get(1).contains("(§7150"));
        assertTrue(lines.get(1).startsWith("§c■§8■"), lines.get(1));       // the hottest square, then an empty one
        assertTrue(lines.get(2).contains("Blauw"));
    }

    @Test
    void theHtmlMapEscapesLabelsAndShowsTotals() {
        int[][] v = {{5, 10}};
        String h = HeatMap.html(List.of("A<B"), List.of("g1", "g2"), v);
        assertTrue(h.contains("A&lt;B"));
        assertTrue(h.contains("<td>15</td>"));
        assertTrue(h.contains("hsl(0,70%,45%)"), "the maximum is red");
        assertTrue(HeatMap.max(new int[0][0]) == 0);
    }

    @Test
    void friendsAreOneWayAndLimited() {
        var b = new FriendBook();
        UUID a = UUID.randomUUID(), c = UUID.randomUUID();
        assertEquals("self", b.add(a, a));
        assertNull(b.add(a, c));
        assertEquals("already", b.add(a, c));
        assertTrue(b.isFriend(a, c));
        assertFalse(b.isFriend(c, a));
        assertEquals(List.of(a), b.watchers(c));
        assertTrue(b.remove(a, c));
        assertFalse(b.remove(a, c));
        for (int i = 0; i < FriendBook.MAX_FRIENDS; i++) assertNull(b.add(a, UUID.randomUUID()));
        assertEquals("full", b.add(a, UUID.randomUUID()));
    }

    @Test
    void theFriendMapRoundTrips() {
        var b = new FriendBook();
        UUID a = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
        b.add(a, c);
        b.add(a, d);
        var back = FriendBook.fromMap(b.toMap());
        assertEquals(b.of(a), back.of(a));
        assertTrue(FriendBook.fromMap(null).of(a).isEmpty());
    }
}
