package nl.kmc.pyro.effects;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Small 5x7 letters for burning texts. */
final class DotFont {

    private DotFont() { }

    private static final Map<Character, int[]> GLYPHS = new java.util.HashMap<>();

    static {
        String[] g = {"A 0E11111F111111", "B 1E11111E11111E", "C 0E11101010110E", "D 1E11111111111E", "E 1F10101E10101F", "F 1F10101E101010", "G 0E11101711110F", "H 1111111F111111",
                "I 0E04040404040E", "J 0702020202120C", "K 11121418141211", "L 1010101010101F", "M 111B1515111111", "N 11111915131111", "O 0E11111111110E", "P 1E11111E101010",
                "Q 0E11111115120D", "R 1E11111E141211", "S 0F10100E01011E", "T 1F040404040404", "U 1111111111110E", "V 11111111110A04", "W 1111111515150A", "X 11110A040A1111",
                "Y 1111110A040404", "Z 1F01020408101F", "0 0E11131519110E", "1 040C040404040E", "2 0E11010204081F", "3 1F02040201110E", "4 02060A121F0202", "5 1F101E0101110E",
                "6 0608101E11110E", "7 1F010204080808", "8 0E11110E11110E", "9 0E11110F01020C", "! 04040404040004", "? 0E110102040004", "- 0000001F000000", "+ 0004041F040400",
                "# 0A0A1F0A1F0A0A", ". 00000000000C0C", "& 0C12140815120D", ": 000C0C000C0C00"};
        for (String s : g) {
            String hex = s.substring(2).replace(" ", "");
            int[] rows = new int[7];
            for (int i = 0; i < 7; i++) rows[i] = Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
            GLYPHS.put(s.charAt(0), rows);
        }
    }

    /** The dots of a text as (column, row from below), centred on column 0. */
    static List<double[]> dots(String text) {
        List<double[]> out = new ArrayList<>();
        String t = text.toUpperCase(Locale.ROOT);
        double middle = (t.length() * 6 - 1 - 1) / 2.0;
        for (int i = 0; i < t.length(); i++) {
            int[] rows = GLYPHS.get(t.charAt(i));
            if (rows == null) continue;
            for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++)
                if ((rows[r] >> (4 - c) & 1) == 1) out.add(new double[]{i * 6 + c - middle, 6 - r});
        }
        return out;
    }
}
