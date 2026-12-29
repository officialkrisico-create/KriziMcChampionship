package nl.kmc.adventure.listeners;

import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.managers.CheckpointManager;
import nl.kmc.adventure.managers.RaceManager;
import nl.kmc.adventure.models.Checkpoint;
import nl.kmc.adventure.models.OutOfBoundsBox;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Tick-based out-of-bounds detector.
 *
 * <p>While a race is ACTIVE, every 5 ticks we scan every racer's location
 * against every OOB box on every checkpoint. If a player is inside an OOB
 * box, they get teleported back to that checkpoint's respawn (or the
 * arena spawn if they've not reached any CP yet).
 *
 * <p>5-tick interval (0.25s) is fast enough that players don't sink very
 * far before being yanked back, and cheap enough at <100 players to be
 * negligible overhead.
 */
public class OutOfBoundsListener {

    private final AdventureEscapePlugin plugin;
    private BukkitTask task;

    public OutOfBoundsListener(AdventureEscapePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        RaceManager rm = plugin.getRaceManager();
        if (rm == null || rm.getState() != RaceManager.State.ACTIVE) return;

        CheckpointManager cm = plugin.getCheckpointManager();
        if (cm == null) return;

        racers:
        for (UUID uuid : rm.getActiveRacerUuids()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) continue;
            if (rm.hasFinished(uuid)) continue;  // don't yank finished players

            Location loc = p.getLocation();

            // Walk all checkpoints' OOB boxes
            for (Checkpoint cp : cm.getAll()) {
                for (OutOfBoundsBox box : cp.getOobBoxes()) {
                    if (box.contains(loc)) {
                        sendBack(p, cp, box.getName());
                        continue racers;                  // one box is enough for him, the others still get their turn
                    }
                }
            }
        }
    }

    private void sendBack(Player p, Checkpoint cp, String boxName) {
        // Back to the checkpoint reached last (named or numbered); only when none was reached: this box's own respawn
        var back = plugin.getCheckpointManager().lastCheckpointTarget(p);
        Location target = back != null ? back.loc() : cp.getRespawn().clone().add(0.5, 0.1, 0.5);
        var rd = plugin.getRaceManager().getRacers().get(p.getUniqueId());
        if (rd != null) rd.fell();
        plugin.getEffectBlockManager().clearTemporary(p);
        p.teleport(target);
        p.setVelocity(p.getVelocity().setX(0).setY(0).setZ(0));
        p.setFallDistance(0f);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.9f);
        p.sendMessage(plugin.getKmcCore().getLanguageManager().tr(p, "ae.oob", back == null ? plugin.getKmcCore().getLanguageManager().tr(p, "ae.label-start")
                : plugin.getKmcCore().getLanguageManager().tr(p, "ae.label-cp", back.name() != null ? back.name() : back.index())));
    }
}
