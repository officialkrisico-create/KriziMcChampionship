package nl.kmc.tnttag.models;

import java.util.UUID;

/**
 * Per-player TNT Tag state — alive/out, "it" status, and the full set of
 * tournament statistics the V3 game tracks.
 */
public class PlayerState {

    private final UUID   uuid;
    private final String name;

    private boolean alive = true;
    private boolean isIt;                 // currently holds the bomb
    private boolean fake;                 // the bomb he holds is filled with confetti; it stays so when it is passed on
    private boolean shielded;             // shield powerup blocks one transfer
    private boolean everReceivedTnt;      // for the "Untouchable" clutch/achievement
    private boolean reachedFinalFive;

    private int  tagsLanded;              // bombs passed ON to others
    private int  tntReceives;             // bombs received
    private int  clutchTransfers;         // last-second passes
    private int  powerupsCollected;
    private int  roundsSurvived;
    private int  totalPoints;
    private int  eliminatedAtRound = -1;

    private long bombSince;               // game tick on which the bomb came
    private long immuneUntil;             // game tick until which nobody can pass a bomb to this player
    private boolean clutchPaid;           // the late-pass bonus pays once per round
    private int gotThisRound, taggedThisRound;
    private long survivalStartMs;         // when the match started for this player
    private long survivalMs;              // frozen at elimination

    public PlayerState(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID    getUuid()              { return uuid; }
    public String  getName()              { return name; }
    public boolean isAlive()              { return alive; }
    public boolean isIt()                 { return isIt; }
    public boolean isShielded()           { return shielded; }
    public boolean hasEverReceivedTnt()   { return everReceivedTnt; }
    public boolean hasReachedFinalFive()  { return reachedFinalFive; }
    public int     getTagsLanded()        { return tagsLanded; }
    public int     getTntReceives()       { return tntReceives; }
    public int     getClutchTransfers()   { return clutchTransfers; }
    public int     getPowerupsCollected() { return powerupsCollected; }
    public int     getRoundsSurvived()    { return roundsSurvived; }
    public int     getTotalPoints()       { return totalPoints; }
    public int     getEliminatedAtRound() { return eliminatedAtRound; }
    public long    getBombSince()         { return bombSince; }
    public boolean isImmune(long now)     { return now < immuneUntil; }
    public long    getImmuneUntil()       { return immuneUntil; }
    public long    getSurvivalMs()        { return survivalMs; }

    public void setIt(boolean it)              { this.isIt = it; }
    public void setShielded(boolean s)         { this.shielded = s; }
    public void markFinalFive()                { this.reachedFinalFive = true; }
    public void markReceivedTnt()              { this.everReceivedTnt = true; this.tntReceives++; this.gotThisRound++; }
    public void incrementTags()                { this.tagsLanded++; }
    public void incrementClutch()              { this.clutchTransfers++; }
    public void incrementPowerups()            { this.powerupsCollected++; }
    public void incrementRoundsSurvived()      { this.roundsSurvived++; }
    public void addPoints(int amount)          { this.totalPoints += amount; }
    public void receiveBomb(long now)          { this.isIt = true; this.bombSince = now; this.immuneUntil = 0; }
    public void passBomb(long now, int immune) { this.isIt = false; this.immuneUntil = now + immune; }
    public void protect(long until)            { this.immuneUntil = Math.max(immuneUntil, until); }
    public boolean isFake()                    { return isIt && fake; }
    public void setFake(boolean f)             { this.fake = f; }
    /** The bomb is gone, and nobody can give him another one for a while. */
    public void defuse(long until)             { this.isIt = false; this.fake = false; protect(until); }
    public void newRound()                     { this.isIt = false; this.fake = false; this.immuneUntil = 0; this.clutchPaid = false; this.gotThisRound = 0; this.taggedThisRound = 0; }
    public int  bombsThisRound()               { return gotThisRound; }
    /** Passing the bomb back and forth pays ten times a round at most. */
    public boolean payTag()                    { return ++taggedThisRound <= 10; }
    /** True the first time in a round. */
    public boolean payClutch()                 { boolean first = !clutchPaid; clutchPaid = true; return first; }
    public void startSurvivalTimer()           { this.survivalStartMs = System.currentTimeMillis(); }
    public long liveSurvivalMs()               { return alive ? System.currentTimeMillis() - survivalStartMs : survivalMs; }

    public void eliminate(int round) {
        this.alive = false;
        this.isIt = false;
        this.shielded = false;
        this.eliminatedAtRound = round;
        this.survivalMs = System.currentTimeMillis() - survivalStartMs;
    }
}
