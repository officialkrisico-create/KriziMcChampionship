package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/**
 * Player Profile GUI — a polished overview of a player's tournament stats,
 * team, streaks, favourite game and achievement progress.
 */
public final class ProfileGui extends Gui {

    public ProfileGui(KMCCore plugin, UUID target, String name) {
        super(t("&1Profiel: &9{0}", name), 5);
        render(plugin, target, name);
    }

    private void render(KMCCore plugin, UUID uuid, String name) {
        PlayerData pd = plugin.getPlayerDataManager().getOrCreate(uuid, name);
        OfflinePlayer off = Bukkit.getOfflinePlayer(uuid);

        var team = plugin.getTeamManager().getTeamByPlayer(uuid);
        String teamLine = team != null
                ? team.getColor() + team.getDisplayName()
                : t("&8Geen team");

        // Header — player head.
        set(4, head(off, "&e&l" + name,
                t("&7Team: {0}", teamLine),
                t("&7Punten: &a{0}", pd.getPoints())));

        double kd = pd.getDeaths() == 0 ? pd.getKills() : (double) pd.getKills() / pd.getDeaths();

        set(19, item(Material.DIAMOND_SWORD, t("&c&lCombat"),
                t("&7Kills: &f{0}", pd.getKills()),
                t("&7Deaths: &f{0}", pd.getDeaths()),
                "&7K/D: &f" + String.format("%.2f", kd)));

        set(21, item(Material.GOLD_INGOT, t("&6&lPunten"),
                t("&7Totaal: &e{0}", pd.getPoints()),
                t("&7Gewonnen games: &a{0}", pd.getWins())));

        set(22, item(Material.NETHER_STAR, t("&b&lStreak"),
                t("&7Huidige winstreak: &f{0}", pd.getWinStreak()),
                t("&7Beste streak ooit: &f{0}", pd.getBestWinStreak())));

        String fav = pd.getFavouriteGame();
        set(23, item(Material.NETHERITE_PICKAXE, t("&d&lActiviteit"),
                t("&7Games gespeeld: &f{0}", pd.getGamesPlayed()),
                t("&7Favoriete game: &f{0}", (fav != null ? fav : "—")),
                t("&7Speeltijd: &f{0} min", pd.getTotalPlayTimeMinutes())));

        // Medals (top-3 finishes across mini-games).
        int[] medals = plugin.getTournamentDataStore().getMedals(uuid);
        set(31, item(Material.GOLD_INGOT, t("&6&lMedailles"),
                t("&6🥇 Goud: &f{0}", medals[0]),
                t("&f🥈 Zilver: &f{0}", medals[1]),
                t("&c🥉 Brons: &f{0}", medals[2]),
                t("&7Gebruik &e/kmcmedals &7voor de ranglijst")));

        // Last game: where the points came from (points ledger).
        var mine = plugin.getPointsLedger().forPlayer(uuid);
        int lastSeq = 0;
        for (var e : mine) lastSeq = Math.max(lastSeq, e.gameSeq());
        if (lastSeq > 0) {
            final int seq = lastSeq;
            var game = plugin.getPointsLedger().game(seq);
            var gm = game != null ? plugin.getGameManager().getGame(game.gameId()) : null;
            var es = mine.stream().filter(e -> e.gameSeq() == seq).toList();
            var by = nl.kmc.kmccore.scoring.PointsLedger.byReason(es);
            java.util.List<String> lore = new java.util.ArrayList<>();
            lore.add(t("&7Game: &f{0}", (gm != null ? gm.getDisplayName() : "?")));
            int total = 0;
            for (var r : by.entrySet()) {
                lore.add("&7" + nl.kmc.kmccore.scoring.ScoreReport.reasonLabel(plugin.getLanguageManager(), uuid, r.getKey()) + ": &a+" + r.getValue());
                total += r.getValue();
            }
            lore.add(t("&7Totaal: &e+{0}", total));
            set(29, item(Material.PAPER, t("&b&lLaatste game"), lore.toArray(new String[0])));
        }

        // History over the archived editions.
        var editions = nl.kmc.kmccore.scoring.EditionArchive.readAll(plugin);
        int played = 0, titles = 0, best = Integer.MAX_VALUE;
        for (var ed : editions) {
            for (var pr : ed.players()) {
                if (!pr.uuid().equals(uuid)) continue;
                played++;
                best = Math.min(best, pr.rank());
                if (ed.championTeamId() != null && ed.championTeamId().equals(pr.teamId())) titles++;
            }
        }
        set(33, item(Material.BOOKSHELF, t("&5&lEdities"),
                t("&7Gespeeld: &f{0}", played),
                t("&7Titels: &6{0}", titles),
                t("&7Beste plek: &f{0}", (best == Integer.MAX_VALUE ? "—" : "#" + best)),
                t("&7Gebruik &e/kmcseason &7voor de ranglijst")));

        // Personal records per game (over all tournaments).
        var recs = plugin.getStatsHub() == null ? java.util.List.<java.util.Map.Entry<String, nl.kmc.kmccore.scoring.GameRecordBook.Entry>>of()
                : plugin.getStatsHub().records.personal(uuid);
        if (!recs.isEmpty()) {
            java.util.List<String> lore = new java.util.ArrayList<>();
            for (int i = 0; i < Math.min(5, recs.size()); i++) {
                var g = plugin.getGameManager().getGame(recs.get(i).getKey());
                lore.add("&7" + (g != null ? g.getDisplayName() : recs.get(i).getKey()) + ": &e" + recs.get(i).getValue().best());
            }
            lore.add(t("&7Gebruik &e/kmcmyrecords &7voor alles"));
            set(30, item(Material.GOLDEN_HELMET, t("&6&lRecords"), lore.toArray(new String[0])));
        }

        // Achievements (V2).
        var ach = plugin.getAchievementServiceV2();
        if (ach != null) {
            int unlocked = ach.getUnlocked(uuid).size();
            int total    = ach.getAll().size();
            set(25, item(Material.EXPERIENCE_BOTTLE, t("&a&lAchievements"),
                    t("&7Behaald: &f{0}&7/&f{1}", unlocked, total),
                    t("&7Gebruik &e/kmcachievements &7voor details")));
        } else {
            set(25, item(Material.EXPERIENCE_BOTTLE, t("&a&lAchievements"),
                    t("&7Gebruik &e/kmcachievements")));
        }

        fillEmpty();
    }
}
