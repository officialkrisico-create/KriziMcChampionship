package nl.kmc.kmccore.achievements;

import nl.kmc.core.points.PointActions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class GameAchievementsTest {

    @Test
    void everyGameHasOneForWinningAndOneOfItsOwn() {
        var games = new TreeSet<String>();
        PointActions.all().forEach(a -> games.add(a.game()));
        assertEquals(17, games.size());
        for (String g : games) {
            assertNotNull(AchievementRegistry.get("win_" + g), g);
            assertNotNull(AchievementRegistry.get("play_" + g), g);
        }
        assertEquals(games.size() * 2, GameAchievements.all().size());
    }

    @Test
    void theyCountAnActionThatExists() {
        for (var s : GameAchievements.specials()) {
            assertNotNull(PointActions.get(s.game(), s.action()), s.toString());
            assertEquals("play_" + s.game(), GameAchievements.forAction(s.game(), s.action()));
            assertTrue(s.times() > 0);
        }
        assertNull(GameAchievements.forAction("tgttos", "late"));
    }

    /** A hook that nobody calls means an achievement that nobody can get: that was the case for twenty of them. */
    @Test
    void everyHookIsCalledSomewhere() throws Exception {
        String manager = Files.readString(Path.of("src/main/java/nl/kmc/kmccore/achievements/AchievementManager.java"));
        StringBuilder rest = new StringBuilder();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java") && !p.endsWith("AchievementManager.java"))::iterator) rest.append(Files.readString(f));
        }
        var hooks = java.util.regex.Pattern.compile("public void (on\\w+)\\(UUID").matcher(manager);
        var dead = new TreeSet<String>();
        int seen = 0;
        while (hooks.find()) { seen++; if (!java.util.regex.Pattern.compile("(chievements?|AchievementManager\\(\\)|\\ba)\\s*(->\\s*a)?\\.\\s*" + hooks.group(1) + "\\(").matcher(rest).find()) dead.add(hooks.group(1)); }
        assertTrue(seen >= 8, "found " + seen);
        assertEquals(new TreeSet<String>(), dead);
        for (Achievement a : AchievementRegistry.getAll())
            if (!GameAchievements.isGame(a)) assertTrue(manager.contains('"' + a.getId() + '"') || rest.toString().contains("unlock(p.getUniqueId(), \"" + a.getId()) || rest.toString().contains("unlock(winner, \"" + a.getId()), a.getId());
    }
}
