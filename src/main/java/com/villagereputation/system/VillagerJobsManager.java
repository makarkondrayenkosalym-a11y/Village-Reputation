package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.villagers.VillagerConversation;
import com.villagereputation.villagers.VillagerIdentity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-side jobs for unemployed adult residents. */
public final class VillagerJobsManager {
    private static final String ROLE_KEY = "vr_job_role";
    private static final String CARGO_KEY = "vr_job_cargo";
    private static final String TARGET_KEY = "vr_job_target";
    private static final String APPROACH_KEY = "vr_job_approach";
    private static final int CARGO_SLOTS = 9;
    private static final int MAX_TREE_LOGS = VillageJobPolicy.MAX_TREE_LOGS;
    // A few leaves are harvested for sapling/fruit drops; the rest decay naturally.
    private static final int MAX_TREE_LEAF_SAMPLES = 8;
    private static final int MINE_MIN_DEPTH = VillageJobPolicy.MINER_MIN_DEPTH;
    private static final int MINE_MAX_DEPTH = VillageJobPolicy.MINER_MAX_DEPTH;
    private static final int MINE_SITE_MAX_RADIUS = VillageJobPolicy.MINER_SITE_MAX_RADIUS;
    private static final int MINE_SEARCH_INTERVAL = 200;
    private static final String MINE_SITE_KEY = "vr_miner_site";
    private static final String MINE_ACTIVE_KEY = "vr_miner_active";
    private static final String MINE_ROUTE_KEY = "vr_miner_route";
    private static final String MINE_TARGET_KEY = "vr_miner_target";
    private static final String MINE_INDEX_KEY = "vr_miner_index";
    private static final String MINE_RETURNING_KEY = "vr_miner_returning";
    private static final String MINE_DIRECTION_KEY = "vr_miner_direction";
    private static final String MINE_EXHAUSTED_KEY = "vr_miner_exhausted";
    private static final String MINE_TRIP_BLOCKS_KEY = "vr_miner_trip_blocks";
    private static final String MINE_LAST_TORCH_INDEX_KEY = "vr_miner_last_torch_index";
    private static final String MINE_TORCH_RESERVE_KEY = "vr_miner_torch_reserve";
    private static final String MINE_NEXT_DIG_KEY = "vr_miner_next_dig";
    private static final String FORESTER_FELLING_KEY = "vr_forester_felling";
    private static final String FORESTER_LOGS_KEY = "vr_forester_tree_logs";
    private static final String FORESTER_LOG_INDEX_KEY = "vr_forester_tree_index";
    private static final String FORESTER_ROOT_KEY = "vr_forester_tree_root";
    private static final String FORESTER_SAPLING_KEY = "vr_forester_tree_sapling";
    private static final String FORESTER_NEXT_CHOP_KEY = "vr_forester_next_chop";
    private static final String FORESTER_PLANT_TARGET_KEY = "vr_forester_plant_target";
    private static final String FORESTER_PLANT_APPROACH_KEY = "vr_forester_plant_approach";
    private static final String FORESTER_PLANT_ITEM_KEY = "vr_forester_plant_item";
    private static final String FORESTER_SEED_SUPPLY_KEY = "vr_forester_seed_supply";
    private static final String FORESTER_SEED_OWNED_KEY = "vr_forester_seed_owned";
    private static final String MINE_PATH_FAILS_KEY = "vr_miner_path_fails";
    private static final String HUNTER_TARGET_KEY = "vr_hunter_target";
    private static final String HUNTER_NEXT_ATTACK_KEY = "vr_hunter_next_attack";
    private static final String HUNTER_PATROL_TARGET_KEY = "vr_hunter_patrol_target";
    private static final String HUNTER_PATROL_RETURNING_KEY = "vr_hunter_patrol_returning";
    private static final String HUNTER_PATROL_WAIT_KEY = "vr_hunter_patrol_wait_until";
    private static final String HUNTER_NEXT_PATROL_KEY = "vr_hunter_next_patrol";
    private static final String HUNTER_LAST_PATROL_KEY = "vr_hunter_last_patrol";
    private static final String HUNTER_PATROL_PATH_RETRY_KEY = "vr_hunter_patrol_path_retry";
    private static final String SHEPHERD_HERD_TARGET_KEY = "vr_shepherd_herd_target";
    private static final int HUNTER_VILLAGE_RADIUS = VillageJobPolicy.HUNTER_VILLAGE_RADIUS;
    private static final int HUNTER_LOCAL_RADIUS = VillageJobPolicy.HUNTER_LOCAL_RADIUS;
    private static final int SHEPHERD_PEN_RADIUS = 3;
    private static final Map<String, Long> NEXT_ASSIGNMENT_CHECK = new HashMap<>();
    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };
    private static final Set<String> STONE_BLOCKS = Set.of(
            "stone", "deepslate", "granite", "diorite", "andesite", "tuff"
    );

    private record JobProfile(String title, VillagerProfession skinProfession,
                              net.minecraft.world.item.Item tool) {}
    private record WorkTarget(BlockPos block, BlockPos approach) {}
    private record PlantingPlan(BlockPos saplingPos, BlockPos approach, Item item) {}
    private record MinePlan(List<BlockPos> route, BlockPos target, Direction direction) {}

    /** Assign one or two of each role, only to loaded, adult, vanilla-unemployed residents. */
    public static void updateAssignments(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village) {
        if (level == null || data == null || village == null) return;
        String key = level.dimension().location() + ":" + village.id();
        long now = level.getGameTime();
        if (now < NEXT_ASSIGNMENT_CHECK.getOrDefault(key, 0L)) return;
        NEXT_ASSIGNMENT_CHECK.put(key, now + 600L);

        int slotsPerRole = VillageJobPolicy.slotsPerRole(village.population());
        if (slotsPerRole <= 0) return;

        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(64.0D, 24.0D, 64.0D),
                resident -> resident.isAlive() && !resident.isBaby()
                        && village.containsResident(resident.getUUID()));
        residents.sort(Comparator
                .comparingDouble((Villager resident) -> resident.distanceToSqr(
                        village.center().getX() + 0.5D, village.center().getY() + 0.5D,
                        village.center().getZ() + 0.5D))
                .thenComparing(resident -> resident.getUUID().toString()));

        for (String role : VillageJobPolicy.roles()) {
            int roleSlots = VillageJobPolicy.slotsForRole(role, village.population());
            int assigned = village.jobCount(role);
            while (assigned < roleSlots) {
                Villager candidate = null;
                for (Villager resident : residents) {
                    if (village.jobFor(resident.getUUID()).isBlank()
                            && resident.getVillagerData().getProfession() == VillagerProfession.NONE) {
                        candidate = resident;
                        break;
                    }
                }
                if (candidate == null || !village.assignJob(candidate.getUUID(), role)) break;
                data.markChanged();
                candidate.getPersistentData().putString(ROLE_KEY, role);
                applyAppearance(candidate, role);
                data.addNews(village, VillagerIdentity.name(candidate)
                        + " теперь работает: " + displayName(role));
                assigned++;
            }
        }
    }

    /** Called every 20 entity ticks for residents that have a saved custom role. */
    public static void tick(ServerLevel level, VillageSavedData data,
                            VillageSavedData.Village village, Villager villager) {
        if (level == null || data == null || village == null || villager == null
                || !villager.isAlive() || villager.isBaby()) return;
        String role = village.jobFor(villager.getUUID());
        if (!VillageJobPolicy.isValidRole(role)) return;

        // Keep the worker's vanilla profession, but stop its brain from choosing
        // a workstation or meeting target while the custom shift is active.
        if (VillageJobPolicy.shouldPrioritizeWorkOverConversation(role, level.getDayTime())) {
            villager.getBrain().eraseMemory(MemoryModuleType.JOB_SITE);
            villager.getBrain().eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }

        CompoundTag tag = villager.getPersistentData();
        if (!role.equals(tag.getString(ROLE_KEY))) tag.putString(ROLE_KEY, role);
        if (!tag.getBoolean("vr_job_appearance") || villager.tickCount % 200 == 0) {
            applyAppearance(villager, role);
        }
        boolean workTime = VillageJobPolicy.isWorkTime(level.getDayTime());
        if (VillagerConversation.isLocked(villager)) {
            if (VillageJobPolicy.shouldPrioritizeWorkOverConversation(role, level.getDayTime())) {
                VillagerConversation.interruptForWork(villager);
            } else {
                tag.remove("vr_job_repair_active");
                return;
            }
        }
        if (VillageJobPolicy.BUILDER.equals(role)) {
            // New construction jobs are scheduled by the village expansion manager,
            // not started independently by every builder tick.
            if (VillageExpansionManager.processHouseBuild(level, data, village, villager, workTime)) {
                return;
            }
            if (workTime && data.restorationEnabled()) {
                VillageRepairManager.processForBuilder(level, data, village, villager);
            } else {
                tag.remove("vr_job_repair_active");
            }
            return;
        }

        SimpleContainer cargo = readCargo(villager);
        if (VillageJobPolicy.FORESTER.equals(role)) {
            tickForester(level, data, village, villager, cargo, workTime);
            return;
        }
        if (VillageJobPolicy.MINER.equals(role)) {
            tickMiner(level, data, village, villager, cargo, workTime);
            return;
        }
        if (VillageJobPolicy.HUNTER.equals(role)) {
            if (!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                    occupiedSlots(cargo), totalItems(cargo), workTime)) {
                deliverToVillageStorage(level, data, village, villager, cargo);
                if (!cargo.isEmpty()) return;
            }
            tickHunter(level, data, village, villager, workTime);
            return;
        }
        if (VillageJobPolicy.SHEPHERD.equals(role)) {
            if (!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                    occupiedSlots(cargo), totalItems(cargo), workTime)) {
                deliverToVillageStorage(level, data, village, villager, cargo);
                if (!cargo.isEmpty()) return;
            }
            tickShepherd(level, data, village, villager, workTime);
            return;
        }
        if (!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                occupiedSlots(cargo), totalItems(cargo), workTime)) {
            deliverToVillageStorage(level, data, village, villager, cargo);
            return;
        }
        if (!workTime) return;

        BlockPos target = tag.contains(TARGET_KEY) ? BlockPos.of(tag.getLong(TARGET_KEY)) : null;
        BlockPos approach = tag.contains(APPROACH_KEY) ? BlockPos.of(tag.getLong(APPROACH_KEY)) : null;
        if (target != null && (!level.hasChunkAt(target)
                || !isValidWorkTarget(level, village, role, target))) {
            clearTarget(villager);
            target = null;
            approach = null;
        }
        if (target == null || approach == null) {
            long now = level.getGameTime();
            if (now < tag.getLong("vr_job_next_search")) return;
            tag.putLong("vr_job_next_search", now + 100L);
            WorkTarget found = findWorkTarget(level, village, villager, role);
            if (found == null) return;
            target = found.block();
            approach = found.approach();
            tag.putLong(TARGET_KEY, target.asLong());
            tag.putLong(APPROACH_KEY, approach.asLong());
        }

        if (villager.distanceToSqr(target.getX() + 0.5D, target.getY() + 0.5D,
                target.getZ() + 0.5D) <= 6.25D) {
            boolean harvested = VillageJobPolicy.MINER.equals(role)
                    ? mineBlock(level, villager, target, cargo)
                    : chopTree(level, villager, target, cargo);
            clearTarget(villager);
            if (harvested) {
                writeCargo(villager, cargo);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                        1, 0.15D, 0.18D, 0.15D, 0.01D);
            } else {
                if (VillageJobPolicy.FORESTER.equals(role)) {
                    // Skip an unsafe/oversized tree for five in-game minutes so
                    // the worker can move on to another suitable tree nearby.
                    tag.putLong("vr_forester_skip_tree", target.asLong());
                    tag.putLong("vr_forester_skip_until", level.getGameTime() + 6000L);
                }
                if (!cargo.isEmpty()) {
                    deliverToVillageStorage(level, data, village, villager, cargo);
                }
            }
            return;
        }

        if (villager.getNavigation().isDone()) {
            var path = villager.getNavigation().createPath(approach, 0);
            if (path != null && path.canReach()) {
                villager.getNavigation().moveTo(path,
                        VillageJobPolicy.FORESTER.equals(role) ? 0.82D : 0.78D);
            } else {
                clearTarget(villager);
                tag.putLong("vr_job_next_search", level.getGameTime() + 200L);
                if (VillageJobPolicy.FORESTER.equals(role)) {
                    tag.putLong("vr_forester_skip_tree", target.asLong());
                    tag.putLong("vr_forester_skip_until", level.getGameTime() + 6000L);
                }
            }
        }
    }


    /**
     * Forest work is incremental: one log is felled per second, and every
     * recovered item is added straight to the village's persistent stock.
     */
    private static void tickForester(ServerLevel level, VillageSavedData data,
                                     VillageSavedData.Village village, Villager villager,
                                     SimpleContainer legacyCargo, boolean workTime) {
        CompoundTag tag = villager.getPersistentData();
        ensureForesterSeed(level, villager);

        // Preserve and deliver cargo from older saves without making new harvests
        // depend on a physical chest being registered.
        if (!legacyCargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                occupiedSlots(legacyCargo), totalItems(legacyCargo), workTime)) {
            deliverToVillageStorage(level, data, village, villager, legacyCargo);
            if (!legacyCargo.isEmpty()) return;
        }

        // Planting is a saved navigation task and can take the forester away from trees.
        // Never interrupt a tree already being felled.
        if (workTime && !tag.getBoolean(FORESTER_FELLING_KEY)
                && tickForesterPlanting(level, data, village, villager)) return;

        // The saved tree-felling job pauses outside the resident's scheduled shift.
        if (!workTime) return;
        if (tag.getBoolean(FORESTER_FELLING_KEY)) {
            tickForesterFelling(level, data, village, villager);
            return;
        }

        BlockPos target = tag.contains(TARGET_KEY) ? BlockPos.of(tag.getLong(TARGET_KEY)) : null;
        BlockPos approach = tag.contains(APPROACH_KEY) ? BlockPos.of(tag.getLong(APPROACH_KEY)) : null;
        if (target != null && (!level.hasChunkAt(target)
                || !isValidWorkTarget(level, village, VillageJobPolicy.FORESTER, target))) {
            clearTarget(villager);
            target = null;
            approach = null;
        }
        if (target == null || approach == null) {
            long now = level.getGameTime();
            if (now < tag.getLong("vr_job_next_search")) return;
            tag.putLong("vr_job_next_search", now + 100L);
            WorkTarget found = findWorkTarget(level, village, villager, VillageJobPolicy.FORESTER);
            if (found == null) return;
            target = found.block();
            approach = found.approach();
            tag.putLong(TARGET_KEY, target.asLong());
            tag.putLong(APPROACH_KEY, approach.asLong());
        }

        if (villager.distanceToSqr(target.getX() + 0.5D, target.getY() + 0.5D,
                target.getZ() + 0.5D) <= 6.25D) {
            if (!beginForesterFelling(level, villager, target)) {
                tag.putLong("vr_forester_skip_tree", target.asLong());
                tag.putLong("vr_forester_skip_until", level.getGameTime() + 6000L);
                clearTarget(villager);
                return;
            }
            tickForesterFelling(level, data, village, villager);
            return;
        }

        if (villager.getNavigation().isDone()) {
            var path = villager.getNavigation().createPath(approach, 0);
            if (path != null && path.canReach()) {
                villager.getNavigation().moveTo(path, 0.72D);
            } else {
                clearTarget(villager);
                tag.putLong("vr_job_next_search", level.getGameTime() + 200L);
                tag.putLong("vr_forester_skip_tree", target.asLong());
                tag.putLong("vr_forester_skip_until", level.getGameTime() + 6000L);
            }
        }
    }

    private static boolean beginForesterFelling(ServerLevel level, Villager villager, BlockPos root) {
        CompoundTag tag = villager.getPersistentData();
        if (!isTreeRoot(level, root, level.getBlockState(root))
                || !isTreeHarvestRegionLoaded(level, root)) return false;
        List<BlockPos> logs = collectTreeLogs(level, root);
        if (!VillageJobPolicy.isHarvestableTree(logs.size())
                || !isTreeFullyCollected(level, logs)) return false;

        ListTag savedLogs = new ListTag();
        for (BlockPos log : logs) savedLogs.add(LongTag.valueOf(log.asLong()));
        tag.put(FORESTER_LOGS_KEY, savedLogs);
        tag.putLong(FORESTER_ROOT_KEY, root.asLong());
        Item sapling = saplingForLog(level.getBlockState(root));
        var saplingId = BuiltInRegistries.ITEM.getKey(sapling);
        tag.putString(FORESTER_SAPLING_KEY, saplingId == null ? "" : saplingId.toString());
        if (saplingId != null) tag.putString(FORESTER_SEED_SUPPLY_KEY, saplingId.toString());
        tag.putInt(FORESTER_LOG_INDEX_KEY, 0);
        tag.putLong(FORESTER_NEXT_CHOP_KEY, level.getGameTime());
        tag.putBoolean(FORESTER_FELLING_KEY, true);
        villager.getNavigation().stop();
        return true;
    }

    private static List<BlockPos> readForesterLogs(CompoundTag tag) {
        List<BlockPos> logs = new ArrayList<>();
        if (!tag.contains(FORESTER_LOGS_KEY, Tag.TAG_LIST)) return logs;
        ListTag saved = tag.getList(FORESTER_LOGS_KEY, Tag.TAG_LONG);
        if (saved.size() > MAX_TREE_LOGS) return logs;
        for (int i = 0; i < saved.size(); i++) {
            logs.add(BlockPos.of(((LongTag) saved.get(i)).getAsLong()));
        }
        return logs;
    }

    private static void tickForesterFelling(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        List<BlockPos> logs = readForesterLogs(tag);
        if (logs.isEmpty()) {
            clearForesterFelling(tag);
            clearTarget(villager);
            return;
        }
        long now = level.getGameTime();
        if (now < tag.getLong(FORESTER_NEXT_CHOP_KEY)) return;

        int index = Math.max(0, Math.min(logs.size(), tag.getInt(FORESTER_LOG_INDEX_KEY)));
        if (index >= logs.size()) {
            if (!finishForesterFelling(level, data, village, villager, logs,
                    BlockPos.of(tag.getLong(FORESTER_ROOT_KEY)))) {
                tag.putLong(FORESTER_NEXT_CHOP_KEY, now + 100L);
            }
            return;
        }

        BlockPos pos = logs.get(index);
        if (!level.hasChunkAt(pos)) {
            tag.putLong(FORESTER_NEXT_CHOP_KEY, now + 100L);
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.LOGS) || level.getBlockEntity(pos) != null) {
            tag.putInt(FORESTER_LOG_INDEX_KEY, index + 1);
            tag.putLong(FORESTER_NEXT_CHOP_KEY, now + VillageJobPolicy.FORESTER_CHOP_INTERVAL_TICKS);
            return;
        }

        List<ItemStack> drops = Block.getDrops(
                state, level, pos, level.getBlockEntity(pos), villager, villager.getMainHandItem());
        if (!canStoreDrops(village, drops)) {
            tag.putLong(FORESTER_NEXT_CHOP_KEY, now + 100L);
            return;
        }
        if (level.destroyBlock(pos, false, villager)) {
            addDropsToVillageStock(data, village, drops);
            level.levelEvent(2001, pos, Block.getId(state));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    2, 0.12D, 0.12D, 0.12D, 0.01D);
            villager.swing(InteractionHand.MAIN_HAND);
        }
        tag.putInt(FORESTER_LOG_INDEX_KEY, index + 1);
        tag.putLong(FORESTER_NEXT_CHOP_KEY, now + VillageJobPolicy.FORESTER_CHOP_INTERVAL_TICKS);
    }

    private static boolean finishForesterFelling(ServerLevel level, VillageSavedData data,
                                                  VillageSavedData.Village village, Villager villager,
                                                  List<BlockPos> logs, BlockPos root) {
        List<BlockPos> leaves = collectNearbyLeaves(level, logs, root);
        Map<BlockPos, List<ItemStack>> plannedLeaves = new LinkedHashMap<>();
        List<ItemStack> allDrops = new ArrayList<>();
        for (BlockPos leaf : leaves) {
            if (!level.hasChunkAt(leaf) || !level.getBlockState(leaf).is(BlockTags.LEAVES)) continue;
            BlockState state = level.getBlockState(leaf);
            List<ItemStack> drops = Block.getDrops(
                    state, level, leaf, level.getBlockEntity(leaf), villager, ItemStack.EMPTY);
            plannedLeaves.put(leaf.immutable(), drops);
            allDrops.addAll(drops);
        }

        // A capped leaf-drop item must not leave the forester stuck forever after
        // the trunk has already been felled. In that case leave the remaining
        // leaves for vanilla decay and finish the log harvest normally.
        boolean leafDropsFit = canStoreDrops(village, allDrops);
        if (!leafDropsFit) {
            plannedLeaves.clear();
            allDrops.clear();
        }

        boolean hasSapling = allDrops.stream().anyMatch(VillagerJobsManager::isSaplingDrop);
        String savedSaplingId = villager.getPersistentData().getString(FORESTER_SAPLING_KEY);
        Item savedSapling = savedSaplingId.isBlank() ? Items.AIR
                : BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(savedSaplingId));
        Item bonusSapling = !leaves.isEmpty() && !hasSapling && savedSapling != Items.AIR
                && level.random.nextInt(3) == 0 ? savedSapling : Items.AIR;
        if (bonusSapling != Items.AIR) {
            List<ItemStack> withBonus = new ArrayList<>(allDrops);
            withBonus.add(new ItemStack(bonusSapling));
            if (canStoreDrops(village, withBonus)) allDrops.add(new ItemStack(bonusSapling));
            else bonusSapling = Items.AIR;
        }

        for (Map.Entry<BlockPos, List<ItemStack>> entry : plannedLeaves.entrySet()) {
            BlockPos leaf = entry.getKey();
            if (!level.hasChunkAt(leaf) || !level.getBlockState(leaf).is(BlockTags.LEAVES)) continue;
            BlockState state = level.getBlockState(leaf);
            if (level.destroyBlock(leaf, false, villager)) {
                addDropsToVillageStock(data, village, entry.getValue());
                level.levelEvent(2001, leaf, Block.getId(state));
            }
        }
        if (bonusSapling != Items.AIR) {
            addDropsToVillageStock(data, village, List.of(new ItemStack(bonusSapling)));
        }

        clearForesterFelling(villager.getPersistentData());
        clearTarget(villager);
        villager.getNavigation().stop();
        data.addNews(village, "Лесник заготовил древесину: " + logs.size() + " блоков");
        data.markChanged();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                3, 0.2D, 0.2D, 0.2D, 0.01D);
        return true;
    }

    private static void clearForesterFelling(CompoundTag tag) {
        tag.remove(FORESTER_FELLING_KEY);
        tag.remove(FORESTER_LOGS_KEY);
        tag.remove(FORESTER_LOG_INDEX_KEY);
        tag.remove(FORESTER_ROOT_KEY);
        tag.remove(FORESTER_SAPLING_KEY);
        tag.remove(FORESTER_NEXT_CHOP_KEY);
    }

    private static boolean tickForesterPlanting(ServerLevel level, VillageSavedData data,
                                                    VillageSavedData.Village village, Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        long now = level.getGameTime();

        if (!tag.contains(FORESTER_PLANT_TARGET_KEY)
                || !tag.contains(FORESTER_PLANT_APPROACH_KEY)
                || tag.getString(FORESTER_PLANT_ITEM_KEY).isBlank()) {
            if (now < tag.getLong("vr_job_next_plant")) return false;
            PlantingPlan plan = findForesterPlantingPlan(level, village, villager);
            if (plan == null) {
                // Retry periodically, but keep chopping if no safe loaded clearing exists.
                tag.putLong("vr_job_next_plant", now + 200L);
                return false;
            }
            var itemId = BuiltInRegistries.ITEM.getKey(plan.item());
            if (itemId == null) return false;
            tag.putLong(FORESTER_PLANT_TARGET_KEY, plan.saplingPos().asLong());
            tag.putLong(FORESTER_PLANT_APPROACH_KEY, plan.approach().asLong());
            tag.putString(FORESTER_PLANT_ITEM_KEY, itemId.toString());
            villager.getNavigation().stop();
        }

        BlockPos saplingPos = BlockPos.of(tag.getLong(FORESTER_PLANT_TARGET_KEY));
        BlockPos approach = BlockPos.of(tag.getLong(FORESTER_PLANT_APPROACH_KEY));
        Item item = ensureForesterSeed(level, villager);
        var itemId = BuiltInRegistries.ITEM.getKey(item);
        if (!(item instanceof BlockItem blockItem) || itemId == null
                || !itemId.toString().equals(tag.getString(FORESTER_PLANT_ITEM_KEY))
                || villager.getOffhandItem().isEmpty()
                || villager.getOffhandItem().getItem() != item
                || !isSafeForesterPlantingSpot(level, village, saplingPos,
                        blockItem.getBlock().defaultBlockState())
                || !isWalkableForesterApproach(level, approach)) {
            clearForesterPlantingTarget(tag);
            tag.putLong("vr_job_next_plant", now + 200L);
            return false;
        }

        if (villager.distanceToSqr(approach.getX() + 0.5D, approach.getY(),
                approach.getZ() + 0.5D) <= 4.0D) {
            ItemStack carriedSeeds = villager.getOffhandItem();
            if (carriedSeeds.isEmpty() || carriedSeeds.getItem() != item) {
                ensureForesterSeed(level, villager);
                carriedSeeds = villager.getOffhandItem();
            }
            if (carriedSeeds.isEmpty() || carriedSeeds.getItem() != item) {
                clearForesterPlantingTarget(tag);
                tag.putLong("vr_job_next_plant", now + 200L);
                return false;
            }
            if (!level.setBlock(saplingPos, blockItem.getBlock().defaultBlockState(), Block.UPDATE_ALL)) {
                clearForesterPlantingTarget(tag);
                tag.putLong("vr_job_next_plant", now + 200L);
                return false;
            }

            carriedSeeds.shrink(1);
            data.markChanged();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    saplingPos.getX() + 0.5D, saplingPos.getY() + 0.7D, saplingPos.getZ() + 0.5D,
                    2, 0.2D, 0.15D, 0.2D, 0.01D);
            villager.swing(InteractionHand.MAIN_HAND);
            clearForesterPlantingTarget(tag);
            tag.putLong("vr_job_next_plant", now + VillageJobPolicy.FORESTER_PLANT_INTERVAL_TICKS);
            return true;
        }

        if (villager.getNavigation().isDone()) {
            var path = villager.getNavigation().createPath(approach, 0);
            if (path == null || !path.canReach()) {
                clearForesterPlantingTarget(tag);
                tag.putLong("vr_job_next_plant", now + 200L);
                return false;
            }
            villager.getNavigation().moveTo(path, 0.88D);
        }
        // Keep the worker focused on reaching the planting site instead of selecting a tree.
        return true;
    }

    private static PlantingPlan findForesterPlantingPlan(ServerLevel level,
                                                          VillageSavedData.Village village,
                                                          Villager villager) {
        BlockPos origin = villager.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        int radius = 24;
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                if (dx * dx + dz * dz > radius * radius) continue;
                BlockPos column = origin.offset(dx, 0, dz);
                if (!level.hasChunkAt(column)) continue;
                BlockPos surface = level.getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (level.hasChunkAt(surface) && level.hasChunkAt(surface.below())) {
                    candidates.add(surface.immutable());
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));

        Item plantingItem = ensureForesterSeed(level, villager);
        if (!(plantingItem instanceof BlockItem blockItem)) return null;

        BlockState sapling = blockItem.getBlock().defaultBlockState();
        int checked = 0;
        for (BlockPos pos : candidates) {
            if (checked++ >= 64) break;
            if (!isSafeForesterPlantingSpot(level, village, pos, sapling)) continue;
            for (Direction side : HORIZONTAL) {
                BlockPos approach = pos.relative(side);
                if (!isWalkableForesterApproach(level, approach)) continue;
                double distanceToApproach = villager.distanceToSqr(
                        approach.getX() + 0.5D, approach.getY(), approach.getZ() + 0.5D);
                var path = villager.getNavigation().createPath(approach, 0);
                if (distanceToApproach <= 4.0D || path != null && path.canReach()) {
                    return new PlantingPlan(pos.immutable(), approach.immutable(), plantingItem);
                }
            }
        }
        return null;
    }

    /** Each forester carries a renewable stack of the local/tree-type sapling in the offhand. */
    private static Item ensureForesterSeed(ServerLevel level, Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        Item seed = null;
        String savedTreeSeed = tag.getString(FORESTER_SAPLING_KEY);
        var treeSeedId = net.minecraft.resources.ResourceLocation.tryParse(savedTreeSeed);
        if (treeSeedId != null) {
            Item candidate = BuiltInRegistries.ITEM.get(treeSeedId);
            if (candidate instanceof BlockItem candidateBlock
                    && candidateBlock.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) seed = candidate;
        }
        if (seed == null) {
            var parsed = net.minecraft.resources.ResourceLocation.tryParse(tag.getString(FORESTER_SEED_SUPPLY_KEY));
            if (parsed != null) {
                Item candidate = BuiltInRegistries.ITEM.get(parsed);
                if (candidate instanceof BlockItem candidateBlock
                        && candidateBlock.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) seed = candidate;
            }
        }
        if (seed == null) {
            ItemStack existing = villager.getOffhandItem();
            if (!existing.isEmpty() && existing.getItem() instanceof BlockItem heldBlock
                    && heldBlock.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) seed = existing.getItem();
        }
        if (seed == null) {
            String biome = level.getBiome(villager.blockPosition()).unwrapKey()
                    .map(key -> key.location().getPath()).orElse("plains");
            if (biome.contains("mangrove")) seed = Items.MANGROVE_PROPAGULE;
            else if (biome.contains("cherry")) seed = Items.CHERRY_SAPLING;
            else if (biome.contains("birch")) seed = Items.BIRCH_SAPLING;
            else if (biome.contains("taiga") || biome.contains("grove")) seed = Items.SPRUCE_SAPLING;
            else if (biome.contains("jungle")) seed = Items.JUNGLE_SAPLING;
            else if (biome.contains("savanna")) seed = Items.ACACIA_SAPLING;
            else seed = Items.OAK_SAPLING;
        }
        var seedId = BuiltInRegistries.ITEM.getKey(seed);
        if (seedId != null) tag.putString(FORESTER_SEED_SUPPLY_KEY, seedId.toString());

        ItemStack offhand = villager.getOffhandItem();
        boolean isSapling = !offhand.isEmpty() && offhand.getItem() instanceof BlockItem heldBlock
                && heldBlock.getBlock().defaultBlockState().is(BlockTags.SAPLINGS);
        if (!isSapling || tag.getBoolean(FORESTER_SEED_OWNED_KEY) || offhand.getItem() != seed) {
            if (offhand.isEmpty() || offhand.getItem() != seed || offhand.getCount() < 1) {
                villager.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(seed, 16));
            }
            tag.putBoolean(FORESTER_SEED_OWNED_KEY, true);
        }
        return seed;
    }

    private static boolean isSafeForesterPlantingSpot(ServerLevel level,
                                                       VillageSavedData.Village village,
                                                       BlockPos pos, BlockState sapling) {
        if (!level.hasChunkAt(pos) || !level.hasChunkAt(pos.below())
                || !VillageJobPolicy.isForesterPlantingArea(pos.distSqr(village.center()))
                || !(level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced())
                || nearVillagePoi(level, pos, 6)
                || !isSuitableSaplingSoil(level, pos.below())
                || !sapling.canSurvive(level, pos)) return false;

        // Keep enough room for a mature trunk and avoid filling the village edge with saplings.
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos nearby = pos.offset(x, y, z);
                    if (!level.hasChunkAt(nearby)) continue;
                    BlockState state = level.getBlockState(nearby);
                    if (state.is(BlockTags.LOGS) || state.is(BlockTags.SAPLINGS)) return false;
                }
            }
        }
        return true;
    }

    private static boolean isWalkableForesterApproach(ServerLevel level, BlockPos approach) {
        if (!level.hasChunkAt(approach) || !level.hasChunkAt(approach.above())
                || !level.hasChunkAt(approach.below())) return false;
        return level.getBlockState(approach).isAir()
                && level.getBlockState(approach.above()).isAir()
                && level.getFluidState(approach).isEmpty()
                && level.getBlockState(approach.below()).isSolid();
    }

    private static void clearForesterPlantingTarget(CompoundTag tag) {
        tag.remove(FORESTER_PLANT_TARGET_KEY);
        tag.remove(FORESTER_PLANT_APPROACH_KEY);
        tag.remove(FORESTER_PLANT_ITEM_KEY);
    }

    private static void tickHunter(ServerLevel level, VillageSavedData data,
                                   VillageSavedData.Village village, Villager hunter,
                                   boolean workTime) {
        CompoundTag tag = hunter.getPersistentData();
        long now = level.getGameTime();

        // A patrol always ends with a return to the village, even if the work shift ends
        // while the hunter is in the forest.
        if (tag.contains(HUNTER_PATROL_TARGET_KEY)) {
            if (!workTime) {
                tag.putBoolean(HUNTER_PATROL_RETURNING_KEY, true);
                tag.remove(HUNTER_PATROL_WAIT_KEY);
            }
            if (tickHunterPatrol(level, data, village, hunter, workTime, now)) return;
        }

        if (!workTime) {
            hunter.getNavigation().stop();
            tag.remove(HUNTER_TARGET_KEY);
            return;
        }

        collectNearbyBones(level, data, village, hunter);
        LivingEntity target = null;
        if (tag.hasUUID(HUNTER_TARGET_KEY)) {
            Entity saved = level.getEntity(tag.getUUID(HUNTER_TARGET_KEY));
            if (isHuntableTarget(saved, village)) {
                target = (LivingEntity) saved;
            } else {
                tag.remove(HUNTER_TARGET_KEY);
            }
        }

        if (target == null && now >= tag.getLong("vr_hunter_next_search")) {
            AABB search = new AABB(village.center()).inflate(HUNTER_VILLAGE_RADIUS, 12.0D,
                    HUNTER_VILLAGE_RADIUS);
            List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, search,
                    candidate -> isHuntableTarget(candidate, village)
                            && candidate.blockPosition().distSqr(village.center()) >= 14L * 14L
                            && candidate.distanceToSqr(hunter) <=
                                (long) HUNTER_LOCAL_RADIUS * HUNTER_LOCAL_RADIUS);
            candidates.sort(Comparator.comparingDouble(hunter::distanceToSqr));
            for (LivingEntity candidate : candidates) {
                var path = hunter.getNavigation().createPath(candidate, 0);
                if (path == null || !path.canReach()) continue;
                target = candidate;
                tag.putUUID(HUNTER_TARGET_KEY, target.getUUID());
                tag.remove("vr_hunter_next_search");
                hunter.getNavigation().moveTo(path, 0.95D);
                break;
            }
            if (target == null) {
                tag.putLong("vr_hunter_next_search",
                        now + VillageJobPolicy.HUNTER_SEARCH_INTERVAL_TICKS);
            }
        }

        if (target != null) {
            if (hunter.distanceToSqr(target) <= 3.2D * 3.2D) {
                hunter.getNavigation().stop();
                if (now >= tag.getLong(HUNTER_NEXT_ATTACK_KEY)) {
                    tag.putLong(HUNTER_NEXT_ATTACK_KEY, now + 20L);
                    target.hurt(level.damageSources().mobAttack(hunter), 6.0F);
                    hunter.swing(InteractionHand.MAIN_HAND);
                    if (!target.isAlive()) tag.remove(HUNTER_TARGET_KEY);
                }
            } else if (hunter.getNavigation().isDone()) {
                var path = hunter.getNavigation().createPath(target, 0);
                if (path != null && path.canReach()) {
                    hunter.getNavigation().moveTo(path, 0.95D);
                } else {
                    tag.remove(HUNTER_TARGET_KEY);
                    tag.putLong("vr_hunter_next_search", now + 100L);
                }
            }
            return;
        }

        if (now < tag.getLong(HUNTER_NEXT_PATROL_KEY)) return;
        BlockPos patrol = findHunterPatrolLocation(level, village, hunter);
        if (patrol == null) {
            tag.putLong(HUNTER_NEXT_PATROL_KEY, now + 200L);
            return;
        }
        var path = hunter.getNavigation().createPath(patrol, 0);
        if (path == null || !path.canReach()) {
            tag.putLong(HUNTER_NEXT_PATROL_KEY, now + 200L);
            return;
        }
        tag.putLong(HUNTER_PATROL_TARGET_KEY, patrol.asLong());
        tag.putLong(HUNTER_LAST_PATROL_KEY, patrol.asLong());
        tag.remove(HUNTER_PATROL_WAIT_KEY);
        tag.remove(HUNTER_PATROL_PATH_RETRY_KEY);
        hunter.getNavigation().moveTo(path, 0.86D);
    }

    private static boolean tickHunterPatrol(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, Villager hunter,
                                            boolean workTime, long now) {
        CompoundTag tag = hunter.getPersistentData();
        boolean returning = tag.getBoolean(HUNTER_PATROL_RETURNING_KEY);
        if (returning) {
            BlockPos home = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    village.center());
            if (hunter.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) <= 36.0D) {
                hunter.getNavigation().stop();
                tag.remove(HUNTER_PATROL_TARGET_KEY);
                tag.remove(HUNTER_PATROL_RETURNING_KEY);
                tag.remove(HUNTER_PATROL_WAIT_KEY);
                tag.remove(HUNTER_PATROL_PATH_RETRY_KEY);
                tag.putLong(HUNTER_NEXT_PATROL_KEY,
                        now + VillageJobPolicy.HUNTER_PATROL_INTERVAL_TICKS);
                return true;
            }
            if (hunter.getNavigation().isDone() && now >= tag.getLong(HUNTER_PATROL_PATH_RETRY_KEY)) {
                var path = hunter.getNavigation().createPath(home, 0);
                if (path != null && path.canReach()) {
                    hunter.getNavigation().moveTo(path, 0.86D);
                    tag.remove(HUNTER_PATROL_PATH_RETRY_KEY);
                } else {
                    tag.putLong(HUNTER_PATROL_PATH_RETRY_KEY, now + 100L);
                }
            }
            return true;
        }

        if (!workTime) {
            tag.putBoolean(HUNTER_PATROL_RETURNING_KEY, true);
            tag.remove(HUNTER_PATROL_WAIT_KEY);
            return true;
        }

        BlockPos target = BlockPos.of(tag.getLong(HUNTER_PATROL_TARGET_KEY));
        if (!level.hasChunkAt(target) || !isSafeHunterPatrolSpot(level, target)) {
            hunter.getNavigation().stop();
            tag.remove(HUNTER_PATROL_TARGET_KEY);
            tag.remove(HUNTER_PATROL_WAIT_KEY);
            tag.remove(HUNTER_PATROL_RETURNING_KEY);
            tag.putLong(HUNTER_NEXT_PATROL_KEY, now + 200L);
            return true;
        }

        if (hunter.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) > 4.0D) {
            if (hunter.getNavigation().isDone()) {
                var path = hunter.getNavigation().createPath(target, 0);
                if (path != null && path.canReach()) {
                    hunter.getNavigation().moveTo(path, 0.86D);
                } else {
                    tag.remove(HUNTER_PATROL_TARGET_KEY);
                    tag.remove(HUNTER_PATROL_WAIT_KEY);
                    tag.putLong(HUNTER_NEXT_PATROL_KEY, now + 200L);
                }
            }
            return true;
        }

        hunter.getNavigation().stop();
        if (!tag.contains(HUNTER_PATROL_WAIT_KEY)) {
            tag.putLong(HUNTER_PATROL_WAIT_KEY,
                    now + VillageJobPolicy.HUNTER_PATROL_WAIT_TICKS + level.random.nextInt(100));
            return true;
        }
        if (now < tag.getLong(HUNTER_PATROL_WAIT_KEY)) return true;

        int gathered = addHunterHuntingLoot(level, data, village);
        if (gathered > 0) {
            hunter.swing(InteractionHand.MAIN_HAND);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    hunter.getX(), hunter.getY() + 1.0D, hunter.getZ(),
                    3, 0.25D, 0.25D, 0.25D, 0.02D);
            data.addNews(village, VillagerIdentity.name(hunter) + " вернулся из леса с добычей");
        }
        tag.putBoolean(HUNTER_PATROL_RETURNING_KEY, true);
        tag.remove(HUNTER_PATROL_WAIT_KEY);
        hunter.getNavigation().stop();
        return true;
    }

    private static BlockPos findHunterPatrolLocation(ServerLevel level,
                                                      VillageSavedData.Village village,
                                                      Villager hunter) {
        CompoundTag tag = hunter.getPersistentData();
        BlockPos previous = tag.contains(HUNTER_LAST_PATROL_KEY)
                ? BlockPos.of(tag.getLong(HUNTER_LAST_PATROL_KEY)) : null;
        for (int pass = 0; pass < 2; pass++) {
            boolean requireWoodland = pass == 0;
            List<BlockPos> candidates = new ArrayList<>();
            for (int attempt = 0; attempt < VillageJobPolicy.HUNTER_PATROL_SEARCH_ATTEMPTS; attempt++) {
                double angle = level.random.nextDouble() * Math.PI * 2.0D;
                int distance = VillageJobPolicy.HUNTER_PATROL_MIN_RADIUS
                        + level.random.nextInt(VillageJobPolicy.HUNTER_PATROL_MAX_RADIUS
                        - VillageJobPolicy.HUNTER_PATROL_MIN_RADIUS + 1);
                int x = village.center().getX() + (int) Math.round(Math.cos(angle) * distance);
                int z = village.center().getZ() + (int) Math.round(Math.sin(angle) * distance);
                BlockPos column = new BlockPos(x, village.center().getY(), z);
                if (!level.hasChunkAt(column)) continue;
                BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (!VillageJobPolicy.isHunterPatrolArea(surface.distSqr(village.center()))
                        || !isSafeHunterPatrolSpot(level, surface)
                        || nearVillagePoi(level, surface, 5)
                        || (previous != null && previous.distSqr(surface) < 8L * 8L)
                        || (requireWoodland && !hasHunterForestCover(level, surface))) continue;
                var path = hunter.getNavigation().createPath(surface, 0);
                if (path == null || !path.canReach()) continue;
                candidates.add(surface.immutable());
            }
            if (!candidates.isEmpty()) {
                candidates.sort(Comparator.comparingDouble(pos -> hunter.distanceToSqr(
                        pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D)));
                return candidates.get(0);
            }
        }
        return null;
    }

    private static boolean isSafeHunterPatrolSpot(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.hasChunkAt(pos.above()) || !level.hasChunkAt(pos.below())
                || !level.getFluidState(pos).isEmpty()) return false;
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        if ((!feet.isAir() && !(feet.canBeReplaced()
                && feet.getCollisionShape(level, pos).isEmpty()))
                || (!head.isAir() && !(head.canBeReplaced()
                && head.getCollisionShape(level, pos.above()).isEmpty()))
                || feet.is(Blocks.FIRE) || feet.is(Blocks.SOUL_FIRE)) return false;
        BlockState floor = level.getBlockState(pos.below());
        return floor.isFaceSturdy(level, pos.below(), Direction.UP)
                && !floor.is(Blocks.MAGMA_BLOCK)
                && !floor.is(Blocks.CAMPFIRE)
                && !floor.is(Blocks.SOUL_CAMPFIRE);
    }

    private static boolean hasHunterForestCover(ServerLevel level, BlockPos pos) {
        int cover = 0;
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                for (int dy = 1; dy <= 5; dy += 2) {
                    BlockPos sample = pos.offset(dx, dy, dz);
                    if (!level.hasChunkAt(sample)) continue;
                    BlockState state = level.getBlockState(sample);
                    if (state.is(BlockTags.LEAVES)) cover++;
                    else if (state.is(BlockTags.LOGS)) cover += 2;
                    if (cover >= 4) return true;
                }
            }
        }
        return false;
    }

    private static int addHunterHuntingLoot(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village) {
        List<Item> meatTypes = List.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON,
                Items.CHICKEN, Items.RABBIT);
        Item meat = meatTypes.get(level.random.nextInt(meatTypes.size()));
        int gathered = addHunterStock(data, village, meat, 2 + level.random.nextInt(3));
        if (level.random.nextInt(3) == 0) {
            gathered += addHunterStock(data, village, Items.LEATHER, 1);
        }
        if (level.random.nextInt(3) == 0) {
            gathered += addHunterStock(data, village, Items.BONE, 1);
        }
        return gathered;
    }

    private static int addHunterStock(VillageSavedData data, VillageSavedData.Village village,
                                      Item item, int requested) {
        var itemId = BuiltInRegistries.ITEM.getKey(item);
        if (itemId == null || requested <= 0) return 0;
        String key = itemId.toString();
        int accepted = Math.min(requested, Math.max(0,
                VillageEconomyPolicy.MAX_STOCK_PER_ITEM - village.stock(key)));
        if (accepted > 0) {
            village.addStock(key, accepted);
            data.markChanged();
        }
        return accepted;
    }

    private static boolean isHuntableTarget(Entity entity, VillageSavedData.Village village) {
        if (!(entity instanceof LivingEntity target) || !target.isAlive()
                || target.isPassenger() || target.isVehicle()
                || target.blockPosition().distSqr(village.center())
                    > (long) HUNTER_VILLAGE_RADIUS * HUNTER_VILLAGE_RADIUS
                || isInsideShepherdPen(village, target.blockPosition())) return false;
        if (target instanceof Animal animal) {
            return isHuntableAnimal(animal) && !animal.isBaby() && !animal.isLeashed();
        }
        // Skeletons are a limited source of the bones requested from the hunter.
        return target instanceof AbstractSkeleton;
    }

    private static boolean isHuntableAnimal(Animal animal) {
        if (animal == null) return false;
        EntityType<?> type = animal.getType();
        return type == EntityType.COW || type == EntityType.PIG
                || type == EntityType.SHEEP || type == EntityType.CHICKEN
                || type == EntityType.RABBIT;
    }

    private static void collectNearbyBones(ServerLevel level, VillageSavedData data,
                                           VillageSavedData.Village village, Villager hunter) {
        AABB search = hunter.getBoundingBox().inflate(12.0D, 6.0D, 12.0D);
        List<ItemEntity> bones = level.getEntitiesOfClass(ItemEntity.class, search,
                item -> item.isAlive() && item.getItem().is(Items.BONE));
        for (ItemEntity bone : bones) {
            if (bone.blockPosition().distSqr(village.center())
                    > (long) HUNTER_VILLAGE_RADIUS * HUNTER_VILLAGE_RADIUS) continue;
            int capacity = Math.max(0, VillageEconomyPolicy.MAX_STOCK_PER_ITEM
                    - village.stock("minecraft:bone"));
            if (capacity <= 0) break;
            ItemStack stack = bone.getItem().copy();
            int accepted = Math.min(capacity, stack.getCount());
            if (accepted <= 0) continue;
            village.addStock("minecraft:bone", accepted);
            stack.shrink(accepted);
            if (stack.isEmpty()) bone.discard();
            else bone.setItem(stack);
            data.markChanged();
        }
    }

    private static boolean isInsideShepherdPen(VillageSavedData.Village village, BlockPos pos) {
        if (village == null || !village.shepherdPenBuilt()) return false;
        BlockPos center = village.shepherdPenCenter();
        return Math.abs(pos.getX() - center.getX()) <= 2
                && Math.abs(pos.getZ() - center.getZ()) <= 2
                && Math.abs(pos.getY() - center.getY()) <= 4;
    }

    private static void tickShepherd(ServerLevel level, VillageSavedData data,
                                     VillageSavedData.Village village, Villager shepherd,
                                     boolean workTime) {
        if (!workTime) {
            if (village.shepherdPenBuilt()) {
                BlockPos gatePos = village.shepherdPenCenter().offset(0, 0, -SHEPHERD_PEN_RADIUS);
                CompoundTag tag = shepherd.getPersistentData();
                if (tag.hasUUID(SHEPHERD_HERD_TARGET_KEY)) {
                    Entity target = level.getEntity(tag.getUUID(SHEPHERD_HERD_TARGET_KEY));
                    if (target instanceof Animal animal) animal.getNavigation().stop();
                }
                closeShepherdGate(level, gatePos);
            }
            return;
        }
        // A single shepherd coordinates the shared enclosure; a second assigned
        // shepherd is a reserve and never builds duplicate pens or breeds twice.
        List<Villager> shepherds = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(64.0D, 24.0D, 64.0D),
                other -> other.isAlive() && village.containsResident(other.getUUID())
                        && VillageJobPolicy.SHEPHERD.equals(village.jobFor(other.getUUID())));
        shepherds.sort(Comparator.comparing(other -> other.getUUID().toString()));
        if (!shepherds.isEmpty() && !shepherds.get(0).getUUID().equals(shepherd.getUUID())) return;

        long now = level.getGameTime();
        if (!village.shepherdPenBuilt()) {
            CompoundTag tag = shepherd.getPersistentData();
            if (now < tag.getLong("vr_shepherd_next_pen_attempt")) return;
            tag.putLong("vr_shepherd_next_pen_attempt",
                    now + VillageHerdPolicy.PEN_SEARCH_INTERVAL_TICKS);
            BlockPos center = findShepherdPenLocation(level, village);
            if (center == null || !buildShepherdPen(level, center)) return;
            village.setShepherdPenCenter(center);
            data.addNews(village, "Пастух построил загон для овец и коров");
            data.markChanged();
        }

        BlockPos penCenter = village.shepherdPenCenter();
        AABB penBounds = shepherdPenBounds(penCenter);
        List<Sheep> sheepInArea = level.getEntitiesOfClass(Sheep.class,
                new AABB(village.center()).inflate(32.0D, 16.0D, 32.0D), Sheep::isAlive);
        if (!village.shepherdInitialSheepSpawned()) {
            if (VillageHerdPolicy.shouldSpawnStarterSheep(sheepInArea.size(), false)) {
                int spawned = spawnStarterSheep(level, penCenter);
                if (spawned > 0) {
                    village.setShepherdInitialSheepSpawned(true);
                    data.markChanged();
                }
            } else {
                // A nearby existing flock is enough; do not generate a second one.
                village.setShepherdInitialSheepSpawned(true);
                data.markChanged();
            }
        }

        herdOneNearbyAnimal(level, shepherd, village, penCenter, now);
        shearOneSheep(level, data, village, penBounds, now);
        breedOneHerdAnimal(level, data, village, penBounds, now);
    }

    private static BlockPos findShepherdPenLocation(ServerLevel level,
                                                     VillageSavedData.Village village) {
        BlockPos origin = village.center();
        for (int attempt = 0; attempt < VillageHerdPolicy.PEN_SEARCH_ATTEMPTS; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = 10 + level.random.nextInt(21);
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, origin.getY(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            BlockPos center = new BlockPos(x, surface.getY(), z);
            if (center.distSqr(origin) < 8L * 8L
                    || center.distSqr(origin) > 30L * 30L
                    || village.hasExpandedBuildingNear(center, 10)
                    || nearVillagePoi(level, center, 5)
                    || !isClearShepherdPenArea(level, center)) continue;
            return center.immutable();
        }
        return null;
    }

    private static boolean isShepherdClearableAir(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || (state.canBeReplaced()
                && level.getFluidState(pos).isEmpty()
                && state.getCollisionShape(level, pos).isEmpty()
                && !state.is(Blocks.FIRE) && !state.is(Blocks.SOUL_FIRE));
    }

    private static boolean isClearShepherdPenArea(ServerLevel level, BlockPos center) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos feet = center.offset(dx, 0, dz);
                BlockPos floor = feet.below();
                if (!level.hasChunkAt(feet) || !level.hasChunkAt(feet.above())
                        || !level.hasChunkAt(floor)
                        || !isShepherdClearableAir(level, feet)
                        || !isShepherdClearableAir(level, feet.above())) return false;
                BlockState ground = level.getBlockState(floor);
                if (!ground.isFaceSturdy(level, floor, Direction.UP)
                        || ground.is(Blocks.MAGMA_BLOCK)
                        || ground.is(Blocks.CAMPFIRE)
                        || ground.is(Blocks.SOUL_CAMPFIRE)
                        || ground.is(Blocks.CACTUS)) return false;
            }
        }
        AABB bounds = new AABB(center.getX() - 3, center.getY(), center.getZ() - 3,
                center.getX() + 4, center.getY() + 3, center.getZ() + 4);
        return level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(1.0D),
                LivingEntity::isAlive).isEmpty();
    }

    private static void clearShepherdPenVegetation(ServerLevel level, BlockPos center) {
        for (int dx = -SHEPHERD_PEN_RADIUS; dx <= SHEPHERD_PEN_RADIUS; dx++) {
            for (int dz = -SHEPHERD_PEN_RADIUS; dz <= SHEPHERD_PEN_RADIUS; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.hasChunkAt(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (!state.isAir() && isShepherdClearableAir(level, pos)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static boolean buildShepherdPen(ServerLevel level, BlockPos center) {
        clearShepherdPenVegetation(level, center);
        List<BlockPos> fencePositions = new ArrayList<>();
        BlockPos gatePos = center.offset(0, 0, -SHEPHERD_PEN_RADIUS);
        for (int dx = -SHEPHERD_PEN_RADIUS; dx <= SHEPHERD_PEN_RADIUS; dx++) {
            for (int dz = -SHEPHERD_PEN_RADIUS; dz <= SHEPHERD_PEN_RADIUS; dz++) {
                if (Math.abs(dx) != SHEPHERD_PEN_RADIUS
                        && Math.abs(dz) != SHEPHERD_PEN_RADIUS) continue;
                BlockPos pos = center.offset(dx, 0, dz);
                if (pos.equals(gatePos)) continue;
                fencePositions.add(pos);
            }
        }
        for (BlockPos pos : fencePositions) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) return false;
        }
        if (!level.hasChunkAt(gatePos) || !level.getBlockState(gatePos).isAir()) return false;

        List<BlockPos> placed = new ArrayList<>();
        for (BlockPos pos : fencePositions) {
            if (!level.setBlock(pos, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL)) {
                rollbackShepherdPen(level, placed);
                return false;
            }
            placed.add(pos);
        }
        BlockState gate = Blocks.OAK_FENCE_GATE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        if (!level.setBlock(gatePos, gate, Block.UPDATE_ALL)) {
            rollbackShepherdPen(level, placed);
            return false;
        }
        return true;
    }

    private static void rollbackShepherdPen(ServerLevel level, List<BlockPos> placed) {
        for (BlockPos pos : placed) {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.OAK_FENCE)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private static AABB shepherdPenBounds(BlockPos center) {
        return new AABB(center.getX() - 2.5D, center.getY() - 1.0D, center.getZ() - 2.5D,
                center.getX() + 2.5D, center.getY() + 5.0D, center.getZ() + 2.5D);
    }

    private static int spawnStarterSheep(ServerLevel level, BlockPos center) {
        int spawned = 0;
        for (int i = 0; i < VillageHerdPolicy.STARTER_SHEEP; i++) {
            Sheep sheep = EntityType.SHEEP.create(level);
            if (sheep == null) continue;
            double offset = i == 0 ? -1.0D : 1.0D;
            sheep.moveTo(center.getX() + 0.5D + offset, center.getY(),
                    center.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
            sheep.setPersistenceRequired();
            if (level.addFreshEntity(sheep)) spawned++;
            else sheep.discard();
        }
        return spawned;
    }

    private static void herdOneNearbyAnimal(ServerLevel level, Villager shepherd,
                                            VillageSavedData.Village village,
                                            BlockPos center, long now) {
        CompoundTag tag = shepherd.getPersistentData();
        BlockPos gatePos = center.offset(0, 0, -SHEPHERD_PEN_RADIUS);
        if (!tag.hasUUID(SHEPHERD_HERD_TARGET_KEY)) closeShepherdGate(level, gatePos);
        if (tag.hasUUID(SHEPHERD_HERD_TARGET_KEY)) {
            Entity saved = level.getEntity(tag.getUUID(SHEPHERD_HERD_TARGET_KEY));
            if (!(saved instanceof Animal animal) || !animal.isAlive()
                    || isInsideShepherdPen(village, animal.blockPosition())) {
                closeShepherdGate(level, gatePos);
                tag.remove(SHEPHERD_HERD_TARGET_KEY);
                village.setShepherdNextHerdTick(now + 100L);
                return;
            }
            setShepherdGate(level, gatePos, true);
            BlockPos destination = center.offset(1, 0, 1);
            if (animal.getNavigation().isDone()) {
                var path = animal.getNavigation().createPath(destination, 0);
                if (path != null && path.canReach()) animal.getNavigation().moveTo(path, 0.9D);
                else if (now >= village.shepherdNextHerdTick()) {
                    closeShepherdGate(level, gatePos);
                    tag.remove(SHEPHERD_HERD_TARGET_KEY);
                    village.setShepherdNextHerdTick(now + 400L);
                }
            }
            return;
        }

        if (now < village.shepherdNextHerdTick()) return;
        AABB search = new AABB(village.center()).inflate(22.0D, 10.0D, 22.0D);
        List<Animal> candidates = level.getEntitiesOfClass(Animal.class, search,
                animal -> (animal instanceof Sheep || animal.getType() == EntityType.COW)
                        && animal.isAlive() && !animal.isLeashed() && !animal.isPassenger()
                        && !animal.isBaby() && !isInsideShepherdPen(village, animal.blockPosition())
                        && animal.distanceToSqr(center.getX() + 0.5D, center.getY() + 0.5D,
                                center.getZ() + 0.5D) <= 20.0D * 20.0D);
        candidates.sort(Comparator.comparingDouble(animal -> animal.distanceToSqr(
                center.getX() + 0.5D, center.getY() + 0.5D, center.getZ() + 0.5D)));
        for (Animal animal : candidates) {
            // Open the gate before path creation so the animal's pathfinder sees
            // an actual passage rather than a closed fence-gate collision.
            setShepherdGate(level, gatePos, true);
            var path = animal.getNavigation().createPath(center.offset(1, 0, 1), 0);
            if (path == null || !path.canReach()) {
                closeShepherdGate(level, gatePos);
                continue;
            }
            tag.putUUID(SHEPHERD_HERD_TARGET_KEY, animal.getUUID());
            animal.getNavigation().moveTo(path, 0.9D);
            village.setShepherdNextHerdTick(now + 100L);
            return;
        }
        closeShepherdGate(level, gatePos);
        village.setShepherdNextHerdTick(now + 400L);
    }

    private static void setShepherdGate(ServerLevel level, BlockPos gatePos, boolean open) {
        if (!level.hasChunkAt(gatePos)) return;
        BlockState state = level.getBlockState(gatePos);
        if (state.is(Blocks.OAK_FENCE_GATE)
                && state.hasProperty(BlockStateProperties.OPEN)
                && state.getValue(BlockStateProperties.OPEN) != open) {
            level.setBlock(gatePos, state.setValue(BlockStateProperties.OPEN, open), Block.UPDATE_ALL);
        }
    }

    private static void closeShepherdGate(ServerLevel level, BlockPos gatePos) {
        setShepherdGate(level, gatePos, false);
    }

    private static void shearOneSheep(ServerLevel level, VillageSavedData data,
                                      VillageSavedData.Village village, AABB penBounds, long now) {
        if (now < village.shepherdNextShearTick()) return;
        List<Sheep> sheep = level.getEntitiesOfClass(Sheep.class, penBounds,
                animal -> animal.isAlive() && !animal.isBaby() && !animal.isSheared());
        sheep.sort(Comparator.comparingDouble(animal -> animal.distanceToSqr(
                village.shepherdPenCenter().getX() + 0.5D,
                village.shepherdPenCenter().getY() + 0.5D,
                village.shepherdPenCenter().getZ() + 0.5D)));
        for (Sheep animal : sheep) {
            String woolId = "minecraft:" + animal.getColor().getName() + "_wool";
            int capacity = Math.max(0, VillageEconomyPolicy.MAX_STOCK_PER_ITEM - village.stock(woolId));
            int amount = Math.min(capacity, 1 + level.random.nextInt(3));
            if (amount <= 0) break;
            animal.setSheared(true);
            village.addStock(woolId, amount);
            level.playSound(null, animal.blockPosition(), SoundEvents.SHEEP_SHEAR,
                    SoundSource.NEUTRAL, 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    animal.getX(), animal.getY() + 0.6D, animal.getZ(),
                    3, 0.2D, 0.25D, 0.2D, 0.01D);
            village.setShepherdNextShearTick(now + 200L);
            data.markChanged();
            return;
        }
        village.setShepherdNextShearTick(now + 100L);
    }

    private static void breedOneHerdAnimal(ServerLevel level, VillageSavedData data,
                                           VillageSavedData.Village village, AABB penBounds, long now) {
        if (now < village.shepherdNextBreedTick()) return;
        if (tryBreedSpecies(level, data, village, penBounds, true)) {
            village.setShepherdNextBreedTick(now + VillageHerdPolicy.BREED_INTERVAL_TICKS);
        } else if (tryBreedSpecies(level, data, village, penBounds, false)) {
            village.setShepherdNextBreedTick(now + VillageHerdPolicy.BREED_INTERVAL_TICKS);
        } else {
            village.setShepherdNextBreedTick(now + 600L);
        }
    }

    private static boolean tryBreedSpecies(ServerLevel level, VillageSavedData data,
                                           VillageSavedData.Village village, AABB penBounds,
                                           boolean sheepSpecies) {
        List<Animal> animals = level.getEntitiesOfClass(Animal.class, penBounds,
                animal -> animal.isAlive() && !animal.isBaby()
                        && (sheepSpecies ? animal instanceof Sheep : animal.getType() == EntityType.COW));
        int nearbyCount = sheepSpecies
                ? level.getEntitiesOfClass(Sheep.class,
                    new AABB(village.center()).inflate(32.0D, 16.0D, 32.0D), Sheep::isAlive).size()
                : level.getEntitiesOfClass(Animal.class,
                    new AABB(village.center()).inflate(32.0D, 16.0D, 32.0D),
                    animal -> animal.getType() == EntityType.COW && animal.isAlive()).size();
        int cap = sheepSpecies ? VillageHerdPolicy.MAX_SHEEP : VillageHerdPolicy.MAX_COWS;
        if (!VillageHerdPolicy.canBreed(nearbyCount, cap, village.stock("minecraft:wheat"))) return false;
        Animal first = animals.stream().filter(Animal::canFallInLove).findFirst().orElse(null);
        Animal second = animals.stream().filter(animal -> animal != first && animal.canFallInLove())
                .findFirst().orElse(null);
        if (first == null || second == null) return false;
        if (!VillageStockManager.consume(level, data, village, "minecraft:wheat",
                VillageHerdPolicy.BREED_WHEAT_COST)) return false;
        AgeableMob offspring = first.getBreedOffspring(level, second);
        if (offspring == null) {
            village.addStock("minecraft:wheat", VillageHerdPolicy.BREED_WHEAT_COST);
            data.markChanged();
            return false;
        }
        offspring.setAge(-24000);
        offspring.moveTo(first.getX(), first.getY(), first.getZ(),
                level.random.nextFloat() * 360.0F, 0.0F);
        if (!level.addFreshEntity(offspring)) {
            village.addStock("minecraft:wheat", VillageHerdPolicy.BREED_WHEAT_COST);
            data.markChanged();
            return false;
        }
        first.setAge(6000);
        second.setAge(6000);
        data.addNews(village, sheepSpecies
                ? "В загоне родился ягнёнок" : "В загоне родился телёнок");
        data.markChanged();
        return true;
    }

    private static boolean canStoreDrops(VillageSavedData.Village village, List<ItemStack> drops) {
        if (village == null || drops == null) return false;
        Map<String, Integer> additions = new HashMap<>();
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null) continue;
            additions.merge(id.toString(), stack.getCount(), Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : additions.entrySet()) {
            if ((long) village.stock(entry.getKey()) + entry.getValue()
                    > VillageEconomyPolicy.MAX_STOCK_PER_ITEM) return false;
        }
        return true;
    }

    private static boolean addDropsToVillageStock(VillageSavedData data,
                                                   VillageSavedData.Village village,
                                                   List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return true;
        if (!canStoreDrops(village, drops)) return false;
        boolean changed = false;
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null) continue;
            village.addStock(id.toString(), stack.getCount());
            changed = true;
        }
        if (changed) data.markChanged();
        return true;
    }
    public static boolean hasActiveBuilder(ServerLevel level, VillageSavedData.Village village) {
        if (level == null || village == null) return false;
        return !level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(72.0D, 24.0D, 72.0D),
                resident -> {
                    CompoundTag tag = resident.getPersistentData();
                    if (!resident.isAlive() || !village.containsResident(resident.getUUID())
                            || !VillageJobPolicy.BUILDER.equals(tag.getString(ROLE_KEY))
                            || !tag.getBoolean("vr_job_repair_active")
                            || !tag.contains("vr_job_repair_target")) return false;
                    BlockPos target = BlockPos.of(tag.getLong("vr_job_repair_target"));
                    return level.hasChunkAt(target)
                            && (resident.distanceToSqr(target.getX() + 0.5D,
                                    target.getY() + 0.5D, target.getZ() + 0.5D) <= 25.0D
                                || !resident.getNavigation().isDone());
                }).stream().findAny().isPresent();
    }

    /** Drop saved cargo once on death, clearing its NBT copy before creating item entities. */
    public static void dropCargoOnDeath(ServerLevel level, Villager villager) {
        if (level == null || villager == null) return;
        SimpleContainer cargo = readCargo(villager);
        if (cargo.isEmpty()) return;
        writeCargo(villager, new SimpleContainer(CARGO_SLOTS));
        for (int slot = 0; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(level, villager.getX(),
                    villager.getY() + 0.4D, villager.getZ(), stack.copy());
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
    }

    private static void applyAppearance(Villager villager, String role) {
        JobProfile profile = profile(role);
        if (profile == null) return;
        villager.setVillagerData(villager.getVillagerData().setProfession(profile.skinProfession()));
        CompoundTag tag = villager.getPersistentData();
        if (villager.getMainHandItem().isEmpty() || tag.getBoolean("vr_job_tool_owned")) {
            ItemStack tool = new ItemStack(profile.tool());
            CompoundTag toolTag = tool.getOrCreateTag();
            toolTag.putBoolean("Unbreakable", true);
            toolTag.putInt("HideFlags", toolTag.getInt("HideFlags") | 4);
            villager.setItemSlot(EquipmentSlot.MAINHAND, tool);
            tag.putBoolean("vr_job_tool_owned", true);
        }
        villager.setCustomName(Component.literal(
                VillagerIdentity.name(villager) + " §8· §6" + profile.title()));
        villager.setCustomNameVisible(true);
        tag.putBoolean("vr_job_appearance", true);
    }

    /** Reset transient movement state after the stuck-resident safety net returns a worker home. */
    public static void onEmergencyTeleport(Villager villager) {
        if (villager == null) return;
        CompoundTag tag = villager.getPersistentData();
        String role = tag.getString(ROLE_KEY);
        villager.getNavigation().stop();
        clearTarget(villager);
        if (VillageJobPolicy.MINER.equals(role)) {
            // Keep the persistent shaft and mined blocks, but resume from its entrance.
            tag.putBoolean(MINE_ACTIVE_KEY, false);
            tag.putBoolean(MINE_RETURNING_KEY, false);
            tag.putInt(MINE_INDEX_KEY, 0);
            tag.remove(MINE_PATH_FAILS_KEY);
        } else if (VillageJobPolicy.HUNTER.equals(role)) {
            tag.remove(HUNTER_TARGET_KEY);
            tag.remove(HUNTER_NEXT_ATTACK_KEY);
            tag.remove(HUNTER_PATROL_TARGET_KEY);
            tag.remove(HUNTER_PATROL_RETURNING_KEY);
            tag.remove(HUNTER_PATROL_WAIT_KEY);
            tag.remove(HUNTER_PATROL_PATH_RETRY_KEY);
            tag.putLong(HUNTER_NEXT_PATROL_KEY, 0L);
        } else if (VillageJobPolicy.SHEPHERD.equals(role)) {
            tag.remove(SHEPHERD_HERD_TARGET_KEY);
        }
        tag.remove("vr_house_build_next_path_retry");
        tag.remove("vr_job_next_search");
        tag.remove("vr_forester_plant_target");
        tag.remove("vr_forester_plant_approach");
        tag.remove("vr_forester_plant_item");
    }

    private static JobProfile profile(String role) {
        return switch (role) {
            case VillageJobPolicy.MINER ->
                    new JobProfile("Шахтёр", VillagerProfession.TOOLSMITH, Items.IRON_PICKAXE);
            case VillageJobPolicy.FORESTER ->
                    new JobProfile("Лесник", VillagerProfession.FLETCHER, Items.IRON_AXE);
            case VillageJobPolicy.BUILDER ->
                    new JobProfile("Строитель", VillagerProfession.MASON, Items.IRON_SHOVEL);
            case VillageJobPolicy.HUNTER ->
                    new JobProfile("Охотник", VillagerProfession.BUTCHER, Items.IRON_SWORD);
            case VillageJobPolicy.SHEPHERD ->
                    new JobProfile("Пастух", VillagerProfession.SHEPHERD, Items.SHEARS);
            default -> null;
        };
    }

    private static String displayName(String role) {
        JobProfile profile = profile(role);
        return profile == null ? role : profile.title();
    }

    /**
     * A miner keeps a persistent mine entrance and extends its horizontal gallery
     * over several trips. The saved route is retraced in reverse for every delivery;
     * no new chunks are forced to load.
     */
    private static void tickMiner(ServerLevel level, VillageSavedData data,
                                   VillageSavedData.Village village, Villager villager,
                                   SimpleContainer cargo, boolean workTime) {
        CompoundTag tag = villager.getPersistentData();
        if (!tag.contains(MINE_TORCH_RESERVE_KEY)) {
            tag.putInt(MINE_TORCH_RESERVE_KEY, VillageJobPolicy.MINER_TORCH_STARTER_SUPPLY);
        }
        List<BlockPos> route = readMineRoute(tag);
        boolean routeReady = route.size() >= MINE_MIN_DEPTH + 1
                && route.size() <= VillageJobPolicy.MINER_MAX_ROUTE_CELLS;
        boolean active = tag.getBoolean(MINE_ACTIVE_KEY) && routeReady;

        long now = level.getGameTime();
        BlockPos mineSite = tag.contains(MINE_SITE_KEY)
                ? BlockPos.of(tag.getLong(MINE_SITE_KEY)) : null;
        if (mineSite == null && routeReady) {
            // Migrate existing workers without moving their established mine.
            mineSite = route.get(0).immutable();
            tag.putLong(MINE_SITE_KEY, mineSite.asLong());
            if (tag.getLong("vr_job_next_search") - now
                    > VillageJobPolicy.MINER_SITE_RETRY_INTERVAL_TICKS) {
                tag.putLong("vr_job_next_search", now + MINE_SEARCH_INTERVAL);
            }
        }
        if (mineSite == null && tag.getLong("vr_job_next_search") - now
                > VillageJobPolicy.MINER_SITE_RETRY_INTERVAL_TICKS) {
            // Drop the former one-day relocation cooldown when upgrading old worlds.
            tag.putLong("vr_job_next_search", now + MINE_SEARCH_INTERVAL);
        }

        if (!active) {
            if (!cargo.isEmpty()) {
                deliverToVillageStorage(level, data, village, villager, cargo);
                if (!villager.getNavigation().isDone()) return;
                if (!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                        occupiedSlots(cargo), totalItems(cargo), workTime)) return;
            }
            if (!workTime) return;

            BlockPos savedTarget = tag.contains(MINE_TARGET_KEY)
                    ? BlockPos.of(tag.getLong(MINE_TARGET_KEY)) : null;
            boolean reusable = routeReady && !tag.getBoolean(MINE_EXHAUSTED_KEY)
                    && readMineDirection(tag, route) != null
                    && savedTarget != null && level.hasChunkAt(savedTarget)
                    && isSafeTunnelStep(level, savedTarget)
                    && isMineable(level, savedTarget, level.getBlockState(savedTarget))
                    && !nearVillagePoi(level, savedTarget, 12);
            if (reusable) {
                tag.putBoolean(MINE_ACTIVE_KEY, true);
                tag.putBoolean(MINE_RETURNING_KEY, false);
                tag.putInt(MINE_INDEX_KEY, 0);
                tag.putInt(MINE_TRIP_BLOCKS_KEY, 0);
                villager.getNavigation().stop();
                active = true;
            } else if (mineSite == null) {
                // Initial selection: one permanent zone per assigned miner.
                if (now < tag.getLong("vr_job_next_search")) return;
                MinePlan plan = findMinePlan(level, village, villager);
                tag.putLong("vr_job_next_search", now + MINE_SEARCH_INTERVAL);
                if (plan == null) return;
                saveMineRoute(tag, plan);
                mineSite = plan.route().get(0).immutable();
                tag.putLong(MINE_SITE_KEY, mineSite.asLong());
                villager.getNavigation().stop();
                return;
            } else {
                // After depletion/obstruction, only search nearby this fixed site.
                if (now < tag.getLong("vr_job_next_search")) return;
                MinePlan plan = findMinePlanAtSite(level, village, villager, mineSite);
                tag.putLong("vr_job_next_search",
                        now + VillageJobPolicy.MINER_SITE_RETRY_INTERVAL_TICKS);
                if (plan == null) return;
                saveMineRoute(tag, plan);
                tag.putLong(MINE_SITE_KEY, mineSite.asLong());
                villager.getNavigation().stop();
                return;
            }
        }

        if (!active) return;
        if (!workTime || (!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                occupiedSlots(cargo), totalItems(cargo), true))) {
            tag.putBoolean(MINE_RETURNING_KEY, true);
        }

        int index = Math.max(0, Math.min(route.size() - 1, tag.getInt(MINE_INDEX_KEY)));
        if (tag.getBoolean(MINE_RETURNING_KEY)) {
            if (!atMineCell(villager, route.get(index))) {
                if (!villager.getNavigation().isDone()) return;
                moveToMineCell(villager, route.get(index), 0.82D);
                if (!villager.getNavigation().isDone()) return;
                if (!atMineCell(villager, route.get(index))) {
                    // A blocked waypoint must not strand the worker underground.
                    for (int candidate = index - 1; candidate >= 0; candidate--) {
                        BlockPos destination = route.get(candidate);
                        if (!isWalkableMineCell(level, destination)) continue;
                        var path = villager.getNavigation().createPath(destination, 0);
                        if (path == null || !path.canReach()) continue;
                        tag.putInt(MINE_INDEX_KEY, candidate);
                        villager.getNavigation().moveTo(path, 0.82D);
                        return;
                    }
                    return;
                }
            }
            if (index == 0) {
                finishMineTrip(level, data, village, villager, cargo);
                return;
            }
            for (int candidate = index - 1; candidate >= 0; candidate--) {
                BlockPos destination = route.get(candidate);
                if (!isWalkableMineCell(level, destination)) continue;
                var path = villager.getNavigation().createPath(destination, 0);
                if (path == null || !path.canReach()) continue;
                tag.putInt(MINE_INDEX_KEY, candidate);
                villager.getNavigation().moveTo(path, 0.82D);
                break;
            }
            return;
        }

        BlockPos current = route.get(index);
        if (!atMineCell(villager, current)) {
            if (!moveToMineCell(villager, current, 0.78D)) {
                int failures = tag.getInt(MINE_PATH_FAILS_KEY) + 1;
                tag.putInt(MINE_PATH_FAILS_KEY, failures);
                if (failures >= 6) {
                    tag.putBoolean(MINE_EXHAUSTED_KEY, true);
                    tag.putBoolean(MINE_RETURNING_KEY, true);
                    tag.remove(MINE_PATH_FAILS_KEY);
                }
            } else {
                tag.remove(MINE_PATH_FAILS_KEY);
            }
            return;
        }

        Direction routeDirection = readMineDirection(tag, route);
        if (routeDirection == null || !isSafeMineSegment(level, current, routeDirection)
                || !clearMineSegment(level, data, village, villager, current, routeDirection)) {
            tag.putBoolean(MINE_EXHAUSTED_KEY, true);
            tag.putBoolean(MINE_RETURNING_KEY, true);
            return;
        }
        placeMineTorch(level, data, village, villager, current, routeDirection, index, route.size(), tag);

        if (index < route.size() - 1) {
            BlockPos next = route.get(index + 1);
            if (!isSafeTunnelStep(level, next) || nearVillagePoi(level, next, 12)) {
                tag.putBoolean(MINE_EXHAUSTED_KEY, true);
                tag.putBoolean(MINE_RETURNING_KEY, true);
                return;
            }

            // Open a genuinely walkable 3-wide by 3-high entrance/gallery segment.
            // Natural floors are retained and unsafe fluids/gravity blocks are rejected.
            if (!isSafeMineSegment(level, next, routeDirection)
                    || !clearMineSegment(level, data, village, villager, next, routeDirection)) {
                tag.putBoolean(MINE_EXHAUSTED_KEY, true);
                tag.putBoolean(MINE_RETURNING_KEY, true);
                return;
            }
            if (!isWalkableMineCell(level, next)) {
                tag.putBoolean(MINE_EXHAUSTED_KEY, true);
                tag.putBoolean(MINE_RETURNING_KEY, true);
                return;
            }
            tag.putInt(MINE_INDEX_KEY, index + 1);
            villager.getNavigation().stop();
            return;
        }

        BlockPos target = tag.contains(MINE_TARGET_KEY)
                ? BlockPos.of(tag.getLong(MINE_TARGET_KEY)) : null;
        Direction direction = readMineDirection(tag, route);
        if (target == null || direction == null || !level.hasChunkAt(target)
                || !isSafeTunnelStep(level, target)
                || !isMineable(level, target, level.getBlockState(target))
                || nearVillagePoi(level, target, 12)) {
            tag.putBoolean(MINE_EXHAUSTED_KEY, true);
            tag.putBoolean(MINE_RETURNING_KEY, true);
            return;
        }

        if (now < tag.getLong(MINE_NEXT_DIG_KEY)) return;
        int minedBlocks = mineMinerFace(level, data, village, villager, target, direction);
        if (minedBlocks <= 0) {
            tag.putBoolean(MINE_EXHAUSTED_KEY, true);
            tag.putBoolean(MINE_RETURNING_KEY, true);
            return;
        }

        tag.putLong(MINE_NEXT_DIG_KEY, now + VillageJobPolicy.MINER_MINE_COOLDOWN_TICKS);
        writeCargo(villager, cargo);
        int tripBlocks = tag.getInt(MINE_TRIP_BLOCKS_KEY) + minedBlocks;
        tag.putInt(MINE_TRIP_BLOCKS_KEY, tripBlocks);

        boolean canContinue = appendMineProgress(level, village, tag, route, target, direction);
        if (!canContinue) {
            tag.putBoolean(MINE_EXHAUSTED_KEY, true);
            tag.putBoolean(MINE_RETURNING_KEY, true);
        }
        if ((!cargo.isEmpty() && VillageJobPolicy.shouldDeliver(
                occupiedSlots(cargo), totalItems(cargo), true))
                || VillageJobPolicy.shouldEndMineTrip(tripBlocks)) {
            tag.putBoolean(MINE_RETURNING_KEY, true);
        }

        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                2, 0.2D, 0.2D, 0.2D, 0.01D);
    }

    private static MinePlan findMinePlan(ServerLevel level, VillageSavedData.Village village,
                                         Villager villager) {
        List<BlockPos> origins = new ArrayList<>();
        BlockPos center = village.center();
        for (int dx = -MINE_SITE_MAX_RADIUS; dx <= MINE_SITE_MAX_RADIUS; dx += 4) {
            for (int dz = -MINE_SITE_MAX_RADIUS; dz <= MINE_SITE_MAX_RADIUS; dz += 4) {
                int distanceSquared = dx * dx + dz * dz;
                if (!VillageJobPolicy.isMineSiteFarEnough(distanceSquared)
                        || distanceSquared > MINE_SITE_MAX_RADIUS * MINE_SITE_MAX_RADIUS) continue;
                BlockPos column = center.offset(dx, 0, dz);
                if (!level.hasChunkAt(column)) continue;
                BlockPos surface = level.getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (!isSafeMineSurface(level, surface) || nearVillagePoi(level, surface, 12)
                        || tooCloseToAnotherMineSite(level, village, villager, surface)) continue;
                origins.add(surface.immutable());
            }
        }
        origins.sort(Comparator.comparingDouble(pos -> villager.distanceToSqr(
                pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D)));

        int checked = 0;
        for (BlockPos origin : origins) {
            if (checked++ >= 48) break;
            var approachPath = villager.getNavigation().createPath(origin, 0);
            if (approachPath == null || !approachPath.canReach()) continue;

            for (Direction direction : HORIZONTAL) {
                MinePlan plan = buildMinePlan(level, village, origin, direction);
                if (plan != null) return plan;
            }
        }
        return null;
    }

    /** Finds a replacement gallery close to the miner's permanent mine site. */
    private static MinePlan findMinePlanAtSite(ServerLevel level,
                                                VillageSavedData.Village village,
                                                Villager villager, BlockPos site) {
        if (site == null) return null;
        List<BlockPos> origins = new ArrayList<>();
        int radius = VillageJobPolicy.MINER_LOCAL_SITE_RADIUS;
        for (int dx = -radius; dx <= radius; dx += 4) {
            for (int dz = -radius; dz <= radius; dz += 4) {
                if ((long) dx * dx + (long) dz * dz > (long) radius * radius) continue;
                BlockPos column = site.offset(dx, 0, dz);
                if (!level.hasChunkAt(column)) continue;
                BlockPos surface = level.getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (!isSafeMineSurface(level, surface) || nearVillagePoi(level, surface, 12)) continue;
                origins.add(surface.immutable());
            }
        }
        origins.sort(Comparator.comparingDouble(pos -> pos.distSqr(site)));

        for (BlockPos origin : origins) {
            var approachPath = villager.getNavigation().createPath(origin, 0);
            if (approachPath == null || !approachPath.canReach()) continue;
            for (Direction direction : HORIZONTAL) {
                MinePlan plan = buildMinePlan(level, village, origin, direction);
                if (plan != null) return plan;
            }
        }
        return null;
    }

    /** Prevents two assigned miners from choosing adjacent or overlapping shafts. */
    private static boolean tooCloseToAnotherMineSite(ServerLevel level,
                                                      VillageSavedData.Village village,
                                                      Villager currentMiner,
                                                      BlockPos candidate) {
        AABB searchArea = new AABB(village.center()).inflate(128.0D, 48.0D, 128.0D);
        List<Villager> miners = level.getEntitiesOfClass(Villager.class, searchArea,
                other -> other.isAlive() && !other.getUUID().equals(currentMiner.getUUID())
                        && village.containsResident(other.getUUID())
                        && VillageJobPolicy.MINER.equals(village.jobFor(other.getUUID())));
        for (Villager other : miners) {
            CompoundTag otherTag = other.getPersistentData();
            BlockPos otherSite = otherTag.contains(MINE_SITE_KEY)
                    ? BlockPos.of(otherTag.getLong(MINE_SITE_KEY)) : null;
            if (otherSite == null) {
                List<BlockPos> otherRoute = readMineRoute(otherTag);
                if (!otherRoute.isEmpty()) otherSite = otherRoute.get(0);
            }
            if (otherSite != null
                    && !VillageJobPolicy.isMineSiteSeparated(otherSite.distSqr(candidate))) {
                return true;
            }
        }
        return false;
    }

    private static MinePlan buildMinePlan(ServerLevel level, VillageSavedData.Village village,
                                          BlockPos origin, Direction direction) {
        if (!isSafeMineSurface(level, origin) || !isSafeMineSegment(level, origin, direction)) return null;
        List<BlockPos> route = new ArrayList<>();
        route.add(origin.immutable());
        BlockPos cursor = origin;
        int soilBlocks = 0;
        int stoneBlocks = 0;
        int emptySteps = 0;

        // Extend one safe stair step at a time. Stop as soon as the tunnel has
        // crossed enough soil and reached a stone/ore face; do not dig deeper
        // than necessary just to satisfy a fixed depth.
        for (int depth = 1; depth <= MINE_MAX_DEPTH; depth++) {
            cursor = cursor.relative(direction).below();
            if (!level.hasChunkAt(cursor)
                    || !isSafeTunnelStep(level, cursor)
                    || !isSafeMineSegment(level, cursor, direction)
                    || nearVillagePoi(level, cursor, 12)) return null;

            BlockPos upper = cursor.above();
            BlockState lowerState = level.getBlockState(cursor);
            BlockState upperState = level.getBlockState(upper);
            boolean lowerAir = lowerState.isAir();
            boolean upperAir = upperState.isAir();
            if (lowerAir && upperAir) emptySteps++;
            if (emptySteps > VillageJobPolicy.MINER_MAX_EMPTY_STEPS) return null;

            if (!lowerAir) {
                if (isSoilBlock(lowerState)) soilBlocks++;
                else if (isMineable(level, cursor, lowerState)) stoneBlocks++;
                else return null;
            }
            if (!upperAir) {
                if (isSoilBlock(upperState)) soilBlocks++;
                else if (isMineable(level, upper, upperState)) stoneBlocks++;
                else return null;
            }
            route.add(cursor.immutable());

            if (depth < MINE_MIN_DEPTH) continue;
            BlockPos target = cursor.relative(direction);
            if (!level.hasChunkAt(target)
                    || !isMineable(level, target, level.getBlockState(target))
                    || !isSafeTunnelStep(level, target)
                    || !isSafeMineSegment(level, target, direction)
                    || !level.getFluidState(target).isEmpty()
                    || nearVillagePoi(level, target, 12)
                    || !VillageJobPolicy.isValidMinePlan(
                            depth, soilBlocks, stoneBlocks + 1, emptySteps)) continue;
            return new MinePlan(List.copyOf(route), target.immutable(), direction);
        }
        return null;
    }


    /**
     * Validates an entrance/gallery cross-section: three blocks wide and three
     * blocks high, with an intact natural floor under every walking lane.
     */
    private static boolean isSafeMineSegment(ServerLevel level, BlockPos feet, Direction direction) {
        if (direction == null) return false;
        Direction side = direction.getClockWise();
        int halfWidth = VillageJobPolicy.MINER_ENTRANCE_WIDTH / 2;
        for (int offset = -halfWidth; offset <= halfWidth; offset++) {
            BlockPos lane = feet.relative(side, offset);
            if (!level.hasChunkAt(lane) || !level.hasChunkAt(lane.below())
                    || !isSafeNaturalFloor(level, lane.below())) return false;
            for (int height = 0; height < VillageJobPolicy.MINER_ENTRANCE_HEIGHT; height++) {
                BlockPos clear = lane.above(height);
                if (!level.hasChunkAt(clear) || !level.getFluidState(clear).isEmpty()
                        || level.getBlockEntity(clear) != null) return false;
                BlockState state = level.getBlockState(clear);
                if (isMinePassable(state)) continue;
                if (!isExcavatableOrAir(level, clear) || isGravityBlock(state)) return false;
            }
        }
        return true;
    }

    /** Clears the validated 3×3 cross-section while retaining its floor. */
    private static boolean clearMineSegment(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, Villager villager,
                                            BlockPos feet, Direction direction) {
        if (!isSafeMineSegment(level, feet, direction)) return false;
        Direction side = direction.getClockWise();
        Map<BlockPos, List<ItemStack>> planned = new LinkedHashMap<>();
        List<ItemStack> allDrops = new ArrayList<>();
        int halfWidth = VillageJobPolicy.MINER_ENTRANCE_WIDTH / 2;
        for (int offset = -halfWidth; offset <= halfWidth; offset++) {
            BlockPos lane = feet.relative(side, offset);
            for (int height = 0; height < VillageJobPolicy.MINER_ENTRANCE_HEIGHT; height++) {
                BlockPos pos = lane.above(height);
                BlockState state = level.getBlockState(pos);
                if (isMinePassable(state)) continue;
                List<ItemStack> drops = Block.getDrops(
                        state, level, pos, level.getBlockEntity(pos), villager, villager.getMainHandItem());
                planned.put(pos.immutable(), drops);
                allDrops.addAll(drops);
            }
        }
        if (!canStoreDrops(village, allDrops)) return false;

        int cleared = 0;
        for (Map.Entry<BlockPos, List<ItemStack>> entry : planned.entrySet()) {
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos)) return false;
            BlockState state = level.getBlockState(pos);
            if (isMinePassable(state) || level.getBlockEntity(pos) != null
                    || !level.getFluidState(pos).isEmpty() || isGravityBlock(state)) return false;
            if (level.destroyBlock(pos, false, villager)) {
                addDropsToVillageStock(data, village, entry.getValue());
                level.levelEvent(2001, pos, Block.getId(state));
                cleared++;
            }
        }
        if (cleared > 0) villager.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    private static boolean isSafeMineSurface(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        BlockPos head = feet.above();
        return level.hasChunkAt(feet) && level.hasChunkAt(floor) && level.hasChunkAt(head)
                && level.getBlockState(feet).isAir()
                && level.getBlockState(head).isAir()
                && level.getFluidState(feet).isEmpty()
                && level.getFluidState(head).isEmpty()
                && isSafeNaturalFloor(level, floor)
                && isHazardFree(level, feet);
    }

    private static boolean isSafeTunnelStep(ServerLevel level, BlockPos feet) {
        BlockPos upper = feet.above();
        BlockPos ceiling = upper.above();
        BlockPos floor = feet.below();
        if (!level.hasChunkAt(feet) || !level.hasChunkAt(upper)
                || !level.hasChunkAt(ceiling) || !level.hasChunkAt(floor)) return false;
        if (!isExcavatableOrAir(level, feet) || !isExcavatableOrAir(level, upper)
                || !isSafeNaturalFloor(level, floor)) return false;
        BlockState ceilingState = level.getBlockState(ceiling);
        if (!level.getFluidState(ceiling).isEmpty() || level.getBlockEntity(ceiling) != null
                || isGravityBlock(ceilingState)) return false;
        return isHazardFree(level, feet);
    }

    private static boolean isExcavatableOrAir(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return isMinePassable(state) || isSoilBlock(state) || isMineable(level, pos, state);
    }

    private static boolean isSoilBlock(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD) || state.is(Blocks.CLAY);
    }

    private static boolean isSafeNaturalFloor(ServerLevel level, BlockPos floor) {
        BlockState state = level.getBlockState(floor);
        return level.getFluidState(floor).isEmpty() && level.getBlockEntity(floor) == null
                && state.isFaceSturdy(level, floor, Direction.UP)
                && (state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                    || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                    || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MYCELIUM)
                    || state.is(Blocks.MUD) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                    || state.is(Blocks.CLAY));
    }

    private static boolean isGravityBlock(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL);
    }

    private static boolean isHazardFree(ServerLevel level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.hasChunkAt(pos) || !level.getFluidState(pos).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    private static void saveMineRoute(CompoundTag tag, MinePlan plan) {
        ListTag route = new ListTag();
        for (BlockPos pos : plan.route()) route.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
        tag.put(MINE_ROUTE_KEY, route);
        tag.putLong(MINE_TARGET_KEY, plan.target().asLong());
        tag.putInt(MINE_DIRECTION_KEY, plan.direction().get2DDataValue());
        tag.putInt(MINE_INDEX_KEY, 0);
        tag.putInt(MINE_TRIP_BLOCKS_KEY, 0);
        tag.putInt(MINE_LAST_TORCH_INDEX_KEY, -1);
        tag.putBoolean(MINE_ACTIVE_KEY, true);
        tag.putBoolean(MINE_RETURNING_KEY, false);
        tag.putBoolean(MINE_EXHAUSTED_KEY, false);
        tag.remove(TARGET_KEY);
        tag.remove(APPROACH_KEY);
    }

    private static List<BlockPos> readMineRoute(CompoundTag tag) {
        List<BlockPos> route = new ArrayList<>();
        if (!tag.contains(MINE_ROUTE_KEY, Tag.TAG_LIST)) return route;
        ListTag values = tag.getList(MINE_ROUTE_KEY, Tag.TAG_LONG);
        if (values.size() > VillageJobPolicy.MINER_MAX_ROUTE_CELLS) return route;
        for (int i = 0; i < values.size(); i++) route.add(BlockPos.of(((LongTag) values.get(i)).getAsLong()));
        return route;
    }

    private static void clearMineRoute(CompoundTag tag) {
        tag.remove(MINE_ACTIVE_KEY);
        tag.remove(MINE_ROUTE_KEY);
        tag.remove(MINE_TARGET_KEY);
        tag.remove(MINE_INDEX_KEY);
        tag.remove(MINE_RETURNING_KEY);
        tag.remove(MINE_DIRECTION_KEY);
        tag.remove(MINE_EXHAUSTED_KEY);
        tag.remove(MINE_TRIP_BLOCKS_KEY);
        tag.remove(MINE_LAST_TORCH_INDEX_KEY);
        tag.remove(MINE_NEXT_DIG_KEY);
    }

    private static Direction readMineDirection(CompoundTag tag, List<BlockPos> route) {
        if (tag.contains(MINE_DIRECTION_KEY)) {
            int stored = tag.getInt(MINE_DIRECTION_KEY);
            for (Direction direction : HORIZONTAL) {
                if (direction.get2DDataValue() == stored) return direction;
            }
        }
        // Compatibility: a saved 1.8 route did not store its direction separately.
        if (route == null || route.size() < 2) return null;
        BlockPos first = route.get(0);
        BlockPos second = route.get(1);
        for (Direction direction : HORIZONTAL) {
            if (second.getX() - first.getX() == direction.getStepX()
                    && second.getZ() - first.getZ() == direction.getStepZ()) {
                tag.putInt(MINE_DIRECTION_KEY, direction.get2DDataValue());
                return direction;
            }
        }
        return null;
    }

    private static boolean sameChunk(BlockPos first, BlockPos second) {
        return (first.getX() >> 4) == (second.getX() >> 4)
                && (first.getZ() >> 4) == (second.getZ() >> 4);
    }

    private static boolean isMineTorch(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH);
    }

    private static boolean isMinePassable(BlockState state) {
        return state.isAir() || isMineTorch(state);
    }

    private static boolean atMineCell(Villager villager, BlockPos pos) {
        double dx = villager.getX() - (pos.getX() + 0.5D);
        double dz = villager.getZ() - (pos.getZ() + 0.5D);
        return Math.abs(villager.getY() - pos.getY()) <= 0.8D
                && dx * dx + dz * dz <= 1.21D;
    }

    private static boolean isWalkableMineCell(ServerLevel level, BlockPos feet) {
        return level.hasChunkAt(feet) && level.hasChunkAt(feet.above())
                && level.hasChunkAt(feet.below())
                && isMinePassable(level.getBlockState(feet))
                && isMinePassable(level.getBlockState(feet.above()))
                && level.getFluidState(feet).isEmpty()
                && level.getFluidState(feet.above()).isEmpty()
                && isSafeNaturalFloor(level, feet.below());
    }

    private static boolean moveToMineCell(Villager villager, BlockPos destination, double speed) {
        if (!villager.getNavigation().isDone()) return true;
        var path = villager.getNavigation().createPath(destination, 0);
        if (path == null || !path.canReach()) return false;
        villager.getNavigation().moveTo(path, speed);
        return true;
    }

    private static void placeMineTorch(ServerLevel level, VillageSavedData data,
                                        VillageSavedData.Village village, Villager villager,
                                        BlockPos feet, Direction tunnelDirection,
                                        int routeIndex, int routeSize, CompoundTag tag) {
        if (!VillageJobPolicy.shouldPlaceMineTorch(routeIndex, routeSize)
                || routeIndex <= tag.getInt(MINE_LAST_TORCH_INDEX_KEY)) return;

        // Put the torch on the gallery's inner edge. The supporting block is one
        // block farther out than the 3-wide excavation, so later clearing won't remove it.
        if (tunnelDirection == null) return;

        Direction side = tunnelDirection.getClockWise();
        for (Direction wallSide : new Direction[]{side, side.getOpposite()}) {
            BlockPos torchPos = feet.relative(wallSide);
            BlockPos supportPos = torchPos.relative(wallSide);
            if (!level.hasChunkAt(torchPos) || !level.hasChunkAt(supportPos)
                    || level.getBlockEntity(torchPos) != null) continue;
            BlockState atTorch = level.getBlockState(torchPos);
            if (atTorch.is(Blocks.WALL_TORCH)) {
                tag.putInt(MINE_LAST_TORCH_INDEX_KEY, routeIndex);
                return;
            }
            // Older saves may already have a standing torch in this wall cell.
            // Reuse it and convert it to a wall torch instead of treating it as finished.
            boolean reuseStandingTorch = atTorch.is(Blocks.TORCH);
            if (!reuseStandingTorch && !atTorch.isAir() && !atTorch.canBeReplaced()) continue;

            BlockState supportState = level.getBlockState(supportPos);
            if (!supportState.isFaceSturdy(level, supportPos, wallSide.getOpposite())) continue;

            BlockState torch = Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, wallSide.getOpposite());
            if (!torch.canSurvive(level, torchPos)) continue;
            boolean usedVillageStock = false;
            boolean usedTorchReserve = false;
            if (!reuseStandingTorch) {
                usedVillageStock = VillageStockManager.consume(
                        level, data, village, "minecraft:torch", 1);
                if (!usedVillageStock) {
                    int reserve = Math.max(0, tag.getInt(MINE_TORCH_RESERVE_KEY));
                    if (reserve <= 0) continue;
                    tag.putInt(MINE_TORCH_RESERVE_KEY, reserve - 1);
                    usedTorchReserve = true;
                }
            }
            if (level.setBlock(torchPos, torch, Block.UPDATE_ALL)) {
                tag.putInt(MINE_LAST_TORCH_INDEX_KEY, routeIndex);
                villager.swing(InteractionHand.MAIN_HAND);
                return;
            }
            if (usedTorchReserve) {
                tag.putInt(MINE_TORCH_RESERVE_KEY,
                        tag.getInt(MINE_TORCH_RESERVE_KEY) + 1);
            } else if (usedVillageStock) {
                village.addStock("minecraft:torch", 1);
                data.markChanged();
            }
            return;
        }

        // Never put a torch on the floor where the widened tunnel can break it.
    }

    /**
     * Mine the block that advances the tunnel, plus a small connected ore cluster
     * visible in the 3x2 face around it. The bounded scan never crosses chunks or
     * removes floor blocks, gravity blocks, fluids or block entities.
     */
    private static int mineMinerFace(ServerLevel level, VillageSavedData data,
                                     VillageSavedData.Village village, Villager villager,
                                     BlockPos target, Direction direction) {
        BlockState targetState = level.getBlockState(target);
        if (!isMineable(level, target, targetState)) return 0;

        List<BlockPos> selected = new ArrayList<>();
        Set<BlockPos> selectedSet = new HashSet<>();
        List<BlockPos> seeds = new ArrayList<>();
        seeds.add(target);
        seeds.add(target.above());
        Direction left = direction.getClockWise();
        Direction right = direction.getCounterClockWise();
        seeds.add(target.relative(left));
        seeds.add(target.relative(right));
        seeds.add(target.relative(left).above());
        seeds.add(target.relative(right).above());

        for (BlockPos seed : seeds) {
            if (!level.hasChunkAt(seed)) continue;
            String family = oreFamily(level.getBlockState(seed));
            if (family == null) continue;
            collectOreVein(level, target, seed, family, selected, selectedSet);
            if (selected.size() >= VillageJobPolicy.MINER_MAX_ORE_VEIN_BLOCKS) break;
        }
        if (selectedSet.add(target.immutable())) selected.add(target.immutable());

        Map<BlockPos, List<ItemStack>> plannedDrops = new LinkedHashMap<>();
        List<ItemStack> allDrops = new ArrayList<>();
        ItemStack pickaxe = villager.getMainHandItem();
        for (BlockPos pos : selected) {
            if (!level.hasChunkAt(pos) || !isSafeOreFaceBlock(level, pos)
                    || !isMineable(level, pos, level.getBlockState(pos))) continue;
            BlockState state = level.getBlockState(pos);
            List<ItemStack> drops = Block.getDrops(
                    state, level, pos, level.getBlockEntity(pos), villager, pickaxe);
            if (drops.isEmpty()) continue;
            plannedDrops.put(pos.immutable(), drops);
            allDrops.addAll(drops);
        }
        if (plannedDrops.isEmpty() || !canStoreDrops(village, allDrops)) return 0;

        int mined = 0;
        for (Map.Entry<BlockPos, List<ItemStack>> entry : plannedDrops.entrySet()) {
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!isMineable(level, pos, state)
                    || level.getBlockEntity(pos) != null
                    || !level.getFluidState(pos).isEmpty()) continue;
            if (level.destroyBlock(pos, false, villager)) {
                addDropsToVillageStock(data, village, entry.getValue());
                level.levelEvent(2001, pos, Block.getId(state));
                mined++;
            }
        }
        if (mined > 0) villager.swing(InteractionHand.MAIN_HAND);
        return mined;
    }

    private static void collectOreVein(ServerLevel level, BlockPos face, BlockPos seed,
                                       String family, List<BlockPos> selected,
                                       Set<BlockPos> selectedSet) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(seed);
        visited.add(seed.immutable());
        while (!queue.isEmpty()
                && selected.size() < VillageJobPolicy.MINER_MAX_ORE_VEIN_BLOCKS) {
            BlockPos pos = queue.removeFirst();
            if (!level.hasChunkAt(pos) || !isInsideMineFace(face, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!family.equals(oreFamily(state)) || !isSafeOreFaceBlock(level, pos)
                    || !isMineable(level, pos, state)) continue;
            if (selectedSet.add(pos.immutable())) selected.add(pos.immutable());
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (isInsideMineFace(face, next) && visited.add(next.immutable())
                        && level.hasChunkAt(next)) {
                    queue.addLast(next);
                }
            }
        }
    }

    private static boolean isInsideMineFace(BlockPos face, BlockPos pos) {
        return sameChunk(face, pos)
                && pos.getY() >= face.getY() && pos.getY() <= face.getY() + 1
                && Math.abs(pos.getX() - face.getX()) <= 1
                && Math.abs(pos.getZ() - face.getZ()) <= 1;
    }

    private static String oreFamily(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null || !"minecraft".equals(id.getNamespace())) return null;
        String path = id.getPath();
        if (!path.endsWith("_ore")) return null;
        if (path.startsWith("deepslate_")) path = path.substring("deepslate_".length());
        if (path.startsWith("nether_")) path = path.substring("nether_".length());
        return path;
    }

    private static boolean isSafeOreFaceBlock(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockPos aboveTwo = above.above();
        if (!level.hasChunkAt(pos) || !level.hasChunkAt(above) || !level.hasChunkAt(aboveTwo)
                || level.getBlockEntity(pos) != null
                || !level.getFluidState(pos).isEmpty()
                || !level.getFluidState(above).isEmpty()
                || isGravityBlock(level.getBlockState(above))
                || isGravityBlock(level.getBlockState(aboveTwo))) return false;
        return true;
    }

    private static boolean appendMineProgress(ServerLevel level, VillageSavedData.Village village,
                                              CompoundTag tag, List<BlockPos> route,
                                              BlockPos minedTarget, Direction direction) {
        if (route.isEmpty() || route.size() >= VillageJobPolicy.MINER_MAX_ROUTE_CELLS
                || !level.hasChunkAt(minedTarget)
                || !isSafeTunnelStep(level, minedTarget)
                || !isSafeMineSegment(level, minedTarget, direction)
                || nearVillagePoi(level, minedTarget, 12)) return false;

        route.add(minedTarget.immutable());
        ListTag savedRoute = new ListTag();
        for (BlockPos pos : route) savedRoute.add(LongTag.valueOf(pos.asLong()));
        tag.put(MINE_ROUTE_KEY, savedRoute);

        BlockPos nextTarget = minedTarget.relative(direction);
        if (!level.hasChunkAt(nextTarget)
                || !isSafeTunnelStep(level, nextTarget)
                || !isSafeMineSegment(level, nextTarget, direction)
                || !isMineable(level, nextTarget, level.getBlockState(nextTarget))
                || nearVillagePoi(level, nextTarget, 12)) {
            tag.remove(MINE_TARGET_KEY);
            return false;
        }
        tag.putLong(MINE_TARGET_KEY, nextTarget.asLong());
        return true;
    }

    private static boolean digTunnelBlock(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village village, Villager villager,
                                          BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (isMinePassable(state)) return true;
        if (!isExcavatableOrAir(level, pos) || level.getBlockEntity(pos) != null
                || !level.getFluidState(pos).isEmpty() || isGravityBlock(state)) return false;
        List<ItemStack> drops = Block.getDrops(state, level, pos,
                level.getBlockEntity(pos), villager, villager.getMainHandItem());
        if (!canStoreDrops(village, drops) || !level.destroyBlock(pos, false, villager)) return false;
        addDropsToVillageStock(data, village, drops);
        villager.swing(InteractionHand.MAIN_HAND);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }

    private static void finishMineTrip(ServerLevel level, VillageSavedData data,
                                       VillageSavedData.Village village, Villager villager,
                                       SimpleContainer cargo) {
        CompoundTag tag = villager.getPersistentData();
        tag.remove(MINE_PATH_FAILS_KEY);
        tag.putBoolean(MINE_ACTIVE_KEY, false);
        tag.putBoolean(MINE_RETURNING_KEY, false);
        tag.putInt(MINE_INDEX_KEY, 0);
        tag.putInt(MINE_TRIP_BLOCKS_KEY, 0);
        villager.getNavigation().stop();
        writeCargo(villager, cargo);
        if (!cargo.isEmpty()) deliverToVillageStorage(level, data, village, villager, cargo);
    }

    private static boolean isValidWorkTarget(ServerLevel level, VillageSavedData.Village village,
                                             String role, BlockPos pos) {
        double distanceSquared = pos.distSqr(village.center());
        if (distanceSquared > 48L * 48L) return false;
        if (VillageJobPolicy.MINER.equals(role) && distanceSquared < 144L) return false;
        if (VillageJobPolicy.FORESTER.equals(role)
                && !VillageJobPolicy.isForesterTreeInWorkArea(distanceSquared)) return false;
        BlockState state = level.getBlockState(pos);
        boolean resource = VillageJobPolicy.MINER.equals(role)
                ? isMineable(level, pos, state) : isTreeRoot(level, pos, state);
        return resource && !nearVillagePoi(level, pos, 6);
    }

    private static WorkTarget findWorkTarget(ServerLevel level, VillageSavedData.Village village,
                                             Villager villager, String role) {
        int radius = VillageJobPolicy.MINER.equals(role) ? 14
                : VillageJobPolicy.FORESTER.equals(role) ? 26 : 18;
        int minY = VillageJobPolicy.MINER.equals(role) ? -8 : -4;
        int maxY = VillageJobPolicy.MINER.equals(role) ? 8 : 8;
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos origin = villager.blockPosition();
        CompoundTag jobTag = villager.getPersistentData();
        long skippedTree = jobTag.getLong("vr_forester_skip_tree");
        boolean skipTreeActive = VillageJobPolicy.FORESTER.equals(role)
                && level.getGameTime() < jobTag.getLong("vr_forester_skip_until");
        if (VillageJobPolicy.FORESTER.equals(role) && !skipTreeActive) {
            jobTag.remove("vr_forester_skip_tree");
            jobTag.remove("vr_forester_skip_until");
        }
        for (int x = -radius; x <= radius; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    BlockPos pos = origin.offset(x, y, z);
                    if (skipTreeActive && pos.asLong() == skippedTree) continue;
                    if (!level.hasChunkAt(pos) || !isValidWorkTarget(level, village, role, pos)) continue;
                    candidates.add(pos.immutable());
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(pos -> villager.distanceToSqr(
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)));
        int checked = 0;
        for (BlockPos candidate : candidates) {
            if (checked++ >= 12) break;
            BlockPos approach = findApproach(level, villager, candidate);
            if (approach != null) return new WorkTarget(candidate, approach);
        }
        return null;
    }

    private static BlockPos findApproach(ServerLevel level, Villager villager, BlockPos target) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction direction : HORIZONTAL) {
            BlockPos candidate = target.relative(direction);
            BlockPos floor = candidate.below();
            if (!level.hasChunkAt(candidate) || !level.hasChunkAt(floor)
                    || !level.getFluidState(candidate).isEmpty()
                    || !level.getBlockState(candidate).getCollisionShape(level, candidate).isEmpty()
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
            double distance = villager.distanceToSqr(candidate.getX() + 0.5D,
                    candidate.getY(), candidate.getZ() + 0.5D);
            if (distance < bestDistance) {
                var path = villager.getNavigation().createPath(candidate, 0);
                if (path != null && path.canReach()) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    private static boolean isMineable(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || level.getBlockEntity(pos) != null
                || !level.getFluidState(pos).isEmpty()
                || state.getDestroySpeed(level, pos) <= 0.0F) return false;
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null || !"minecraft".equals(id.getNamespace())) return false;
        String path = id.getPath();
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || STONE_BLOCKS.contains(path) || path.endsWith("_ore");
    }

    private static boolean isTreeRoot(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS) || level.getBlockEntity(pos) != null
                || !isTreeHarvestRegionLoaded(level, pos)) return false;
        BlockPos below = pos.below();
        if (!level.hasChunkAt(below) || level.getBlockState(below).is(BlockTags.LOGS)
                || !isNaturalTreeSoil(level.getBlockState(below))
                || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        // A 2x2 trunk has several ground-level logs. Select only its canonical
        // north-west root so the same oversized tree is not tried four times.
        for (Direction direction : HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            if (!level.hasChunkAt(neighbor) || !level.getBlockState(neighbor).is(BlockTags.LOGS)) continue;
            BlockPos neighborFloor = neighbor.below();
            if (!level.hasChunkAt(neighborFloor)
                    || !isNaturalTreeSoil(level.getBlockState(neighborFloor))) continue;
            if (neighbor.getX() < pos.getX()
                    || neighbor.getX() == pos.getX() && neighbor.getZ() < pos.getZ()) return false;
        }
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y <= 15; y++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos leaf = pos.offset(x, y, z);
                    if (level.hasChunkAt(leaf) && level.getBlockState(leaf).is(BlockTags.LEAVES)) return true;
                }
            }
        }
        return false;
    }

    /**
     * The bounded breadth-first scan must have seen every face-connected log.
     * If a trunk/branch continues beyond our safe radius or into an unloaded
     * neighbour chunk, leave the tree untouched rather than felling half of it.
     */
    private static boolean isTreeFullyCollected(ServerLevel level, List<BlockPos> logs) {
        Set<BlockPos> knownLogs = new HashSet<>(logs);
        for (BlockPos log : logs) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = log.relative(direction);
                if (!level.hasChunkAt(neighbor)) return false;
                if (level.getBlockState(neighbor).is(BlockTags.LOGS)
                        && !knownLogs.contains(neighbor)) return false;
            }
        }
        return true;
    }

    private static boolean isNaturalTreeSoil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD) || state.is(Blocks.CLAY);
    }

    /** Do not fell only half a tree because its canopy crosses an unloaded chunk. */
    private static boolean isTreeHarvestRegionLoaded(ServerLevel level, BlockPos root) {
        for (int dx : new int[]{-4, 4}) {
            for (int dz : new int[]{-4, 4}) {
                if (!level.hasChunkAt(root.offset(dx, 0, dz))
                        || !level.hasChunkAt(root.offset(dx, 15, dz))) return false;
            }
        }
        return true;
    }

    private static boolean mineBlock(ServerLevel level, Villager villager,
                                     BlockPos pos, SimpleContainer cargo) {
        BlockState state = level.getBlockState(pos);
        if (!isMineable(level, pos, state)) return false;
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos),
                villager, villager.getMainHandItem());
        if (drops.isEmpty() || !canFit(cargo, drops)) return false;
        if (!level.destroyBlock(pos, false, villager)) return false;
        addDrops(cargo, drops);
        villager.swing(InteractionHand.MAIN_HAND);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }

    private static boolean chopTree(ServerLevel level, Villager villager,
                                    BlockPos root, SimpleContainer cargo) {
        if (!isTreeRoot(level, root, level.getBlockState(root))
                || !isTreeHarvestRegionLoaded(level, root)) return false;
        List<BlockPos> logs = collectTreeLogs(level, root);
        if (!VillageJobPolicy.isHarvestableTree(logs.size())
                || !isTreeFullyCollected(level, logs)) return false;

        // Fell the connected trunk and branches. Harvest only a small sample of
        // leaves for vanilla sapling/fruit loot; the remaining canopy decays
        // naturally instead of overflowing the worker's nine-slot pack.
        List<BlockPos> leaves = collectNearbyLeaves(level, logs, root);
        Map<BlockPos, List<ItemStack>> dropsByBlock = new HashMap<>();
        List<ItemStack> plannedDrops = new ArrayList<>();
        ItemStack axe = villager.getMainHandItem();
        for (BlockPos pos : logs) {
            BlockState state = level.getBlockState(pos);
            List<ItemStack> blockDrops = Block.getDrops(
                    state, level, pos, level.getBlockEntity(pos), villager, axe);
            dropsByBlock.put(pos, blockDrops);
            plannedDrops.addAll(blockDrops);
        }
        for (BlockPos pos : leaves) {
            BlockState state = level.getBlockState(pos);
            List<ItemStack> blockDrops = Block.getDrops(
                    state, level, pos, level.getBlockEntity(pos), villager, ItemStack.EMPTY);
            dropsByBlock.put(pos, blockDrops);
            plannedDrops.addAll(blockDrops);
        }

        boolean hasSapling = plannedDrops.stream().anyMatch(VillagerJobsManager::isSaplingDrop);
        Item bonusSapling = !hasSapling && level.random.nextInt(3) == 0
                ? saplingForLog(level.getBlockState(root)) : Items.AIR;
        if (bonusSapling != Items.AIR) plannedDrops.add(new ItemStack(bonusSapling));
        if (plannedDrops.isEmpty() || !canFit(cargo, plannedDrops)) return false;

        // Validate every log again before changing the world. Leaves not in the
        // sample are intentionally left for vanilla leaf decay and sapling drops.
        for (BlockPos pos : logs) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.LOGS)
                    || level.getBlockEntity(pos) != null) return false;
        }
        for (BlockPos pos : leaves) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.LEAVES)) return false;
        }

        // Add loot only for blocks that were actually removed. This avoids
        // duplicating items if a protection event prevents a particular break.
        List<ItemStack> actualDrops = new ArrayList<>();
        boolean felledAtLeastOneLog = false;
        for (BlockPos pos : logs) {
            BlockState state = level.getBlockState(pos);
            if (level.destroyBlock(pos, false, villager)) {
                actualDrops.addAll(dropsByBlock.getOrDefault(pos, List.of()));
                level.levelEvent(2001, pos, Block.getId(state));
                felledAtLeastOneLog = true;
            }
        }
        // Do not touch the canopy until at least part of the actual trunk was
        // removed. This avoids collateral leaf removal when protection cancels logs.
        if (!felledAtLeastOneLog) return false;
        for (BlockPos pos : leaves) {
            BlockState state = level.getBlockState(pos);
            if (level.destroyBlock(pos, false, villager)) {
                actualDrops.addAll(dropsByBlock.getOrDefault(pos, List.of()));
                level.levelEvent(2001, pos, Block.getId(state));
            }
        }
        if (bonusSapling != Items.AIR) actualDrops.add(new ItemStack(bonusSapling));
        addDrops(cargo, actualDrops);
        villager.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    private static boolean isSaplingDrop(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock().defaultBlockState().is(BlockTags.SAPLINGS);
    }

    private static Item saplingForLog(BlockState log) {
        var id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        if (id == null || !"minecraft".equals(id.getNamespace())) return Items.AIR;
        String name = id.getPath().replace("stripped_", "");
        if (name.contains("mangrove")) return Items.MANGROVE_PROPAGULE;
        if (name.contains("cherry")) return Items.CHERRY_SAPLING;
        if (name.contains("dark_oak")) return Items.DARK_OAK_SAPLING;
        if (name.contains("acacia")) return Items.ACACIA_SAPLING;
        if (name.contains("jungle")) return Items.JUNGLE_SAPLING;
        if (name.contains("birch")) return Items.BIRCH_SAPLING;
        if (name.contains("spruce")) return Items.SPRUCE_SAPLING;
        if (name.contains("oak")) return Items.OAK_SAPLING;
        return Items.AIR;
    }

    private static List<BlockPos> collectTreeLogs(ServerLevel level, BlockPos root) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(root);
        visited.add(root);
        while (!queue.isEmpty() && result.size() <= MAX_TREE_LOGS) {
            BlockPos current = queue.removeFirst();
            if (!level.hasChunkAt(current) || !level.getBlockState(current).is(BlockTags.LOGS)) continue;
            result.add(current);
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                if (next.getY() < root.getY() || next.getY() > root.getY() + 16
                        || Math.abs(next.getX() - root.getX()) > 4
                        || Math.abs(next.getZ() - root.getZ()) > 4
                        || !visited.add(next) || !level.hasChunkAt(next)) continue;
                if (level.getBlockState(next).is(BlockTags.LOGS)) queue.addLast(next);
            }
        }
        return result;
    }

    private static List<BlockPos> collectNearbyLeaves(ServerLevel level, List<BlockPos> logs, BlockPos root) {
        List<BlockPos> leaves = new ArrayList<>();
        for (int x = -4; x <= 4 && leaves.size() < MAX_TREE_LEAF_SAMPLES; x++) {
            for (int y = 0; y <= 15 && leaves.size() < MAX_TREE_LEAF_SAMPLES; y++) {
                for (int z = -4; z <= 4 && leaves.size() < MAX_TREE_LEAF_SAMPLES; z++) {
                    BlockPos pos = root.offset(x, y, z);
                    if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.LEAVES)) continue;
                    boolean nearTrunk = false;
                    for (BlockPos log : logs) {
                        if (log.distSqr(pos) <= 16.0D) {
                            nearTrunk = true;
                            break;
                        }
                    }
                    if (nearTrunk) leaves.add(pos.immutable());
                }
            }
        }
        return leaves;
    }

    private static boolean canFit(SimpleContainer cargo, List<ItemStack> drops) {
        SimpleContainer test = new SimpleContainer(CARGO_SLOTS);
        for (int i = 0; i < CARGO_SLOTS; i++) test.setItem(i, cargo.getItem(i).copy());
        for (ItemStack drop : drops) {
            if (!drop.isEmpty() && !test.addItem(drop.copy()).isEmpty()) return false;
        }
        return true;
    }

    private static void addDrops(SimpleContainer cargo, List<ItemStack> drops) {
        for (ItemStack drop : drops) if (!drop.isEmpty()) cargo.addItem(drop.copy());
    }

    private static SimpleContainer readCargo(Villager villager) {
        SimpleContainer cargo = new SimpleContainer(CARGO_SLOTS);
        ListTag list = villager.getPersistentData().getList(CARGO_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getByte("Slot") & 255;
            if (slot < CARGO_SLOTS) {
                ItemStack stack = ItemStack.of(entry);
                if (!stack.isEmpty()) cargo.setItem(slot, stack);
            }
        }
        return cargo;
    }

    private static void writeCargo(Villager villager, SimpleContainer cargo) {
        ListTag list = new ListTag();
        for (int i = 0; i < CARGO_SLOTS; i++) {
            ItemStack stack = cargo.getItem(i);
            if (stack.isEmpty()) continue;
            CompoundTag entry = stack.save(new CompoundTag());
            entry.putByte("Slot", (byte) i);
            list.add(entry);
        }
        if (list.isEmpty()) villager.getPersistentData().remove(CARGO_KEY);
        else villager.getPersistentData().put(CARGO_KEY, list);
    }

    private static int occupiedSlots(SimpleContainer cargo) {
        int count = 0;
        for (int i = 0; i < cargo.getContainerSize(); i++) if (!cargo.getItem(i).isEmpty()) count++;
        return count;
    }

    private static int totalItems(SimpleContainer cargo) {
        int count = 0;
        for (int i = 0; i < cargo.getContainerSize(); i++) count += cargo.getItem(i).getCount();
        return count;
    }

    private static void deliverToVillageStorage(ServerLevel level, VillageSavedData data,
                                                VillageSavedData.Village village, Villager villager,
                                                SimpleContainer cargo) {
        if (level.getGameTime() < villager.getPersistentData().getLong("vr_job_next_delivery")) return;
        BlockPos closest = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : village.storageChests()) {
            if (!level.hasChunkAt(pos)) continue; // Never force-load a warehouse chunk.
            BlockState chestState = level.getBlockState(pos);
            if (!(chestState.getBlock() instanceof ChestBlock)
                    || !(level.getBlockEntity(pos) instanceof Container)) {
                village.removeStorageChest(pos);
                data.markChanged();
                continue;
            }
            // Do not race a player who currently has this chest menu open.
            if (chestState.hasProperty(BlockStateProperties.OPEN) && chestState.getValue(BlockStateProperties.OPEN)) continue;
            VillageStockManager.syncChest(level, data, village, pos);
            double distance = villager.distanceToSqr(pos.getX() + 0.5D,
                    pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (distance < bestDistance) {
                closest = pos;
                bestDistance = distance;
            }
        }
        if (closest == null) return; // No warehouse is marked; keep the cargo safe.

        if (bestDistance > 16.0D) {
            if (villager.getNavigation().isDone()) {
                var path = villager.getNavigation().createPath(closest, 0);
                if (path != null && path.canReach()) villager.getNavigation().moveTo(path, 0.85D);
                else villager.getPersistentData().putLong("vr_job_next_delivery", level.getGameTime() + 200L);
            }
            return;
        }

        Container container = (Container) level.getBlockEntity(closest);
        int insertedTotal = 0;
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null) continue;
            int capacity = Math.max(0, VillageEconomyPolicy.MAX_STOCK_PER_ITEM - village.stock(id.toString()));
            if (capacity <= 0) continue;
            ItemStack offered = stack.copy();
            offered.setCount(Math.min(stack.getCount(), capacity));
            int inserted = insertIntoContainer(container, offered);
            if (inserted > 0) {
                stack.shrink(inserted);
                village.addStock(id.toString(), inserted);
                insertedTotal += inserted;
            }
        }
        if (insertedTotal > 0) {
            container.setChanged();
            VillageStockManager.recordManagedChestChange(data, village, closest, container);
            data.markChanged();
        }
        writeCargo(villager, cargo);
        if (cargo.isEmpty()) {
            clearTarget(villager);
            villager.getNavigation().stop();
            villager.getPersistentData().remove("vr_job_next_delivery");
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                    3, 0.2D, 0.2D, 0.2D, 0.01D);
        } else {
            // A full chest must not cause a tight repeated inventory insertion loop.
            villager.getPersistentData().putLong("vr_job_next_delivery", level.getGameTime() + 100L);
        }
    }

    private static int insertIntoContainer(Container container, ItemStack source) {
        if (container == null || source == null || source.isEmpty()) return 0;
        int original = source.getCount();
        for (int slot = 0; slot < container.getContainerSize() && !source.isEmpty(); slot++) {
            if (!container.canPlaceItem(slot, source)) continue;
            ItemStack current = container.getItem(slot);
            if (current.isEmpty()) {
                int moved = Math.min(source.getCount(),
                        Math.min(source.getMaxStackSize(), container.getMaxStackSize()));
                ItemStack placed = source.copy();
                placed.setCount(moved);
                container.setItem(slot, placed);
                source.shrink(moved);
            } else if (ItemStack.isSameItemSameTags(current, source)) {
                int capacity = Math.min(current.getMaxStackSize(), container.getMaxStackSize())
                        - current.getCount();
                int moved = Math.min(Math.max(0, capacity), source.getCount());
                if (moved > 0) {
                    current.grow(moved);
                    source.shrink(moved);
                }
            }
        }
        return original - source.getCount();
    }

    private static boolean plantOneSapling(ServerLevel level, Villager villager, SimpleContainer cargo) {
        BlockPos origin = villager.blockPosition();
        for (int slot = 0; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) continue;
            BlockState sapling = blockItem.getBlock().defaultBlockState();
            if (!sapling.is(BlockTags.SAPLINGS)) continue;

            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        BlockPos soil = pos.below();
                        if (!level.hasChunkAt(pos) || !level.hasChunkAt(soil)
                                || !level.getBlockState(pos).isAir()
                                || nearVillagePoi(level, pos, 5)
                                || !isSuitableSaplingSoil(level, soil)
                                || !sapling.canSurvive(level, pos)) continue;
                        boolean tooCloseToTree = false;
                        for (int x = -2; x <= 2 && !tooCloseToTree; x++) {
                            for (int y = -1; y <= 3 && !tooCloseToTree; y++) {
                                for (int z = -2; z <= 2; z++) {
                                    BlockPos nearby = pos.offset(x, y, z);
                                    if (level.hasChunkAt(nearby)
                                            && (level.getBlockState(nearby).is(BlockTags.LOGS)
                                                || level.getBlockState(nearby).is(BlockTags.SAPLINGS))) {
                                        tooCloseToTree = true;
                                        break;
                                    }
                                }
                            }
                        }
                        if (tooCloseToTree) continue;
                        level.setBlock(pos, sapling, Block.UPDATE_ALL);
                        stack.shrink(1);
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                                2, 0.2D, 0.15D, 0.2D, 0.01D);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isSuitableSaplingSoil(ServerLevel level, BlockPos soil) {
        BlockState state = level.getBlockState(soil);
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.PODZOL);
    }

    private static boolean nearVillagePoi(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().getInRange(holder -> holder.is(PoiTypeTags.VILLAGE),
                pos, radius, PoiManager.Occupancy.ANY).findAny().isPresent();
    }

    private static void clearTarget(Villager villager) {
        villager.getPersistentData().remove(TARGET_KEY);
        villager.getPersistentData().remove(APPROACH_KEY);
    }

    private VillagerJobsManager() {}
}
