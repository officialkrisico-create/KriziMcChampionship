package nl.kmc.formula.models;

import org.bukkit.Location;

import java.util.UUID;

/** Per-race state of one participant. */
public final class Racer {

    private final UUID uuid;
    private final String name;
    private final String teamId;
    private final org.bukkit.Color color;
    private final nl.kmc.formula.boat.BoatMotion motion = new nl.kmc.formula.boat.BoatMotion();
    private long missedToldMs;

    private UUID boatId;
    /** Checkpoints passed in the current lap (0..checkpoints.size()). */
    private int nextCheckpoint;
    private int lapsCompleted;
    private long lapStartMs;
    private long sectorStartMs;
    private long lastLapMs = -1;
    private long bestLapMs = -1;
    private boolean finished;
    private long finishMs;
    private int finishPlace;

    private Location lastPoll;
    private long lastMovedMs;
    private Location lastSafe;

    /** Qualifying lap time in ms (-1 = none yet) and whether the racer is done qualifying. */
    private long qualiMs = -1;
    private boolean qualiDone;

    public Racer(UUID uuid, String name, String teamId, org.bukkit.Color color) {
        this.uuid = uuid;
        this.name = name;
        this.teamId = teamId;
        this.color = color;
    }

    public UUID getUuid()        { return uuid; }
    public String getName()      { return name; }
    public String getTeamId()    { return teamId; }

    public org.bukkit.Color getColor() { return color; }
    private org.bukkit.Material paint = org.bukkit.Material.WHITE_CONCRETE;
    private String chat = "§f";
    private final java.util.List<double[]> path = new java.util.ArrayList<>();
    /** The colour of his team as a block, and as a colour code for texts. */
    public org.bukkit.Material getPaint() { return paint; }
    public String getChat()               { return chat; }
    public void setTeamLook(org.bukkit.Material block, String code) { paint = block; chat = code; }
    /** Where he drove in this lap of the qualifying, for a circuit whose road is not known yet. */
    public java.util.List<double[]> getPath() { return path; }
    /** The measured speed of his boat. */
    public nl.kmc.formula.boat.BoatMotion getMotion() { return motion; }
    public long getMissedToldMs()        { return missedToldMs; }
    public void setMissedToldMs(long ms) { this.missedToldMs = ms; }

    public UUID getBoatId()      { return boatId; }
    public void setBoatId(UUID id) { this.boatId = id; }

    public int  getNextCheckpoint()        { return nextCheckpoint; }
    public void setNextCheckpoint(int i)   { this.nextCheckpoint = i; }
    public int  getLapsCompleted()         { return lapsCompleted; }
    public long getLapStartMs()            { return lapStartMs; }
    public long getSectorStartMs()         { return sectorStartMs; }
    public void setSectorStartMs(long ms)  { this.sectorStartMs = ms; }
    public void setLapStartMs(long ms)     { this.lapStartMs = ms; }
    private boolean hitWall;
    /** Hit a wall (or left the track) in this lap. */
    public boolean hasHitWall()            { return hitWall; }
    public void setHitWall(boolean hit)    { this.hitWall = hit; }
    public long getLastLapMs()             { return lastLapMs; }
    public long getBestLapMs()             { return bestLapMs; }

    /** Records a finished lap; returns the lap time in ms. */
    public long completeLap(long now) {
        long lap = now - lapStartMs;
        lapsCompleted++;
        lastLapMs = lap;
        if (bestLapMs < 0 || lap < bestLapMs) bestLapMs = lap;
        lapStartMs = now;
        nextCheckpoint = 0;
        return lap;
    }

    public long getQualiMs()             { return qualiMs; }
    public boolean isQualiDone()         { return qualiDone; }
    public void markQualiDone(long ms)   { this.qualiDone = true; this.qualiMs = ms; }

    private int qualiLaps;
    public int getQualiLaps()            { return qualiLaps; }

    /** Records one timed qualifying lap; the fastest one counts. Returns true when it is the new best. */
    public boolean recordQualiLap(long ms) {
        qualiLaps++;
        boolean better = qualiMs < 0 || ms < qualiMs;
        if (better) qualiMs = ms;
        return better;
    }

    /** Clears the lap state of the qualifying session so the race starts from zero. */
    public void resetForRace() {
        nextCheckpoint = 0;
        lapsCompleted = 0;
        qualiLaps = 0;
        hitWall = false;
        lastLapMs = -1;
        bestLapMs = -1;
        lapStartMs = 0;
        sectorStartMs = 0;
        lastPoll = null;
        lastMovedMs = 0;
        finished = false;
    }

    public boolean isFinished()   { return finished; }
    public long getFinishMs()     { return finishMs; }
    public int  getFinishPlace()  { return finishPlace; }
    public void markFinished(long totalMs, int place) {
        this.finished = true;
        this.finishMs = totalMs;
        this.finishPlace = place;
    }

    public Location getLastPoll()        { return lastPoll; }
    public void setLastPoll(Location l)  { this.lastPoll = l; }
    public long getLastMovedMs()         { return lastMovedMs; }
    public void setLastMovedMs(long ms)  { this.lastMovedMs = ms; }
    public Location getLastSafe()        { return lastSafe; }
    public void setLastSafe(Location l)  { this.lastSafe = l; }
}
