package nl.kmc.chaos;

import java.util.*;

/** Chooses the rules of a cycle: only rules that go together, and not the ones that were just there. */
final class RulePicker {

    /** A chosen rule; {@code secret} = the players only see question marks. */
    record Pick(Rule rule, boolean secret) { }

    private final Random rnd;
    private final Set<Rule> enabled;
    private final Deque<Rule> recent = new ArrayDeque<>();

    RulePicker(Random rnd, Collection<Rule> enabled) {
        this.rnd = rnd;
        this.enabled = enabled.isEmpty() ? EnumSet.allOf(Rule.class) : EnumSet.copyOf(enabled);
    }

    /** @param wanted rules that must come first when they fit (a vote, a command) */
    List<Pick> pick(int count, int phase, List<Rule> wanted) {
        List<Pick> out = new ArrayList<>();
        for (Rule r : wanted) if (out.size() < count) add(out, r, phase);
        while (out.size() < count) {
            List<Rule> can = candidates(out, phase, true, true);
            if (can.isEmpty()) can = candidates(out, phase, false, true);
            if (can.isEmpty()) break;
            Rule r = can.get(rnd.nextInt(can.size()));
            if (r.rare() && rnd.nextInt(3) > 0) r = can.get(rnd.nextInt(can.size()));
            add(out, r, phase);
        }
        for (Pick p : out) { recent.remove(p.rule); recent.addLast(p.rule); }
        while (recent.size() > Math.min(14, enabled.size() / 2)) recent.removeFirst();
        return out;
    }

    private void add(List<Pick> out, Rule r, int phase) {
        if (r != Rule.SECRET) { if (fits(r, out)) out.add(new Pick(r, false)); return; }
        List<Rule> can = candidates(out, phase, true, false);
        if (can.isEmpty()) can = candidates(out, phase, false, false);
        if (!can.isEmpty()) out.add(new Pick(can.get(rnd.nextInt(can.size())), true));
    }

    private static boolean fits(Rule r, List<Pick> out) { return out.stream().allMatch(p -> p.rule.fitsWith(r)); }

    private List<Rule> candidates(List<Pick> out, int phase, boolean fresh, boolean secret) {
        List<Rule> l = new ArrayList<>();
        boolean hidden = out.stream().anyMatch(Pick::secret);
        for (Rule r : enabled) {
            if (r.from > phase || fresh && recent.contains(r) || !fits(r, out)) continue;
            // a secret lie, or a secret colour nobody can read, cannot be played
            if (r == Rule.SECRET ? !secret || hidden : !secret && (r == Rule.LIAR || r == Rule.SAFE_COLOR)) continue;
            l.add(r);
        }
        return l;
    }

    /** Different rules to vote about. */
    List<Rule> options(int n, int phase) {
        List<Rule> l = candidates(List.of(), phase, true, true);
        Collections.shuffle(l, rnd);
        return new ArrayList<>(l.subList(0, Math.min(n, l.size())));
    }
}
