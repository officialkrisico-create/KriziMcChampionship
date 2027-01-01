package nl.kmc.kmccore.style;

import nl.kmc.kmccore.lobby.living.Pixels;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/** The logo of a team: seven by five blocks that each have one of sixteen colours, or the colour of the team itself. Written as 35 signs, the top row first. */
public record Logo(String cells) {

    public static final int WIDE = 7, TALL = 5;
    /** This block has the colour of the team. */
    public static final char TEAM = '.';
    /** The order of the colours in the drawing menu; the place is the sign they are written with (0-f). */
    public static final List<DyeColor> COLOURS = List.of(DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK, DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE,
            DyeColor.YELLOW, DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK);
    private static final String SIGNS = "0123456789abcdef";

    public static final Logo EMPTY = new Logo(String.valueOf(TEAM).repeat(WIDE * TALL));

    public static boolean valid(String s) { return s != null && s.matches("[0-9a-f.]{" + WIDE * TALL + "}"); }

    /** The logo a team has until it draws one: its letter, in a colour that shows on its own colour. */
    public static Logo letter(char letter, boolean darkLetter) {
        Logo l = EMPTY;
        int wide = Pixels.width(String.valueOf(letter));
        for (Pixels.Cell c : Pixels.cells(String.valueOf(letter))) l = l.with(c.x() + (WIDE - wide) / 2, c.y(), COLOURS.indexOf(darkLetter ? DyeColor.BLACK : DyeColor.WHITE));
        return l;
    }

    /** The colour at a place, or null for the colour of the team. */
    public DyeColor at(int x, int y) { char c = cells.charAt(y * WIDE + x); return c == TEAM ? null : COLOURS.get(SIGNS.indexOf(c)); }

    /** @param colour the place in {@link #COLOURS}, or -1 for the colour of the team */
    public Logo with(int x, int y, int colour) {
        StringBuilder s = new StringBuilder(cells);
        s.setCharAt(y * WIDE + x, colour < 0 ? TEAM : SIGNS.charAt(colour));
        return new Logo(s.toString());
    }

    public boolean empty() { return equals(EMPTY); }

    public Material block(int x, int y, Material team) { DyeColor c = at(x, y); return c == null ? team : Material.valueOf(c.name() + "_CONCRETE"); }

    public Color light(int x, int y, Color team) { DyeColor c = at(x, y); return c == null ? team : c.getColor(); }

    /** The logo as five lines of coloured blocks, for a chat line, the text on an item or a text display. */
    public List<String> lines(ChatColor team) {
        List<String> out = new ArrayList<>();
        for (int y = 0; y < TALL; y++) {
            StringBuilder s = new StringBuilder();
            String last = "";
            for (int x = 0; x < WIDE; x++) {
                DyeColor c = at(x, y);
                String code = c == null ? team.toString() : hex(c.getColor());
                if (!code.equals(last)) s.append(last = code);
                s.append('█');
            }
            out.add(s.toString());
        }
        return out;
    }

    private static String hex(Color c) {
        StringBuilder s = new StringBuilder("§x");
        for (char d : String.format("%06x", c.asRGB()).toCharArray()) s.append('§').append(d);
        return s.toString();
    }
}
