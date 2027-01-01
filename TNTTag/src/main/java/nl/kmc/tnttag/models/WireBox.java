package nl.kmc.tnttag.models;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

/** The open bomb: three wires, one of them is the wrong one. */
public final class WireBox implements InventoryHolder {

    public static final int[] SLOTS = {11, 13, 15};

    public final UUID target;
    private final int wrong;
    private Inventory inventory;

    /** @param wrong 0 to 2 */
    public WireBox(UUID target, int wrong) { this.target = target; this.wrong = wrong; }

    public void setInventory(Inventory i) { inventory = i; }
    @Override public Inventory getInventory() { return inventory; }

    /** 1: the bomb is dead, -1: that was the wrong one, 0: there is no wire here. */
    public int cut(int slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return i == wrong ? -1 : 1;
        return 0;
    }
}
