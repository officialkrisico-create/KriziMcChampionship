package nl.kmc.formula.boat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntityType;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.function.Consumer;

/**
 * A normal boat that ignores every other entity but still hits blocks (track, floor, walls).
 *
 * <p>In Minecraft a boat is a solid obstacle for other boats, on the server too: when two overlap, the server
 * refuses the move and throws the driver back. Neither scoreboard teams nor cancelled collision events change
 * that, only these methods do. The only class in KMC that uses server internals: it compiles against
 * {@code nms-stubs} and has to be checked again for every new Minecraft version.
 */
final class RaceBoat extends Boat {

    private RaceBoat(EntityType<? extends Boat> type, ServerLevel level) { super(type, level, () -> null); }

    @Override public boolean canCollideWith(Entity other)         { return false; }
    @Override public boolean canBeCollidedWith(Entity other)      { return false; }
    @Override public boolean isCollidable(boolean ignoreClimbing) { return false; }
    @Override public void push(Entity other)                      { }

    @SuppressWarnings("unchecked")
    static org.bukkit.entity.Boat spawn(Location at, org.bukkit.entity.EntityType type, Consumer<org.bukkit.entity.Boat> setup) {
        ServerLevel level = ((CraftWorld) (Object) at.getWorld()).getHandle();
        RaceBoat boat = new RaceBoat((EntityType<? extends Boat>) CraftEntityType.bukkitToMinecraft(type), level);
        boat.snapTo(at.getX(), at.getY(), at.getZ(), at.getYaw(), 0f);
        var bukkit = (org.bukkit.entity.Boat) (Object) boat.getBukkitEntity();
        setup.accept(bukkit);
        level.addFreshEntity(boat, CreatureSpawnEvent.SpawnReason.CUSTOM);
        return bukkit;
    }
}
