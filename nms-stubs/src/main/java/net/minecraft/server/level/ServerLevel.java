package net.minecraft.server.level;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.bukkit.event.entity.CreatureSpawnEvent;

/** Compile-time shell. */
public class ServerLevel extends Level {
    public boolean addFreshEntity(Entity entity, CreatureSpawnEvent.SpawnReason reason) { throw new AbstractMethodError(); }
}
