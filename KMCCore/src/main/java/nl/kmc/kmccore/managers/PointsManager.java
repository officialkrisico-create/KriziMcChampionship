package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.scoring.AwardGuard;
import nl.kmc.kmccore.scoring.PointRules;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nl.kmc.core.points.PointActions;
import nl.kmc.kmccore.scoring.GamePot;
import nl.kmc.kmccore.scoring.PointPlan;
import nl.kmc.kmccore.scoring.TournamentPrizes;
import org.bukkit.entity.Player;

/**
 * The one place where points are given; every amount is in points.yml.
 *
 * <p>During a game nothing is paid yet: actions are collected in the {@link GamePot}. {@link #settle} pays when the game ends:
 * the shared-out pot, the placement and the team bonus, times the multiplier of the round. Every payment is written in the
 * points ledger, and points of a player always count for the team too.
 */
public class PointsManager {

    private final KMCCore plugin;
    private File             pointsFile;
    private FileConfiguration pointsCfg;

    // Golden Hour: one surprise round per tournament with a boosted multiplier,
    // overriding whatever the round's own configured multiplier would be.
    /** The same placement or kill never pays twice. */
    private final AwardGuard guard = new AwardGuard(System::currentTimeMillis);
    private static final long KILL_WINDOW_MS = 1_000;

    private boolean goldenHourActive;
    private PointPlan plan;
    /** What happens for points in the game that is being played; it is shared out when that game ends. */
    private GamePot pot;

    public PointsManager(KMCCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        pointsFile = new File(plugin.getDataFolder(), "points.yml");
        if (pointsFile.exists() && YamlConfiguration.loadConfiguration(pointsFile).getInt("points-version", 1) < 2) {
            File old = new File(plugin.getDataFolder(), "points-old.yml");                     // the amounts of the old system mean nothing in this one
            if (pointsFile.renameTo(old)) plugin.getLogger().info("points.yml is from the old point system: kept as " + old.getName());
        }
        if (!pointsFile.exists()) plugin.saveResource("points.yml", false);
        pointsCfg = YamlConfiguration.loadConfiguration(pointsFile);
        plan = PointPlan.of(pointsCfg);
        plugin.getLogger().info("Loaded points.yml (1st place " + plan.top().get(0) + ", action pot " + Math.round(plan.potPerPlayer() * 32) + " for 32 players)");
    }

    /** The amounts and the arithmetic of points.yml. */
    public PointPlan plan() { return plan; }

    // ----------------------------------------------------------------
    // Multiplier
    // ----------------------------------------------------------------

    /** The multiplier of a round: even steps, and the last round pays the most. A preset with its own ladder (tournament.custom-multipliers) goes first. */
    public double getMultiplierForRound(int round) {
        if (plugin.getConfig().getBoolean("tournament.custom-multipliers", false)) {
            var sec = plugin.getConfig().getConfigurationSection("tournament.multipliers");
            if (sec != null) for (int r = Math.max(1, round); r >= 1; r--)
                if (sec.isSet(String.valueOf(r))) return sec.getDouble(String.valueOf(r), 1.0);
        }
        return plan.multiplier(round, plugin.getTournamentManager().getTotalRounds());
    }

    public double getCurrentMultiplier() {
        double m = getMultiplierForRound(plugin.getTournamentManager().getCurrentRound());
        return goldenHourActive ? plan.golden(m) : m;
    }

    /** The golden round: a bit more on the multiplier for everything until {@link #deactivateGoldenHour()}. */
    public void activateGoldenHour() { this.goldenHourActive = true; }

    public void deactivateGoldenHour() { this.goldenHourActive = false; }

    public boolean isGoldenHourActive() { return goldenHourActive; }

    // ----------------------------------------------------------------
    // During a game: only collecting
    // ----------------------------------------------------------------

    /** A new game (not a next round of the same one). */
    public void openPot(String gameId) { pot = new GamePot(gameId, PointActions.isTeamGame(gameId)); }

    private GamePot pot(String gameId) {
        if (pot == null || !pot.gameId().equals(gameId)) openPot(gameId);
        return pot;
    }

    /** What an action is worth before the conversion: points.yml, or the default. 0 = switched off. */
    public int worth(String gameId, String key) {
        var a = PointActions.get(gameId, key);
        if (a == null) { plugin.getLogger().warning("[KMC] Unknown point action " + gameId + "." + key); return 0; }
        return Math.max(0, pointsCfg.getInt("actions." + a.id(), a.points()));
    }

    /** A player did something for points, {@code times} times. @return the plain points */
    public int action(String gameId, UUID player, String key, int times) {
        int points = worth(gameId, key) * times;
        if (player == null || points <= 0) return 0;
        pot(gameId).add(player, gameId + "." + key, points);
        feed(player, gameId, key, times, points);
        return points;
    }

    /** A team did something: the points are for the players who did it, or for the whole team. @return the plain points */
    public int teamAction(String gameId, Collection<UUID> who, String key, int times) {
        int points = worth(gameId, key) * times;
        if (who == null || who.isEmpty() || points <= 0) return 0;
        for (UUID u : who) {
            pot(gameId).add(u, gameId + "." + key, points / (double) who.size());
            feed(u, gameId, key, times, points);
        }
        return points;
    }

    /** Shows it at once. The sidebar shows the running total (see {@link #earnedNow}). */
    private void feed(UUID player, String gameId, String key, int times, int points) {
        if (Bukkit.getServer() == null) return;
        plugin.achieve(a -> a.onAction(player, gameId, key, times));
        Player p = Bukkit.getPlayer(player);
        if (p == null) return;
        if (plugin.getShow() != null) plugin.getShow().points().earned(p, points);
        if (points < 3) return;           // small amounts only count up in the sidebar: the games need the action bar themselves
        p.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize("§a§l+" + points + " §7" + plugin.getLanguageManager().tr(p, "act." + gameId + "." + key)));
        p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.35f, 1.5f);
    }

    /** The action points of a player in the game that is being played. */
    public int earnedNow(UUID player) { return pot == null ? 0 : pot.earned(player); }

    public void rankRound(String gameId, List<UUID> bestFirst) { pot(gameId).round(bestFirst); }

    public void rankTeams(String gameId, List<String> bestFirst) { pot(gameId).teams(bestFirst); }

    // ----------------------------------------------------------------
    // The end of a game: sharing out and booking
    // ----------------------------------------------------------------

    /** The game is over: turns everything that was collected into points and books it. */
    public void settle(String gameId) {
        GamePot done = pot;
        pot = null;
        if (done == null || !done.gameId().equals(gameId) || done.isEmpty()) return;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return; }

        Map<String, List<UUID>> members = new LinkedHashMap<>();
        for (KMCTeam t : plugin.getTeamManager().getAllTeams()) {
            List<UUID> there = t.getMembers().stream().filter(u -> done.took(u) || Bukkit.getServer() != null && Bukkit.getPlayer(u) != null).toList();
            if (!there.isEmpty()) members.put(t.getId(), there);
        }
        var standings = plugin.getTeamManager().getTeamsSortedByPoints();
        boolean begun = standings.size() >= 3 && standings.get(0).getPoints() > 0;
        var playing = standings.stream().filter(t -> members.containsKey(t.getId())).toList();
        String last = begun && !playing.isEmpty() ? playing.get(playing.size() - 1).getId() : null;

        var result = done.settle(plan, members);
        double mul = getCurrentMultiplier();
        Map<UUID, List<GamePot.Line>> perPlayer = new LinkedHashMap<>();
        Map<String, List<GamePot.Line>> perTeam = new LinkedHashMap<>();
        for (var l : result.lines()) {
            if (l.player() != null) perPlayer.computeIfAbsent(l.player(), k -> new ArrayList<>()).add(l);
            else if (l.team() != null) perTeam.computeIfAbsent(l.team(), k -> new ArrayList<>()).add(l);
        }
        Map<String, Double> comeback = new HashMap<>();
        members.keySet().forEach(t -> comeback.put(t, comebackOf(plugin.getTeamManager().getTeam(t))));        // the standings of before this game, for everybody
        perPlayer.forEach((u, lines) -> credit(u, null, gameId, lines, mul, comeback.getOrDefault(teamId(u), 1.0)));
        perTeam.forEach((t, lines) -> credit(null, t, gameId, lines, mul, comeback.getOrDefault(t, 1.0)));

        prizes(gameId, result, members, last);
        medals(result.places());
    }

    private String teamId(UUID player) {
        KMCTeam t = plugin.getTeamManager().getTeamByPlayer(player);
        return t == null ? "" : t.getId();
    }

    private void medals(Map<UUID, Integer> places) {
        var store = plugin.getTournamentDataStore();
        if (store != null) places.forEach((u, place) -> {
            if (place > 3) return;
            PlayerData pd = plugin.getPlayerDataManager().get(u);
            store.awardMedal(u, pd != null ? pd.getName() : null, place);
        });
    }

    private void prizes(String gameId, GamePot.Result result, Map<String, List<UUID>> members, String lastTeam) {
        var ledger = plugin.getPointsLedger();
        if (ledger == null) return;
        Map<Integer, Map<UUID, Integer>> before = TournamentPrizes.places(ledger.highlights());
        before.remove(ledger.lastGameSeq());
        Map<Integer, String> gameOf = new HashMap<>();
        ledger.games().forEach(g -> gameOf.put(g.seq(), g.gameId()));
        List<TournamentPrizes.Prize> won = new ArrayList<>(TournamentPrizes.after(before, gameOf, gameId, result.places(), result.teams(), members, lastTeam));
        result.places().forEach((u, place) -> note(TournamentPrizes.PLACE, u, gameId, place));
        var guess = plugin.getPredictions();
        if (guess != null && !result.teams().isEmpty())
            for (UUID u : guess.winners(result.teams().get(0))) won.add(new TournamentPrizes.Prize(TournamentPrizes.PREDICTION, u, null));
        for (var p : won) {
            int points = prize(p.id().substring(6).toLowerCase(java.util.Locale.ROOT));
            if (points <= 0) continue;
            credit(p.player(), p.team(), gameId, List.of(new GamePot.Line(p.player(), p.team(), p.id(), points)), 1.0, 1.0);
            tell(p, points, members);
        }
    }

    private void tell(TournamentPrizes.Prize prize, int points, Map<String, List<UUID>> members) {
        if (Bukkit.getServer() == null) return;
        for (UUID u : prize.player() != null ? List.of(prize.player()) : members.getOrDefault(prize.team(), List.of())) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            var lm = plugin.getLanguageManager();
            p.sendMessage(lm.tr(p, "prize.won", lm.tr(p, "score.reason." + prize.id()), points));
        }
    }

    /** One of the small tournament prizes of points.yml. */
    public int prize(String key) { return Math.max(0, pointsCfg.getInt("prizes." + key, 0)); }

    /** Books lines for one player (his team gets the same) or one team, as one award. */
    private void credit(UUID player, String team, String gameId, List<GamePot.Line> lines, double mul, double comeback) {
        PlayerData pd = null;
        KMCTeam t;
        if (player != null) {
            pd = plugin.getPlayerDataManager().getOrCreate(player, null);
            if (pd == null) return;
            t = plugin.getTeamManager().getTeamByPlayer(player);
        } else {
            t = plugin.getTeamManager().getTeam(team);
            if (t == null) return;
        }
        Map<Integer, Double> exact = new LinkedHashMap<>(), plain = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) { plain.put(i, lines.get(i).points() * mul); exact.put(i, lines.get(i).points() * mul * comeback); }
        Map<Integer, Integer> whole = PointPlan.whole(exact), before = PointPlan.whole(plain);
        int total = whole.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return;
        String kind = PointActions.kind(lines.get(0).reason());
        int points = announce(player, pd != null ? pd.getName() : null, t, new Ctx(kind, gameId, total, mul), total);
        if (points <= 0) return;
        if (points != total) whole.merge(0, points - total, Integer::sum);                       // another plugin changed the amount
        if (pd != null) { pd.addPoints(points); plugin.getDatabaseManager().savePlayer(pd); }
        if (t != null) { t.addPoints(points); plugin.getDatabaseManager().saveTeam(t); }
        for (int i = 0; i < lines.size(); i++)
            if (whole.get(i) != 0) book(new Ctx(lines.get(i).reason(), gameId, lines.get(i).points(), mul), before.get(i), whole.get(i), player,
                    pd != null ? pd.getName() : null, t != null ? t.getId() : null, player == null);
    }

    // ----------------------------------------------------------------
    // Corrections by an admin
    // ----------------------------------------------------------------

    /** Why a booking happens. */
    private record Ctx(String reason, String gameId, int base, double multiplier) {}

    /** An admin gives points: exactly the number they type, for the player and his team. */
    private int credit(UUID uuid, int amount, Ctx ctx) {
        if (amount <= 0) return 0;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return 0; }   // dry-run: no points
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd == null) return 0;
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(uuid);
        int points = announce(uuid, pd.getName(), team, ctx, amount);
        if (points <= 0) return 0;

        pd.addPoints(points);
        plugin.getDatabaseManager().savePlayer(pd);
        if (team != null) {
            team.addPoints(points);
            plugin.getDatabaseManager().saveTeam(team);
        }
        book(ctx, amount, points, uuid, pd.getName(), team != null ? team.getId() : null, false);
        return points;
    }

    private int creditTeam(String teamId, int amount, Ctx ctx) {
        if (amount <= 0) return 0;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return 0; }
        KMCTeam t = plugin.getTeamManager().getTeam(teamId);
        if (t == null) return 0;
        int points = announce(null, null, t, ctx, amount);
        if (points <= 0) return 0;
        t.addPoints(points);
        plugin.getDatabaseManager().saveTeam(t);
        book(ctx, amount, points, null, null, t.getId(), true);
        return points;
    }

    /** Tells the other parts about the award before it is booked: they may change the amount or cancel it. @return the points that are left */
    private int announce(UUID player, String name, KMCTeam team, Ctx ctx, int points) {
        if (points <= 0 || Bukkit.getServer() == null) return points;                    // no server: a unit test
        var reason = nl.kmc.core.domain.PointAward.Reason.BONUS;
        if (ctx != null) try { reason = nl.kmc.core.domain.PointAward.Reason.valueOf(ctx.reason()); } catch (IllegalArgumentException ignored) { }
        var award = new nl.kmc.core.domain.PointAward(player, name, team != null ? team.getId() : null, ctx != null ? ctx.gameId() : null,
                reason, points, plugin.getTournamentManager().getCurrentRound(), false);
        return new nl.kmc.core.event.PointsAwardedEvent(award).callEvent() ? award.getAmount() : 0;
    }

    /** Writes one line in the ledger for the award that was just credited. */
    private void book(Ctx ctx, int beforeComeback, int credited, UUID player, String name, String teamId, boolean teamOnly) {
        var ledger = plugin.getPointsLedger();
        if (ledger == null) return;
        String reason = ctx != null ? ctx.reason() : "OTHER";
        int base = ctx != null ? ctx.base() : beforeComeback;
        double mul = ctx != null ? ctx.multiplier() : 1.0;
        String gameId = ctx != null ? ctx.gameId() : null;
        int seq = 0;
        var gm = plugin.getGameManager();
        if (gm != null && gm.isGameActive()) {
            seq = ledger.lastGameSeq();
            if (gameId == null) gameId = gm.getActiveGame().getId();
        }
        int round = plugin.getTournamentManager() != null ? plugin.getTournamentManager().getCurrentRound() : 0;
        ledger.record(new nl.kmc.kmccore.scoring.PointsLedger.Entry(System.currentTimeMillis(), round, seq,
                gameId, reason, player, name, teamId, base, mul, credited - beforeComeback, credited, teamOnly));
    }

    // ----------------------------------------------------------------
    // Kills: only counted here, what they pay is an action of the game
    // ----------------------------------------------------------------

    /**
     * Counts a kill in the statistics and tells the other parts. Every kill comes through here once, whoever reports it first: the game
     * itself or the general kill listener.
     *
     * @return false when this kill was already counted
     */
    public boolean recordKill(UUID killer, UUID victim, String gameId) {
        if (killer == null || killer.equals(victim)) return false;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return false; }
        if (victim != null && !guard.first(PointRules.killKey(killer, victim), KILL_WINDOW_MS)) return false;
        PlayerData pd = plugin.getPlayerDataManager().get(killer);
        if (pd != null) {
            pd.addKill();
            plugin.getDatabaseManager().savePlayer(pd);
        }
        note("kill", killer, gameId);
        if (victim != null) recordDeath(victim, gameId);
        PlayerData vd = victim != null ? plugin.getPlayerDataManager().get(victim) : null;
        if (pd != null && vd != null && Bukkit.getServer() != null) {
            new nl.kmc.core.event.KMCKillEvent(Bukkit.getPlayer(killer), Bukkit.getPlayer(victim),
                    nl.kmc.kmccore.api.V1KMCApi.toKMCPlayer(pd), nl.kmc.kmccore.api.V1KMCApi.toKMCPlayer(vd), gameId).callEvent();
        }
        return true;
    }

    /** Somebody was knocked out or died, with or without a killer. The game and the general death listener both report it: it counts once. */
    public void recordDeath(UUID victim, String gameId) {
        if (victim == null || nl.kmc.core.DryRun.active() || !guard.first("death:" + victim, KILL_WINDOW_MS)) return;
        PlayerData pd = plugin.getPlayerDataManager().get(victim);
        if (pd != null) {
            pd.addDeath();
            plugin.getDatabaseManager().savePlayer(pd);
        }
        note("death", victim, gameId);
    }

    /** Writes a count in the book of this tournament (for the statistics and the awards), so it survives a restart and a rerun takes it back. */
    private void note(String category, UUID player, String gameId) { note(category, player, gameId, 1); }

    private void note(String category, UUID player, String gameId, int value) {
        var ledger = plugin.getPointsLedger();
        if (ledger == null) return;
        PlayerData pd = plugin.getPlayerDataManager().get(player);
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(player);
        ledger.recordHighlight(new nl.kmc.kmccore.scoring.PointsLedger.Highlight(category, player, pd != null ? pd.getName() : null,
                team != null ? team.getId() : null, value, gameId, ledger.lastGameSeq()));
    }

    /** A new game or a rerun: what was collected or counted before does not matter any more. */
    public void forgetPaid() { guard.clear(); pot = null; }

    // ----------------------------------------------------------------
    // Comeback bonus — keeps a runaway tournament interesting by giving
    // whichever team is currently in last place a small boost on every
    // point award, once a meaningful gap has actually formed.
    // ----------------------------------------------------------------

    /** The bonus factor of {@code team} right now: only the last team gets one, see {@link PointRules#comeback}. */
    private double comebackOf(KMCTeam team) {
        if (team == null || !pointsCfg.getBoolean("comeback.enabled", true)) return 1.0;
        var standings = plugin.getTeamManager().getTeamsSortedByPoints();
        if (standings.size() < 2) return 1.0;
        return PointRules.comeback(team.getId(), standings.stream().map(KMCTeam::getId).toList(), standings.get(0).getPoints(),
                standings.get(standings.size() - 1).getPoints(), pointsCfg.getInt("comeback.min-gap", 500),
                1 + pointsCfg.getDouble("comeback.bonus", 0.10));
    }

    // ----------------------------------------------------------------
    // Manual admin adjustments
    // These DON'T auto-credit the team — admins can use team commands
    // explicitly if they want to bump team points directly.
    // ----------------------------------------------------------------

    public void setTeamPoints(String teamId, int amount) {
        KMCTeam t = plugin.getTeamManager().getTeam(teamId);
        if (t == null) return;
        t.setPoints(amount);
        plugin.getDatabaseManager().saveTeam(t);
    }
    public void addTeamPoints(String teamId, int amount) {
        KMCTeam t = plugin.getTeamManager().getTeam(teamId);
        if (t == null) return;
        if (amount < 0) { removeTeamPoints(teamId, -amount); return; }
        creditTeam(teamId, amount, new Ctx("MANUAL", null, amount, 1.0));
    }
    public void removeTeamPoints(String teamId, int amount) {
        KMCTeam t = plugin.getTeamManager().getTeam(teamId);
        if (t == null) return;
        int off = PointRules.removable(t.getPoints(), amount);
        t.setPoints(t.getPoints() - off);
        plugin.getDatabaseManager().saveTeam(t);
        if (off > 0) book(new Ctx("MANUAL", null, -off, 1.0), -off, -off, null, null, t.getId(), true);
    }

    public void setPlayerPoints(UUID uuid, int amount) {
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd == null) return;
        pd.setPoints(amount);
        plugin.getDatabaseManager().savePlayer(pd);
    }
    /** Admin add — ALSO credits the team, staying consistent with in-game awards. */
    public void addPlayerPoints(UUID uuid, int amount) {
        if (amount < 0) { removePlayerPoints(uuid, -amount); return; }
        credit(uuid, amount, new Ctx("MANUAL", null, amount, 1.0));
    }
    public void removePlayerPoints(UUID uuid, int amount) {
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd == null) return;
        int off = PointRules.removable(pd.getPoints(), amount);                          // the team loses no more than the player had
        pd.removePoints(off);
        plugin.getDatabaseManager().savePlayer(pd);

        // Also remove from team
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(uuid);
        if (team != null) {
            team.setPoints(team.getPoints() - off);
            plugin.getDatabaseManager().saveTeam(team);
        }
        if (off > 0) book(new Ctx("MANUAL", null, -off, 1.0), -off, -off, uuid, pd.getName(), team != null ? team.getId() : null, false);
    }
}