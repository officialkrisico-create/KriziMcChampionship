package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.scoring.EditionArchive;
import nl.kmc.kmccore.scoring.EditionArchive.Edition;
import nl.kmc.kmccore.scoring.SeasonRanking;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Season / all-time ranking over every archived edition: best players, best teams and the editions
 * themselves (champion, rounds, crowd rating). Left-click the bottom button to switch between
 * "all time" and "this season" (the last {@code season.editions} editions).
 */
public final class SeasonGui extends Gui {

    private final KMCCore plugin;
    private final boolean seasonOnly;

    public SeasonGui(KMCCore plugin, boolean seasonOnly) {
        super(seasonOnly ? t("&1&lSeizoen") : t("&1&lAll-time ranglijst"), 6);
        this.plugin = plugin;
        this.seasonOnly = seasonOnly;
        render();
    }

    private void render() {
        List<Edition> all = EditionArchive.readAll(plugin);
        int seasonSize = Math.max(1, plugin.getConfig().getInt("season.editions", 4));
        List<Edition> used = seasonOnly ? SeasonRanking.lastN(all, seasonSize) : all;

        set(4, item(Material.NETHER_STAR, seasonOnly ? t("&6&lDit seizoen") : t("&6&lAll-time"),
                t("&7Edities: &e{0}{1}", used.size(), (seasonOnly ? t("&7 (laatste {0})", seasonSize) : "")),
                used.isEmpty() ? t("&8Nog geen afgeronde toernooien.") : ""));

        // Players: top 10 in two rows.
        var players = SeasonRanking.players(used);
        for (int i = 0; i < Math.min(10, players.size()); i++) {
            var p = players.get(i);
            int slot = (i < 5 ? 10 : 19) + (i % 5);
            set(slot, head(Bukkit.getOfflinePlayer(p.uuid()),
                    (i == 0 ? "&6&l" : "&e") + "#" + (i + 1) + " " + p.name(),
                    t("&7Punten: &a{0}", p.points()),
                    t("&7Edities: &f{0} &8| &7Titels: &6{1}", p.editions(), p.editionWins()),
                    t("&7Kills: &c{0} &8| &7Game-wins: &f{1}", p.kills(), p.wins()),
                    t("&7Beste plek: &f#{0}", p.bestRank())));
        }

        // Teams: top 7.
        var teams = SeasonRanking.teams(used);
        for (int i = 0; i < Math.min(7, teams.size()); i++) {
            var t = teams.get(i);
            var live = plugin.getTeamManager().getTeam(t.key());
            if (live == null) for (var kt : plugin.getTeamManager().getTeamsInOrder())
                if (kt.getDisplayName().equalsIgnoreCase(t.name())) { live = kt; break; }
            String label = (i == 0 ? "&6&l" : "&f") + "#" + (i + 1) + " " + t.name();
            String[] lore = {t("&7Titels: &6{0}", t.titles()), t("&7Punten: &a{0}", t.points()),
                    t("&7Edities: &f{0} &8| &7Beste: &f#{1}", t.editions(), t.bestRank())};
            ItemStack stack = item(i == 0 ? Material.GOLDEN_HELMET : Material.WHITE_BANNER, label, lore);
            if (live != null) {                  // the banner of the team (its colour and emblem), as in the Hall of Fame
                stack = plugin.getTeamEmblems().banner(live);
                var meta = stack.getItemMeta();
                meta.setDisplayName(org.bukkit.ChatColor.translateAlternateColorCodes('&', label));
                meta.setLore(java.util.Arrays.stream(lore).map(x -> org.bukkit.ChatColor.translateAlternateColorCodes('&', x)).toList());
                stack.setItemMeta(meta);
            }
            set(28 + i, stack);
        }

        // Editions: the latest 7.
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy", new Locale("nl"));
        int start = Math.max(0, used.size() - 7);
        for (int i = start; i < used.size(); i++) {
            Edition e = used.get(i);
            set(37 + (i - start), item(Material.PAPER, t("&e&lKMC #{0}", e.number()),
                    t("&7Datum: &f{0}", df.format(new Date(e.date()))),
                    t("&7Kampioen: &6{0}", (e.championName() != null ? e.championName() : "—")),
                    t("&7Rondes: &f{0} &8| &7Spelers: &f{1}", e.rounds(), e.players().size()),
                    e.feedbackVotes() > 0
                            ? t("&7Beoordeling: &a{0}&7/5 &8({1})", String.format(Locale.ROOT, "%.1f", e.feedbackAverage()), e.feedbackVotes())
                            : t("&8Geen beoordelingen")));
        }

        button(49, item(seasonOnly ? Material.BOOK : Material.CLOCK,
                        seasonOnly ? t("&b&lToon all-time") : t("&b&lToon dit seizoen"),
                        t("&7Wisselt tussen alle edities en de laatste {0}.", seasonSize)),
                p -> new SeasonGui(plugin, !seasonOnly).open(p));
        fillEmpty();
    }
}
