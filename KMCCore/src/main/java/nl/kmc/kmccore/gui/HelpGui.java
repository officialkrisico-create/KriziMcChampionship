package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.service.GameRegistryService;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/**
 * Help / Wiki GUI — explains the tournament and lists every game. Click a game
 * to open a detailed explanation ({@link HelpDetailGui}).
 */
public final class HelpGui extends Gui {

    private final KMCCore plugin;

    public HelpGui(KMCCore plugin) {
        super(t("&1&lKMC — Hoe werkt het?"), 6);
        this.plugin = plugin;
        render();
    }

    private void render() {
        set(4, item(Material.ENCHANTED_BOOK, "&6&l" + plugin.getConfig().getString("tournament.name", "KMC Toernooi"),
                t("&7Teams strijden in meerdere mini-games"),
                t("&7om de meeste punten. Het team met de"),
                t("&7meeste punten aan het eind wint!"),
                "",
                t("&7• Punten tellen voor jou én je team"),
                t("&7• Latere rondes geven meer punten"),
                t("&7• Stem op de volgende game met &e/kmcvote"),
                "",
                t("&eKlik op een game voor de volledige uitleg.")));

        List<GameRegistration> regs = new ArrayList<>();
        GameRegistryService registry = registry();
        if (registry != null) regs.addAll(registry.getAll());

        // Centred 7-wide grid (columns 1-7, rows 2-4).
        int idx = 0;
        if (!regs.isEmpty()) {
            for (GameRegistration reg : regs) {
                int slot = (2 + idx / 7) * 9 + (1 + idx % 7);
                if (slot >= 45) break;
                button(slot, item(reg.getIcon() != null ? reg.getIcon() : Material.PAPER,
                        "&e&l" + reg.getDisplayName(),
                        "&7" + safe(nl.kmc.kmccore.lang.Texts.known(reg.getDescription())),
                        "",
                        t("&eKlik voor uitleg")),
                        p -> new HelpDetailGui(plugin, reg).open(p));
                idx++;
            }
        } else {
            // V1 fallback (no rich descriptions available).
            for (var g : plugin.getGameManager().getAllGames()) {
                int slot = (2 + idx / 7) * 9 + (1 + idx % 7);
                if (slot >= 45) break;
                set(slot, item(g.getIcon() != null ? g.getIcon() : Material.PAPER,
                        "&e&l" + g.getDisplayName(),
                        t("&7Min. spelers: &f{0}", g.getMinPlayers())));
                idx++;
            }
        }

        button(49, item(Material.BARRIER, t("&c&lSluiten")), org.bukkit.entity.Player::closeInventory);
        fillEmpty();
    }

    private static String safe(String s) { return (s == null || s.isBlank()) ? "—" : s; }

    private GameRegistryService registry() {
        return nl.kmc.kmccore.KMCCore.getInstance().getServices().get(GameRegistryService.class);
    }
}
