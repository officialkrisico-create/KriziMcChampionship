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
import java.util.UUID;

/**
 * Calculates and awards all point rewards.
 *
 * <p><b>Key rule:</b> Whenever a player earns points, their team also
 * earns the same amount. This is handled centrally by
 * {@link #awardPlayerPoints(UUID, int)} which routes through
 * {@link PlayerData#addPoints(int)} AND
 * {@link KMCTeam#addPoints(int)} in one call. Every other method
 * that awards player points delegates here so the team total
 * stays in sync automatically.
 *
 * <p>Example: if player A earns 10 and player B (same team) earns 50,
 * the team total is 60 — both players' personal totals show their own
 * amount only.
 */
public class PointsManager {

    private final KMCCore plugin;
    private File             pointsFile;
    private FileConfiguration pointsCfg;

    // Golden Hour: one surprise round per tournament with a boosted multiplier,
    // overriding whatever the round's own configured multiplier would be.
    /** The same placement or kill never pays twice. */
    private final AwardGuard guard = new AwardGuard(System::currentTimeMillis);
    private static final long PLACEMENT_WINDOW_MS = 15_000, KILL_WINDOW_MS = 1_000;

    private boolean goldenHourActive;
    private double  goldenHourMultiplier = 2.0;

    public PointsManager(KMCCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        pointsFile = new File(plugin.getDataFolder(), "points.yml");
        if (!pointsFile.exists()) plugin.saveResource("points.yml", false);
        pointsCfg = YamlConfiguration.loadConfiguration(pointsFile);
        plugin.getLogger().info("Loaded points.yml (kill=" + getPerKill() +
                ", 1st place=" + getPlacementFirst() + ")");
    }

    // ----------------------------------------------------------------
    // Multiplier
    // ----------------------------------------------------------------

    /**
     * Multiplier for a round. A round beyond the configured ladder keeps the highest configured step, so a
     * longer tournament (set up via /kmcauto) never falls back to x1 by accident.
     */
    public double getMultiplierForRound(int round) {
        var sec = plugin.getConfig().getConfigurationSection("tournament.multipliers");
        if (sec == null) return 1.0;
        for (int r = Math.max(1, round); r >= 1; r--) {
            if (sec.isSet(String.valueOf(r))) return sec.getDouble(String.valueOf(r), 1.0);
        }
        return 1.0;
    }

    public double getCurrentMultiplier() {
        if (goldenHourActive) return goldenHourMultiplier;
        return getMultiplierForRound(plugin.getTournamentManager().getCurrentRound());
    }

    /** Activates Golden Hour: every point award uses this multiplier until {@link #deactivateGoldenHour()}. */
    public void activateGoldenHour(double multiplier) {
        this.goldenHourMultiplier = multiplier;
        this.goldenHourActive = true;
    }

    public void deactivateGoldenHour() { this.goldenHourActive = false; }

    public boolean isGoldenHourActive() { return goldenHourActive; }

    // ----------------------------------------------------------------
    // CENTRAL POINT-AWARD METHOD
    // Every point a player gets flows through here.
    // ----------------------------------------------------------------

    /**
     * Awards {@code amount} points to a player AND the same amount to
     * their team if they have one. Saves both to the database.
     *
     * <p>This is the <b>single source of truth</b> for point awards —
     * every other method that gives points calls this.
     *
     * @param uuid   player UUID
     * @param amount points to award (negative amounts are refused)
     * @return actual amount awarded (0 if player not found)
     */
    public int awardPlayerPoints(UUID uuid, int amount) {
        return credit(uuid, amount, null);
    }

    // ----------------------------------------------------------------
    // THE booking point: every award ends up in credit()/creditTeam()
    // ----------------------------------------------------------------

    /** Why a booking happens — filled in by the typed entry points, "OTHER" when unknown. */
    private record Ctx(String reason, String gameId, int base, double multiplier) {}

    /**
     * Awards {@code baseAmount} to a player for {@code reason}: applies the round multiplier (kills and
     * assists stay flat unless configured otherwise), the comeback bonus, credits player + team and books
     * the award in the {@link nl.kmc.kmccore.scoring.PointsLedger}.
     *
     * @return the points actually credited
     */
    public int award(UUID uuid, int baseAmount, nl.kmc.core.domain.PointAward.Reason reason, String gameId) {
        if (baseAmount <= 0) return 0;
        boolean killLike = reason == nl.kmc.core.domain.PointAward.Reason.KILL
                || reason == nl.kmc.core.domain.PointAward.Reason.ASSIST;
        double mul = (!killLike || killsUseMultiplier()) ? getCurrentMultiplier() : 1.0;
        int scaled = (int) Math.round(baseAmount * mul);
        return credit(uuid, scaled, new Ctx(reason.name(), gameId, baseAmount, mul));
    }

    /** Team-only award (no individual credit), with the round multiplier. @return points credited. */
    public int awardTeam(String teamId, int baseAmount, nl.kmc.core.domain.PointAward.Reason reason, String gameId) {
        if (baseAmount <= 0) return 0;
        double mul = getCurrentMultiplier();
        int scaled = (int) Math.round(baseAmount * mul);
        return creditTeam(teamId, scaled, new Ctx(reason.name(), gameId, baseAmount, mul));
    }

    /** Everything that is not a manual correction gets the factors of the moment. */
    private PointRules.Sum sum(int multiplied, Ctx ctx, KMCTeam team) {
        if (ctx != null && "MANUAL".equals(ctx.reason())) return new PointRules.Sum(multiplied, multiplied);   // an admin means the number they type
        return PointRules.award(multiplied, 1.0, nl.kmc.core.PointScale.factor(), scaleOf(ctx != null ? ctx.gameId() : null), comebackOf(team));
    }

    private int credit(UUID uuid, int amount, Ctx ctx) {
        if (amount <= 0) return 0;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return 0; }   // dry-run: no points
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd == null) return 0;
        KMCTeam team = plugin.getTeamManager().getTeamByPlayer(uuid);

        // The comeback bonus is in the sum, so player and team get the same amount and stay in sync.
        PointRules.Sum sum = sum(amount, ctx, team);
        int points = announce(uuid, pd.getName(), team, ctx, sum.credited());
        if (points <= 0) return 0;

        pd.addPoints(points);
        plugin.getDatabaseManager().savePlayer(pd);
        if (team != null) {
            team.addPoints(points);
            plugin.getDatabaseManager().saveTeam(team);
        }
        book(ctx, sum.scaled(), points, uuid, pd.getName(), team != null ? team.getId() : null, false);
        return points;
    }

    private int creditTeam(String teamId, int amount, Ctx ctx) {
        if (amount <= 0) return 0;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return 0; }
        KMCTeam t = plugin.getTeamManager().getTeam(teamId);
        if (t == null) return 0;
        PointRules.Sum sum = sum(amount, ctx, t);
        int points = announce(null, null, t, ctx, sum.credited());
        if (points <= 0) return 0;
        t.addPoints(points);
        plugin.getDatabaseManager().saveTeam(t);
        book(ctx, sum.scaled(), points, null, null, t.getId(), true);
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
    // Kill rewards
    // ----------------------------------------------------------------

    public int     getPerKill()            { return pointsCfg.getInt("kills.per-kill", 50); }
    public boolean killsUseMultiplier() {
        // Golden Hour is an absolute "everything is boosted" spectacle — it
        // overrides the normal flat-kills design for its one special round.
        if (goldenHourActive) return true;
        return pointsCfg.getBoolean("kills.apply-multiplier", true);
    }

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
        PlayerData vd = victim != null ? plugin.getPlayerDataManager().get(victim) : null;
        if (pd != null && vd != null && Bukkit.getServer() != null) {
            new nl.kmc.core.event.KMCKillEvent(Bukkit.getPlayer(killer), Bukkit.getPlayer(victim),
                    nl.kmc.kmccore.api.V1KMCApi.toKMCPlayer(pd), nl.kmc.kmccore.api.V1KMCApi.toKMCPlayer(vd), gameId).callEvent();
        }
        return true;
    }

    /**
     * A kill in a game that does not pay kills itself: counts it and pays the standard kill points.
     *
     * @return points awarded, 0 when the game already reported this kill
     */
    public int awardKill(UUID killer, UUID victim) {
        if (!recordKill(killer, victim, null)) return 0;
        int base   = getPerKill();
        double mul = killsUseMultiplier() ? getCurrentMultiplier() : 1.0;
        return credit(killer, (int) Math.round(base * mul), new Ctx("KILL", null, base, mul));
    }

    public int awardKill(UUID killer) { return awardKill(killer, null); }

    // ----------------------------------------------------------------
    // Placement rewards (individual)
    // ----------------------------------------------------------------

    /** Base team-placement bonus (before the multiplier) for a team that ends in {@code position}. */
    public int getTeamPlacementBase(int position) {
        String path = switch (position) {
            case 1 -> "team-placement.first-place";
            case 2 -> "team-placement.second-place";
            case 3 -> "team-placement.third-place";
            case 4 -> "team-placement.fourth-place";
            default -> null;
        };
        return path != null ? pointsCfg.getInt(path, 0) : 0;
    }

    public int  getPlacementFirst()          { return pointsCfg.getInt("placement.first-place", 500); }
    public int  getPlacementLast()           { return pointsCfg.getInt("placement.last-place", 10); }
    public int  getMaxTrackedPosition()      { return pointsCfg.getInt("placement.max-tracked-position", 32); }
    public boolean placementUsesMultiplier() { return pointsCfg.getBoolean("placement.apply-multiplier", true); }

    public int getBasePointsForPlacement(int position) {
        String path = "placement.overrides." + position;
        if (pointsCfg.contains(path)) return pointsCfg.getInt(path);
        if (position > getMaxTrackedPosition()) return getPlacementLast();

        // Between two explicit places (8th = 150 and 32nd = 10) the points fall in a straight line from one to the other: the smooth
        // curve from the 1st place used to give the 9th place 374, far more than the 4th to the 8th.
        var ov = pointsCfg.getConfigurationSection("placement.overrides");
        if (ov != null) {
            int lo = -1, hi = -1;
            for (String k : ov.getKeys(false)) {
                try {
                    int n = Integer.parseInt(k);
                    if (n < position && n > lo) lo = n;
                    if (n > position && (hi < 0 || n < hi)) hi = n;
                } catch (NumberFormatException ignored) { }
            }
            if (lo > 0 && hi > 0) {
                int vLo = ov.getInt(String.valueOf(lo)), vHi = ov.getInt(String.valueOf(hi));
                return (int) Math.round(vLo + (vHi - vLo) * (position - lo) / (double) (hi - lo));
            }
        }

        int first = getPlacementFirst();
        int last  = getPlacementLast();
        int maxPos = getMaxTrackedPosition();
        double decrement = (double)(first - last) / Math.max(1, maxPos - 1);
        return (int) Math.max(last, Math.round(first - (position - 1) * decrement));
    }

    private boolean firstPlacement(String key) {
        if (guard.first(key, PLACEMENT_WINDOW_MS)) return true;
        plugin.getLogger().warning("[KMC] Same placement paid twice, second one ignored: " + key);
        return false;
    }

    /** A rerun or a new tournament: everything may be paid again. */
    public void forgetPaid() { guard.clear(); }

    /** Awards placement points (routes through central method → team auto-credited). */
    public int awardPlayerPlacement(UUID uuid, int position) { return awardPlayerPlacement(uuid, position, null); }

    public int awardPlayerPlacement(UUID uuid, int position, String gameId) {
        if (gameId != null && !firstPlacement(PointRules.placementKey(gameId, nl.kmc.core.Series.round(gameId), uuid))) return 0;
        int base   = getBasePointsForPlacement(position);
        double mul = placementUsesMultiplier() ? getCurrentMultiplier() : 1.0;
        int award  = (int) Math.round(base * mul);
        return credit(uuid, award, new Ctx("PLACEMENT", gameId, base, mul));
    }

    /**
     * The balance knob per game: {@code game-scale.<gameId>} in points.yml multiplies everything that game pays (kills, objectives,
     * placements, team bonuses), so a game that pays too much or too little can be tuned without touching its own config.
     */
    public double getGameScale(String gameId) {
        return gameId == null ? 1.0 : pointsCfg.getDouble("game-scale." + gameId, 1.0);
    }

    private double scaleOf(String gameId) {
        if (gameId == null) {                                  // e.g. a kill: the game that is being played now
            var active = plugin.getGameManager() != null ? plugin.getGameManager().getActiveGame() : null;
            if (active != null) gameId = active.getId();
        }
        return getGameScale(gameId);
    }

    // ----------------------------------------------------------------
    // Comeback bonus — keeps a runaway tournament interesting by giving
    // whichever team is currently in last place a small boost on every
    // point award, once a meaningful gap has actually formed.
    // ----------------------------------------------------------------

    /** The bonus factor of {@code team} right now: only the last team gets one, see {@link PointRules#comeback}. */
    private double comebackOf(KMCTeam team) {
        if (team == null || !plugin.getConfig().getBoolean("comeback-bonus.enabled", true)) return 1.0;
        var standings = plugin.getTeamManager().getTeamsSortedByPoints();
        if (standings.size() < 2) return 1.0;
        return PointRules.comeback(team.getId(), standings.stream().map(KMCTeam::getId).toList(), standings.get(0).getPoints(),
                standings.get(standings.size() - 1).getPoints(), plugin.getConfig().getInt("comeback-bonus.min-gap", 100),
                plugin.getConfig().getDouble("comeback-bonus.multiplier", 1.25));
    }

    // ----------------------------------------------------------------
    // Team-only placement bonus
    // This is a SEPARATE reward on top of player placements — used for
    // team-based games where winning as a team matters even above and
    // beyond individual scores. Does NOT affect personal points.
    // ----------------------------------------------------------------

    public int awardTeamPlacement(String teamId, int position) { return awardTeamPlacement(teamId, position, null); }

    public int awardTeamPlacement(String teamId, int position, String gameId) {
        KMCTeam team = plugin.getTeamManager().getTeam(teamId);
        if (team == null) return 0;
        if (nl.kmc.core.DryRun.active()) { nl.kmc.core.DryRun.suppressed(); return 0; }   // dry-run: no team bonus
        int base = getTeamPlacementBase(position);
        if (base == 0) return 0;
        if (gameId != null && !firstPlacement(PointRules.teamPlacementKey(gameId, nl.kmc.core.Series.round(gameId), team.getId()))) return 0;
        double mul = pointsCfg.getBoolean("team-placement.apply-multiplier", true)
                ? getCurrentMultiplier() : 1.0;
        int award = (int) Math.round(base * mul);
        return creditTeam(teamId, award, new Ctx("TEAM_PLACEMENT", gameId, base, mul));
    }

    // ----------------------------------------------------------------
    // Bonuses
    // ----------------------------------------------------------------

    public int getDoubleKillBonus()  { return pointsCfg.getInt("bonus.double-kill", 25); }
    public int getTripleKillBonus()  { return pointsCfg.getInt("bonus.triple-kill", 75); }
    public int getMegaKillBonus()    { return pointsCfg.getInt("bonus.mega-kill", 150); }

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