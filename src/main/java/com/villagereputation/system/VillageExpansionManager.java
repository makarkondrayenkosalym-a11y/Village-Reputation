package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.villagers.VillagerIdentity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Gradually extends established villages with the original vanilla village buildings.
 * Only loaded, flat, natural terrain is considered; the manager never force-loads chunks.
 */
public final class VillageExpansionManager {
    private static final int MAX_ADDITIONAL_BUILDINGS = VillageExpansionPolicy.MAX_ADDITIONAL_BUILDINGS;
    private static final long EXPANSION_INTERVAL = VillageExpansionPolicy.EXPANSION_INTERVAL_TICKS;
    private static final int PLACEMENT_ATTEMPTS = VillageExpansionPolicy.PLACEMENT_ATTEMPTS;
    private static final long HOUSE_ATTEMPT_INTERVAL_TICKS = EXPANSION_INTERVAL;
    private static final int HOUSE_BLOCKS_PER_TICK = VillageExpansionPolicy.BUILDER_BLOCKS_PER_TICK;
    private static final int HOUSE_BLOCKS_INSPECTED_PER_TICK =
            VillageExpansionPolicy.BUILDER_BLOCKS_INSPECTED_PER_TICK;
    private static final long HOUSE_BLOCK_RETRY_TICKS = 1_200L;

    private static final List<String> PLAINS = List.of(
            "plains_small_house_1", "plains_small_house_2", "plains_small_house_3",
            "plains_small_house_4", "plains_small_house_5", "plains_small_house_6",
            "plains_small_house_7", "plains_small_house_8", "plains_medium_house_1",
            "plains_medium_house_2", "plains_big_house_1", "plains_butcher_shop_1",
            "plains_cartographer_1", "plains_fisher_cottage_1", "plains_fletcher_house_1",
            "plains_library_1", "plains_masons_house_1", "plains_shepherds_house_1",
            "plains_tool_smith_1", "plains_weaponsmith_1", "plains_small_farm_1",
            "plains_large_farm_1", "plains_animal_pen_1", "plains_animal_pen_2",
            "plains_animal_pen_3", "plains_stable_1"
    );
    private static final List<String> DESERT = List.of(
            "desert_small_house_1", "desert_small_house_2", "desert_small_house_3",
            "desert_small_house_4", "desert_small_house_5", "desert_small_house_6",
            "desert_small_house_7", "desert_small_house_8", "desert_medium_house_1",
            "desert_medium_house_2", "desert_butcher_shop_1", "desert_cartographer_house_1",
            "desert_fletcher_house_1", "desert_library_1", "desert_mason_1",
            "desert_shepherd_house_1", "desert_tool_smith_1", "desert_weaponsmith_1",
            "desert_tannery_1", "desert_farm_1", "desert_farm_2", "desert_large_farm_1",
            "desert_animal_pen_1", "desert_animal_pen_2"
    );
    private static final List<String> SAVANNA = List.of(
            "savanna_small_house_1", "savanna_small_house_2", "savanna_small_house_3",
            "savanna_small_house_4", "savanna_small_house_5", "savanna_small_house_6",
            "savanna_small_house_7", "savanna_small_house_8", "savanna_medium_house_1",
            "savanna_medium_house_2", "savanna_butchers_shop_1", "savanna_cartographer_1",
            "savanna_fisher_cottage_1", "savanna_fletcher_house_1", "savanna_library_1",
            "savanna_mason_1", "savanna_shepherd_1", "savanna_tool_smith_1",
            "savanna_weaponsmith_1", "savanna_weaponsmith_2", "savanna_small_farm",
            "savanna_large_farm_1", "savanna_large_farm_2", "savanna_animal_pen_1",
            "savanna_animal_pen_2", "savanna_animal_pen_3"
    );
    private static final List<String> TAIGA = List.of(
            "taiga_small_house_1", "taiga_small_house_2", "taiga_small_house_3",
            "taiga_small_house_4", "taiga_small_house_5", "taiga_medium_house_1",
            "taiga_medium_house_2", "taiga_medium_house_3", "taiga_medium_house_4",
            "taiga_armorer_house_1", "taiga_butcher_shop_1", "taiga_cartographer_house_1",
            "taiga_fisher_cottage_1", "taiga_fletcher_house_1", "taiga_library_1",
            "taiga_masons_house_1", "taiga_shepherds_house_1", "taiga_tool_smith_1",
            "taiga_weaponsmith_1", "taiga_weaponsmith_2", "taiga_small_farm_1",
            "taiga_large_farm_1", "taiga_large_farm_2", "taiga_animal_pen_1"
    );
    private static final List<String> SNOWY = List.of(
            "snowy_small_house_1", "snowy_small_house_2", "snowy_small_house_3",
            "snowy_small_house_4", "snowy_small_house_5", "snowy_small_house_6",
            "snowy_small_house_7", "snowy_small_house_8", "snowy_medium_house_1",
            "snowy_medium_house_2", "snowy_medium_house_3", "snowy_armorer_house_1",
            "snowy_armorer_house_2", "snowy_butchers_shop_1", "snowy_butchers_shop_2",
            "snowy_cartographer_house_1", "snowy_fisher_cottage", "snowy_fletcher_house_1",
            "snowy_library_1", "snowy_masons_house_1", "snowy_masons_house_2",
            "snowy_shepherds_house_1", "snowy_tool_smith_1", "snowy_weapon_smith_1",
            "snowy_farm_1", "snowy_farm_2", "snowy_animal_pen_1", "snowy_animal_pen_2"
    );

    public static boolean tryExpand(ServerLevel level, VillageSavedData data,
                                    VillageSavedData.Village village) {
        int reservedBuild = village != null && village.hasHouseBuild() ? 1 : 0;
        if (level == null || data == null || village == null
                || village.expandedBuildingCount() + reservedBuild >= MAX_ADDITIONAL_BUILDINGS) return false;

        long now = level.getGameTime();
        long next = village.nextExpansionTick();
        if (next < 0L) {
            // Give a newly registered settlement its first visible project fairly soon.
            village.setNextExpansionTick(now + 12_000L);
            data.markChanged();
            return false;
        }
        if (next - now > EXPANSION_INTERVAL) {
            village.setNextExpansionTick(now + 100L);
            data.markChanged();
            return false;
        }
        if (now < next) return false;

        // A scheduled expansion slot is one new structure every two Minecraft days.
        village.setNextExpansionTick(now + EXPANSION_INTERVAL);
        data.markChanged();

        VillageExpansionPolicy.BuildingPlan plan =
                VillageExpansionPolicy.planForBuilding(village.expandedBuildingCount());

        if (!village.hasHouseBuild()) {
            boolean started = switch (plan) {
                case HOUSE -> tryStartBuildingConstruction(level, data, village, true);
                case WORKPLACE -> tryStartBuildingConstruction(level, data, village, false);
                case LANDMARK -> false;
            };
            if (started) {
                data.addNews(village, plan == VillageExpansionPolicy.BuildingPlan.HOUSE
                        ? "Строители начали возводить новый дом"
                        : "Строители начали возводить новое хозяйственное здание");
                data.markChanged();
                return true;
            }
        }

        boolean placed = false;
        if (plan == VillageExpansionPolicy.BuildingPlan.LANDMARK) {
            VillageExpansionPolicy.Landmark landmark =
                    VillageExpansionPolicy.landmarkForBuilding(village.expandedBuildingCount());
            placed = landmark == VillageExpansionPolicy.Landmark.FOUNTAIN
                    ? placeFountain(level, data, village)
                    : placeHayStack(level, data, village);
            // A hay stack needs wheat; if stores are low, a stone fountain is the fallback.
            if (!placed && landmark == VillageExpansionPolicy.Landmark.HAY_STACK) {
                placed = placeFountain(level, data, village);
            }
        }

        // If a builder or the required materials are unavailable, keep the village
        // alive by adding an authentic biome-specific farm, pen, stable or workplace.
        if (!placed) placed = placeOneBuilding(level, data, village, false);
        if (!placed) return false;

        data.addNews(village, "Деревня расширилась: жители построили новое здание");
        village.adjustEconomy(1, 1, 0, 1);
        data.markChanged();
        return true;
    }

    /**
     * The mayor can commission a real vanilla-style house after the player
     * earns the village's trust and pays the agreed price.
     */
    public static boolean tryBuildPlayerHouse(ServerLevel level, VillageSavedData data,
                                              VillageSavedData.Village village) {
        if (village.expandedBuildingCount() >= MAX_ADDITIONAL_BUILDINGS + 4) return false;
        if (!placeOneBuilding(level, data, village, true)) return false;
        data.addNews(village, "Мэр одобрил строительство дома за счёт общих ресурсов деревни");
        village.adjustEconomy(2, 4, 1, 3);
        data.markChanged();
        return true;
    }

    private static boolean placeOneBuilding(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, boolean housesOnly) {
        String biome = villageStyle(level, village.center());
        List<String> choices = new java.util.ArrayList<>(templatesFor(biome));
        if (housesOnly) {
            choices = choices.stream().filter(VillageExpansionManager::isHouseTemplate).toList();
        } else {
            // New homes are always built gradually by an assigned builder.
            choices = choices.stream().filter(name -> !isHouseTemplate(name)).toList();
        }
        // House templates are unavailable until the village can pay the exact material cost.
        if (!canAffordHouse(village)) {
            choices = choices.stream().filter(name -> !isHouseTemplate(name)).toList();
        }
        if (choices.isEmpty()) return false;

        // Prefer a template that this village has not used before. This makes
        // expansion visually varied instead of repeating the same small house.
        List<String> availableChoices = new java.util.ArrayList<>();
        for (String choice : choices) {
            if (!village.hasExpandedBuildingTemplate(choice)) availableChoices.add(choice);
        }
        if (availableChoices.isEmpty()) availableChoices.addAll(choices);

        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS && !availableChoices.isEmpty(); attempt++) {
            String name = availableChoices.remove(level.random.nextInt(availableChoices.size()));
            ResourceLocation id = new ResourceLocation("minecraft",
                    "village/" + biome + "/houses/" + name);
            Optional<StructureTemplate> optional = level.getStructureManager().get(id);
            if (optional.isEmpty()) continue;

            StructureTemplate template = optional.get();
            Vec3i size = template.getSize();
            if (size.getX() < 4 || size.getZ() < 4 || size.getX() > 25
                    || size.getZ() > 25 || size.getY() < 3 || size.getY() > 20) continue;

            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = 34 + level.random.nextInt(29);
            int targetX = village.center().getX() + (int) Math.round(Math.cos(angle) * distance);
            int targetZ = village.center().getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(targetX, village.center().getY(), targetZ);
            if (!level.hasChunkAt(column)) continue;

            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            int baseY = surface.getY();
            BlockPos origin = new BlockPos(targetX - size.getX() / 2, baseY,
                    targetZ - size.getZ() / 2);
            BlockPos buildingCenter = origin.offset(size.getX() / 2, 0, size.getZ() / 2);

            if (village.hasExpandedBuildingNear(buildingCenter, 22)
                    || nearActiveConstruction(village, buildingCenter, 22)) continue;
            if (!isAreaClear(level, origin, size, baseY)) continue;

            int poiRadius = Math.max(8, Math.max(size.getX(), size.getZ()) / 2 + 3);
            boolean nearExistingVillagePoi = level.getPoiManager()
                    .getInRange(holder -> holder.is(PoiTypeTags.VILLAGE), buildingCenter,
                            poiRadius, PoiManager.Occupancy.ANY)
                    .findAny().isPresent();
            if (nearExistingVillagePoi) continue;

            AABB bounds = new AABB(origin.getX(), baseY, origin.getZ(),
                    origin.getX() + size.getX(), baseY + size.getY(), origin.getZ() + size.getZ());
            if (!level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(2.0D),
                    LivingEntity::isAlive).isEmpty()) continue;

            StructurePlaceSettings settings = new StructurePlaceSettings()
                    .setRotation(Rotation.NONE)
                    .setMirror(Mirror.NONE)
                    .setIgnoreEntities(false)
                    .setKnownShape(false)
                    .setFinalizeEntities(true);

            VillageEconomyPolicy.HouseMaterialCost houseCost = isHouseTemplate(name)
                    ? houseMaterialCost(village) : null;
            if (isHouseTemplate(name) && houseCost == null) continue;
            if (houseCost != null && !consumeHouseMaterials(level, data, village, houseCost)) continue;
            if (!template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL)) {
                if (houseCost != null) refundHouseMaterials(data, village, houseCost);
                continue;
            }

            village.recordExpandedBuilding(buildingCenter, name);
            extendPath(level, village.center(), buildingCenter);
            return true;
        }
        return false;
    }


    private static VillageEconomyPolicy.HouseMaterialCost houseMaterialCost(
            VillageSavedData.Village village) {
        Map<String, Integer> planks = new HashMap<>();
        Map<String, Integer> logs = new HashMap<>();
        for (Map.Entry<String, Integer> entry : village.stockItems().entrySet()) {
            if (entry.getValue() < VillageEconomyPolicy.HOUSE_WOOD_COST) continue;
            ResourceLocation itemId = ResourceLocation.tryParse(entry.getKey());
            if (itemId == null) continue;
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(itemId);
            if (item == Items.AIR) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.is(ItemTags.PLANKS)) planks.put(entry.getKey(), entry.getValue());
            else if (stack.is(ItemTags.LOGS)) logs.put(entry.getKey(), entry.getValue());
        }
        return VillageEconomyPolicy.houseMaterialCost(planks, logs,
                village.stock("minecraft:stone"), village.stock("minecraft:cobblestone"));
    }

    private static boolean canAffordHouse(VillageSavedData.Village village) {
        return houseMaterialCost(village) != null;
    }

    /** Starts a saved vanilla-structure job; the builder places it in visible batches. */
    private static boolean tryStartBuildingConstruction(ServerLevel level, VillageSavedData data,
                                                         VillageSavedData.Village village,
                                                         boolean housesOnly) {
        if (level == null || data == null || village == null || village.hasHouseBuild()
                || village.expandedBuildingCount() >= MAX_ADDITIONAL_BUILDINGS) return false;
        long now = level.getGameTime();
        if (now < village.houseBuildNextAttemptTick()) return false;
        village.setHouseBuildNextAttemptTick(now + HOUSE_ATTEMPT_INTERVAL_TICKS);
        data.markChanged();

        VillageEconomyPolicy.HouseMaterialCost cost = houseMaterialCost(village);
        if (cost == null) return false;

        Villager builder = level.getEntitiesOfClass(Villager.class,
                        new AABB(village.center()).inflate(80.0D, 24.0D, 80.0D),
                        resident -> resident.isAlive() && !resident.isBaby()
                                && village.containsResident(resident.getUUID())
                                && VillageJobPolicy.BUILDER.equals(village.jobFor(resident.getUUID())))
                .stream().min(Comparator.comparingDouble(resident ->
                        resident.distanceToSqr(village.center().getX() + 0.5D,
                                village.center().getY() + 0.5D,
                                village.center().getZ() + 0.5D))).orElse(null);
        if (builder == null) return false;

        String biome = villageStyle(level, village.center());
        List<String> choices = templatesFor(biome).stream()
                .filter(name -> isHouseTemplate(name) == housesOnly)
                .filter(name -> !village.hasExpandedBuildingTemplate(name))
                .toList();
        if (choices.isEmpty()) {
            choices = templatesFor(biome).stream()
                    .filter(name -> isHouseTemplate(name) == housesOnly).toList();
        }
        if (choices.isEmpty()) return false;

        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
            String name = choices.get(level.random.nextInt(choices.size()));
            ResourceLocation id = new ResourceLocation("minecraft",
                    "village/" + biome + "/houses/" + name);
            Optional<StructureTemplate> optional = level.getStructureManager().get(id);
            if (optional.isEmpty()) continue;
            StructureTemplate template = optional.get();
            Vec3i size = template.getSize();
            if (size.getX() < 4 || size.getZ() < 4 || size.getX() > 25
                    || size.getZ() > 25 || size.getY() < 3 || size.getY() > 20) continue;

            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = 24 + level.random.nextInt(25);
            int targetX = village.center().getX() + (int) Math.round(Math.cos(angle) * distance);
            int targetZ = village.center().getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(targetX, village.center().getY(), targetZ);
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            int baseY = surface.getY();
            BlockPos origin = new BlockPos(targetX - size.getX() / 2, baseY,
                    targetZ - size.getZ() / 2);
            BlockPos buildingCenter = origin.offset(size.getX() / 2, 0, size.getZ() / 2);
            if (village.hasExpandedBuildingNear(buildingCenter, 22)
                    || nearActiveConstruction(village, buildingCenter, 22)
                    || !isAreaClear(level, origin, size, baseY)) continue;

            int poiRadius = Math.max(8, Math.max(size.getX(), size.getZ()) / 2 + 3);
            boolean nearExistingVillagePoi = level.getPoiManager()
                    .getInRange(holder -> holder.is(PoiTypeTags.VILLAGE), buildingCenter,
                            poiRadius, PoiManager.Occupancy.ANY)
                    .findAny().isPresent();
            if (nearExistingVillagePoi) continue;

            AABB bounds = new AABB(origin.getX(), baseY, origin.getZ(),
                    origin.getX() + size.getX(), baseY + size.getY(), origin.getZ() + size.getZ());
            if (!level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(2.0D),
                    LivingEntity::isAlive).isEmpty()) continue;

            BlockPos approach = origin.offset(size.getX() / 2, 0, size.getZ() + 2);
            if (!level.hasChunkAt(approach)) continue;
            var path = builder.getNavigation().createPath(approach, 0);
            if (path == null || !path.canReach()) continue;
            if (!consumeHouseMaterials(level, data, village, cost)) return false;

            village.startHouseBuild(id.toString(), origin, buildingCenter, builder.getUUID(), cost);
            data.markChanged();
            builder.getLookControl().setLookAt(buildingCenter.getX() + 0.5D,
                    buildingCenter.getY() + 1.0D, buildingCenter.getZ() + 0.5D, 10.0F, 20.0F);
            return true;
        }
        return false;
    }

    /** Called by the assigned builder every work tick while a village structure is active. */
    public static boolean processHouseBuild(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, Villager builder,
                                            boolean workTime) {
        if (level == null || data == null || village == null || builder == null
                || !village.hasHouseBuild()) return false;
        if (level.getGameTime() < village.houseBuildRetryTick()) return true;
        UUID assignedBuilder = village.houseBuildBuilder();
        if (assignedBuilder == null || level.getEntity(assignedBuilder) == null) {
            // The previous builder may have died or unloaded with its chunk.
            // Let the first loaded builder claim the persistent job again.
            village.setHouseBuildBuilder(builder.getUUID());
            data.markChanged();
        } else if (!assignedBuilder.equals(builder.getUUID())) {
            return false;
        }

        ResourceLocation templateId = ResourceLocation.tryParse(village.houseBuildTemplate());
        StructureTemplate template = templateId == null ? null
                : level.getStructureManager().get(templateId).orElse(null);
        if (template == null) {
            finishUnusableHouseBuild(data, village, "Шаблон дома не найден");
            return false;
        }
        List<StructureBlockInfo> blocks = readHouseBlocks(level, template);
        if (blocks.isEmpty()) {
            finishUnusableHouseBuild(data, village, "Шаблон дома пуст или повреждён");
            return false;
        }

        BlockPos origin = village.houseBuildOrigin();
        BlockPos center = village.houseBuildCenter();
        Vec3i size = template.getSize();
        BlockPos approach = origin.offset(size.getX() / 2, 0, size.getZ() + 2);
        if (builder.blockPosition().distSqr(approach) > 16.0D) {
            CompoundTag builderTag = builder.getPersistentData();
            long now = level.getGameTime();
            long nextPathRetry = builderTag.getLong("vr_house_build_next_path_retry");
            if (!builder.getNavigation().isDone() && now < nextPathRetry) return true;

            builder.getNavigation().stop();
            var path = builder.getNavigation().createPath(approach, 0);
            if (path != null && path.canReach()) {
                builder.getNavigation().moveTo(path, 1.0D);
                builderTag.putLong("vr_house_build_next_path_retry", now + 600L);
            } else {
                builderTag.remove("vr_house_build_next_path_retry");
                village.setHouseBuildBuilder(null);
                village.setHouseBuildRetryTick(now + HOUSE_BLOCK_RETRY_TICKS);
                data.addNews(village, "Строитель пока не может пройти к площадке; сохранённая стройка будет повторена позже");
                data.markChanged();
            }
            return true;
        }
        builder.getPersistentData().remove("vr_house_build_next_path_retry");
        if (!workTime) return true;

        int index = Math.min(village.houseBuildIndex(), blocks.size());
        int placed = 0;
        int inspected = 0;
        while (index < blocks.size() && placed < HOUSE_BLOCKS_PER_TICK
                && inspected < HOUSE_BLOCKS_INSPECTED_PER_TICK) {
            StructureBlockInfo info = blocks.get(index);
            index++;
            inspected++;
            if (info.state().isAir() || isTemplateControlBlock(info.state())) continue;
            BlockPos target = origin.offset(info.pos());
            if (!level.hasChunkAt(target)) {
                index--;
                village.setHouseBuildRetryTick(level.getGameTime() + 200L);
                data.markChanged();
                break;
            }
            BlockState current = level.getBlockState(target);
            if (current.equals(info.state())) continue;
            if (!current.isAir() && !current.canBeReplaced()) {
                // Never overwrite a player block. Keep the saved index at this exact
                // blueprint block and retry after the obstruction can be removed.
                index--;
                village.setHouseBuildRetryTick(level.getGameTime() + HOUSE_BLOCK_RETRY_TICKS);
                data.addNews(village, "Стройка приостановлена: препятствие на "
                        + target.getX() + " " + target.getY() + " " + target.getZ()
                        + ". Строитель продолжит после освобождения участка.");
                data.markChanged();
                break;
            }
            if (!level.setBlock(target, info.state(), Block.UPDATE_ALL)) {
                index--;
                village.setHouseBuildRetryTick(level.getGameTime() + 200L);
                data.markChanged();
                break;
            }
            if (info.nbt() != null) {
                BlockEntity blockEntity = level.getBlockEntity(target);
                if (blockEntity != null) {
                    CompoundTag blockTag = info.nbt().copy();
                    blockTag.putInt("x", target.getX());
                    blockTag.putInt("y", target.getY());
                    blockTag.putInt("z", target.getZ());
                    blockEntity.load(blockTag);
                    blockEntity.setChanged();
                }
            }
            placed++;
        }
        village.setHouseBuildIndex(index);
        if (placed > 0) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    builder.getX(), builder.getY() + 1.0D, builder.getZ(),
                    1, 0.15D, 0.2D, 0.15D, 0.005D);
        }
        data.markChanged();

        if (index >= blocks.size()) {
            String templateName = templateId.getPath().substring(templateId.getPath().lastIndexOf('/') + 1);
            village.recordExpandedBuilding(center, templateName);
            extendPath(level, village.center(), center);
            village.clearHouseBuild();
            village.adjustEconomy(2, 2, 0, 4);
            data.addNews(village, "Новое здание построено: " + templateName.replace('_', ' ')
                    + "; координаты: " + center.getX() + " " + center.getY() + " " + center.getZ());
            data.markChanged();
            celebrateNewHouse(level, village, center, templateName);
        }
        return true;
    }

    /** Jigsaw/structure/void/barrier blocks are template controls, never village building blocks. */
    private static boolean isTemplateControlBlock(BlockState state) {
        return state.is(Blocks.JIGSAW) || state.is(Blocks.STRUCTURE_BLOCK)
                || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.BARRIER);
    }

    private static List<StructureBlockInfo> readHouseBlocks(ServerLevel level, StructureTemplate template) {
        CompoundTag saved = template.save(new CompoundTag());
        ListTag palette = saved.getList("palette", Tag.TAG_COMPOUND);
        if (palette.isEmpty()) {
            ListTag palettes = saved.getList("palettes", Tag.TAG_LIST);
            if (!palettes.isEmpty()) palette = palettes.getList(0);
        }
        ListTag blockTags = saved.getList("blocks", Tag.TAG_COMPOUND);
        if (palette.isEmpty() || blockTags.isEmpty()) return List.of();

        List<StructureBlockInfo> result = new ArrayList<>(blockTags.size());
        var blockLookup = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        for (int i = 0; i < blockTags.size(); i++) {
            CompoundTag blockTag = blockTags.getCompound(i);
            ListTag pos = blockTag.getList("pos", Tag.TAG_INT);
            int stateIndex = blockTag.getInt("state");
            if (pos.size() < 3 || stateIndex < 0 || stateIndex >= palette.size()) continue;
            BlockPos local = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
            BlockState state = NbtUtils.readBlockState(blockLookup, palette.getCompound(stateIndex));
            CompoundTag blockEntityNbt = blockTag.contains("nbt", Tag.TAG_COMPOUND)
                    ? blockTag.getCompound("nbt").copy() : null;
            result.add(new StructureBlockInfo(local, state, blockEntityNbt));
        }
        result.sort(Comparator.comparingInt((StructureBlockInfo block) -> block.pos().getY())
                .thenComparingInt(block -> block.pos().getX())
                .thenComparingInt(block -> block.pos().getZ()));
        return result;
    }

    private static void finishUnusableHouseBuild(VillageSavedData data,
                                                  VillageSavedData.Village village,
                                                  String reason) {
        int progress = village.houseBuildIndex();
        if (progress <= 0) {
            VillageEconomyPolicy.HouseMaterialCost cost = new VillageEconomyPolicy.HouseMaterialCost(
                    village.houseBuildWoodItem(), village.houseBuildStoneAmount(),
                    village.houseBuildCobblestoneAmount());
            refundHouseMaterials(data, village, cost);
            data.addNews(village, reason + "; строительство отменено, материалы возвращены");
        } else {
            // Some template blocks are already in the world. Do not duplicate the paid
            // resources by refunding them while leaving a partial structure behind.
            String template = village.houseBuildTemplate();
            String templateName = template.substring(template.lastIndexOf('/') + 1);
            BlockPos center = village.houseBuildCenter();
            village.recordExpandedBuilding(center, templateName + "_unfinished");
            data.addNews(village, reason + "; частично построенный дом оставлен на месте, материалы не возвращены");
        }
        village.clearHouseBuild();
        data.markChanged();
    }

    private static void celebrateNewHouse(ServerLevel level, VillageSavedData.Village village,
                                          BlockPos center, String templateName) {
        level.playSound(null, center, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.2F, 1.0F);
        level.sendParticles(ParticleTypes.FIREWORK, center.getX() + 0.5D,
                center.getY() + 2.0D, center.getZ() + 0.5D, 18, 2.0D, 2.0D, 2.0D, 0.02D);
        level.sendParticles(ParticleTypes.HEART, center.getX() + 0.5D,
                center.getY() + 1.0D, center.getZ() + 0.5D, 14, 2.0D, 1.0D, 2.0D, 0.02D);

        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(center).inflate(64.0D, 24.0D, 64.0D),
                resident -> resident.isAlive() && village.containsResident(resident.getUUID()));
        for (Villager resident : residents) {
            resident.getLookControl().setLookAt(center.getX() + 0.5D,
                    center.getY() + 1.0D, center.getZ() + 0.5D, 10.0F, 20.0F);
            resident.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.5F, 0.9F + level.random.nextFloat() * 0.2F);
        }

        String announcement = "§a§l🏠 В ДЕРЕВНЕ НОВЫЙ ДОМ! §f"
                + templateName.replace('_', ' ') + " · координаты: "
                + center.getX() + " " + center.getY() + " " + center.getZ()
                + " · жители празднуют!";
        BlockPos villageCenter = village.center();
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().distSqr(villageCenter) <= 128L * 128L
                    || player.blockPosition().distSqr(center) <= 64L * 64L) {
                player.displayClientMessage(Component.literal(announcement), false);
            }
        }
    }

    private static boolean consumeHouseMaterials(ServerLevel level, VillageSavedData data,
                                                 VillageSavedData.Village village,
                                                 VillageEconomyPolicy.HouseMaterialCost cost) {
        if (cost == null || !VillageStockManager.consume(level, data, village,
                cost.woodItemId(), VillageEconomyPolicy.HOUSE_WOOD_COST)) return false;
        if (cost.cobblestoneAmount() > 0
                && !VillageStockManager.consume(level, data, village,
                        "minecraft:cobblestone", cost.cobblestoneAmount())) {
            village.addStock(cost.woodItemId(), VillageEconomyPolicy.HOUSE_WOOD_COST);
            return false;
        }
        if (cost.stoneAmount() > 0
                && !VillageStockManager.consume(level, data, village,
                        "minecraft:stone", cost.stoneAmount())) {
            if (cost.cobblestoneAmount() > 0) {
                village.addStock("minecraft:cobblestone", cost.cobblestoneAmount());
            }
            village.addStock(cost.woodItemId(), VillageEconomyPolicy.HOUSE_WOOD_COST);
            return false;
        }
        data.markChanged();
        return true;
    }

    private static void refundHouseMaterials(VillageSavedData data,
                                             VillageSavedData.Village village,
                                             VillageEconomyPolicy.HouseMaterialCost cost) {
        if (cost == null) return;
        village.addStock(cost.woodItemId(), VillageEconomyPolicy.HOUSE_WOOD_COST);
        if (cost.stoneAmount() > 0) village.addStock("minecraft:stone", cost.stoneAmount());
        if (cost.cobblestoneAmount() > 0) {
            village.addStock("minecraft:cobblestone", cost.cobblestoneAmount());
        }
        data.markChanged();
    }

    private static boolean isAreaClear(ServerLevel level, BlockPos origin, Vec3i size, int baseY) {
        int minX = origin.getX();
        int maxX = minX + size.getX() - 1;
        int minZ = origin.getZ();
        int maxZ = minZ + size.getZ() - 1;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos column = new BlockPos(x, baseY, z);
                if (!level.hasChunkAt(column)) return false;
                BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (surface.getY() != baseY || !level.getFluidState(surface).isEmpty()) return false;

                BlockState top = level.getBlockState(surface);
                if (!top.isAir() && !top.canBeReplaced()) return false;

                BlockState ground = level.getBlockState(surface.below());
                if (!ground.isSolid() || !isNaturalGround(ground)) return false;

                for (int y = baseY; y < baseY + size.getY(); y++) {
                    BlockPos check = new BlockPos(x, y, z);
                    if (!level.hasChunkAt(check) || !level.getFluidState(check).isEmpty()) return false;
                    BlockState state = level.getBlockState(check);
                    if (!state.isAir() && !state.canBeReplaced()) return false;
                    if (state.is(BlockTags.LOGS)) return false;
                }
            }
        }
        return true;
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK);
    }

    private static void extendPath(ServerLevel level, BlockPos villageCenter, BlockPos buildingCenter) {
        double dx = buildingCenter.getX() - villageCenter.getX();
        double dz = buildingCenter.getZ() - villageCenter.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 12.0D) return;

        // A three-block-wide road is more readable and easier for villagers to follow.
        double perpendicularX = -dz / length;
        double perpendicularZ = dx / length;
        int steps = (int) length;
        for (int step = 8; step < steps - 5; step++) {
            int centerX = villageCenter.getX() + (int) Math.round(dx * step / length);
            int centerZ = villageCenter.getZ() + (int) Math.round(dz * step / length);
            for (int lane = -1; lane <= 1; lane++) {
                int x = centerX + (int) Math.round(perpendicularX * lane);
                int z = centerZ + (int) Math.round(perpendicularZ * lane);
                BlockPos column = new BlockPos(x, villageCenter.getY(), z);
                if (!level.hasChunkAt(column)) continue;
                BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (Math.abs(surface.getY() - villageCenter.getY()) > 4
                        || !level.getFluidState(surface).isEmpty()) continue;
                BlockPos groundPos = surface.below();
                BlockState ground = level.getBlockState(groundPos);
                BlockState above = level.getBlockState(surface);
                if ((ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT)
                        || ground.is(Blocks.COARSE_DIRT))
                        && (above.isAir() || above.canBeReplaced())) {
                    level.setBlock(groundPos, Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }


    private static boolean nearActiveConstruction(VillageSavedData.Village village,
                                                   BlockPos center, int radius) {
        if (village == null || center == null || !village.hasHouseBuild()) return false;
        BlockPos activeCenter = village.houseBuildCenter();
        return activeCenter.distSqr(center) < (double) radius * radius;
    }

    /** Finds a loaded, flat, natural site without removing player blocks or village POIs. */
    private static BlockPos findExpansionSite(ServerLevel level, VillageSavedData.Village village,
                                              Vec3i size, int minDistance, int maxDistance) {
        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = minDistance + level.random.nextInt(maxDistance - minDistance + 1);
            int targetX = village.center().getX() + (int) Math.round(Math.cos(angle) * distance);
            int targetZ = village.center().getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(targetX, village.center().getY(), targetZ);
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            int baseY = surface.getY();
            BlockPos origin = new BlockPos(targetX - size.getX() / 2, baseY,
                    targetZ - size.getZ() / 2);
            BlockPos center = origin.offset(size.getX() / 2, 0, size.getZ() / 2);
            if (village.hasExpandedBuildingNear(center, 14)
                    || nearActiveConstruction(village, center, 18)
                    || !isAreaClear(level, origin, size, baseY)) continue;

            int poiRadius = Math.max(5, Math.max(size.getX(), size.getZ()) / 2 + 2);
            if (level.getPoiManager().getInRange(holder -> holder.is(PoiTypeTags.VILLAGE),
                    center, poiRadius, PoiManager.Occupancy.ANY).findAny().isPresent()) continue;

            AABB bounds = new AABB(origin.getX(), baseY, origin.getZ(),
                    origin.getX() + size.getX(), baseY + size.getY(), origin.getZ() + size.getZ());
            if (!level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(2.0D),
                    LivingEntity::isAlive).isEmpty()) continue;
            return origin;
        }
        return null;
    }

    /** A small stone fountain adds a recognisable public landmark using vanilla blocks only. */
    private static boolean placeFountain(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village) {
        int materialCost = 30;
        String material = village.stock("minecraft:stone") >= materialCost
                ? "minecraft:stone" : "minecraft:cobblestone";
        if (village.stock(material) < materialCost) return false;

        Vec3i size = new Vec3i(7, 5, 7);
        BlockPos origin = findExpansionSite(level, village, size, 22, 54);
        if (origin == null || !VillageStockManager.consume(
                level, data, village, material, materialCost)) return false;

        String biome = villageStyle(level, village.center());
        BlockState floor = switch (biome) {
            case "desert" -> Blocks.SANDSTONE.defaultBlockState();
            case "savanna" -> Blocks.CUT_SANDSTONE.defaultBlockState();
            case "taiga" -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case "snowy" -> Blocks.STONE_BRICKS.defaultBlockState();
            default -> Blocks.COBBLESTONE.defaultBlockState();
        };
        BlockState wall = Blocks.COBBLESTONE_WALL.defaultBlockState();
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                level.setBlock(origin.offset(x, 0, z), floor, Block.UPDATE_ALL);
                if (x == 0 || x == 6 || z == 0 || z == 6) {
                    level.setBlock(origin.offset(x, 1, z), wall, Block.UPDATE_ALL);
                } else {
                    level.setBlock(origin.offset(x, 1, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        // Raised centre with a water source makes the basin read as a fountain.
        level.setBlock(origin.offset(3, 1, 3), floor, Block.UPDATE_ALL);
        level.setBlock(origin.offset(3, 2, 3), floor, Block.UPDATE_ALL);
        level.setBlock(origin.offset(3, 3, 3), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);

        BlockPos center = origin.offset(3, 0, 3);
        village.recordExpandedBuilding(center, "village_fountain_" + biome);
        extendPath(level, village.center(), center);
        data.markChanged();
        return true;
    }

    /** A small hay-bale stack converts stored wheat into visible village infrastructure. */
    private static boolean placeHayStack(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village) {
        int wheatCost = 27;
        if (village.stock("minecraft:wheat") < wheatCost) return false;
        Vec3i size = new Vec3i(5, 4, 5);
        BlockPos origin = findExpansionSite(level, village, size, 22, 54);
        if (origin == null || !VillageStockManager.consume(
                level, data, village, "minecraft:wheat", wheatCost)) return false;

        BlockState hay = Blocks.HAY_BLOCK.defaultBlockState();
        level.setBlock(origin.offset(1, 0, 1), hay, Block.UPDATE_ALL);
        level.setBlock(origin.offset(2, 0, 1), hay, Block.UPDATE_ALL);
        level.setBlock(origin.offset(1, 1, 1), hay, Block.UPDATE_ALL);

        String biome = villageStyle(level, village.center());
        BlockPos center = origin.offset(2, 0, 2);
        village.recordExpandedBuilding(center, "village_hay_stack_" + biome);
        extendPath(level, village.center(), center);
        data.markChanged();
        return true;
    }

    private static String villageStyle(ServerLevel level, BlockPos center) {
        String biome = level.getBiome(center).unwrapKey()
                .map(key -> key.location().getPath()).orElse("plains");
        if (biome.contains("desert")) return "desert";
        if (biome.contains("savanna")) return "savanna";
        // Snowy taiga villages use the taiga building palette in vanilla.
        if (biome.contains("snowy_taiga")) return "taiga";
        if (biome.contains("snow") || biome.contains("frozen")) return "snowy";
        if (biome.contains("taiga")) return "taiga";
        return "plains";
    }

    private static boolean isHouseTemplate(String name) {
        return name.contains("small_house") || name.contains("medium_house") || name.contains("big_house");
    }

    private static List<String> templatesFor(String biome) {
        return switch (biome) {
            case "desert" -> DESERT;
            case "savanna" -> SAVANNA;
            case "taiga" -> TAIGA;
            case "snowy" -> SNOWY;
            default -> PLAINS;
        };
    }

    private VillageExpansionManager() {}
}
