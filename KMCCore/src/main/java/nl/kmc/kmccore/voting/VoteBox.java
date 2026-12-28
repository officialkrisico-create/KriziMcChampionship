package nl.kmc.kmccore.voting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * One vote: the options, who voted for what, and who wins. A player has at most one vote, whatever they click or type and how often.
 * No server needed, so it is unit-tested.
 */
public final class VoteBox {

    public enum Result { OK, CHANGED, SAME, ALREADY, NOT_YOUR_TURN, INVALID, CLOSED }

    private final List<String> options;
    private final String pickerTeam;
    private final boolean mayChange;
    private final Map<UUID, String> votes = new LinkedHashMap<>();
    private boolean open = true;

    /**
     * @param options    game ids, in the order they are shown
     * @param pickerTeam the only team that may vote, or null for everybody
     * @param mayChange  a second click moves the vote; otherwise the first one stands
     */
    public VoteBox(List<String> options, String pickerTeam, boolean mayChange) {
        this.options = List.copyOf(options);
        this.pickerTeam = pickerTeam;
        this.mayChange = mayChange;
    }

    /** @param team the team of the voter, or null */
    public Result cast(UUID voter, String team, String option) {
        if (!open) return Result.CLOSED;
        if (!mayVote(team)) return Result.NOT_YOUR_TURN;
        if (option == null || !options.contains(option)) return Result.INVALID;
        String before = votes.get(voter);
        if (option.equals(before)) return Result.SAME;
        if (before != null && !mayChange) return Result.ALREADY;
        votes.put(voter, option);
        return before == null ? Result.OK : Result.CHANGED;
    }

    public boolean mayVote(String team) { return pickerTeam == null || pickerTeam.equals(team); }

    /** The option with this number as shown to the players (1 = the first), or null. */
    public String option(int number) { return number >= 1 && number <= options.size() ? options.get(number - 1) : null; }

    public int count(String option) {
        int n = 0;
        for (String v : votes.values()) if (v.equals(option)) n++;
        return n;
    }

    /** Percentage of the votes, 0 when nobody voted yet. */
    public int share(String option) { return votes.isEmpty() ? 0 : Math.round(100f * count(option) / votes.size()); }

    /** The options with the most votes: more than one is a tie, empty when nobody voted. */
    public List<String> leaders() {
        Map<String, Integer> tally = new HashMap<>();
        for (String v : votes.values()) tally.merge(v, 1, Integer::sum);
        int most = tally.values().stream().max(Integer::compare).orElse(0);
        List<String> out = new ArrayList<>();
        if (most > 0) for (String o : options) if (tally.getOrDefault(o, 0) == most) out.add(o);
        return out;
    }

    /** Closes the vote. The winner is drawn from the {@link #leaders()} (a tie is a fair draw); null when nobody voted. */
    public String close(Random rnd) {
        open = false;
        List<String> best = leaders();
        return best.isEmpty() ? null : best.get(rnd.nextInt(best.size()));
    }

    public List<String> options() { return options; }
    public String pickerTeam() { return pickerTeam; }
    public String voteOf(UUID voter) { return votes.get(voter); }
    public int total() { return votes.size(); }
    public boolean isOpen() { return open; }
}
