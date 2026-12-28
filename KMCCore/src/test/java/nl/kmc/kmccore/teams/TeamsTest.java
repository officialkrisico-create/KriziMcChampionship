package nl.kmc.kmccore.teams;

import nl.kmc.core.domain.KMCTeam;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static nl.kmc.kmccore.teams.Registrations.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class TeamsTest {

    @Test
    void theCaptainIsAlwaysAMember() {
        KMCTeam t = new KMCTeam("rood", "Rood", ChatColor.RED, ChatColor.RED);
        assertNull(t.getCaptain());
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), stranger = UUID.randomUUID();
        t.addMember(a);
        t.addMember(b);
        assertEquals(a, t.getCaptain(), "the first member when nobody was chosen");
        assertFalse(t.setCaptain(stranger));
        assertTrue(t.setCaptain(b));
        assertTrue(t.isCaptain(b));
        t.removeMember(b);
        assertEquals(a, t.getCaptain(), "somebody takes over when the captain leaves");
        t.addMember(b);
        assertEquals(a, t.getCaptain(), "and coming back does not give it back");
        t.removeMember(a);
        t.removeMember(b);
        assertNull(t.getCaptain());
    }

    @Test
    void aTeamKeepsAValidNameAndColour() {
        KMCTeam t = new KMCTeam("rood", "Rood", ChatColor.RED, ChatColor.RED);
        t.setDisplayName("  ");
        t.setColor(ChatColor.BOLD);
        assertEquals("Rood", t.getDisplayName());
        assertEquals(ChatColor.RED, t.getColor());
        t.setColor(ChatColor.AQUA);
        assertEquals(ChatColor.AQUA, t.getTagColor());
    }

    @Test
    void playersAreDividedEvenlyAndNobodyIsLost() {
        for (int players = 0; players <= 40; players++) {
            Map<String, Integer> sizes = new LinkedHashMap<>(Map.of());
            sizes.put("a", 3); sizes.put("b", 0); sizes.put("c", 1); sizes.put("d", 0);
            List<Integer> who = new ArrayList<>();
            for (int i = 0; i < players; i++) who.add(i);
            var d = TeamDivider.divide(who, sizes, 4);
            assertEquals(players, d.team().size() + d.left().size());
            Map<String, Integer> now = new HashMap<>(sizes);
            d.team().values().forEach(t -> now.merge(t, 1, Integer::sum));
            assertTrue(now.values().stream().allMatch(n -> n <= 4), "never over the maximum");
            if (!d.left().isEmpty()) assertTrue(now.values().stream().allMatch(n -> n == 4), "only when everything is full");
            if (players >= 8 && players <= 12) assertTrue(now.values().stream().mapToInt(n -> n).max().orElse(0) - now.values().stream().mapToInt(n -> n).min().orElse(0) <= 1);
        }
    }

    @Test
    void registrationsAreUniqueOrderedAndLimited() {
        Registrations r = new Registrations(null);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        assertEquals(CLOSED, r.add(a, "A", 2));
        r.setOpen(true);
        assertEquals(OK, r.add(a, "A", 2));
        assertEquals(ALREADY, r.add(a, "A", 2));
        assertEquals(OK, r.add(b, "B", 2));
        assertEquals(FULL, r.add(c, "C", 2));
        assertEquals(OK, r.add(c, "C", 0), "0 = no limit");
        assertEquals(List.of("A", "B", "C"), List.copyOf(r.all().values()));
        r.setOpen(false);
        assertEquals(OK, r.remove(b), "signing off is always possible");
        assertEquals(NOT_REGISTERED, r.remove(b));
        r.clear();
        assertEquals(0, r.size());
    }

    @Test
    void everyStatusFollowsFromTheSituation() {
        assertEquals(PlayerStatus.NO_TEAM, PlayerStatus.of(true, false, false, true, false));
        assertEquals(PlayerStatus.REGISTERED, PlayerStatus.of(false, false, true, false, false));
        assertEquals(PlayerStatus.OFFLINE, PlayerStatus.of(false, true, true, true, false));
        assertEquals(PlayerStatus.LOBBY, PlayerStatus.of(true, true, false, false, true), "a ghost only counts during a game");
        assertEquals(PlayerStatus.OUT, PlayerStatus.of(true, true, false, true, true));
        assertEquals(PlayerStatus.PLAYING, PlayerStatus.of(true, true, false, true, false));
    }
}
