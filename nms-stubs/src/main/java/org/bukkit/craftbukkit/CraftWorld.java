package org.bukkit.craftbukkit;

/** Compile-time shell; the real one also implements org.bukkit.World. */
public abstract class CraftWorld {
    public net.minecraft.server.level.ServerLevel getHandle() { throw new AbstractMethodError(); }
}
