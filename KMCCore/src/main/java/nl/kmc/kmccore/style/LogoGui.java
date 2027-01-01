package nl.kmc.kmccore.style;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.gui.Gui;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import static nl.kmc.kmccore.lang.Texts.t;

/** Drawing the logo of a team: the left part is the drawing, the right part the paint. Left click paints, right click rubs out. */
public final class LogoGui extends Gui {

    private final KMCCore plugin;
    private final KMCTeam team;
    private Logo logo;
    private int brush;

    public LogoGui(KMCCore plugin, KMCTeam team) {
        super(t("&8Logo van {0}", org.bukkit.ChatColor.stripColor(team.getDisplayName())), 6);
        this.plugin = plugin;
        this.team = team;
        this.logo = plugin.getTeamLogos().of(team);
        ownNavigation();
        draw();
    }

    /** The slot of paint {@code i}: two columns on the right, the last six in the bottom row. */
    static int paint(int i) { return i < 10 ? i / 2 * 9 + 7 + i % 2 : 45 + i - 10; }

    private void draw() {
        clearActions();
        Material mine = Boxes.concrete(team.getColor());
        for (int y = 0; y < Logo.TALL; y++) for (int x = 0; x < Logo.WIDE; x++) set(y * 9 + x, item(logo.block(x, y, mine), t("&7Klik: verven &8• &7rechts: uitgummen")));
        for (int i = 0; i < Logo.COLOURS.size(); i++) {
            final int n = i;
            DyeColor c = Logo.COLOURS.get(i);
            button(paint(i), item(Material.valueOf(c.name() + "_DYE"), (brush == i ? "&a&l✔ " : "&f") + t("Verf"), t("&7Klik om deze kleur te pakken")), p -> { brush = n; click(p, 1.4f); });
        }
        button(51, item(Material.SPONGE, t("&c&lLeegmaken"), t("&7Alles in de kleur van je team")), p -> { logo = Logo.EMPTY; click(p, 0.7f); });
        button(52, item(Material.PAPER, t("&e&lTerug naar de letter"), t("&7Het logo zonder tekening")), p -> { plugin.getTeamLogos().set(team, null); logo = plugin.getTeamLogos().of(team); click(p, 0.9f); });
        button(53, item(Material.EMERALD, t("&a&lOpslaan"), t("&7Op jullie vlag, op jullie rug en als vuurwerk")), p -> {
            plugin.getTeamLogos().set(team, logo);
            p.closeInventory();
            p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
            p.sendMessage(t("§a✔ Het logo van je team is opgeslagen:"));
            for (String l : logo.lines(team.getColor())) p.sendMessage("   " + l);
        });
    }

    @Override
    public void handleClick(Player p, int slot, boolean rightClick) {
        int x = slot % 9, y = slot / 9;
        if (x < Logo.WIDE && y < Logo.TALL) { logo = logo.with(x, y, rightClick ? -1 : brush); click(p, rightClick ? 0.8f : 1.2f); }
        else handleClick(p, slot);
    }

    private void click(Player p, float pitch) { draw(); p.playSound(p, Sound.BLOCK_WOOL_PLACE, 0.6f, pitch); }

    public Logo logo() { return logo; }
}
