package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything that happens for points in one game (all its rounds). During the game it only collects; {@link #settle} shares the points out at the
 * end, so every game is worth the same however often something happened. Pure: no server.
 */
public final class GamePot {

    /** One line of the result. {@code player} null = for the team only. {@code reason} is a ledger reason. */
    public record Line(UUID player, String team, String reason, int points) {}

    /** @param places the end place per player (empty in a team game), {@code teams} the teams from best to last */
    public record Result(List<Line> lines, Map<UUID, Integer> places, List<String> teams) {}

    public static final String PLACEMENT = "PLACEMENT", TEAM_PLACEMENT = "TEAM_PLACEMENT", TEAM_SIZE = "TEAM_SIZE";

    private final String gameId;
    private final boolean teamGame;
    private final Map<UUID, Map<String, Double>> actions = new LinkedHashMap<>();
    private final List<List<UUID>> rounds = new ArrayList<>();
    private List<String> teamOrder = List.of();

    public GamePot(String gameId, boolean teamGame) { this.gameId = gameId; this.teamGame = teamGame; }

    public String gameId() { return gameId; }
    public boolean teamGame() { return teamGame; }

    // ── During the game ───────────────────────────────────────────────────────

    public void add(UUID player, String reason, double points) {
        if (player != null && points > 0) actions.computeIfAbsent(player, k -> new LinkedHashMap<>()).merge(reason, points, Double::sum);
    }

    /** Whether this player had any part in the game. */
    public boolean took(UUID player) { return actions.containsKey(player) || rounds.stream().anyMatch(r -> r.contains(player)); }

    /** What a player earned with actions so far, before it is converted to the pot. */
    public int earned(UUID player) { return (int) Math.round(sum(player)); }

    private double sum(UUID player) { return actions.getOrDefault(player, Map.of()).values().stream().mapToDouble(Double::doubleValue).sum(); }

    /** The order of one round, best first. Every round counts the same. */
    public void round(List<UUID> bestFirst) { if (bestFirst != null && !bestFirst.isEmpty()) rounds.add(List.copyOf(new LinkedHashSet<>(bestFirst))); }

    /** The end order of a team game, best first. */
    public void teams(List<String> bestFirst) { teamOrder = List.copyOf(new LinkedHashSet<>(bestFirst)); }

    public boolean isEmpty() { return actions.isEmpty() && rounds.isEmpty() && teamOrder.isEmpty(); }

    // ── At the end ────────────────────────────────────────────────────────────

    /** @param members who played, per team; players without a team only score for themselves */
    public Result settle(PointPlan plan, Map<String, ? extends Collection<UUID>> members) {
        Map<UUID, String> teamOf = new HashMap<>();
        members.forEach((t, l) -> l.forEach(u -> teamOf.put(u, t)));
        Set<UUID> everybody = new LinkedHashSet<>();
        rounds.forEach(everybody::addAll);
        if (teamGame) members.values().forEach(everybody::addAll);
        everybody.addAll(actions.keySet());

        List<Line> lines = new ArrayList<>();
        Map<UUID, Integer> places = new LinkedHashMap<>();
        Map<UUID, Double> placed = new LinkedHashMap<>();
        if (!teamGame && !rounds.isEmpty()) {
            for (UUID u : everybody) {
                double s = 0;
                for (List<UUID> r : rounds) if (r.contains(u)) s += plan.placement(r.indexOf(u) + 1, r.size());
                placed.put(u, s / rounds.size());
            }
            Map<UUID, Integer> whole = PointPlan.whole(placed);
            for (UUID u : everybody) if (whole.get(u) > 0) lines.add(new Line(u, teamOf.get(u), PLACEMENT, whole.get(u)));
            List<UUID> order = new ArrayList<>(everybody);
            order.sort(Comparator.comparingDouble((UUID u) -> placed.get(u)).reversed().thenComparing(Comparator.comparingDouble(this::sum).reversed()));
            for (UUID u : order) if (placed.get(u) > 0) places.put(u, places.size() + 1);
        }

        shareActions(plan, everybody, teamOf, lines);

        if (teamGame) {
            List<String> order = new ArrayList<>(teamOrder);
            order.removeIf(t -> !members.containsKey(t));
            members.keySet().stream().filter(t -> !order.contains(t)).sorted(Comparator.comparingInt((String t) -> total(lines, t)).reversed()).forEach(order::add);
            for (int i = 0; i < order.size(); i++) {
                Map<UUID, Double> part = new LinkedHashMap<>();
                var who = members.get(order.get(i));
                for (UUID u : who) part.put(u, plan.teamGame(i + 1) / (double) who.size());
                for (var e : PointPlan.whole(part).entrySet()) lines.add(new Line(e.getKey(), order.get(i), TEAM_PLACEMENT, e.getValue()));
            }
            return new Result(lines, places, order);
        }

        // a team with fewer players than the biggest one is made up for: otherwise it could never win
        Map<String, Integer> size = new HashMap<>();
        members.forEach((t, l) -> { int n = (int) l.stream().filter(everybody::contains).count(); if (n > 0) size.put(t, n); });
        int full = size.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        for (var t : size.entrySet()) {
            int extra = (int) Math.round(total(lines, t.getKey()) * (full / (double) t.getValue() - 1));
            if (extra > 0) lines.add(new Line(null, t.getKey(), TEAM_SIZE, extra));
        }
        List<String> order = new ArrayList<>(size.keySet());
        order.sort(Comparator.comparingInt((String t) -> total(lines, t)).reversed().thenComparing(Comparator.naturalOrder()));
        if (!lines.isEmpty()) for (int i = 0; i < order.size(); i++) lines.add(new Line(null, order.get(i), TEAM_PLACEMENT, plan.teamBonus(i + 1)));
        return new Result(lines, places, order);
    }

    private void shareActions(PointPlan plan, Set<UUID> everybody, Map<UUID, String> teamOf, List<Line> lines) {
        double pot = plan.potPerPlayer() * everybody.size();
        Map<UUID, Double> raw = new LinkedHashMap<>();
        for (UUID u : actions.keySet()) raw.put(u, sum(u));
        Map<UUID, Integer> got;
        if (teamGame) {                                              // first per team, then within the team
            Map<String, Map<UUID, Double>> perTeam = new LinkedHashMap<>();
            raw.forEach((u, v) -> perTeam.computeIfAbsent(teamOf.getOrDefault(u, "?" + u), k -> new LinkedHashMap<>()).put(u, v));
            Map<String, Double> teamRaw = new LinkedHashMap<>();
            perTeam.forEach((t, m) -> teamRaw.put(t, m.values().stream().mapToDouble(Double::doubleValue).sum()));
            got = new LinkedHashMap<>();
            PointPlan.share(teamRaw, pot, plan.maxTeam()).forEach((t, n) ->
                    got.putAll(PointPlan.share(perTeam.get(t), n, Math.max(plan.maxPlayer(), n / (double) perTeam.get(t).size()))));
        } else got = PointPlan.share(raw, pot, plan.maxPlayer());
        got.forEach((u, n) -> PointPlan.share(actions.get(u), n, Double.MAX_VALUE).forEach((reason, p) -> {
            if (p > 0) lines.add(new Line(u, teamOf.get(u), reason, p));
        }));
    }

    private static int total(List<Line> lines, String team) {
        int s = 0;
        for (Line l : lines) if (team.equals(l.team())) s += l.points();
        return s;
    }
}
