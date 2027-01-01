package nl.kmc.chaos;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Every rule the wheel can choose. {@link Lock}s keep the game fair: two rules that share a lock are never active together, so
 * "do not jump" never meets the arms you have to jump over.
 */
enum Rule {
    // your body
    LOW_GRAVITY("FEATHER", 1, Lock.GRAVITY),
    HEAVY("ANVIL", 1, Lock.GRAVITY, Lock.JUMP),
    TINY("RED_MUSHROOM", 1, Lock.SIZE),
    GIANT("HAY_BLOCK", 1, Lock.SIZE),
    FAST("SUGAR", 1, Lock.SPEED),
    REVERSED("COMPASS", 1, Lock.STEER),
    BOUNCY("SLIME_BALL", 1, Lock.GRAVITY, Lock.JUMP),
    // the floor
    SLIDE("PISTON", 1, Lock.FLOOR),
    TRAPDOORS("OAK_TRAPDOOR", 1, Lock.FLOOR, Lock.PLACE),
    ICE("PACKED_ICE", 1, Lock.FLOOR, Lock.STEER),
    TRAMPOLINE("SLIME_BLOCK", 1, Lock.FLOOR, Lock.JUMP),
    WAVE("HEART_OF_THE_SEA", 1, Lock.FLOOR, Lock.JUMP),
    SAFE_COLOR("PAINTING", 1, Lock.LAW, Lock.FLOOR, Lock.PLACE, Lock.STEER, Lock.FORCE),
    HOLE("ENDER_EYE", 2, Lock.FLOOR, Lock.PLACE),
    CAKE("CAKE", 1, Lock.FLOOR, Lock.SPIN),
    PIANO("NOTE_BLOCK", 1, Lock.FLOOR),
    DONUT("COOKIE", 1, Lock.FLOOR, Lock.PLACE),
    /** The floor is gone behind you. */
    VANISH("PHANTOM_MEMBRANE", 1, Lock.FLOOR, Lock.PLACE),
    // the arena
    FASTER("FIREWORK_ROCKET", 1, Lock.SPIN),
    FLIP("RECOVERY_COMPASS", 1, Lock.SPIN),
    RINGS("MUSIC_DISC_CAT", 1, Lock.SPIN),
    TOWER("LADDER", 2, Lock.FLOOR, Lock.PLACE),
    SPIRAL("QUARTZ_STAIRS", 2, Lock.FLOOR, Lock.PLACE, Lock.JUMP, Lock.SPIN, Lock.DANGER, Lock.GRAVITY, Lock.FORCE),
    TWIN("MUSIC_DISC_BLOCKS", 2, Lock.FLOOR, Lock.PLACE),
    /** Everybody falls up to a second disc. */
    SKYFALL("SHULKER_SHELL", 2, Lock.FLOOR, Lock.PLACE, Lock.JUMP, Lock.SPIN, Lock.DANGER, Lock.GRAVITY, Lock.FORCE),
    // danger
    WIND("WIND_CHARGE", 1, Lock.FORCE),
    ARMS("BLAZE_ROD", 1, Lock.DANGER, Lock.JUMP),
    HAMMER("MACE", 1, Lock.DANGER),
    BALL("MAGMA_CREAM", 1, Lock.DANGER),
    METEORS("FIRE_CHARGE", 1, Lock.DANGER),
    FLIPPERS("LEVER", 1, Lock.DANGER, Lock.JUMP),
    CANNONS("TNT", 1, Lock.DANGER),
    BOWLING("COAL_BLOCK", 1, Lock.DANGER, Lock.LOOK),
    BLACK_HOLE("CRYING_OBSIDIAN", 2, Lock.FORCE, Lock.FLOOR, Lock.STEER),
    // forbidden
    NO_JUMP("RABBIT_FOOT", 1, Lock.LAW, Lock.JUMP),
    KEEP_MOVING("CLOCK", 1, Lock.LAW),
    NO_SPRINT("LEATHER_BOOTS", 1, Lock.LAW),
    EYE("SPYGLASS", 1, Lock.LAW),
    APART("CACTUS", 1, Lock.LAW, Lock.FORCE),
    // the players
    SWAP("ENDER_PEARL", 1, Lock.PLACE),
    DOUBLE_PUSH("STICK", 1, Lock.PUSH),
    CHAINED("LEAD", 1, Lock.FORCE, Lock.PLACE),
    MAGNET("LODESTONE", 1, Lock.FORCE),
    SAME_LOOK("ARMOR_STAND", 1, Lock.LOOK),
    COPIES("PLAYER_HEAD", 1, Lock.LOOK),
    // deceit
    LIAR("MAP", 2, Lock.LAW, Lock.JUMP, Lock.FLOOR, Lock.DANGER, Lock.FORCE, Lock.STEER, Lock.GRAVITY),
    /** Another rule, but nobody is told which. */
    SECRET("BLACK_SHULKER_BOX", 2);

    enum Lock { GRAVITY, SIZE, SPEED, STEER, FLOOR, PLACE, JUMP, SPIN, DANGER, FORCE, LAW, PUSH, LOOK }

    private final String icon;
    /** The first phase in which the wheel may choose it. */
    final int from;
    final Set<Lock> locks;

    Rule(String icon, int from, Lock... locks) {
        this.icon = icon;
        this.from = from;
        this.locks = locks.length == 0 ? EnumSet.noneOf(Lock.class) : EnumSet.of(locks[0], locks);
    }

    /** The item on the wheel. */
    String icon() { return icon; }
    /** Comes by less often than the others. */
    boolean rare() { return this == SKYFALL; }
    String id() { return name().toLowerCase(Locale.ROOT).replace('_', '-'); }

    boolean fitsWith(Rule o) {
        if (o == this) return false;
        for (Lock l : locks) if (o.locks.contains(l)) return false;
        return true;
    }

    static Rule of(String s) {
        try { return valueOf(s.trim().toUpperCase(Locale.ROOT).replace('-', '_')); } catch (IllegalArgumentException e) { return null; }
    }
}
