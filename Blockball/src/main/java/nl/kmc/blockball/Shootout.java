package nl.kmc.blockball;

import java.util.ArrayList;
import java.util.List;

/** The score of a penalty shoot-out: the sides take turns, best of a number of kicks, and after that whoever misses first loses. */
public final class Shootout {

    private final int each, most;
    private final List<List<Boolean>> kicks = List.of(new ArrayList<>(), new ArrayList<>());

    /** @param each kicks per side, @param most kicks per side at which it stays a draw */
    public Shootout(int each, int most) { this.each = Math.max(1, each); this.most = Math.max(this.each, most); }

    public int next() { return kicks.get(0).size() <= kicks.get(1).size() ? 0 : 1; }
    public int taken(int side) { return kicks.get(side).size(); }
    public List<Boolean> kicks(int side) { return kicks.get(side); }
    public int goals(int side) { return (int) kicks.get(side).stream().filter(b -> b).count(); }
    public void kick(boolean goal) { if (!over()) kicks.get(next()).add(goal); }

    public int winner() {
        int a = goals(0), b = goals(1), ka = taken(0), kb = taken(1);
        if (ka <= each && kb <= each) {
            if (a > b + each - kb) return 0;
            if (b > a + each - ka) return 1;
            return -1;
        }
        return ka != kb || a == b ? -1 : a > b ? 0 : 1;
    }

    public boolean over() { return winner() >= 0 || taken(0) >= most && taken(1) >= most; }

    /** Green for a goal, red for a miss, grey for one that is still to come. */
    public String dots(int side) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.max(each, Math.max(taken(0), taken(1))); i++) s.append(i < taken(side) ? kicks.get(side).get(i) ? "§a●" : "§c●" : "§8●");
        return s.toString();
    }
}
