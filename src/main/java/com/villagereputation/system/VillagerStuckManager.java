package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/**
 * Returns only villagers whose active navigation path has made no progress for
 * a long time. Standing, sleeping, talking, panicking or fighting is not enough.
 */
public final class VillagerStuckManager {
    private static final String LAST_X = "vr_stuck_last_x";
    private static final String LAST_Y = "vr_stuck_last_y";
    private static final String LAST_Z = "vr_stuck_last_z";
    private static final String LAST_PATH_INDEX = "vr_stuck_last_path_index";
    private static final String STALLED_SINCE = "vr_stuck_since";
    private static final String COOLDOWN_UNTIL = "vr_stuck_cooldown_until";

    public static boolean tick(ServerLevel level, VillageSavedData data,
                               VillageSavedData.Village village, Villager villager) {
        if (level == null || data == null || village == null || villager == null
                || !villager.isAlive() || villager.tickCount % VillagerStuckPolicy.SAMPLE_INTERVAL_TICKS != 0) {
            return false;
        }
        // Do not teleport a resident while the murder-memory behaviour is
        // deliberately steering them away from the player who killed a neighbour.
        if (villager.getPersistentData().getLong("vr_murder_fear_until") > level.getGameTime()) {
            clearObservation(villager.getPersistentData());
            return false;
        }

        var brain = villager.getBrain();
        Path path = villager.getNavigation().getPath();
        boolean activePath = villager.getNavigation().isInProgress()
                && path != null && !path.isDone();
        boolean eligible = VillagerStuckPolicy.shouldTrack(activePath,
                VillagerConversation.isLocked(villager), villager.isSleeping(),
                brain.hasMemoryValue(MemoryModuleType.IS_PANICKING),
                brain.hasMemoryValue(MemoryModuleType.HURT_BY)
                        || brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET),
                villager.isPassenger(),
                brain.hasMemoryValue(MemoryModuleType.INTERACTION_TARGET),
                villager.isInWater());
        var tag = villager.getPersistentData();
        long now = level.getGameTime();
        if (!eligible) {
            clearObservation(tag);
            return false;
        }
        if (now < tag.getLong(COOLDOWN_UNTIL)) {
            clearObservation(tag);
            return false;
        }

        BlockPos target = path.getTarget();
        if (target == null || villager.distanceToSqr(target.getX() + 0.5D,
                target.getY() + 0.5D, target.getZ() + 0.5D) <= 4.0D) {
            clearObservation(tag);
            return false;
        }

        int nextNode = path.getNextNodeIndex();
        boolean firstSample = !tag.contains(STALLED_SINCE);
        boolean moved = !firstSample && VillagerStuckPolicy.hasMoved(
                tag.getDouble(LAST_X), tag.getDouble(LAST_Y), tag.getDouble(LAST_Z),
                villager.getX(), villager.getY(), villager.getZ());
        boolean pathAdvanced = !firstSample && tag.getInt(LAST_PATH_INDEX) != nextNode;
        if (firstSample || moved || pathAdvanced) {
            saveObservation(tag, villager, nextNode, now);
            return false;
        }

        if (!VillagerStuckPolicy.shouldTeleport(now, tag.getLong(STALLED_SINCE),
                tag.getLong(COOLDOWN_UNTIL), true)) return false;

        BlockPos safe = findSafeVillagePosition(level, village.center(), villager);
        if (safe == null) {
            // Do not loop every second if the center is currently obstructed.
            saveObservation(tag, villager, nextNode, now);
            return false;
        }

        villager.getNavigation().stop();
        VillagerJobsManager.onEmergencyTeleport(villager);
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
        villager.teleportTo(safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D);
        tag.putLong(COOLDOWN_UNTIL, now + VillagerStuckPolicy.TELEPORT_COOLDOWN_TICKS);
        clearObservation(tag);

        data.addNews(village, "Житель " + villager.getName().getString()
                + " застрял и был возвращён в безопасное место деревни");
        level.sendParticles(ParticleTypes.CLOUD,
                villager.getX(), villager.getY() + 0.4D, villager.getZ(),
                8, 0.25D, 0.2D, 0.25D, 0.02D);
        data.markChanged();
        return true;
    }

    private static BlockPos findSafeVillagePosition(ServerLevel level, BlockPos center,
                                                     Villager villager) {
        for (int radius = 0; radius <= 6; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    BlockPos column = center.offset(dx, 0, dz);
                    if (!level.hasChunkAt(column)) continue;
                    BlockPos feet = level.getHeightmapPos(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                    BlockPos floor = feet.below();
                    BlockPos head = feet.above();
                    if (!level.hasChunkAt(feet) || !level.hasChunkAt(floor)
                            || !level.hasChunkAt(head)) continue;
                    BlockState feetState = level.getBlockState(feet);
                    BlockState headState = level.getBlockState(head);
                    if (!level.getFluidState(feet).isEmpty()
                            || !level.getFluidState(head).isEmpty()
                            || !feetState.getCollisionShape(level, feet).isEmpty()
                            || !headState.getCollisionShape(level, head).isEmpty()
                            || isHazardous(feetState) || isHazardous(headState)) continue;
                    BlockState floorState = level.getBlockState(floor);
                    if (!floorState.isFaceSturdy(level, floor, Direction.UP)
                            || isHazardous(floorState)
                            || !level.getFluidState(floor).isEmpty()) continue;
                    AABB occupied = new AABB(feet.getX(), feet.getY(), feet.getZ(),
                            feet.getX() + 1.0D, feet.getY() + 2.0D, feet.getZ() + 1.0D);
                    if (!level.getEntitiesOfClass(LivingEntity.class, occupied,
                            entity -> entity != villager && entity.isAlive()).isEmpty()) continue;
                    return feet.immutable();
                }
            }
        }
        return null;
    }

    private static boolean isHazardous(BlockState state) {
        return state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.POWDER_SNOW);
    }

    private static void saveObservation(net.minecraft.nbt.CompoundTag tag, Villager villager,
                                        int pathIndex, long now) {
        tag.putDouble(LAST_X, villager.getX());
        tag.putDouble(LAST_Y, villager.getY());
        tag.putDouble(LAST_Z, villager.getZ());
        tag.putInt(LAST_PATH_INDEX, pathIndex);
        tag.putLong(STALLED_SINCE, now);
    }

    private static void clearObservation(net.minecraft.nbt.CompoundTag tag) {
        tag.remove(LAST_X);
        tag.remove(LAST_Y);
        tag.remove(LAST_Z);
        tag.remove(LAST_PATH_INDEX);
        tag.remove(STALLED_SINCE);
    }

    private VillagerStuckManager() {}
}
