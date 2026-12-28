package nl.kmc.kmccore.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A very small PDF writer without any library: A4 pages of plain Helvetica text (title in bold, then lines that wrap and run over onto more pages).
 * Enough for a stats export. Characters outside Latin-1 become '?', Minecraft colour codes are removed.
 */
public final class SimplePdf {

    private SimplePdf() { }

    private static final int PAGE_W = 595, PAGE_H = 842, MARGIN = 50, SIZE = 11, LEAD = 15, TITLE_SIZE = 18;
    /** Rough characters per line for Helvetica 11 on the A4 text width (a conservative average character width of 5.8 pt). */
    static final int WRAP = 86;

    /** Removes colour codes ({@code §a}, {@code &a} is left alone) and swaps characters PDF's WinAnsi font cannot show. */
    public static String clean(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§') { i++; continue; }
            if (c == '\t') { sb.append("    "); continue; }
            sb.append(c >= 32 && c <= 255 && c != 127 ? c : '?');
        }
        return sb.toString();
    }

    /** Splits a line into pieces of at most {@code width} characters, at spaces where it can. */
    public static List<String> wrap(String line, int width) {
        List<String> out = new ArrayList<>();
        String rest = line;
        while (rest.length() > width) {
            int cut = rest.lastIndexOf(' ', width);
            if (cut <= 0) cut = width;
            out.add(rest.substring(0, cut));
            rest = rest.substring(cut).stripLeading();
        }
        out.add(rest);
        return out;
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    /** The pdf as bytes: a title and body lines (empty lines are kept as blank space). */
    public static byte[] build(String title, List<String> lines) {
        List<String> all = new ArrayList<>();
        for (String l : lines) all.addAll(wrap(clean(l), WRAP));
        int perPage = (PAGE_H - 2 * MARGIN - TITLE_SIZE - 10) / LEAD;
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);

        // object numbers: 1 catalog, 2 pages, 3 font, 4 bold font, then per page: page object and content stream
        List<byte[]> objects = new ArrayList<>();
        objects.add(obj("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int p = 0; p < pages; p++) kids.append(5 + 2 * p).append(" 0 R ");
        objects.add(obj("<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pages + " >>"));
        objects.add(obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objects.add(obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        for (int p = 0; p < pages; p++) {
            objects.add(obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + PAGE_W + " " + PAGE_H + "] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents "
                    + (6 + 2 * p) + " 0 R >>"));
            StringBuilder c = new StringBuilder("BT\n");
            int y = PAGE_H - MARGIN;
            if (p == 0) {
                c.append("/F2 ").append(TITLE_SIZE).append(" Tf\n1 0 0 1 ").append(MARGIN).append(' ').append(y - TITLE_SIZE).append(" Tm\n(")
                        .append(esc(clean(title))).append(") Tj\n");
            }
            y -= TITLE_SIZE + 10;
            c.append("/F1 ").append(SIZE).append(" Tf\n");
            for (int i = p * perPage; i < Math.min(all.size(), (p + 1) * perPage); i++) {
                y -= LEAD;
                c.append("1 0 0 1 ").append(MARGIN).append(' ').append(y).append(" Tm\n(").append(esc(all.get(i))).append(") Tj\n");
            }
            c.append("ET");
            byte[] data = c.toString().getBytes(StandardCharsets.ISO_8859_1);
            objects.add(concat(("<< /Length " + data.length + " >>\nstream\n").getBytes(StandardCharsets.ISO_8859_1), data,
                    "\nendstream".getBytes(StandardCharsets.ISO_8859_1)));
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.4\n");
        int[] offsets = new int[objects.size()];
        for (int i = 0; i < objects.size(); i++) {
            offsets[i] = out.size();
            write(out, (i + 1) + " 0 obj\n");
            out.writeBytes(objects.get(i));
            write(out, "\nendobj\n");
        }
        int xref = out.size();
        write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int off : offsets) write(out, String.format("%010d 00000 n \n", off));
        write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static byte[] obj(String s) { return s.getBytes(StandardCharsets.ISO_8859_1); }

    private static void write(ByteArrayOutputStream out, String s) { out.writeBytes(s.getBytes(StandardCharsets.ISO_8859_1)); }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parts) o.writeBytes(p);
        return o.toByteArray();
    }
}
