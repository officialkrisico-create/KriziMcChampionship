package nl.kmc.kmccore.tournament;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.closing.ClosingStage;
import nl.kmc.kmccore.scoring.PointsLedger;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * The end credits: the tournament in numbers, one at a time (title + chat). The teams were just on the towers and the podium,
 * and the thank-you comes at the very end ({@link ClosingStage#farewell}), so neither is here. Texts per language ({@code credits.*}).
 */
public final class CreditsCeremony {

    private static CreditsCeremony active;

    private final KMCCore plugin;
    private final int edition;
    private final Runnable onDone;
    private final List<BukkitTask> tasks = new ArrayList<>();
    private boolean finished;

    private CreditsCeremony(KMCCore plugin, int edition, Runnable onDone) {
        this.plugin = plugin;
        this.edition = edition;
        this.onDone = onDone;
    }

    public static void run(KMCCore plugin, int edition, Runnable onDone) {
        if (active != null) active.finishNow();
        if (!plugin.getConfig().getBoolean("credits.enabled", true)) {
            if (onDone != null) onDone.run();
            return;
        }
        active = new CreditsCeremony(plugin, edition, onDone);
        active.start();
    }

    public static boolean skip() {
        if (active == null) return false;
        active.finishNow();
        return true;
    }

    private void start() {
        int per = Math.max(3, plugin.getConfig().getInt("credits.seconds-per-card", 5));
        List<Card> cards = new ArrayList<>();

        var ledger = plugin.getPointsLedger();
        int games = (int) ledger.games().stream().filter(g -> !ledger.forGame(g.seq()).isEmpty()).count();
        int totalPoints = 0, kills = 0;
        for (var e : ledger.all()) {
            if (e.teamOnly()) continue;
            totalPoints += e.points();
        }
        int players = plugin.getPlayerDataManager().getLeaderboard().size();
        for (var h : plugin.getPointsLedger().highlights()) if ("kill".equals(h.category())) kills += h.value();      // the same count as the awards
        for (var line : List.of(Map.entry("games", games), Map.entry("players", players), Map.entry("points", totalPoints), Map.entry("kills", kills)))
            if (line.getValue() > 0) cards.add(new Card(plugin.getLanguageManager(), line.getKey(), line.getValue()));
        long t = 1;
        for (int i = 0; i < cards.size(); i++) {
            int n = i;
            schedule(t, () -> show(cards.get(n), n));
            t += per;
        }
        schedule(t, this::finishNow);
        ClosingStage.credits((int) t * 20);
    }

    private record Card(nl.kmc.kmccore.lang.LanguageManager lang, String key, int value) { }

    /** One number at a time, with a shell from one of the towers. */
    private void show(Card c, int n) {
        List<KMCTeam> teams = plugin.getTournamentManager().getFinalStandings();
        if (!teams.isEmpty()) ClosingStage.salute(teams.get(n % teams.size()));
        for (Player p : Bukkit.getOnlinePlayers()) {
            String head = c.lang.tr(p, "credits.numbers.title", plugin.getConfig().getString("tournament.name", "KMC"), edition), line = c.lang.tr(p, "credits.numbers." + c.key, c.value);
            if (n == 0) { p.sendMessage(""); p.sendMessage("   " + head); }
            p.sendMessage("   " + line);
            p.sendTitle(line, head, n == 0 ? 8 : 0, 100, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.1f + n * 0.15f);
        }
    }

    private void schedule(long seconds, Runnable r) {
        tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!finished) r.run(); }, seconds * 20L));
    }

    private void finishNow() {
        if (finished) return;
        finished = true;
        ClosingStage.creditsOver();
        tasks.forEach(t -> { if (t != null) t.cancel(); });
        tasks.clear();
        if (active == this) active = null;
        if (onDone != null) try { onDone.run(); } catch (Throwable ignored) { }
    }
}
