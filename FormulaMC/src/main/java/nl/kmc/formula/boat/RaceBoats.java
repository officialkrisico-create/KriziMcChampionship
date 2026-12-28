package nl.kmc.formula.boat;

import org.bukkit.Location;
import org.bukkit.entity.Boat;
import org.bukkit.entity.EntityType;

import java.util.function.Consumer;
import java.util.logging.Logger;

/** Spawns race boats; on a server version {@link RaceBoat} does not fit, a normal boat with a clear error. */
public final class RaceBoats {

    private static boolean broken;

    private RaceBoats() { }

    public static Boat spawn(Location at, EntityType type, Consumer<Boat> setup, Logger log) {
        if (!broken) {
            try {
                return RaceBoat.spawn(at, type, setup);
            } catch (LinkageError | ClassCastException e) {
                broken = true;
                log.severe("[FormulaMC] The race boat does not work on this server version, so boats can block each other. "
                        + "FormulaMC needs an update for this version: " + e);
            }
        }
        return (Boat) at.getWorld().spawnEntity(at, type, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM,
                e -> setup.accept((Boat) e));
    }

    /** Whether boats can block each other because the server version does not fit. */
    public static boolean isBroken() { return broken; }
}
