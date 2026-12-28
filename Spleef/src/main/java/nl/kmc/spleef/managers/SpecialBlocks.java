package nl.kmc.spleef.managers;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The kinds of floor block next to plain snow: a share of the floor is made of a stronger kind (ice that needs two hits, blue ice that needs
 * three). Pure numbers so it can be unit-tested; the config is {@code game.special-blocks.<MATERIAL>.chance / hits}.
 */
public final class SpecialBlocks {

    private SpecialBlocks() { }

    /**
     * The material for one floor block. {@code chances} maps a material to its share (0–1, in order); {@code roll} is a random number in [0, 1).
     * The shares are laid out one after the other, what is left over is the {@code base} material.
     */
    public static String pick(String base, LinkedHashMap<String, Double> chances, double roll) {
        double at = 0;
        for (Map.Entry<String, Double> e : chances.entrySet()) {
            at += Math.max(0, e.getValue());
            if (roll < at) return e.getKey();
        }
        return base;
    }

    /** Hits a block takes to break: the configured number for a special block, else 1. */
    public static int hits(String material, Map<String, Integer> hitsByMaterial) {
        return Math.max(1, hitsByMaterial.getOrDefault(material, 1));
    }
}
