package nl.kmc.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which games are being played as a series of rounds right now and in which round they are, so that the presentation
 * (introduction, flyover, tutorial, host) is only shown before the first round.
 */
public final class Series {

    private static final Map<String, int[]> RUNNING = new ConcurrentHashMap<>();

    private Series() { }

    public static void begin(String gameId, int round, int total) { if (gameId != null) RUNNING.put(gameId, new int[]{round, total}); }

    public static void end(String gameId) { if (gameId != null) RUNNING.remove(gameId); }

    /** Another game that is in a series right now (also in the break between two rounds), or null. */
    public static String other(String gameId) {
        for (String id : RUNNING.keySet()) if (!id.equals(gameId)) return id;
        return null;
    }

    /** The round (1-based) of the series this game is in, or 1. */
    public static int round(String gameId) {
        int[] r = gameId == null ? null : RUNNING.get(gameId);
        return r == null ? 1 : r[0];
    }

    public static int total(String gameId) {
        int[] r = gameId == null ? null : RUNNING.get(gameId);
        return r == null ? 1 : r[1];
    }

    /** True from the second round on: nothing is explained again. */
    public static boolean later(String gameId) { return round(gameId) > 1; }
}
