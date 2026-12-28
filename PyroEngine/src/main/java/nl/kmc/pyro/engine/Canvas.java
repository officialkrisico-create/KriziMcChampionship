package nl.kmc.pyro.engine;

/** What an effect can draw. On the server this goes to the players ({@code BukkitCanvas}); the tests simply look at it. */
public interface Canvas {

    /** Things that have no colour of their own. */
    enum Spark { WHITE, GLITTER, ELECTRIC, SMOKE, SPLASH }

    enum Cue { LIFT, BURST, BURST_BIG, REPORT, CRACKLE, WHISTLE, HUM, SIZZLE, MINE, JET }

    /** A glowing dot that glides from one place to the other in this many ticks and then goes out. */
    void ember(double x, double y, double z, double toX, double toY, double toZ, int rgb, int ticks);

    void spark(Spark kind, double x, double y, double z, int count, double spread);

    /** A bright flash that lights up everything for a moment. */
    void flash(double x, double y, double z, int rgb);

    void sound(Cue cue, double x, double y, double z, double volume, double pitch);
}
