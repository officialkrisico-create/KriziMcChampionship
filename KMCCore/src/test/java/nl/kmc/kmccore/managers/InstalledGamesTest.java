package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.models.KMCGame;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InstalledGamesTest {

    private static final List<KMCGame> LISTED = List.of(
            new KMCGame("tnt_tag", "TNT Tag", Material.TNT, 2),
            new KMCGame("old_game", "Old Game", Material.PAPER, 2));

    private static List<String> ids(Set<String> loaded) {
        return GameManager.installedOnly(LISTED, loaded::contains).stream().map(KMCGame::getId).toList();
    }

    @Test
    void aGameWithoutAPluginIsNotOffered() {
        assertEquals(List.of("tnt_tag"), ids(Set.of("tnt_tag")));
    }

    @Test
    void withoutARegistryNothingIsHidden() {
        assertEquals(List.of("tnt_tag", "old_game"), ids(Set.of()));
    }
}
