package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.villagers.VillagerConversation;
import com.villagereputation.villagers.VillagerIdentity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
    private static final int MAX_TREE_LOGS = 32;
    private static final int MAX_TREE_LEAVES = 36;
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
            int assigned = village.jobCount(role);
            while (assigned < slotsPerRole) {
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

        CompoundTag tag = villager.getPersistentData();
        if (!role.equals(tag.getString(ROLE_KEY))) tag.putString(ROLE_KEY, role);
        if (!tag.getBoolean("vr_job_appearance") || villager.tickCount % 200 == 0) {
            applyAppearance(villager, role);
        }
        if (VillagerConversation.isLocked(villager)) {
            tag.remove("vr_job_repair_active");
            return;
        }

        boolean workTime = VillageJobPolicy.isWorkTime(level.getDayTime());
        if (VillageJobPolicy.BUILDER.equals(role)) {
            if (workTime && data.restorationEnabled()) {
                VillageRepairManager.processForBuilder(level, data, village, villager);
            } else {
                tag.remove("vr_job_repair_active");
            }
            return;
        }

        SimpleContainer cargo = readCargo(villager);
        if (workTime && VillageJobPolicy.FORESTER.equals(role)
                && level.getGameTime() >= tag.getLong("vr_job_next_plant")) {
            tag.putLong("vr_job_next_plant", level.getGameTime() + 200L);
            if (plantOneSapling(level, villager, cargo)) {
                writeCargo(villager, cargo);
                return;
            }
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
            } else if (!cargo.isEmpty()) {
                // A full pack must be taken to storage before another target is selected.
                deliverToVillageStorage(level, data, village, villager, cargo);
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
            }
        }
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
            villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(profile.tool()));
            tag.putBoolean("vr_job_tool_owned", true);
        }
        villager.setCustomName(Component.literal(
                VillagerIdentity.name(villager) + " §8· §6" + profile.title()));
        villager.setCustomNameVisible(true);
        tag.putBoolean("vr_job_appearance", true);
    }

    private static JobProfile profile(String role) {
        return switch (role) {
            case VillageJobPolicy.MINER ->
                    new JobProfile("Шахтёр", VillagerProfession.TOOLSMITH, Items.IRON_PICKAXE);
            case VillageJobPolicy.FORESTER ->
                    new JobProfile("Лесник", VillagerProfession.FLETCHER, Items.IRON_AXE);
            case VillageJobPolicy.BUILDER ->
                    new JobProfile("Строитель", VillagerProfession.MASON, Items.IRON_SHOVEL);
            default -> null;
        };
    }

    private static String displayName(String role) {
        JobProfile profile = profile(role);
        return profile == null ? role : profile.title();
    }

    private static boolean isValidWorkTarget(ServerLevel level, VillageSavedData.Village village,
                                             String role, BlockPos pos) {
        if (pos.distSqr(village.center()) < 144.0D || pos.distSqr(village.center()) > 48L * 48L) return false;
        BlockState state = level.getBlockState(pos);
        boolean resource = VillageJobPolicy.MINER.equals(role)
                ? isMineable(level, pos, state) : isTreeRoot(level, pos, state);
        return resource && !nearVillagePoi(level, pos, 6);
    }

    private static WorkTarget findWorkTarget(ServerLevel level, VillageSavedData.Village village,
                                             Villager villager, String role) {
        int radius = VillageJobPolicy.MINER.equals(role) ? 14 : 18;
        int minY = VillageJobPolicy.MINER.equals(role) ? -8 : -4;
        int maxY = VillageJobPolicy.MINER.equals(role) ? 8 : 8;
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos origin = villager.blockPosition();
        for (int x = -radius; x <= radius; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    BlockPos pos = origin.offset(x, y, z);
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
                || state.getDestroySpeed(level, pos) <= 0.0F) return false;
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null || !"minecraft".equals(id.getNamespace())) return false;
        String path = id.getPath();
        return STONE_BLOCKS.contains(path) || path.endsWith("_ore");
    }

    private static boolean isTreeRoot(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS) || level.getBlockEntity(pos) != null) return false;
        BlockPos below = pos.below();
        if (!level.hasChunkAt(below) || level.getBlockState(below).is(BlockTags.LOGS)
                || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y <= 8; y++) {
                for (int z = -3; z <= 3; z++) {
                    BlockPos leaf = pos.offset(x, y, z);
                    if (level.hasChunkAt(leaf) && level.getBlockState(leaf).is(BlockTags.LEAVES)) return true;
                }
            }
        }
        return false;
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
        return true;
    }

    private static boolean chopTree(ServerLevel level, Villager villager,
                                    BlockPos root, SimpleContainer cargo) {
        if (!isTreeRoot(level, root, level.getBlockState(root))) return false;
        List<BlockPos> logs = collectTreeLogs(level, root);
        if (logs.size() < 2 || logs.size() > MAX_TREE_LOGS) return false;
        List<BlockPos> leaves = collectNearbyLeaves(level, logs, root);
        if (leaves.size() > MAX_TREE_LEAVES) return false;

        List<ItemStack> drops = new ArrayList<>();
        ItemStack axe = villager.getMainHandItem();
        for (BlockPos pos : logs) {
            BlockState state = level.getBlockState(pos);
            drops.addAll(Block.getDrops(state, level, pos, level.getBlockEntity(pos), villager, axe));
        }
        for (BlockPos pos : leaves) {
            BlockState state = level.getBlockState(pos);
            drops.addAll(Block.getDrops(state, level, pos, level.getBlockEntity(pos), villager, ItemStack.EMPTY));
        }
        if (drops.isEmpty() || !canFit(cargo, drops)) return false;

        // Only bounded trees are touched; an oversized tree is left completely intact.
        for (BlockPos pos : leaves) level.destroyBlock(pos, false, villager);
        for (BlockPos pos : logs) level.destroyBlock(pos, false, villager);
        addDrops(cargo, drops);
        return true;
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
        for (int x = -4; x <= 4 && leaves.size() <= MAX_TREE_LEAVES; x++) {
            for (int y = 0; y <= 9 && leaves.size() <= MAX_TREE_LEAVES; y++) {
                for (int z = -4; z <= 4 && leaves.size() <= MAX_TREE_LEAVES; z++) {
                    BlockPos pos = root.offset(x, y, z);
                    if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.LEAVES)) continue;
                    boolean nearTrunk = false;
                    for (BlockPos log : logs) {
                        if (log.distSqr(pos) <= 16.0D) {
                            nearTrunk = true;
                            break;
                        }
                    }
                    if (nearTrunk) leaves.add(pos);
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
            if (!(level.getBlockState(pos).getBlock() instanceof ChestBlock)
                    || !(level.getBlockEntity(pos) instanceof Container)) {
                village.removeStorageChest(pos);
                data.markChanged();
                continue;
            }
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
            int inserted = insertIntoContainer(container, stack);
            if (inserted > 0) {
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id != null) village.addStock(id.toString(), inserted);
                insertedTotal += inserted;
            }
        }
        if (insertedTotal > 0) {
            container.setChanged();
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
