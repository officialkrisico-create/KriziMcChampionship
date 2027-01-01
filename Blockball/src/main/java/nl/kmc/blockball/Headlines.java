package nl.kmc.blockball;

/** Which headline is in the paper after a match. */
public final class Headlines {

    private Headlines() { }

    /** The keys are in the language files under blockball.news. */
    public enum Head { SHOOTOUT, HATTRICK, KEEPER, COMEBACK, LATE, THRASHING, CLEAN, NARROW, NOGOALS, DRAW, WIN }

    /**
     * @param behind how many goals the winner was behind at most
     * @param most   the most goals of one player, @param saves the most saves of one keeper
     * @param late   the last goal fell in overtime
     */
    public static Head pick(int winnerGoals, int loserGoals, boolean draw, boolean shootout, int behind, int most, int saves, boolean late) {
        if (shootout && !draw) return Head.SHOOTOUT;
        if (draw) return winnerGoals == 0 ? Head.NOGOALS : Head.DRAW;
        if (behind >= 2) return Head.COMEBACK;
        if (most >= 3) return Head.HATTRICK;
        if (late) return Head.LATE;
        if (saves >= 4) return Head.KEEPER;
        if (winnerGoals - loserGoals >= 3) return Head.THRASHING;
        if (loserGoals == 0) return Head.CLEAN;
        return winnerGoals - loserGoals == 1 ? Head.NARROW : Head.WIN;
    }
}
