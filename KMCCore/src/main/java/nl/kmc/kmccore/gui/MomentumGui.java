package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.tournament.TournamentDataStore;
import org.bukkit.Material;

/** Momentum board — biggest rise/fall and current hot streaks this tournament. */
public final class MomentumGui extends Gui {

    public MomentumGui(KMCCore plugin) {
        super(t("&b&lKMC Momentum"), 5);
        render(plugin);
    }

    private void render(KMCCore plugin) {
        TournamentDataStore store = plugin.getTournamentDataStore();

        set(4, item(Material.COMPASS, t("&b&lMomentum"),
                t("&7Hoe teams bewegen tussen games.")));

        String riseTeam = store.getBiggestRiseTeam();
        set(20, item(Material.LIME_BANNER, t("&a&l▲ GROOTSTE STIJGER"),
                riseTeam != null ? t("{0} §a+{1} posities", teamName(plugin, riseTeam), store.getBiggestRise())
                                 : t("&7Nog geen data")));

        String fallTeam = store.getBiggestFallTeam();
        set(22, item(Material.RED_BANNER, t("&c&l▼ GROOTSTE DALER"),
                fallTeam != null ? t("{0} §c-{1} posities", teamName(plugin, fallTeam), store.getBiggestFall())
                                 : t("&7Nog geen data")));

        // Hot streaks (teams on consecutive top-3 finishes).
        set(24, item(Material.BLAZE_POWDER, t("&6&l🔥 HOT STREAKS"),
                hotStreakLines(plugin, store)));

        fillEmpty();
    }

    private String[] hotStreakLines(KMCCore plugin, TournamentDataStore store) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (KMCTeam t : plugin.getTeamManager().getTeamsSortedByPoints()) {
            int streak = store.getHotStreak(t.getId());
            if (streak >= 2) lines.add(t("{0}{1} §7— §6{2} op rij top-3", t.getColor(), t.getDisplayName(), streak));
        }
        if (lines.isEmpty()) lines.add(t("&7Nog geen streaks"));
        return lines.toArray(new String[0]);
    }

    private String teamName(KMCCore plugin, String teamId) {
        var t = plugin.getTeamManager().getTeam(teamId);
        return t != null ? t.getColor() + t.getDisplayName() : "§f" + teamId;
    }
}
