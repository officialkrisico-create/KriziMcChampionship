package nl.kmc.adventure.managers;

import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.models.Checkpoint;
import nl.kmc.adventure.models.OutOfBoundsBox;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Manages checkpoints for the Adventure Escape arena.
 *
 * <p>Checkpoints persist to {@code config.yml} under {@code arena.checkpoints.<name>}:
 * <pre>
 *   arena:
 *     checkpoints:
 *       cp1:
 *         respawn: &lt;Location&gt;
 *         trigger:
 *           pos1: &lt;Location&gt;
 *           pos2: &lt;Location&gt;
 *         oob:
 *           water1:
 *             pos1: &lt;Location&gt;
 *             pos2: &lt;Location&gt;
 * </pre>
 *
 * <p>The manager also tracks per-player "last reached checkpoint" while a
 * race is active, and exposes {@link #getRespawnFor(UUID)} which returns
 * either the player's last CP respawn or the default spawn grid origin.
 */
public class CheckpointManager {

    private final AdventureEscapePlugin plugin;
    private final Map<String, Checkpoint> checkpoints = new LinkedHashMap<>();

    /** Per-player last reached checkpoint name (null = none yet, use spawn). */
    private final Map<UUID, String> lastCheckpoint = new HashMap<>();

    /** When each racer last reached a named checkpoint / a numbered race checkpoint (to know which one is the latest). */
    private final Map<UUID, Long> namedAt = new HashMap<>();
    private final Map<UUID, Long> raceAt = new HashMap<>();

    public CheckpointManager(AdventureEscapePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    // ----------------------------------------------------------------
    // Persistence
    // ----------------------------------------------------------------

    public void load() {
        checkpoints.clear();

        ConfigurationSection root = plugin.getConfig().getConfigurationSection("arena.checkpoints");
        if (root == null) return;

        for (String cpName : root.getKeys(false)) {
            ConfigurationSection cpSec = root.getConfigurationSection(cpName);
            if (cpSec == null) continue;

            Location respawn = cpSec.getLocation("respawn");
            if (respawn == null) {
                plugin.getLogger().warning("Checkpoint '" + cpName + "' has no respawn — skipping.");
                continue;
            }

            Checkpoint cp = new Checkpoint(cpName, respawn);

            // Optional trigger region
            Location tp1 = cpSec.getLocation("trigger.pos1");
            Location tp2 = cpSec.getLocation("trigger.pos2");
            if (tp1 != null && tp2 != null) cp.setTrigger(tp1, tp2);

            // OOB boxes
            ConfigurationSection oobSec = cpSec.getConfigurationSection("oob");
            if (oobSec != null) {
                for (String oobName : oobSec.getKeys(false)) {
                    Location p1 = oobSec.getLocation(oobName + ".pos1");
                    Location p2 = oobSec.getLocation(oobName + ".pos2");
                    if (p1 != null && p2 != null) {
                        cp.addOobBox(new OutOfBoundsBox(oobName, p1, p2));
                    }
                }
            }

            checkpoints.put(cpName.toLowerCase(), cp);
        }

        plugin.getLogger().info("Loaded " + checkpoints.size() + " checkpoint(s).");
    }

    public void save() {
        var cfg = plugin.getConfig();
        cfg.set("arena.checkpoints", null);  // wipe and rewrite

        for (Checkpoint cp : checkpoints.values()) {
            String base = "arena.checkpoints." + cp.getName();
            cfg.set(base + ".respawn", cp.getRespawn());
            if (cp.hasTrigger()) {
                cfg.set(base + ".trigger.pos1", cp.getTriggerPos1());
                cfg.set(base + ".trigger.pos2", cp.getTriggerPos2());
            }
            for (OutOfBoundsBox box : cp.getOobBoxes()) {
                String boxBase = base + ".oob." + box.getName();
                cfg.set(boxBase + ".pos1", box.getPos1());
                cfg.set(boxBase + ".pos2", box.getPos2());
            }
        }
        plugin.saveConfig();
    }

    // ----------------------------------------------------------------
    // Checkpoint mutation
    // ----------------------------------------------------------------

    /**
     * Creates or updates a checkpoint with the given respawn location.
     * @return the (new or existing) Checkpoint
     */
    public Checkpoint setOrCreate(String name, Location respawn) {
        String key = name.toLowerCase();
        Checkpoint existing = checkpoints.get(key);
        if (existing != null) {
            // Replace respawn — keep OOB boxes and trigger
            Checkpoint replacement = new Checkpoint(name, respawn);
            if (existing.hasTrigger()) {
                replacement.setTrigger(existing.getTriggerPos1(), existing.getTriggerPos2());
            }
            for (OutOfBoundsBox box : existing.getOobBoxes()) {
                replacement.addOobBox(box);
            }
            checkpoints.put(key, replacement);
            save();
            return replacement;
        }
        Checkpoint cp = new Checkpoint(name, respawn);
        checkpoints.put(key, cp);
        save();
        return cp;
    }

    public boolean remove(String name) {
        boolean removed = checkpoints.remove(name.toLowerCase()) != null;
        if (removed) save();
        return removed;
    }

    public Checkpoint get(String name) {
        return checkpoints.get(name.toLowerCase());
    }

    public Collection<Checkpoint> getAll() {
        return Collections.unmodifiableCollection(checkpoints.values());
    }

    public boolean addOob(String cpName, String boxName, Location p1, Location p2) {
        Checkpoint cp = get(cpName);
        if (cp == null) return false;
        cp.removeOobBox(boxName);  // overwrite if exists
        cp.addOobBox(new OutOfBoundsBox(boxName, p1, p2));
        save();
        return true;
    }

    public boolean removeOob(String cpName, String boxName) {
        Checkpoint cp = get(cpName);
        if (cp == null) return false;
        boolean removed = cp.removeOobBox(boxName);
        if (removed) save();
        return removed;
    }

    // ----------------------------------------------------------------
    // Per-racer state
    // ----------------------------------------------------------------

    /** Called every tick by RaceManager — checks if any player has entered a CP trigger region. */
    public void tickCheckpointDetection(Set<UUID> activeRacers) {
        for (UUID uuid : activeRacers) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) continue;
            // Spectators (and finished racers, who spectate) flying over a checkpoint don't "reach" it.
            if (nl.kmc.core.Ghosts.isOut(p) || plugin.getRaceManager().hasFinished(uuid)) continue;

            Location loc = p.getLocation();
            for (Checkpoint cp : checkpoints.values()) {
                if (!cp.hasTrigger()) continue;
                if (containsBox(loc, cp.getTriggerPos1(), cp.getTriggerPos2())) {
                    String prev = lastCheckpoint.get(uuid);
                    if (prev == null || !prev.equalsIgnoreCase(cp.getName())) {
                        lastCheckpoint.put(uuid, cp.getName());
                        namedAt.put(uuid, System.currentTimeMillis());
                        plugin.getEffectBlockManager().clearTemporary(p);
                        p.sendMessage(plugin.getKmcCore().getLanguageManager().tr(p, "ae.cp-named", cp.getName()));
                        p.playSound(p.getLocation(),
                                org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
                    }
                }
            }
        }
    }

    private boolean containsBox(Location loc, Location p1, Location p2) {
        if (p1 == null || p2 == null || loc.getWorld() == null) return false;
        if (!loc.getWorld().equals(p1.getWorld())) return false;
        double minX = Math.min(p1.getX(), p2.getX());
        double maxX = Math.max(p1.getX(), p2.getX()) + 1;
        double minY = Math.min(p1.getY(), p2.getY());
        double maxY = Math.max(p1.getY(), p2.getY()) + 1;
        double minZ = Math.min(p1.getZ(), p2.getZ());
        double maxZ = Math.max(p1.getZ(), p2.getZ()) + 1;
        return loc.getX() >= minX && loc.getX() <= maxX
            && loc.getY() >= minY && loc.getY() <= maxY
            && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    /**
     * Returns the respawn point for this player.
     * <p>If they've reached a CP, returns that CP's respawn.
     * <p>Otherwise returns null — caller should fall back to the spawn grid.
     */
    public Location getRespawnFor(UUID uuid) {
        String cpName = lastCheckpoint.get(uuid);
        if (cpName == null) return null;
        Checkpoint cp = get(cpName);
        return cp != null ? cp.getRespawn() : null;
    }

    /** The player has just passed numbered race checkpoint (see LineCrossListener). */
    public void markRaceCheckpoint(Player p) {
        raceAt.put(p.getUniqueId(), System.currentTimeMillis());
        plugin.getEffectBlockManager().clearTemporary(p);
    }

    /** Where a racer goes back to: the checkpoint it reached last, named ({@code name}) or numbered ({@code index}). */
    public record Target(Location loc, String name, int index) { }

    /**
     * The spot of the checkpoint this racer reached LAST — a named respawn checkpoint or a numbered race
     * checkpoint, whichever came later — or null when none has been reached yet.
     */
    public Target lastCheckpointTarget(Player p) {
        UUID id = p.getUniqueId();
        Location named = getRespawnFor(id);
        Location race = lastRaceCheckpointSpot(p);
        long tn = namedAt.getOrDefault(id, 0L), tr = raceAt.getOrDefault(id, 0L);
        if (named != null && (race == null || tn >= tr))
            return new Target(named.clone().add(0.5, 0.1, 0.5), lastCheckpoint.get(id), -1);
        if (race != null) {
            var rd = plugin.getRaceManager().getRacers().get(id);
            return new Target(race, null, rd != null ? rd.getLastCheckpointIndex() : -1);
        }
        return null;
    }

    /** A safe spot at the middle of the numbered checkpoint the racer passed last, or null. */
    private Location lastRaceCheckpointSpot(Player p) {
        var rd = plugin.getRaceManager().getRacers().get(p.getUniqueId());
        if (rd == null || rd.getLastCheckpointIndex() <= 0) return null;
        for (Checkpoint c : plugin.getArenaManager().getCheckpoints()) {
            if (c.getIndex() != rd.getLastCheckpointIndex()) continue;
            Location a = c.getPos1(), b = c.getPos2();
            if (a == null || b == null || a.getWorld() == null) return null;
            double x = (Math.min(a.getX(), b.getX()) + Math.max(a.getX(), b.getX()) + 1) / 2.0;
            double z = (Math.min(a.getZ(), b.getZ()) + Math.max(a.getZ(), b.getZ()) + 1) / 2.0;
            int minY = (int) Math.floor(Math.min(a.getY(), b.getY()));
            int maxY = (int) Math.floor(Math.max(a.getY(), b.getY()));
            var w = a.getWorld();
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            int y = minY;
            for (int cy = minY; cy <= maxY + 1; cy++) {                 // the first standing place with room for the body
                if (w.getBlockAt(bx, cy - 1, bz).getType().isSolid()
                        && !w.getBlockAt(bx, cy, bz).getType().isSolid()
                        && !w.getBlockAt(bx, cy + 1, bz).getType().isSolid()) { y = cy; break; }
            }
            return new Location(w, x, y + 0.1, z, yawToNext(x, z, c.getIndex() + 1, p.getLocation().getYaw()), 0f);
        }
        return null;
    }

    /** Look at the next checkpoint (or the finish) after coming back, not at wherever you were falling to. */
    private float yawToNext(double x, double z, int next, float otherwise) {
        Location a = plugin.getArenaManager().getFinishPos1(), b = plugin.getArenaManager().getFinishPos2();
        for (Checkpoint c : plugin.getArenaManager().getCheckpoints()) if (c.getIndex() == next) { a = c.getPos1(); b = c.getPos2(); }
        if (a == null || b == null) return otherwise;
        return (float) Math.toDegrees(Math.atan2(x - (a.getX() + b.getX() + 1) / 2, (a.getZ() + b.getZ() + 1) / 2 - z));
    }

    public String getLastCheckpointName(UUID uuid) {
        return lastCheckpoint.get(uuid);
    }

    /** Clears all per-racer state — call on race start/end. */
    public void resetAllRacerState() {
        lastCheckpoint.clear();
        namedAt.clear();
        raceAt.clear();
    }

    public void clearRacer(UUID uuid) {
        lastCheckpoint.remove(uuid);
        namedAt.remove(uuid);
        raceAt.remove(uuid);
    }
}
