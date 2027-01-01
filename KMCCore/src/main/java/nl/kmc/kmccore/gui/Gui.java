package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Minimal chest-GUI framework shared by all KMC menus.
 *
 * <p>Subclasses build their layout in the constructor with {@link #set} /
 * {@link #button}. Clicks are routed to per-slot actions by {@code GuiListener}
 * — no per-GUI listener boilerplate. A GUI is identified by being the
 * inventory's {@link InventoryHolder}.
 */
public abstract class Gui implements InventoryHolder {

    protected final Inventory inventory;
    private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
    private Gui previous;
    private boolean opened, ownNavigation;
    private int navigation = -1;

    protected Gui(String title, int rows) {
        this.inventory = Bukkit.createInventory(this, rows * 9,
                ChatColor.translateAlternateColorCodes('&', title));
    }

    @Override public Inventory getInventory() { return inventory; }

    /**
     * Shows this menu. When it is opened from another menu it gets a "back" button to that one, otherwise a "close" button, in the bottom row
     * (the middle if that is free). A menu with a button of its own for that calls {@link #ownNavigation()} in its constructor.
     */
    public void open(Player p) {
        if ((this instanceof StandingsGui || this instanceof ProfileGui || this instanceof TeamProfileGui)
                && nl.kmc.kmccore.presentation.closing.SecretGate.denied(org.bukkit.plugin.java.JavaPlugin.getPlugin(nl.kmc.kmccore.KMCCore.class), p)) return;
        if (!opened && p.getOpenInventory().getTopInventory().getHolder() instanceof Gui from && from != this) previous = parentFor(from, getClass());
        opened = true;
        placeNavigation();
        p.openInventory(inventory);
    }

    /** Where "back" leads to. A page of the same menu, or a menu that is already on the way here, is not a step deeper. */
    static Gui parentFor(Gui from, Class<?> menu) {
        for (Gui g = from; g != null; g = g.previous) if (g.getClass() == menu) return g.previous;
        return from;
    }

    /** This menu has its own button to go back or to close. */
    protected final void ownNavigation() { ownNavigation = true; }

    private void placeNavigation() {
        if (ownNavigation || !opened) return;
        int size = inventory.getSize();
        int[] order = {size - 5, size - 1, size - 9, size - 2, size - 8, size - 3, size - 7, size - 4, size - 6};
        navigation = -1;
        for (int slot : order) if (free(slot)) { navigation = slot; break; }
        if (navigation < 0) return;
        inventory.setItem(navigation, previous != null ? item(Material.ARROW, t("&7« Terug")) : item(Material.BARRIER, t("&c&lSluiten")));
    }

    private boolean free(int slot) {
        ItemStack there = inventory.getItem(slot);
        return !actions.containsKey(slot) && (there == null || there.getType().isAir() || there.getType() == Material.GRAY_STAINED_GLASS_PANE);
    }

    /** Every click comes in here. */
    public final void click(Player p, int slot, boolean rightClick) {
        if (slot != navigation || actions.containsKey(slot)) handleClick(p, slot, rightClick);
        else if (previous != null) previous.open(p);
        else p.closeInventory();
    }

    /** Called by GuiListener when a player clicks a slot in this GUI. */
    public void handleClick(Player p, int slot) {
        Consumer<Player> action = actions.get(slot);
        if (action != null) action.accept(p);
    }

    /**
     * Click variant that also knows the mouse button. Defaults to the plain
     * {@link #handleClick(Player, int)}; override when a GUI needs left/right
     * to mean different things (e.g. +1 / -1).
     */
    public void handleClick(Player p, int slot, boolean rightClick) {
        handleClick(p, slot);
    }

    // ── Layout helpers ──────────────────────────────────────────────────────

    protected void set(int slot, ItemStack item) { inventory.setItem(slot, item); }

    protected void button(int slot, ItemStack item, Consumer<Player> onClick) {
        inventory.setItem(slot, item);
        if (onClick != null) actions.put(slot, onClick);
    }

    protected void clearActions() { actions.clear(); }

    /** Builds a display item with a coloured name + lore (each supports &-codes). */
    protected static ItemStack item(Material mat, String name, String... lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
            if (lore.length > 0) {
                List<String> l = java.util.Arrays.stream(lore)
                        .map(s -> ChatColor.translateAlternateColorCodes('&', s)).toList();
                meta.setLore(l);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** A plain filler pane for empty slots. */
    protected static ItemStack filler() {
        return item(Material.GRAY_STAINED_GLASS_PANE, " ");
    }

    /** A player-head item showing the given player's skin. */
    protected static ItemStack head(org.bukkit.OfflinePlayer owner, String name, String... lore) {
        ItemStack stack = item(Material.PLAYER_HEAD, name, lore);
        if (stack.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta sm) {
            sm.setOwningPlayer(owner);
            stack.setItemMeta(sm);
        }
        return stack;
    }

    protected void fillEmpty() {
        ItemStack f = filler();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null || i == navigation && !actions.containsKey(i)) inventory.setItem(i, f);
        }
        placeNavigation();                                               // a menu that draws itself again while it is open
    }
}
