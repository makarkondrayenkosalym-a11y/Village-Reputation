package com.villagereputation.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/**
 * A guard deliberately uses PathfinderMob rather than Villager.
 * Villager brain behaviours include panic and flee reactions; guard movement
 * is controlled explicitly by VillageSystems instead.
 */
public final class GuardEntity extends PathfinderMob {
    public GuardEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }
}
