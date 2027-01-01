package nl.kmc.kmccore.lobby.living;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Letters and digits of three by five blocks, for flags and the clock. */
public final class Pixels {

    /** A lit cell: {@code x} from the left, {@code y} from the top. */
    public record Cell(int x, int y) { }

    /** Every digit is one row of three blocks, from the top: 4 is the left one, 2 the middle, 1 the right. */
    private static final Map<Character, String> FONT = new HashMap<>();
    static {
        String all = "A25755 B65656 C34443 D65556 E74647 F74644 G34553 H55755 I72227 J11152 K55655 L44447 M57755 N65555 O25552 P65644 Q25563 R65655 S34216 T72222 "
                + "U55557 V55552 W55775 X55255 Y55222 Z71247 075557 126227 271747 371717 455711 574717 674757 771222 875757 975717 -00700 ?71202 !22202";
        for (String s : all.split(" ")) FONT.put(s.charAt(0), s.substring(1));
    }

    private Pixels() { }

    public static boolean known(char c) { return FONT.containsKey(Character.toUpperCase(c)); }

    /** How wide the text is, with one empty column between the letters. A colon is one block wide. */
    public static int width(String text) {
        int w = 0;
        for (char c : text.toCharArray()) w += (c == ':' ? 1 : 3) + 1;
        return Math.max(0, w - 1);
    }

    public static List<Cell> cells(String text) {
        List<Cell> out = new ArrayList<>();
        int at = 0;
        for (char c : text.toUpperCase(Locale.ROOT).toCharArray()) {
            if (c == ':') { out.add(new Cell(at, 1)); out.add(new Cell(at, 3)); at += 2; continue; }
            String rows = FONT.get(c);
            if (rows != null) for (int y = 0; y < 5; y++) {
                int bits = rows.charAt(y) - '0';
                for (int x = 0; x < 3; x++) if ((bits & (4 >> x)) != 0) out.add(new Cell(at + x, y));
            }
            at += 4;
        }
        return out;
    }
}
