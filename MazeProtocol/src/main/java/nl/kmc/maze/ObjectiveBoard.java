package nl.kmc.maze;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The objectives of one team with explicit states and prerequisites. An objective is LOCKED until everything it needs
 * is done, AVAILABLE after that and DONE once; completing it unlocks the next ones exactly once, and completing it
 * again changes nothing — so a reward can never be paid twice. No Bukkit.
 */
public final class ObjectiveBoard {

    public enum State { LOCKED, AVAILABLE, DONE }

    public record Objective(String id, boolean mandatory, List<String> requires) {
        public Objective { requires = List.copyOf(requires); }
    }

    private final Map<String, Objective> defs = new LinkedHashMap<>();
    private final Map<String, State> states = new LinkedHashMap<>();

    public ObjectiveBoard(List<Objective> objectives) {
        for (Objective o : objectives) defs.put(o.id(), o);
        for (Objective o : objectives) states.put(o.id(), o.requires().isEmpty() ? State.AVAILABLE : State.LOCKED);
    }

    public State state(String id) { return states.getOrDefault(id, State.LOCKED); }

    public boolean exists(String id) { return defs.containsKey(id); }

    public boolean available(String id) { return state(id) == State.AVAILABLE; }

    public boolean done(String id) { return state(id) == State.DONE; }

    /**
     * Completes an objective that is AVAILABLE.
     *
     * @return the objectives this unlocked, or null when nothing happened (unknown, still locked, already done)
     */
    public List<String> complete(String id) {
        if (state(id) != State.AVAILABLE) return null;
        states.put(id, State.DONE);
        List<String> unlocked = new ArrayList<>();
        for (Objective o : defs.values()) {
            if (states.get(o.id()) != State.LOCKED) continue;
            boolean all = true;
            for (String r : o.requires()) if (states.getOrDefault(r, State.LOCKED) != State.DONE) { all = false; break; }
            if (all) { states.put(o.id(), State.AVAILABLE); unlocked.add(o.id()); }
        }
        return unlocked;
    }

    public boolean mandatory(String id) { Objective o = defs.get(id); return o != null && o.mandatory(); }

    public int mandatoryTotal() { int n = 0; for (Objective o : defs.values()) if (o.mandatory()) n++; return n; }

    public int mandatoryDone() {
        int n = 0;
        for (Objective o : defs.values()) if (o.mandatory() && states.get(o.id()) == State.DONE) n++;
        return n;
    }

    public boolean allMandatoryDone() { return mandatoryDone() == mandatoryTotal(); }

    public int doneOptional() {
        int n = 0;
        for (Objective o : defs.values()) if (!o.mandatory() && states.get(o.id()) == State.DONE) n++;
        return n;
    }

    public List<String> ids() { return new ArrayList<>(defs.keySet()); }
}
