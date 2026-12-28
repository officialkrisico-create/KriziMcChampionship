package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A points heatmap: rows (teams) x columns (games), every cell a colour square that gets hotter with more points. One chat text form (colour
 * codes) and one html table for the web page. Pure, no Bukkit.
 */
public final class HeatMap {

    private HeatMap() { }

    /** Chat colours from cold to hot; a cell without points is dark grey. */
    private static final String[] CHAT = {"§9", "§b", "§a", "§e", "§6", "§c"};

    /** The heat level of a value: 0 = nothing, 1..levels = cold..hot (linear in the biggest value of the whole map). */
    public static int level(int value, int max, int levels) {
        if (value <= 0 || max <= 0) return 0;
        int l = (int) Math.ceil((double) value / max * levels);
        return Math.max(1, Math.min(levels, l));
    }

    /** The biggest value in the grid (0 for an empty one). */
    public static int max(int[][] values) {
        int m = 0;
        for (int[] row : values) for (int v : row) m = Math.max(m, v);
        return m;
    }

    /**
     * The map as chat lines: a header with the game numbers (1..n, one digit each) and a line per row with its squares and the total.
     * {@code rowLabels} may carry colour codes; the squares of a row are always {@code values[row].length} wide.
     */
    public static List<String> chat(List<String> rowLabels, int[][] values) {
        List<String> out = new ArrayList<>();
        int max = max(values);
        int cols = 0;
        for (int[] row : values) cols = Math.max(cols, row.length);
        StringBuilder head = new StringBuilder("§8");
        for (int c = 0; c < cols; c++) head.append((c + 1) % 10);
        out.add(head.toString());
        for (int r = 0; r < values.length; r++) {
            StringBuilder sb = new StringBuilder();
            int total = 0;
            for (int c = 0; c < cols; c++) {
                int v = c < values[r].length ? values[r][c] : 0;
                total += v;
                int l = level(v, max, CHAT.length);
                sb.append(l == 0 ? "§8■" : CHAT[l - 1] + "■");
            }
            sb.append(" §f").append(r < rowLabels.size() ? rowLabels.get(r) : "?").append(" §8(§7").append(total).append("§8)");
            out.add(sb.toString());
        }
        return out;
    }

    /** The map as an html table (inline styles only); the colour goes from blue through yellow to red. */
    public static String html(List<String> rowLabels, List<String> colLabels, int[][] values) {
        int max = max(values);
        StringBuilder sb = new StringBuilder("<table class=\"heat\"><tr><th></th>");
        for (String c : colLabels) sb.append("<th>").append(esc(c)).append("</th>");
        sb.append("<th>Σ</th></tr>");
        for (int r = 0; r < values.length; r++) {
            sb.append("<tr><th>").append(esc(r < rowLabels.size() ? rowLabels.get(r) : "?")).append("</th>");
            int total = 0;
            for (int c = 0; c < colLabels.size(); c++) {
                int v = c < values[r].length ? values[r][c] : 0;
                total += v;
                sb.append("<td style=\"background:").append(color(v, max)).append("\">").append(v).append("</td>");
            }
            sb.append("<td>").append(total).append("</td></tr>");
        }
        return sb.append("</table>").toString();
    }

    /** An hsl colour: hue 220 (blue) at a few points to 0 (red) at the maximum; no points = a neutral grey. */
    static String color(int value, int max) {
        if (value <= 0 || max <= 0) return "hsl(0,0%,30%)";
        double f = Math.min(1.0, (double) value / max);
        return String.format(Locale.ROOT, "hsl(%d,70%%,45%%)", (int) Math.round(220 - 220 * f));
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
