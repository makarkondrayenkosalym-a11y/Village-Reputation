package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;

/**
 * Handles queued repairs independently from the event coordinator.
 * All searches are chunk-safe and all material sources are scoped to one village.
 */
public final class VillageRepairManager {
    public static void process(ServerLevel level, VillageSavedData data) {
        if (level == null || data == null || !data.restorationEnabled()) return;
        for (VillageSavedData.Village village : data.villages()) {
            if (!village.dimension().equals(level.dimension().location().toString())
                    || village.repairs().isEmpty()
                    || VillagerJobsManager.hasActiveBuilder(level, village)) continue;
            // Do not let an unloaded first entry block repairs in other loaded chunks.
            VillageSavedData.RepairEntry entry = VillageRepairPolicy.firstLoaded(
                    village.repairs(), candidate -> candidate != null && level.hasChunkAt(candidate.pos));
            if (entry == null) continue;
            if (!level.getBlockState(entry.pos).isAir()) {
                village.removeRepair(entry);
                data.markChanged();
                continue;
            }

            ResourceLocation id = ResourceLocation.tryParse(entry.blockId);
            if (id == null) {
                village.removeRepair(entry);
                data.markChanged();
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.get(id);
            if (block == Blocks.AIR || !isRestorable(block)) {
                village.removeRepair(entry);
                data.markChanged();
                continue;
            }
            BlockState restoredState = block.defaultBlockState();
            if (!restoredState.canSurvive(level, entry.pos)) {
                // A fence/torch without support would immediately pop back off.
                // Discard the impossible repair rather than spending materials.
                village.removeRepair(entry);
                data.markChanged();
                continue;
            }

            boolean paidFromStock = village.consumeStock(entry.blockId, 1);
            if (!paidFromStock
                    && !withdrawFromNearbyContainer(level, data, village, entry.pos, entry.blockId)) continue;
            if (!level.setBlock(entry.pos, restoredState, Block.UPDATE_ALL)) {
                // Preserve the material as shared stock if world placement was cancelled.
                village.addStock(entry.blockId, 1);
                data.markChanged();
                continue;
            }
            village.removeRepair(entry);
            data.markChanged();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, entry.pos.getX() + 0.5D,
                    entry.pos.getY() + 0.7D, entry.pos.getZ() + 0.5D,
                    3, 0.3D, 0.2D, 0.3D, 0.01D);
        }
    }

    /** A builder walks to the closest loaded repair and restores it using village stock or marked storage. */
    public static boolean processForBuilder(ServerLevel level, VillageSavedData data,
                                             VillageSavedData.Village village, Villager builder) {
        if (level == null || data == null || village == null || builder == null
                || !builder.isAlive() || !data.restorationEnabled() || village.repairs().isEmpty()) {
            if (builder != null) clearBuilderTarget(builder);
            return false;
        }
        VillageSavedData.RepairEntry entry = village.repairs().stream()
                .filter(candidate -> candidate != null && level.hasChunkAt(candidate.pos))
                .min(Comparator.comparingDouble(candidate ->
                        builder.distanceToSqr(candidate.pos.getX() + 0.5D,
                                candidate.pos.getY() + 0.5D, candidate.pos.getZ() + 0.5D)))
                .orElse(null);
        if (entry == null) {
            clearBuilderTarget(builder);
            return false;
        }
        if (!level.getBlockState(entry.pos).isAir()) {
            village.removeRepair(entry);
            data.markChanged();
            clearBuilderTarget(builder);
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(entry.blockId);
        if (id == null) {
            village.removeRepair(entry);
            data.markChanged();
            clearBuilderTarget(builder);
            return false;
        }
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == Blocks.AIR || !isRestorable(block)) {
            village.removeRepair(entry);
            data.markChanged();
            clearBuilderTarget(builder);
            return false;
        }
        BlockState restoredState = block.defaultBlockState();
        if (!restoredState.canSurvive(level, entry.pos)) {
            village.removeRepair(entry);
            data.markChanged();
            clearBuilderTarget(builder);
            return false;
        }
        if (village.stock(entry.blockId) <= 0
                && !hasItemInMarkedStorage(level, village, entry.blockId)) {
            clearBuilderTarget(builder);
            return false;
        }

        builder.getPersistentData().putBoolean("vr_job_repair_active", true);
        builder.getPersistentData().putLong("vr_job_repair_target", entry.pos.asLong());
        double distance = builder.distanceToSqr(entry.pos.getX() + 0.5D,
                entry.pos.getY() + 0.5D, entry.pos.getZ() + 0.5D);
        if (distance > 16.0D) {
            if (builder.getNavigation().isDone()) {
                var path = builder.getNavigation().createPath(entry.pos, 0);
                if (path != null && path.canReach()) {
                    builder.getNavigation().moveTo(path, 0.82D);
                } else {
                    clearBuilderTarget(builder);
                    return false;
                }
            }
            return true;
        }

        boolean withdrawnFromChest = withdrawFromMarkedStorage(level, village, entry.blockId);
        if (withdrawnFromChest) {
            // Physical chest contents and the village's mirrored stock counter stay in sync.
            village.consumeStock(entry.blockId, 1);
        } else if (!village.consumeStock(entry.blockId, 1)) {
            clearBuilderTarget(builder);
            return false;
        }
        if (!level.setBlock(entry.pos, restoredState, Block.UPDATE_ALL)) {
            // If a placement hook rejects the block after the item was withdrawn,
            // move that item into the shared stock instead of losing it.
            village.addStock(entry.blockId, 1);
            data.markChanged();
            clearBuilderTarget(builder);
            return false;
        }
        village.removeRepair(entry);
        data.markChanged();
        clearBuilderTarget(builder);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, entry.pos.getX() + 0.5D,
                entry.pos.getY() + 0.7D, entry.pos.getZ() + 0.5D,
                3, 0.3D, 0.2D, 0.3D, 0.01D);
        return true;
    }

    private static boolean hasItemInMarkedStorage(ServerLevel level,
                                                   VillageSavedData.Village village, String itemId) {
        ResourceLocation resource = ResourceLocation.tryParse(itemId);
        if (resource == null) return false;
        Item requested = BuiltInRegistries.ITEM.get(resource);
        if (requested == Items.AIR) return false;
        for (BlockPos chestPos : village.storageChests()) {
            if (!level.hasChunkAt(chestPos)
                    || !(level.getBlockState(chestPos).getBlock() instanceof net.minecraft.world.level.block.ChestBlock)
                    || !(level.getBlockEntity(chestPos) instanceof Container container)) continue;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty() && stack.is(requested)) return true;
            }
        }
        return false;
    }

    private static boolean withdrawFromMarkedStorage(ServerLevel level,
                                                      VillageSavedData.Village village, String itemId) {
        ResourceLocation resource = ResourceLocation.tryParse(itemId);
        if (resource == null) return false;
        Item requested = BuiltInRegistries.ITEM.get(resource);
        if (requested == Items.AIR) return false;
        for (BlockPos chestPos : village.storageChests()) {
            if (!level.hasChunkAt(chestPos)
                    || !(level.getBlockState(chestPos).getBlock() instanceof net.minecraft.world.level.block.ChestBlock)
                    || !(level.getBlockEntity(chestPos) instanceof Container container)) continue;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty() && stack.is(requested)) {
                    stack.shrink(1);
                    container.setChanged();
                    return true;
                }
            }
        }
        return false;
    }

    private static void clearBuilderTarget(Villager builder) {
        builder.getPersistentData().remove("vr_job_repair_active");
        builder.getPersistentData().remove("vr_job_repair_target");
    }

    private static boolean withdrawFromNearbyContainer(ServerLevel level, VillageSavedData data,
                                                        VillageSavedData.Village village,
                                                        BlockPos repairPos, String itemId) {
        ResourceLocation resource = ResourceLocation.tryParse(itemId);
        if (resource == null) return false;
        Item requested = BuiltInRegistries.ITEM.get(resource);
        if (requested == Items.AIR || !nearVillageAnchor(level, repairPos, 12)) return false;

        for (int x = -8; x <= 8; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -8; z <= 8; z++) {
                    BlockPos chestPos = repairPos.offset(x, y, z);
                    if (!level.hasChunkAt(chestPos)
                            || !(level.getBlockEntity(chestPos) instanceof Container container)) continue;
                    if (data.findNearest(level.dimension(), chestPos, data.villageRadius()) != village
                            || !nearVillageAnchor(level, chestPos, 8)) continue;
                    for (int slot = 0; slot < container.getContainerSize(); slot++) {
                        ItemStack stack = container.getItem(slot);
                        if (!stack.isEmpty() && stack.is(requested)) {
                            stack.shrink(1);
                            container.setChanged();
                            return true;
                        }
                    }
                }
            }
        }

        // Villagers may carry spare materials or supplies in their own vanilla inventories.
        for (Villager resident : level.getEntitiesOfClass(Villager.class,
                new AABB(repairPos).inflate(12.0D), villager -> !villager.isBaby()
                        && village.containsResident(villager.getUUID()))) {
            net.minecraft.world.SimpleContainer inventory = resident.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!stack.isEmpty() && stack.is(requested)) {
                    stack.shrink(1);
                    inventory.setChanged();
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean nearVillageAnchor(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().getInRange(holder -> holder.is(PoiTypeTags.VILLAGE),
                pos, radius, PoiManager.Occupancy.ANY).findAny().isPresent();
    }

    public static boolean isRestorable(Block block) {
        return block.defaultBlockState().is(BlockTags.PLANKS) || block instanceof FenceBlock
                || block == Blocks.COBBLESTONE || block == Blocks.GLASS || block == Blocks.GLASS_PANE
                || block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE || block == Blocks.COMPOSTER
                || block == Blocks.BARREL || block == Blocks.TORCH || block == Blocks.OAK_FENCE
                || block == Blocks.STONE_BRICKS || block == Blocks.BRICKS
                || block == Blocks.GRINDSTONE || block == Blocks.CAULDRON;
    }

    private VillageRepairManager() {}
}
