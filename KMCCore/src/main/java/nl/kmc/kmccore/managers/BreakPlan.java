package nl.kmc.kmccore.managers;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.stream.IntStream;

/** When the tournament stops for a break: {@code count} short breaks, spread evenly over the rounds. {@code seconds} is all of them together. */
public record BreakPlan(List<Integer> afterRounds, int secondsEach) {

    /** @param after the round an admin chose for the one and only break, or 0 */
    public static BreakPlan of(int rounds, int count, int seconds, int after) {
        if (rounds < 2 || count < 1) return new BreakPlan(List.of(), 0);
        if (after > 0) return new BreakPlan(after < rounds ? List.of(after) : List.of(), seconds);
        int n = Math.min(count, rounds - 1);
        List<Integer> at = IntStream.rangeClosed(1, n).map(i -> Math.max(1, Math.round(rounds * i / (float) (n + 1)))).distinct().boxed().toList();
        return new BreakPlan(at, Math.max(10, seconds / at.size()));
    }

    public static BreakPlan of(ConfigurationSection cfg, int rounds) {
        String p = "automation.mid-break.";
        if (!cfg.getBoolean(p + "enabled", true)) return new BreakPlan(List.of(), 0);
        return of(rounds, cfg.getInt(p + "count", 2), cfg.getInt(p + "seconds", 300), cfg.getInt(p + "after-round", 0));
    }

    /** Which break comes after this round: 1 for the first, 0 for none. */
    public int after(int round) { return afterRounds.indexOf(round) + 1; }
}
