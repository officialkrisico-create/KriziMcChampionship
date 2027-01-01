package nl.kmc.kmccore.lobby.living;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/**
 * One block of a small model: its middle stands at (x, z), its underside at y, it is w by h by d blocks, and turned by rx, ry and rz degrees.
 * The model looks towards +z. {@code TEAM} as the material is the colour of a team.
 */
public record Piece(Material material, double x, double y, double z, double w, double h, double d, double rx, double ry, double rz) {

    /** {@code "OAK_PLANKS 0 1 0 2 2 2"}, and with a turn {@code "... 0 45 0"}. */
    static Piece of(String line) {
        String[] s = line.trim().split("\\s+");
        double[] n = new double[9];
        for (int i = 1; i < s.length; i++) n[i - 1] = Double.parseDouble(s[i]);
        return new Piece(s[0].equals("TEAM") ? null : Material.valueOf(s[0]), n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8]);
    }

    public static List<Piece> model(String text) {
        List<Piece> out = new ArrayList<>();
        for (String line : text.split("[;\n]")) if (!line.isBlank()) out.add(of(line));
        return List.copyOf(out);
    }

    Material in(Material team) { return material == null ? team : material; }
}
