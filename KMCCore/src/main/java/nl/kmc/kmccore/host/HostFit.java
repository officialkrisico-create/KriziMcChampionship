package nl.kmc.kmccore.host;

import nl.kmc.kmccore.host.HostQueue.SpeechLine;

import java.util.ArrayList;
import java.util.List;

/**
 * Trims a speech to the time that is available — by whole sentences. A sentence that does not fit on one page of the
 * bubble is shown over several pages; those pages belong together and are never separated: a page of a sentence on
 * its own would be a few stray words at the wrong moment. The first sentence (the opening) and the last one (the
 * closing) are kept; sentences are dropped from the back of the middle. No Bukkit dependency.
 */
final class HostFit {

    private HostFit() { }

    /** The pages that belong to one sentence, in order. */
    static List<List<SpeechLine>> sentences(List<SpeechLine> lines) {
        List<List<SpeechLine>> out = new ArrayList<>();
        for (SpeechLine l : lines) {
            if (!out.isEmpty() && l.stage().isContinuation()) out.get(out.size() - 1).add(l);
            else {
                List<SpeechLine> g = new ArrayList<>();
                g.add(l);
                out.add(g);
            }
        }
        return out;
    }

    static long ticks(List<SpeechLine> lines) {
        long total = 0;
        for (SpeechLine l : lines) total += l.delayTicks() + l.holdTicks();
        return total;
    }

    /** {@code lines} cut down to {@code budgetTicks}, whole sentences only; never fewer than the opening and the closing. */
    static List<SpeechLine> trim(List<SpeechLine> lines, long budgetTicks) {
        List<List<SpeechLine>> groups = sentences(lines);
        long total = ticks(lines);
        while (total > budgetTicks && groups.size() > 2) {
            List<SpeechLine> removed = groups.remove(groups.size() - 2);     // keep the closing
            total -= ticks(removed);
        }
        List<SpeechLine> out = new ArrayList<>();
        for (List<SpeechLine> g : groups) out.addAll(g);
        return out;
    }
}
