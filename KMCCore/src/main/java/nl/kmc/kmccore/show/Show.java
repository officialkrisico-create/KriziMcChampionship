package nl.kmc.kmccore.show;

import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.music.KmcTune;
import nl.kmc.kmccore.scoring.PlayerStatsLog;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/** Everything that is shown between two games: the poster of the next one with a fact about it, the world that folds shut, and how close everybody is to the next place. */
public final class Show {

    private final KMCCore plugin;
    private final Random rnd = new Random();
    private final FloatingPoints points;
    private GamePoster poster;
    private BukkitTask posterTask;
    private WorldBox box;

    public Show(KMCCore plugin) { this.plugin = plugin; this.points = new FloatingPoints(plugin); }

    public FloatingPoints points() { return points; }

    private boolean on(String what) { return plugin.getConfig().getBoolean("presentation." + what, true); }

    // ── The next game ─────────────────────────────────────────────────────────

    /** The countdown to this game begins: its poster turns over, and there is something to tell about it. */
    public void next(KMCGame game) {
        takeDown();
        GameFacts.Fact fact = on("facts") ? fact(game.getId()) : null;
        if (fact != null) for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(plugin.getLanguageManager().tr(p, "show.fact-chat", text(p, fact)));
        Location at = on("poster") ? posterSpot() : null;
        if (at == null || at.getWorld() == null || at.getWorld().getPlayers().isEmpty()) return;
        GameStyle style = GameStyle.of(game.getId());
        var lm = plugin.getLanguageManager();
        poster = new GamePoster(plugin, at, style, new GamePoster.Words(p -> lm.tr(p, "show.poster-top"),
                p -> style.colour() + "§l" + ChatColor.stripColor(game.getDisplayName()).toUpperCase(Locale.ROOT),
                p -> { String[] s = {""}; nl.kmc.kmccore.lang.Texts.as(p, () -> s[0] = "§7§o" + style.tagline()); return s[0]; },
                p -> fact == null ? "" : "§f" + text(p, fact)));
        GamePoster mine = poster;
        posterTask = Bukkit.getScheduler().runTaskTimer(plugin, mine::tick, 1, 2);
        KmcTune.play(plugin, KmcTune.Way.SMALL, 50);
    }

    /** Where the poster stands: the place an admin chose, else at the back of the stage. Null when there is neither. */
    public Location posterSpot() {
        boolean island = plugin.getIsland() != null && plugin.getIsland().isLobby();
        Location own = island || plugin.getLivingLobby() == null ? null : plugin.getLivingLobby().spots().poster;
        if (own != null) return own.clone();
        if (!plugin.getPodium().isSet()) return null;
        Location c = plugin.getPodium().getCenter();
        double a = Math.toRadians(c.getYaw());
        return c.add(Math.sin(a) * 2.6, 1, -Math.cos(a) * 2.6);
    }

    private GameFacts.Fact fact(String game) {
        var rows = rows();
        if (rows.stream().filter(r -> r.gameId().equals(game)).count() != plugin.getStatsHub().log.rows().stream().filter(r -> r.gameId().equals(game)).count())
            return null;                                         // it was played this tournament, and nobody may hear yet how that went
        Map<UUID, String> here = new LinkedHashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()) != null) here.put(p.getUniqueId(), p.getName());
        var all = GameFacts.before(rows, game, here);
        return all.isEmpty() ? null : all.get(rnd.nextInt(Math.min(3, all.size())));
    }

    /** Everything ever booked, without this tournament while its results are secret. */
    private List<PlayerStatsLog.Row> rows() {
        var rows = plugin.getStatsHub().log.rows();
        if (!plugin.getTournamentManager().resultsSecret()) return rows;
        int now = plugin.getTournamentManager().getEventNumber();
        return rows.stream().filter(r -> r.edition() != now).toList();
    }

    private String text(Player p, GameFacts.Fact f) { return plugin.getLanguageManager().tr(p, "show.fact." + f.key(), f.args()); }

    /** The poster goes away again. */
    public void takeDown() {
        if (posterTask != null) posterTask.cancel();
        if (poster != null) poster.remove();
        poster = null;
        posterTask = null;
    }

    /** The world folds shut around everybody, {@code launch} starts the game, and there it opens again. Without boxes it starts at once. */
    public void travel(KMCGame game, Runnable launch) {
        if (box != null) box.stop();
        List<Player> who = new ArrayList<>(Bukkit.getOnlinePlayers());
        who.removeIf(p -> p.isDead() || plugin.getCinematicManager() != null && plugin.getCinematicManager().isInCinematic(p.getUniqueId()));
        if (!on("world-box") || who.isEmpty()) { takeDown(); launch.run(); return; }
        GameStyle style = GameStyle.of(game.getId());
        WorldBox[] self = new WorldBox[1];
        box = self[0] = new WorldBox(plugin, style, who,
                p -> p.sendTitle(style.colour() + "§l" + ChatColor.stripColor(game.getDisplayName()), "", 2, 24, 8),
                () -> { takeDown(); launch.run(); }, () -> { if (box == self[0]) box = null; });
    }

    // ── After a game ──────────────────────────────────────────────────────────

    /** The game is booked: what was special about it, and the host may find a nickname for somebody. */
    public void booked(int seq) {
        var info = plugin.getPointsLedger().game(seq);
        if (info == null || plugin.getTournamentManager().resultsSecret() || nl.kmc.core.DryRun.active()) return;
        GameFacts.Fact f = on("facts") ? GameFacts.after(plugin.getStatsHub().log.rows(), info.gameId()) : null;
        if (f != null) Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) { p.sendMessage(plugin.getLanguageManager().tr(p, "show.fact-chat", text(p, f))); p.playSound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.4f); }
        }, 90);
        var nick = plugin.getPlayerStyles().after(seq);
        if (nick != null && plugin.getHost() != null) plugin.getHost().onNickname(nick.player(), nick.id());
    }

    /** Right after the standings: how many points everybody and his team need for the next place. Nothing while the results are secret. */
    public void close() {
        if (!on("next-place") || plugin.getTournamentManager().resultsSecret()) return;
        var lm = plugin.getLanguageManager();
        List<Integer> teams = plugin.getTeamManager().getAllTeams().stream().filter(t -> !t.getMembers().isEmpty()).map(KMCTeam::getPoints).toList();
        List<Integer> players = new ArrayList<>();
        for (KMCTeam t : plugin.getTeamManager().getAllTeams()) for (UUID id : t.getMembers()) { var d = plugin.getPlayerDataManager().get(id); players.add(d == null ? 0 : d.getPoints()); }
        for (Player p : Bukkit.getOnlinePlayers()) {
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
            if (t == null) continue;
            var team = GameFacts.gap(teams, t.getPoints());
            var data = plugin.getPlayerDataManager().get(p.getUniqueId());
            var mine = GameFacts.gap(players, data == null ? 0 : data.getPoints());
            if (team == null) continue;
            String first = team.place() == 0 ? lm.tr(p, "show.gap.team-first", team.behind()) : lm.tr(p, "show.gap.team", team.points(), team.place());
            p.sendTitle(team.place() == 0 ? lm.tr(p, "show.gap.title-first") : lm.tr(p, "show.gap.title", team.points()), first, 6, 50, 12);
            p.sendMessage(first);
            if (mine != null) p.sendMessage(mine.place() == 0 ? lm.tr(p, "show.gap.you-first", mine.behind()) : lm.tr(p, "show.gap.you", mine.points(), mine.place()));
            p.playSound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_BIT, 0.7f, team.place() == 0 ? 1.6f : 1.2f);
        }
    }

    /** Everything away at once (stopped, or the server closes). */
    public void clear() { if (box != null) box.stop(); takeDown(); points.clear(); }

    public String status() { return "poster " + (poster == null ? 0 : poster.size()) + " box " + (box == null ? 0 : box.size()) + " points " + points.size(); }
}
