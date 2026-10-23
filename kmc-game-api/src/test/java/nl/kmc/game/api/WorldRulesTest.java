package nl.kmc.game.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The names WorldRules looks up must exist on the server API it is built against, so a rename is caught at build time.
 * The classes are loaded without initialising them (that needs a running server).
 */
class WorldRulesTest {

    @Test
    void everyRuleExistsUnderItsCurrentName() throws Exception {
        Class<?> rules = Class.forName("org.bukkit.GameRules", false, getClass().getClassLoader());
        for (WorldRules.Rule r : WorldRules.Rule.values()) {
            assertNotNull(rules.getField(WorldRules.names(r)[0]), "GameRules." + WorldRules.names(r)[0]);
        }
    }

    @Test
    void theOldClassIsStillThere() throws Exception {
        Class<?> old = Class.forName("org.bukkit.GameRule", false, getClass().getClassLoader());
        assertNotNull(old.getField(WorldRules.names(WorldRules.Rule.SPAWN_MOBS)[1]));
    }
}
