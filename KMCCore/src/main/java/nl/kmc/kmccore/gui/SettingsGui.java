package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Settings GUI — flip the most-used tournament settings without editing YAML.
 * Every click saves {@code config.yml} immediately and refreshes the screen.
 * (Bool = toggle, numbers = click to cycle through sensible values.)
 */
public final class SettingsGui extends Gui {

    private final KMCCore plugin;

    public SettingsGui(KMCCore plugin) {
        super(t("&1&lKMC Instellingen"), 4);
        this.plugin = plugin;
        render();
    }

    private void render() {
        inventory.clear();
        clearActions();
        var cfg = plugin.getConfig();

        set(4, item(Material.COMPARATOR, t("&6&lInstellingen"),
                t("&7Klik om aan te passen — wijzigingen worden direct opgeslagen.")));

        boolean voting = cfg.getBoolean("games.voting-enabled", true);
        button(10, item(voting ? Material.LIME_DYE : Material.GRAY_DYE,
                t("&f&lStemmen"),
                voting ? t("&aAAN") : t("&cUIT"),
                t("&7Spelers stemmen op de volgende game."),
                t("&eKlik om te wisselen")),
                p -> toggle("games.voting-enabled", voting, p));

        String ach = cfg.getString("settings.achievement-system", "v1");
        button(12, item(Material.EXPERIENCE_BOTTLE, t("&f&lAchievement-systeem"),
                t("&7Actief: &e{0}", ach.toUpperCase()),
                t("&7v1 = legacy, v2 = nieuw (kmc-stats)"),
                t("&eKlik om te wisselen")),
                p -> { cfg.set("settings.achievement-system", ach.equalsIgnoreCase("v1") ? "v2" : "v1");
                       save(p); });

        int gpr = cfg.getInt("automation.games-per-round", 3);
        button(14, item(Material.REPEATER, t("&f&lGames per ronde"),
                t("&7Nu: &e{0}", gpr),
                t("&eKlik: cycle 1 → 6")),
                p -> { cfg.set("automation.games-per-round", gpr >= 6 ? 1 : gpr + 1); save(p); });

        int rounds = cfg.getInt("tournament.total-rounds", 8);
        button(16, item(Material.CLOCK, t("&f&lAantal rondes"),
                t("&7Nu: &e{0}", rounds),
                t("&eKlik: cycle 1 → 12")),
                p -> { plugin.getTournamentManager().setTotalRounds(rounds >= 12 ? 1 : rounds + 1); save(p); });

        int inter = cfg.getInt("automation.intermission-seconds", 30);
        button(22, item(Material.HOPPER, t("&f&lTussenpauze (sec)"),
                t("&7Nu: &e{0}", inter),
                t("&eKlik: +5 (10 → 60)")),
                p -> { cfg.set("automation.intermission-seconds", inter >= 60 ? 10 : inter + 5); save(p); });

        button(24, item(Material.REPEATING_COMMAND_BLOCK, t("&f&lGame-herhalingen"),
                t("&7Stel per game in hoe vaak hij"),
                t("&7gespeeld wordt (3× SkyWars, 1× Bingo)."),
                t("&eKlik om te openen")),
                p -> new GameRepetitionsGui(plugin).open(p));

        fillEmpty();
    }

    private void toggle(String path, boolean current, Player p) {
        plugin.getConfig().set(path, !current);
        save(p);
    }

    private void save(Player p) {
        plugin.saveConfig();
        render();
        p.updateInventory();
    }
}
