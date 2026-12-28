package net.minecraft.world.entity.vehicle.boat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** Compile-time shell. */
public class Boat extends Entity {
    public Boat(EntityType<? extends Boat> type, Level level, Supplier<Item> dropItem) { }
}
