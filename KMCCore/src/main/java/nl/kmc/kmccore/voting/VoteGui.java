package nl.kmc.kmccore.voting;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.gui.Gui;
import nl.kmc.kmccore.models.KMCGame;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The voting menu: one icon per game with its goal, a bar with the votes so far, and a glow on your own choice. Shows live counts. */
public final class VoteGui extends Gui {

    private final KMCCore plugin;
    private final UUID viewer;

    public VoteGui(KMCCore plugin, Player viewer, int options) {
        super(plugin.getLanguageManager().tr(viewer, "vote.menu.title"), Math.min(6, 3 + (options - 1) / 7));
        ownNavigation();
        this.plugin = plugin;
        this.viewer = viewer.getUniqueId();
        render();
    }

    /** Draws the counts again for everybody who has the menu open. */
    public static void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof VoteGui g) g.render();
    }

    public static void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof VoteGui) p.closeInventory();
    }

    private String tr(String key, Object... args) { return plugin.getLanguageManager().tr(viewer, key, args); }

    private void render() {
        VoteBox box = plugin.getGameManager().getVote();
        if (box == null || !box.isOpen()) return;
        inventory.clear();
        clearActions();
        String mine = box.voteOf(viewer);
        set(4, item(Material.PAPER, tr("vote.menu.header"), tr("vote.menu.votes", box.total()),
                mine == null ? tr("vote.menu.not-voted") : tr("vote.menu.voted", nameOf(mine))));
        List<String> options = box.options();
        for (int i = 0; i < options.size(); i++) {
            int row = i / 7, inRow = Math.min(7, options.size() - row * 7);
            int slot = 9 + row * 9 + (9 - inRow) / 2 + i % 7 + (inRow % 2 == 0 && i % 7 >= inRow / 2 ? 1 : 0);
            if (slot >= inventory.getSize()) break;
            String id = options.get(i);
            button(slot, icon(box, id, i + 1, id.equals(mine)), p -> plugin.getGameManager().castVote(p, id));
        }
        fillEmpty();
    }

    private String nameOf(String id) {
        if (plugin.getGameManager().isSurpriseHidden(id)) return tr("vote.menu.surprise");
        KMCGame g = plugin.getGameManager().getGame(id);
        return g != null ? g.getDisplayName() : id;
    }

    private ItemStack icon(VoteBox box, String id, int number, boolean mine) {
        boolean hidden = plugin.getGameManager().isSurpriseHidden(id);
        KMCGame game = plugin.getGameManager().getGame(id);
        List<String> lore = new ArrayList<>();
        if (hidden) lore.add(tr("vote.menu.surprise-lore"));
        else {
            var reg = plugin.getServices().get(nl.kmc.core.service.GameRegistryService.class).get(id).orElse(null);
            if (reg != null && reg.getObjective() != null && !reg.getObjective().isBlank())
                nl.kmc.kmccore.lang.Texts.as(Bukkit.getPlayer(viewer), () -> lore.addAll(wrap("§7" + nl.kmc.kmccore.lang.Texts.known(reg.getObjective()), 42)));
        }
        lore.add(" ");
        lore.add(bar(box.share(id)) + " " + tr("vote.menu.count", box.count(id), box.share(id)));
        lore.add(mine ? tr("vote.menu.yours") : tr("vote.menu.click", number));
        Material mat = hidden ? Material.ENDER_CHEST : game != null && game.getIcon() != null ? game.getIcon() : Material.PAPER;
        ItemStack item = item(mat, (hidden ? "&d&l" : "&b&l") + nameOf(id), lore.toArray(String[]::new));
        item.setAmount(Math.max(1, Math.min(64, box.count(id))));
        item.editMeta(m -> {
            m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            if (mine) m.addEnchant(Enchantment.UNBREAKING, 1, true);
        });
        return item;
    }

    /** Ten blocks that fill up with the share of the votes. */
    static String bar(int percent) {
        int full = Math.max(0, Math.min(10, Math.round(percent / 10f)));
        return "§a" + "■".repeat(full) + "§8" + "■".repeat(10 - full);
    }

    /** Breaks a line at spaces, so a long goal does not become one very wide tooltip. */
    static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String w : text.split(" ")) {
            if (line.length() > 0 && line.length() + w.length() + 1 > width) { out.add(line.toString()); line = new StringBuilder("§7"); }
            else if (line.length() > 0) line.append(' ');
            line.append(w);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
