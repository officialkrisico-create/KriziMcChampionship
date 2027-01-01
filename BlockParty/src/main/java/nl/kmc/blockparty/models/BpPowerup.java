package nl.kmc.blockparty.models;

import org.bukkit.Material;

import java.util.Locale;

/**
 * The powerups of Block Party, handed out to a few players every round. Each is an item in the hotbar that is used with a
 * right-click while the colour is shown and the floor is still there (except Second Chance, which works by itself).
 */
public enum BpPowerup {

    /** Turns the floor around you into the colour that survives: a safe patch for you (and anybody who jumps on). */
    COLOR_BOMB(Material.SLIME_BALL),
    /** Teleports you onto the nearest block of the colour that survives. */
    COLOR_TP(Material.ENDER_PEARL),
    /** Passive: when you would drop out, you are put on a safe block instead and the item is gone. */
    SECOND_CHANCE(Material.TOTEM_OF_UNDYING),
    /** Speed II for a few seconds. */
    SPEED_BOOST(Material.SUGAR),
    /** Slows everybody around you for a moment (not you). */
    FREEZE(Material.PACKED_ICE),
    /** For a few seconds you roll a strip of the colour that survives over the floor, wherever you walk. */
    PAINT_ROLLER(Material.BRUSH);

    private final Material icon;

    BpPowerup(Material icon) { this.icon = icon; }

    public Material icon() { return icon; }

    public String configKey() { return name().toLowerCase(Locale.ROOT); }

    public static BpPowerup fromKey(String key) {
        if (key == null) return null;
        try { return valueOf(key.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
    }
}
