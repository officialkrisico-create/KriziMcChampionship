package nl.kmc.kmccore.host;

import nl.kmc.kmccore.host.HostExtras.Personality;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HostExtrasTest {

    private static Map<String, Object> personalities() {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("excited", Map.of("pitch", 1.4, "intro", List.of("Wat een spanning!", Map.of("nl", "Daar gaan we!", "en", "Here we go!"))));
        all.put("calm", Map.of("pitch", 0.8, "results", List.of("Mooi gespeeld.")));
        all.put("empty", Map.of("pitch", 9.0));
        return all;
    }

    @Test
    void personalitiesParseWithTextsPerLanguage() {
        var nl = HostExtras.parsePersonalities(personalities(), "nl");
        assertEquals(3, nl.size());
        assertEquals(1.4f, nl.get("excited").pitch(), 1e-6);
        assertEquals(List.of("Wat een spanning!", "Daar gaan we!"), nl.get("excited").lines().get("intro"));
        var en = HostExtras.parsePersonalities(personalities(), "en");
        assertTrue(en.get("excited").lines().get("intro").contains("Here we go!"));
        assertEquals(2.0f, nl.get("empty").pitch(), 1e-6, "the pitch is clamped");
        assertNull(nl.get("empty").remark("intro", new Random(1)));
        assertTrue(HostExtras.parsePersonalities(null, "nl").isEmpty());
    }

    @Test
    void aRemarkComesFromTheRightMoment() {
        var p = HostExtras.parsePersonalities(personalities(), "nl").get("calm");
        assertEquals("Mooi gespeeld.", p.remark("results", new Random(1)));
        assertNull(p.remark("intro", new Random(1)));
    }

    @Test
    void chooseHandlesRandomNoneAndUnknown() {
        var all = HostExtras.parsePersonalities(personalities(), "nl");
        assertEquals("calm", HostExtras.choose(all, "Calm", new Random(1)).id());
        assertNull(HostExtras.choose(all, "none", new Random(1)));
        assertNull(HostExtras.choose(all, "grumpy", new Random(1)));
        assertNull(HostExtras.choose(Map.of(), "random", new Random(1)));
        Personality any = HostExtras.choose(all, "random", new Random(3));
        assertNotNull(any);
        assertTrue(all.containsKey(any.id()));
    }

    @Test
    void chatReactionsMatchTheFirstRuleAndFillInThePlayer() {
        List<Object> rules = List.of(
                Map.of("match", "\\bgg\\b", "replies", List.of("Goed gespeeld, {player}!")),
                Map.of("match", "host", "replies", List.of("Ja, ik ben er!")),
                Map.of("match", "([", "replies", List.of("kapot")),                 // invalid regex: skipped
                Map.of("match", "x", "replies", List.of()));                          // no replies: skipped
        var parsed = HostExtras.parseReactions(rules, "nl");
        assertEquals(2, parsed.size());
        assertEquals("Goed gespeeld, Anna!", HostExtras.reactTo(parsed, "GG iedereen", "Anna", new Random(1)));
        assertEquals("Ja, ik ben er!", HostExtras.reactTo(parsed, "hoi host", "Anna", new Random(1)));
        assertNull(HostExtras.reactTo(parsed, "niets bijzonders", "Anna", new Random(1)));
        assertNull(HostExtras.reactTo(parsed, null, "Anna", new Random(1)));
    }

    @Test
    void aReactionNeedsCooldownAndLuck() {
        Random always = new Random() { @Override public double nextDouble() { return 0.0; } };
        assertFalse(HostExtras.mayReact(10_000, 5_000, 10_000, 1.0, always));
        assertTrue(HostExtras.mayReact(20_000, 5_000, 10_000, 1.0, always));
        assertFalse(HostExtras.mayReact(20_000, 5_000, 10_000, 0.0, always));
    }

    @Test
    void theRevealUncoversLetterByLetter() {
        var f = HostExtras.revealFrames("§6Spleef");
        assertEquals(7, f.size());
        assertEquals("§8_ §8_ §8_ §8_ §8_ §8_", f.get(0));
        assertTrue(f.get(1).startsWith("§f§lS "));
        assertEquals("§f§lS §f§lp §f§ll §f§le §f§le §f§lf", f.get(6));
        var spaced = HostExtras.revealFrames("Block Party");
        assertEquals(12, spaced.size());
        assertTrue(spaced.get(0).contains("  "), "a space stays a gap");
        assertEquals(1, HostExtras.revealFrames("").size());
    }

    @Test
    void theTrailerHasNameGoalRulesAndDuration() {
        var cards = HostExtras.trailer("Spleef", "Laat de rest vallen.", List.of("Graaf de vloer weg.", "Blijf staan.", "Derde regel."), "ongeveer 5 minuten", null, 2);
        assertEquals(5, cards.size());
        assertEquals("§6§lSpleef", cards.get(0).title());
        assertTrue(cards.get(2).title().contains("Graaf de vloer weg."));
        assertTrue(cards.get(4).title().contains("5 minuten"));
        var custom = HostExtras.trailer("X", "", List.of("a"), "", List.of("eigen 1", "eigen 2"), 5);
        assertEquals(3, custom.size());
        assertTrue(custom.get(1).title().contains("eigen 1"));
    }

    @Test
    void theVoiceIdIsStableAndIgnoresColoursAndSpacing() {
        String a = HostExtras.voiceId("nl", "§6Welkom   bij KMC!");
        assertEquals(12, a.length());
        assertEquals(a, HostExtras.voiceId("NL", "Welkom bij KMC!"));
        assertNotEquals(a, HostExtras.voiceId("en", "Welkom bij KMC!"));
        assertNotEquals(a, HostExtras.voiceId("nl", "Welkom bij KMC"));
        assertEquals("Welkom bij KMC!", HostExtras.voicePlain("  §6Welkom\n bij  KMC!  "));
    }
}
