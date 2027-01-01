package nl.kmc.kmccore.style;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.gui.Gui;
import nl.kmc.kmccore.lang.Texts;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

import static nl.kmc.kmccore.lang.Texts.t;

/** Everybody's own things: his victory dance and the title under his name; the captain finds the logo of the team here too. */
public final class StyleGui extends Gui {

    private final KMCCore plugin;

    public StyleGui(KMCCore plugin, Player p) {
        super(t("&8Jouw dansje en titel"), 6);
        this.plugin = plugin;
        draw(p);
    }

    private void draw(Player p) {
        clearActions();
        inventory.clear();
        var styles = plugin.getPlayerStyles();
        var id = p.getUniqueId();
        Dance mine = styles.dance(id);
        set(0, item(Material.JUKEBOX, t("&d&lJouw dansje"), t("&7Zo dans je als je team wint")));
        int slot = 1;
        for (Dance d : Dance.values()) {
            if (slot == 8) slot = 10;
            button(slot++, item(d.icon, (d == mine ? "&a&l✔ " : "&f") + t(d.label), t("&7Klik: kiezen en bekijken")), q -> { styles.dance(id, d); draw(q); q.closeInventory(); styles.preview(q); });
        }
        set(18, item(Material.NAME_TAG, t("&e&lDe titel onder je naam"), t("&7Je verdient ze door te spelen")));
        String now = styles.chosen(id), lang = plugin.getLanguageManager().getLanguage(id);
        button(19, item(Material.BARRIER, (now.isEmpty() ? "&a&l✔ " : "&f") + t("Geen titel")), q -> { styles.title(id, ""); draw(q); });
        slot = 20;
        List<String> have = styles.titles(id);
        for (String title : have) {
            if (slot > 43) break;
            button(slot++, item(title.equals(Titles.NICKNAME) ? Material.WRITABLE_BOOK : Titles.game(title) != null ? Material.GOLD_NUGGET : Material.PAPER,
                    (title.equals(now) ? "&a&l✔ " : "") + styles.label(id, title, lang)), q -> { styles.title(id, title); draw(q); });
        }
        var team = plugin.getTeamManager().getTeamByPlayer(id);
        if (team != null) {
            boolean captain = team.isCaptain(id);
            String[] lore = new String[Logo.TALL + 1];
            List<String> logo = plugin.getTeamLogos().of(team).lines(team.getColor());
            for (int i = 0; i < Logo.TALL; i++) lore[i] = logo.get(i);
            lore[Logo.TALL] = captain ? t("&eKlik om te tekenen") : t("&7De captain van je team tekent het logo");
            button(45, item(Material.PAINTING, t("&b&lHet logo van je team"), lore), captain ? q -> Texts.as(q, () -> new LogoGui(plugin, team).open(q)) : null);
        }
        fillEmpty();
    }
}
