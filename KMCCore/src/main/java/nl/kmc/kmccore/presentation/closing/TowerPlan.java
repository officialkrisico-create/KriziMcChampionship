package nl.kmc.kmccore.presentation.closing;

/**
 * When every score tower stops and how high it is then. All towers grow at the same speed, so nobody can see beforehand who drops out next;
 * the last team stops first, and the three that are left stop together without a name: the podium gives those away.
 */
record TowerPlan(int teams) {

    static final int START = 40, MYSTERY = 3;
    private static final double BASE = 2, TOP = 13;
    /** How high the first three are once the podium has named them. */
    private static final double[] REVEALED = {0, 21, 16, 11};

    /** Ticks between two teams that drop out: slower with few teams, never longer than about a quarter of a minute together. */
    int gap() { return Math.max(12, Math.min(44, 320 / Math.max(1, dropouts()))); }

    int dropouts() { return Math.max(0, teams - MYSTERY); }

    /** The tick at which the towers of the first three stop. */
    int end() { return START + dropouts() * gap() + 70; }

    int stop(int place) { return place <= MYSTERY ? end() : START + (teams - place + 1) * gap(); }

    /** The height at which the tower of this place stops growing. */
    double height(int place) { return BASE + (TOP - BASE) * (stop(place) - START) / (end() - START); }

    double revealed(int place) { return place <= MYSTERY ? REVEALED[place] : height(place); }

    /** From the middle of one tower to the next. */
    double spacing() { return Math.min(3.4, 32.0 / Math.max(1, teams - 1)); }

    double width() { return spacing() * 0.62; }

    /** How far to the right of the middle the tower in this column stands. */
    double side(int column) { return (column - (teams - 1) / 2.0) * spacing(); }
}
