package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.managers.CeremonyManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/**
 * Edits a single ceremony phase: title, subtitle, message lines and duration.
 * Text edits use the shared {@link ChatInput} ("type the new value in chat").
 */
public final class CeremonyPhaseGui extends Gui {

    private static final Map<String, String> NO_PH = Map.of();

    private final KMCCore plugin;
    private final String  phase;

    public CeremonyPhaseGui(KMCCore plugin, String phase) {
        super(t("&1Ceremonie: &9{0}", phase), 5);
        ownNavigation();
        this.plugin = plugin;
        this.phase  = phase;
        render();
    }

    private void render() {
        inventory.clear();
        clearActions();
        CeremonyManager cm = plugin.getCeremonyManager();

        String title    = cm.getTitle(phase, NO_PH);
        String subtitle = cm.getSubtitle(phase, NO_PH);
        List<String> msgs = cm.getMessages(phase, NO_PH);
        int dur = cm.getDuration(phase, 8);

        set(4, item(Material.PAPER, "&e&l" + phase, t("&7Fase-instellingen")));

        // Duration — click to cycle +5s (0 → 120).
        button(10, item(Material.CLOCK, t("&f&lDuur"),
                t("&7Nu: &e{0}s", dur),
                t("&eKlik: +5s (0 → 120)")),
                p -> { cm.setDuration(phase, dur >= 120 ? 0 : dur + 5); render(); p.updateInventory(); });

        // Title.
        button(12, item(Material.NAME_TAG, t("&f&lTitel"),
                t("&7Nu: {0}", (title.isBlank() ? t("&8(leeg)") : "&r" + title)),
                t("&eKlik om te wijzigen (typ in chat)")),
                p -> plugin.getChatInput().await(p,
                        t("Typ de nieuwe titel voor '{0}' (& voor kleuren, of 'leeg'):", phase),
                        in -> { cm.setTitle(phase, in.equalsIgnoreCase("leeg") ? "" : in);
                                new CeremonyPhaseGui(plugin, phase).open(p); }));

        // Subtitle.
        button(14, item(Material.NAME_TAG, t("&f&lSubtitel"),
                t("&7Nu: {0}", (subtitle.isBlank() ? t("&8(leeg)") : "&r" + subtitle)),
                t("&eKlik om te wijzigen (typ in chat)")),
                p -> plugin.getChatInput().await(p,
                        t("Typ de nieuwe subtitel voor '{0}' (of 'leeg'):", phase),
                        in -> { cm.setSubtitle(phase, in.equalsIgnoreCase("leeg") ? "" : in);
                                new CeremonyPhaseGui(plugin, phase).open(p); }));

        // Messages: add / clear.
        button(16, item(Material.WRITABLE_BOOK, t("&f&lBerichten (&e{0}&f)", msgs.size()),
                t("&7De chatregels die spelers zien."),
                t("&aLinkerklik-actie: voeg een regel toe")),
                p -> plugin.getChatInput().await(p,
                        t("Typ een nieuwe berichtregel voor '{0}':", phase),
                        in -> { cm.addMessage(phase, in);
                                new CeremonyPhaseGui(plugin, phase).open(p); }));

        button(25, item(Material.LAVA_BUCKET, t("&c&lWis alle berichten"),
                t("&7Verwijdert alle chatregels van deze fase.")),
                p -> { cm.clearMessages(phase); render(); p.updateInventory(); });

        // Preview the messages (read-only) in lore of an info item.
        if (!msgs.isEmpty()) {
            String[] lore = msgs.stream().limit(8).map(m -> "&r" + m).toArray(String[]::new);
            set(22, item(Material.BOOK, t("&7Huidige berichten"), lore));
        }

        button(40, item(Material.ARROW, t("&7« Terug")),
                p -> new CeremonyEditorGui(plugin).open(p));

        fillEmpty();
    }
}
