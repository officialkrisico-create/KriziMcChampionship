package nl.kmc.kmccore.style;

import org.bukkit.Material;

/**
 * The victory dances. Every dance says where a dancer is at a moment: how high, how far aside, how he is turned, whether he ducks or lies, and
 * when he swings an arm. One beat is ten ticks. Pure mathematics: no server needed.
 */
public enum Dance {

    JUMP("Springen", Material.RABBIT_FOOT) {
        @Override public Step at(int t) { return new Step(hop(t, 10, 1), 0, 0, 0, Body.STAND, t % 10 == 0, false); }
    },
    SPIN("Draaitol", Material.MUSIC_DISC_CAT) {
        @Override public Step at(int t) { return new Step(0, 0, t * 27, 0, Body.STAND, t % 8 == 0, t % 8 == 4); }
    },
    BOUNCE("Op en neer", Material.SLIME_BALL) {
        @Override public Step at(int t) { return new Step(0, 0, t / 40 % 2 == 0 ? 0 : 180, 0, t % 10 < 5 ? Body.DUCK : Body.STAND, false, false); }
    },
    HEADBANG("Headbangen", Material.NOTE_BLOCK) {
        @Override public Step at(int t) { return new Step(0, 0, 0, t % 10 < 5 ? 55 : -25, Body.STAND, false, t % 20 == 0); }
    },
    ROBOT("Robot", Material.IRON_INGOT) {
        @Override public Step at(int t) { int b = t / 10; return new Step(0, 0, new int[]{0, 45, 45, 0, -45, -45}[b % 6], b % 2 == 0 ? 0 : 20, Body.STAND, t % 20 == 0, t % 20 == 10); }
    },
    MOONWALK("Moonwalk", Material.END_STONE) {
        @Override public Step at(int t) { double way = t % 80 < 40 ? 1 : -1, far = (t % 40) / 40.0 * 2 - 1; return new Step(0, far * way * 0.9, way > 0 ? -90 : 90, 0, Body.STAND, false, false); }
    },
    WORM("De worm", Material.STRING) {
        @Override public Step at(int t) { return new Step(0.12 + 0.1 * Math.sin(t * 0.6), 0.35 * Math.sin(t * 0.16), t / 60 % 2 == 0 ? 90 : -90, (float) (Math.sin(t * 0.6) * 35), Body.LIE, false, false); }
    },
    WAVE("Zwaaien", Material.FEATHER) {
        @Override public Step at(int t) { return new Step(hop(t, 20, 0.35), 0.25 * Math.sin(t * Math.PI / 20), 15 * Math.sin(t * Math.PI / 20), -10, Body.STAND, t % 10 == 0, t % 10 == 5); }
    },
    HELICOPTER("Helikopter", Material.ELYTRA) {
        @Override public Step at(int t) { double up = Math.sin(Math.min(1, (t % 80) / 80.0) * Math.PI); return new Step(up * 1.6, 0, t * (20 + 20 * up), 0, Body.STAND, t % 6 == 0, t % 6 == 3); }
    },
    DISCO("Disco", Material.JUKEBOX) {
        @Override public Step at(int t) { int b = t / 10 % 4; return new Step(b == 3 ? hop(t, 10, 0.8) : 0, b < 2 ? 0.3 : -0.3, b % 2 == 0 ? 25 : -25, b % 2 == 0 ? -35 : 25, b == 2 ? Body.DUCK : Body.STAND, t % 20 == 0, t % 20 == 10); }
    };

    /** How the body is held. */
    public enum Body { STAND, DUCK, LIE }

    /** @param up blocks above the floor; {@code side} blocks to the left or right; {@code turn} degrees; {@code nod} the pitch of the head */
    public record Step(double up, double side, double turn, float nod, Body body, boolean right, boolean left) {
        Step(double up, double side, double turn, int nod, Body body, boolean right, boolean left) { this(up, side, turn, (float) nod, body, right, left); }
    }

    public final String label;
    public final Material icon;

    Dance(String label, Material icon) { this.label = label; this.icon = icon; }

    public abstract Step at(int t);

    /** A jump every {@code every} ticks, this high. */
    private static double hop(int t, int every, double high) { double k = t % every / (double) every; return 4 * high * k * (1 - k); }

    /** The dance with this name, or null. */
    public static Dance byId(String id) {
        for (Dance d : values()) if (d.name().equalsIgnoreCase(id)) return d;
        return null;
    }
}
