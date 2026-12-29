package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits text over pages of a written book. A page shows 14 lines of 114 pixels; what does not fit is simply not shown by the game, so everything
 * that can get long goes through here.
 */
final class BookPages {

    static final int LINES = 14, WIDTH = 114;

    private BookPages() { }

    /** The blocks spread over pages: a block (one or more lines) is never cut in two. {@code used} = the lines the title and the link back take. */
    static List<List<String>> split(List<String> blocks, int used) {
        List<List<String>> pages = new ArrayList<>();
        List<String> page = new ArrayList<>();
        int left = LINES - used;
        for (String b : blocks) {
            int n = lines(b);
            if (n > left && !page.isEmpty()) { pages.add(page); page = new ArrayList<>(); left = LINES - used; }
            page.add(b);
            left -= n;
        }
        if (!page.isEmpty() || pages.isEmpty()) pages.add(page);
        return pages;
    }

    /** How many lines a text takes, with the lines that are too wide wrapped at a space like the game does. */
    static int lines(String text) {
        int n = 0;
        for (String line : text.split("\n")) {
            n++;
            int x = 0;
            boolean bold = false;
            for (String word : line.split("(?<= )")) {
                int w = 0;
                for (int i = 0; i < word.length(); i++) {
                    char c = word.charAt(i);
                    if (c == '§' && i + 1 < word.length()) { bold = word.charAt(++i) == 'l'; continue; }
                    w += width(c) + (bold ? 1 : 0);
                }
                if (x > 0 && x + w - (word.endsWith(" ") ? 4 : 0) > WIDTH) { n++; x = 0; }
                while (w > WIDTH) { n++; w -= WIDTH; }
                x += w;
            }
        }
        return n;
    }

    private static int width(char c) {
        if ("i.,:;!|'".indexOf(c) >= 0) return 2;
        if (c == 'l' || c == '`') return 3;
        if (" It[]\"".indexOf(c) >= 0) return 4;
        if ("fk<>(){}*".indexOf(c) >= 0) return 5;
        return c < 128 ? (c == '@' || c == '~' ? 7 : 6) : 9;
    }
}
