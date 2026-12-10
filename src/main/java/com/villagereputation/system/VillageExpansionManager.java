package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/**
 * Gradually extends established villages with the original vanilla village buildings.
 * Only loaded, flat, natural terrain is considered; the manager never force-loads chunks.
 */
public final class VillageExpansionManager {
    private static final int MAX_ADDITIONAL_BUILDINGS = 14;
    private static final long EXPANSION_INTERVAL = 6_000L;
    private static final int PLACEMENT_ATTEMPTS = 40;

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
        if (village.expandedBuildingCount() >= MAX_ADDITIONAL_BUILDINGS) return false;

        long now = level.getGameTime();
        long next = village.nextExpansionTick();
        if (next < 0L) {
            village.setNextExpansionTick(now + 6_000L);
            data.markChanged();
            return false;
        }
        // Migrate old worlds whose saved timer still points to the former
        // 24,000-tick schedule before applying the ordinary wait check.
        if (next - now > EXPANSION_INTERVAL) {
            village.setNextExpansionTick(now + 100L);
            data.markChanged();
            return false;
        }
        if (now < next) return false;

        // Failed placement is retried after five in-game minutes, not every tick.
        village.setNextExpansionTick(now + EXPANSION_INTERVAL);
        data.markChanged();

        if (!placeOneBuilding(level, data, village, false)) return false;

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

            if (village.hasExpandedBuildingNear(buildingCenter, 22)) continue;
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
            if (houseCost != null && !consumeHouseMaterials(data, village, houseCost)) continue;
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
        return VillageEconomyPolicy.houseMaterialCost(
                village.stock("minecraft:oak_planks"),
                village.stock("minecraft:oak_log"),
                village.stock("minecraft:stone"),
                village.stock("minecraft:cobblestone"));
    }

    private static boolean canAffordHouse(VillageSavedData.Village village) {
        return houseMaterialCost(village) != null;
    }

    private static boolean consumeHouseMaterials(VillageSavedData data,
                                                 VillageSavedData.Village village,
                                                 VillageEconomyPolicy.HouseMaterialCost cost) {
        if (cost == null || !village.consumeStock(cost.woodItemId(),
                VillageEconomyPolicy.HOUSE_WOOD_COST)) return false;
        if (cost.cobblestoneAmount() > 0
                && !village.consumeStock("minecraft:cobblestone", cost.cobblestoneAmount())) {
            village.addStock(cost.woodItemId(), VillageEconomyPolicy.HOUSE_WOOD_COST);
            return false;
        }
        if (cost.stoneAmount() > 0
                && !village.consumeStock("minecraft:stone", cost.stoneAmount())) {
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

        int steps = (int) length;
        for (int step = 8; step < steps - 5; step++) {
            int x = villageCenter.getX() + (int) Math.round(dx * step / length);
            int z = villageCenter.getZ() + (int) Math.round(dz * step / length);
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
