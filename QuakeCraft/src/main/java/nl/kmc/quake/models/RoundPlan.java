package nl.kmc.quake.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** What happens in a round of QuakeCraft and when. Everything comes once, the train twice; the order differs per round. */
public final class RoundPlan {

    public enum Event { TRAIN, RULE, GLITCH, DARK }
    /** The rules the hall can get for a while. */
    public enum Rule { MOON, OVERDRIVE, BOUNCE, EXPOSED }
    public enum Variant { NONE, ARSENAL, CYCLES }

    public record Moment(Event event, int second) { }

    private RoundPlan() { }

    public static List<Moment> of(int seconds, Variant variant, Random rnd) {
        List<Event> what = new ArrayList<>(variant == Variant.CYCLES ? List.of(Event.TRAIN, Event.DARK) : List.of(Event.TRAIN, Event.RULE, Event.GLITCH, Event.DARK));
        Collections.shuffle(what, rnd);
        if (variant != Variant.CYCLES) what.add(Event.TRAIN);
        List<Moment> l = new ArrayList<>();
        for (int i = 0; i < what.size(); i++) l.add(new Moment(what.get(i), (int) Math.round(seconds * (0.14 + 0.74 * i / Math.max(1, what.size() - 1)))));
        return l;
    }

    /** The colour of a block under this rule, or null when it stays as it is. Blue and orange are the two colours of the hall. */
    public static String colour(String block, Rule rule) {
        for (String kind : List.of("_STAINED_GLASS", "_CONCRETE", "_WOOL")) {
            if (!block.endsWith(kind)) continue;
            String c = block.substring(0, block.length() - kind.length());
            boolean first = List.of("BLUE", "LIGHT_BLUE", "CYAN").contains(c), second = List.of("ORANGE", "RED", "YELLOW").contains(c);
            if (!first && !second) return null;
            boolean deep = kind.equals("_WOOL");
            return switch (rule) {
                case MOON -> first ? deep ? "PURPLE" : "MAGENTA" : deep ? "MAGENTA" : "PINK";
                case OVERDRIVE -> first ? "RED" : deep ? "RED" : "ORANGE";
                case BOUNCE -> first ? deep ? "GREEN" : "LIME" : deep ? "LIME" : "YELLOW";
                case EXPOSED -> first ? "WHITE" : "LIGHT_GRAY";
            } + kind;
        }
        return null;
    }

    /** The quietest lane: {@code solid[i]} is how full row {@code i} is. Three rows wide, not through the middle. @return the middle row */
    public static int lane(int[] solid, int middle, int keepOff) {
        int best = -1, least = Integer.MAX_VALUE;
        for (int i = 2; i < solid.length - 2; i++) {
            if (Math.abs(i - middle) < keepOff) continue;
            int n = solid[i - 1] + solid[i] + solid[i + 1];
            if (n < least) { least = n; best = i; }
        }
        return best;
    }
}
