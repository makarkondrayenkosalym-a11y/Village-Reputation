package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the aggregate village stock counter and the physical contents of marked
 * chests in one accounting model. Stock is the total; snapshots identify the
 * physical portion so a spending operation never consumes it twice.
 */
public final class VillageStockManager {
    private static final int NEARBY_SYNC_RADIUS = 12;

    private record SlotRemoval(BlockPos chestPos, Container container, int slot,
                               ItemStack originalStack, int amount) {}

    /** Registers a new shared chest and credits its current contents exactly once. */
    public static boolean registerChest(ServerLevel level, VillageSavedData data,
                                        VillageSavedData.Village village, BlockPos pos) {
        if (level == null || data == null || village == null || pos == null
                || !level.hasChunkAt(pos)
                || !(level.getBlockState(pos).getBlock() instanceof ChestBlock)
                || !(level.getBlockEntity(pos) instanceof Container container)
                || !village.addStorageChest(pos)) return false;

        Map<String, Integer> current = countItems(container);
        Map<String, Integer> accounted = new HashMap<>();
        for (Map.Entry<String, Integer> entry : current.entrySet()) {
            int before = village.stock(entry.getKey());
            village.addStock(entry.getKey(), entry.getValue());
            int accepted = Math.max(0, village.stock(entry.getKey()) - before);
            if (accepted > 0) accounted.put(entry.getKey(), accepted);
        }
        village.setStorageChestInventory(pos, current);
        village.setStorageChestAccountedInventory(pos, accounted);
        data.markChanged();
        return true;
    }

    /** Records a worker deposit whose value was already credited to aggregate stock. */
    public static void recordManagedChestChange(VillageSavedData data,
                                                VillageSavedData.Village village,
                                                BlockPos pos, Container container) {
        if (data == null || village == null || pos == null || container == null
                || !village.storageChests().contains(pos)) return;
        Map<String, Integer> before = village.storageChestInventory(pos);
        Map<String, Integer> after = countItems(container);
        Set<String> itemIds = new LinkedHashSet<>(before.keySet());
        itemIds.addAll(after.keySet());
        for (String itemId : itemIds) {
            int delta = after.getOrDefault(itemId, 0) - before.getOrDefault(itemId, 0);
            if (delta > 0) village.adjustStorageChestAccountedInventory(pos, itemId, delta);
            else if (delta < 0) village.adjustStorageChestAccountedInventory(pos, itemId, delta);
        }
        village.setStorageChestInventory(pos, after);
        data.markChanged();
    }

    /** Returns the registered chest positions near a player/container location. */
    public static Set<BlockPos> nearbyStoragePositions(VillageSavedData.Village village,
                                                         BlockPos center, int radius) {
        Set<BlockPos> positions = new LinkedHashSet<>();
        if (village == null || center == null || radius < 0) return positions;
        long radiusSquared = (long) radius * radius;
        for (BlockPos pos : village.storageChests()) {
            if (pos.distSqr(center) <= radiusSquared) positions.add(pos.immutable());
        }
        return positions;
    }

    /** Synchronizes one registered chest without force-loading its chunk. */
    public static boolean syncChest(ServerLevel level, VillageSavedData data,
                                    VillageSavedData.Village village, BlockPos pos) {
        if (level == null || data == null || village == null || pos == null) return false;
        return syncOne(level, data, village, pos);
    }

    /** Synchronizes marked chests near an opened/closed container. */
    public static Set<BlockPos> syncNearbyChests(ServerLevel level, VillageSavedData data,
                                                  VillageSavedData.Village village, BlockPos center) {
        Set<BlockPos> changed = new LinkedHashSet<>();
        if (level == null || data == null || village == null || center == null) return changed;
        long radiusSquared = (long) NEARBY_SYNC_RADIUS * NEARBY_SYNC_RADIUS;
        for (BlockPos pos : village.storageChests()) {
            if (pos.distSqr(center) > radiusSquared || !level.hasChunkAt(pos)) continue;
            if (syncOne(level, data, village, pos)) changed.add(pos);
        }
        return changed;
    }

    /**
     * Reconciles every loaded chest. If a legacy marked chest has not yet been
     * inspected, spending waits until that chest's chunk is loaded and a baseline
     * can be recorded. No chunks are force-loaded.
     */
    private static boolean syncAllLoadedChests(ServerLevel level, VillageSavedData data,
                                               VillageSavedData.Village village) {
        for (BlockPos pos : village.storageChests()) {
            if (!level.hasChunkAt(pos)) continue;
            syncOne(level, data, village, pos);
        }
        return village.storageChestLedgerReady();
    }

    private static boolean syncOne(ServerLevel level, VillageSavedData data,
                                   VillageSavedData.Village village, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)
                || !(level.getBlockEntity(pos) instanceof Container container)) {
            village.removeStorageChest(pos);
            data.markChanged();
            return true;
        }

        Map<String, Integer> current = countItems(container);
        Map<String, Integer> previous = village.storageChestInventory(pos);
        Map<String, Integer> previousAccounted = village.storageChestAccountedInventory(pos);
        boolean migration = !village.hasStorageChestInventory(pos)
                || !village.hasStorageChestAccountedInventory(pos);
        if (migration) {
            // Legacy chest snapshots did not distinguish physical from aggregate stock.
            // Allocate only the remaining aggregate amount to each loaded chest, once.
            Map<String, Integer> accounted = new HashMap<>();
            for (Map.Entry<String, Integer> entry : current.entrySet()) {
                int remainingAggregate = Math.max(0,
                        village.stock(entry.getKey()) - village.trackedStorageStock(entry.getKey()));
                int counted = Math.min(entry.getValue(), remainingAggregate);
                if (counted > 0) accounted.put(entry.getKey(), counted);
            }
            village.setStorageChestInventory(pos, current);
            village.setStorageChestAccountedInventory(pos, accounted);
            data.markChanged();
            return true;
        }

        Set<String> itemIds = new LinkedHashSet<>(previous.keySet());
        itemIds.addAll(current.keySet());
        boolean changed = false;
        Map<String, Integer> accounted = new HashMap<>(previousAccounted);
        for (String itemId : itemIds) {
            int before = previous.getOrDefault(itemId, 0);
            int after = current.getOrDefault(itemId, 0);
            int delta = after - before;
            if (delta > 0) {
                int accepted = VillageEconomyPolicy.acceptedStorageDeposit(village.stock(itemId), delta);
                if (accepted > 0) {
                    village.addStock(itemId, accepted);
                    accounted.merge(itemId, accepted, Integer::sum);
                }
                changed = true;
            } else if (delta < 0) {
                int countedLoss = VillageEconomyPolicy.accountedStorageLoss(
                        accounted.getOrDefault(itemId, 0), -delta);
                if (countedLoss > 0) {
                    village.removeStock(itemId, countedLoss);
                    int remaining = accounted.getOrDefault(itemId, 0) - countedLoss;
                    if (remaining <= 0) accounted.remove(itemId);
                    else accounted.put(itemId, remaining);
                }
                changed = true;
            }
        }
        if (changed || !previous.equals(current)) {
            village.setStorageChestInventory(pos, current);
            village.setStorageChestAccountedInventory(pos, accounted);
            data.markChanged();
            return true;
        }
        return false;
    }

    /**
     * Atomically spends the requested aggregate stock. Virtual stock is used
     * first; any remainder is removed from loaded, closed marked chests.
     */
    public static boolean consume(ServerLevel level, VillageSavedData data,
                                  VillageSavedData.Village village, String itemId, int amount) {
        if (level == null || data == null || village == null || itemId == null
                || itemId.isBlank() || amount <= 0) return false;
        if (!syncAllLoadedChests(level, data, village)) return false;

        int total = village.stock(itemId);
        int trackedPhysical = village.trackedStorageStock(itemId);
        int requiredPhysical = VillageEconomyPolicy.storageWithdrawalRequired(
                total, trackedPhysical, amount);
        if (requiredPhysical < 0) return false;

        List<SlotRemoval> plan = new ArrayList<>();
        int remaining = requiredPhysical;
        if (remaining > 0) {
            for (BlockPos pos : village.storageChests()) {
                if (remaining <= 0) break;
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof ChestBlock)
                        || !state.hasProperty(BlockStateProperties.OPEN) || state.getValue(BlockStateProperties.OPEN)
                        || !(level.getBlockEntity(pos) instanceof Container container)) continue;

                int recordedForChest = village.storageChestAccountedInventory(pos).getOrDefault(itemId, 0);
                if (recordedForChest <= 0) continue;
                for (int slot = 0; slot < container.getContainerSize() && remaining > 0
                        && recordedForChest > 0; slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (stack.isEmpty()) continue;
                    var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (key == null || !key.toString().equals(itemId)) continue;
                    int take = Math.min(remaining, Math.min(recordedForChest, stack.getCount()));
                    if (take <= 0) continue;
                    plan.add(new SlotRemoval(pos, container, slot, stack.copy(), take));
                    remaining -= take;
                    recordedForChest -= take;
                }
            }
        }
        if (remaining > 0) return false;

        Set<BlockPos> changedChests = new LinkedHashSet<>();
        List<SlotRemoval> applied = new ArrayList<>();
        for (SlotRemoval removal : plan) {
            ItemStack current = removal.container().getItem(removal.slot());
            if (current.isEmpty() || current.getCount() < removal.amount()) {
                for (SlotRemoval rollback : applied) {
                    rollback.container().setItem(rollback.slot(), rollback.originalStack().copy());
                    rollback.container().setChanged();
                }
                return false;
            }
            current.shrink(removal.amount());
            removal.container().setChanged();
            changedChests.add(removal.chestPos());
            applied.add(removal);
        }

        if (!village.consumeStock(itemId, amount)) {
            for (SlotRemoval removal : plan) {
                removal.container().setItem(removal.slot(), removal.originalStack().copy());
                removal.container().setChanged();
            }
            return false;
        }
        for (BlockPos pos : changedChests) {
            village.adjustStorageChestAccountedInventory(pos, itemId,
                    -plan.stream().filter(removal -> removal.chestPos().equals(pos))
                            .mapToInt(SlotRemoval::amount).sum());
            if (level.getBlockEntity(pos) instanceof Container container) {
                village.setStorageChestInventory(pos, countItems(container));
            }
        }
        data.markChanged();
        return true;
    }

    public static Map<String, Integer> countItems(Container container) {
        Map<String, Integer> counts = new HashMap<>();
        if (container == null) return counts;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null) continue;
            counts.merge(id.toString(), stack.getCount(), Integer::sum);
        }
        return counts;
    }

    private VillageStockManager() {}
}
