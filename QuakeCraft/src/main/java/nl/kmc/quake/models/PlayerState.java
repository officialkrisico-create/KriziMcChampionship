package nl.kmc.quake.models;

import java.util.UUID;

/**
 * Per-player state during an active QuakeCraft game.
 *
 * <p>Tracks kills, deaths, killstreaks, and the active powerup
 * (if any). Cleared at game end.
 */
public class PlayerState {

    private final UUID   uuid;
    private final String name;

    private int kills;
    private int deaths;
    private int currentStreak;
    private int bestStreak;
    private int placement = -1;

    /** Last time the railgun was fired (millis), for cooldown enforcement. */
    private long lastShotMs;

    /** Currently equipped powerup (null = base railgun only). */
    private ActivePowerup activePowerup;

    public PlayerState(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    // ---- Stats -----------------------------------------------------

    public void addKill() {
        kills++;
        currentStreak++;
        if (currentStreak > bestStreak) bestStreak = currentStreak;
    }

    public void addDeath() {
        deaths++;
        currentStreak = 0;
    }

    // ---- Powerup ---------------------------------------------------

    public boolean hasPowerup()                    { return activePowerup != null; }
    public ActivePowerup getActivePowerup()        { return activePowerup; }
    public void setActivePowerup(ActivePowerup p)  { this.activePowerup = p; }
    public void clearPowerup()                     { this.activePowerup = null; }

    /**
     * Decrements remaining uses on the powerup. If it hits 0, the
     * powerup is removed.
     *
     * @return true if the powerup is still active, false if exhausted
     */
    public boolean consumePowerupUse() {
        if (activePowerup == null) return false;
        activePowerup.decrementUses();
        if (activePowerup.getRemainingUses() <= 0) {
            activePowerup = null;
            return false;
        }
        return true;
    }

    // ---- Timed buffs (picked up, not held) -------------------------

    private long shieldUntilMs;
    private long rapidFireUntilMs;

    public void giveShield(long ms)       { shieldUntilMs = System.currentTimeMillis() + ms; }
    public void giveRapidFire(long ms)    { rapidFireUntilMs = System.currentTimeMillis() + ms; }

    public boolean hasShield()       { return System.currentTimeMillis() < shieldUntilMs; }
    public boolean hasRapidFire()    { return System.currentTimeMillis() < rapidFireUntilMs; }

    /** The shield absorbs exactly one hit, then it is gone. */
    public void breakShield() { shieldUntilMs = 0; }

    /** All timed buffs end (on death). */
    public void clearBuffs() { shieldUntilMs = 0; rapidFireUntilMs = 0; heat.cold(); }

    /** The hall gives everybody twice the speed of fire for a while. */
    private boolean overdrive;
    public void setOverdrive(boolean on) { overdrive = on; }

    private Heat heat = new Heat(0.13);
    public Heat heat() { return heat; }
    /** What the gun looked like the last time it was drawn. */
    public int shownHeat;

    // ---- Cooldown --------------------------------------------------

    /** Rapid fire halves every cooldown. */
    private long scaled(long cooldownMs) { return hasRapidFire() || overdrive ? cooldownMs / 2 : cooldownMs; }

    public boolean canShoot(long cooldownMs) {
        return System.currentTimeMillis() - lastShotMs >= scaled(cooldownMs);
    }

    public void markShot() { this.lastShotMs = System.currentTimeMillis(); }

    public long msUntilNextShot(long cooldownMs) {
        long elapsed = System.currentTimeMillis() - lastShotMs;
        return Math.max(0, scaled(cooldownMs) - elapsed);
    }

    // ---- Getters ---------------------------------------------------

    public UUID   getUuid()           { return uuid; }
    public String getName()           { return name; }
    public int    getKills()          { return kills; }
    public int    getDeaths()         { return deaths; }
    public int    getCurrentStreak()  { return currentStreak; }
    public int    getBestStreak()     { return bestStreak; }
    public int    getPlacement()      { return placement; }
    public void   setPlacement(int p) { this.placement = p; }

    public double getKD() {
        return deaths == 0 ? kills : (double) kills / deaths;
    }
}
