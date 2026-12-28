package net.minecraft.world.entity;

/** Compile-time shell; signatures as in Paper 26.3. */
public abstract class Entity {
    public boolean canCollideWith(Entity other) { throw new AbstractMethodError(); }
    public boolean canBeCollidedWith(Entity other) { throw new AbstractMethodError(); }
    public boolean isCollidable(boolean ignoreClimbing) { throw new AbstractMethodError(); }
    public void push(Entity other) { throw new AbstractMethodError(); }
    public void snapTo(double x, double y, double z, float yRot, float xRot) { throw new AbstractMethodError(); }
    public org.bukkit.craftbukkit.entity.CraftEntity getBukkitEntity() { throw new AbstractMethodError(); }
}
