package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Moves existing settlement stock along short, loaded regional trade routes.
 * This is a persistent stock simulation, not a spawned physical caravan entity.
 */
public final class VillageTradeManager {
    private static final int MAX_GOODS_PER_DAY = 2;
    private static final int FOOD_RESERVE = 8;
    private static final int FOOD_TARGET = 16;
    private static final int BUILDING_RESERVE = 12;
    private static final int BUILDING_TARGET = 24;
    private static final int FOOD_TRANSFER_LIMIT = 4;
    private static final int BUILDING_TRANSFER_LIMIT = 3;
    private static final double MIN_ROUTE_DISTANCE_SQR = 32.0D * 32.0D;
    private static final double MAX_ROUTE_DISTANCE_SQR = 160.0D * 160.0D;

    private static final String[] FOOD_GOODS = {
            "minecraft:bread", "minecraft:carrot", "minecraft:potato",
            "minecraft:cod", "minecraft:beef"
    };
    private static final String[] BUILDING_GOODS = {
            "minecraft:oak_planks", "minecraft:cobblestone", "minecraft:oak_log",
            "minecraft:glass", "minecraft:torch", "minecraft:arrow"
    };

    public static void processDailyTrade(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village source) {
        if (level == null || data == null || source == null || source.population() <= 0
                || !source.dimension().equals(level.dimension().location().toString())
                || !level.hasChunkAt(source.center())) return;

        VillageSavedData.Village destination = data.villages().stream()
                .filter(candidate -> candidate != source && candidate.population() > 0
                        && candidate.dimension().equals(source.dimension())
                        && level.hasChunkAt(candidate.center()))
                .filter(candidate -> {
                    double distance = source.center().distSqr(candidate.center());
                    return distance >= MIN_ROUTE_DISTANCE_SQR && distance <= MAX_ROUTE_DISTANCE_SQR;
                })
                .min(Comparator.comparingDouble(candidate ->
                        source.center().distSqr(candidate.center())))
                .orElse(null);
        if (destination == null) return;

        List<String> moved = new ArrayList<>();
        transferGoods(source, destination, FOOD_GOODS, FOOD_RESERVE,
                FOOD_TARGET, FOOD_TRANSFER_LIMIT, moved);
        if (moved.size() < MAX_GOODS_PER_DAY) {
            transferGoods(source, destination, BUILDING_GOODS, BUILDING_RESERVE,
                    BUILDING_TARGET, BUILDING_TRANSFER_LIMIT, moved);
        }
        if (moved.isEmpty()) return;

        String cargo = String.join(", ", moved);
        data.addNews(source, "Региональный караван отправил товары: " + cargo);
        data.addNews(destination, "Караван из соседнего поселения доставил товары: " + cargo);
        data.markChanged();
    }

    private static void transferGoods(VillageSavedData.Village source,
                                      VillageSavedData.Village destination,
                                      String[] goods, int reserve, int target,
                                      int limit, List<String> moved) {
        for (String itemId : goods) {
            if (moved.size() >= MAX_GOODS_PER_DAY) return;
            int amount = VillageTradePolicy.transferAmount(source.stock(itemId),
                    destination.stock(itemId), reserve, target, limit);
            if (amount <= 0 || !source.consumeStock(itemId, amount)) continue;
            destination.addStock(itemId, amount);
            moved.add(displayName(itemId) + " ×" + amount);
        }
    }

    private static String displayName(String itemId) {
        int separator = itemId.indexOf(':');
        String path = separator >= 0 ? itemId.substring(separator + 1) : itemId;
        return path.replace('_', ' ');
    }

    private VillageTradeManager() {}
}
