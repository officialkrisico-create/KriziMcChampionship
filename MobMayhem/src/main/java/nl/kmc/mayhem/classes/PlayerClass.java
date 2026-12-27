package nl.kmc.mayhem.classes;

import java.util.Locale;

/** The classes a player of a team can pick in Mob Mayhem. The numbers are the defaults; {@code classes.<id>.*} in config.yml overrides them. */
public enum PlayerClass {
    /** Many hearts, a shield and heavy armour; keeps the mobs busy. */
    TANK("tank", 8.0, 0.4),
    /** Weak in a fight, but heals the team around them and has a big heal on a button. */
    HEALER("healer", 0.0, 0.0),
    /** A bow with extra damage and arrows that come back; fewer hearts. */
    GUNNER("gunner", -4.0, 0.0);

    public final String id;
    /** Hearts bonus (in half hearts: 2.0 = one heart) added to the 20 health, and the share of knockback that is resisted. */
    public final double extraHealth, knockbackResistance;

    PlayerClass(String id, double extraHealth, double knockbackResistance) {
        this.id = id;
        this.extraHealth = extraHealth;
        this.knockbackResistance = knockbackResistance;
    }

    public static PlayerClass parse(String s) {
        if (s == null) return null;
        String t = s.trim().toLowerCase(Locale.ROOT);
        for (PlayerClass c : values()) if (c.id.equals(t)) return c;
        return null;
    }
}
