package com.villagereputation.system;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Creates visible regional caravans between nearby loaded settlements.
 * Cargo is removed from the source stock at departure and added to the
 * destination stock only when the wandering trader reaches the destination.
 */
public final class VillageTradeManager {
    private static final String CARAVAN_KEY = "vr_regional_caravan";
    private static final String CARGO_KEY = "vr_trade_cargo";
    private static final long CARAVAN_TTL = 24000L * 2L;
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

    private static final String[] CRAFT_GOODS = {
            "minecraft:stone_bricks", "minecraft:iron_ingot", "minecraft:leather",
            "minecraft:white_wool", "minecraft:paper", "minecraft:book"
    };

    public static void processDailyTrade(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village source) {
        if (level == null || data == null || source == null || source.population() <= 0
                || !source.dimension().equals(level.dimension().location().toString())
                || source.lastTradeDay() >= Math.floorDiv(level.getDayTime(), 24000L)
                || !level.hasChunkAt(source.center())) return;
        // The trader may be in an unloaded chunk. Its expiry is resolved by tickCaravan
        // when the entity is loaded again; clearing this ID here could dispatch a
        // duplicate shipment while the original trader still exists off-screen.
        if (VillageTradePolicy.hasActiveCaravan(source.activeCaravanId())) return;
        if (hasActiveCaravan(level, source.id(), source.center())) return;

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

        BlockPos spawnPos = findSurfacePosition(level, source.center(), 6, 14);
        BlockPos destinationPos = findSurfacePosition(level, destination.center(), 3, 10);
        if (spawnPos == null || destinationPos == null
                || !routeChunksLoaded(level, spawnPos, destinationPos)) return;

        CompoundTag cargo = new CompoundTag();
        List<String> moved = new ArrayList<>();
        planGoods(source, destination, FOOD_GOODS, FOOD_RESERVE,
                FOOD_TARGET, FOOD_TRANSFER_LIMIT, cargo, moved);
        if (moved.size() < MAX_GOODS_PER_DAY) {
            planGoods(source, destination, BUILDING_GOODS, BUILDING_RESERVE,
                    BUILDING_TARGET, BUILDING_TRANSFER_LIMIT, cargo, moved);
        }
        if (moved.size() < MAX_GOODS_PER_DAY) {
            planGoods(source, destination, CRAFT_GOODS, 4, 12, 2, cargo, moved);
        }
        if (moved.isEmpty()) return;

        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) return;
        trader.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(),
                spawnPos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        trader.setCustomName(Component.literal("Караванщик"));
        trader.setCustomNameVisible(true);
        trader.setPersistenceRequired();

        CompoundTag tag = trader.getPersistentData();
        tag.putBoolean(CARAVAN_KEY, true);
        tag.putString("vr_trade_source_village", source.id());
        tag.putString("vr_trade_destination_village", destination.id());
        tag.putLong("vr_trade_destination_pos", destinationPos.asLong());
        tag.putLong("vr_trade_expires", level.getGameTime() + CARAVAN_TTL);
        CompoundTag reservedCargo = new CompoundTag();
        tag.put(CARGO_KEY, reservedCargo);

        // Reserve each item only after confirming the source still owns it.
        // If a later reservation fails, only already-removed items are returned.
        for (String itemId : cargo.getAllKeys()) {
            int amount = cargo.getInt(itemId);
            if (!VillageStockManager.consume(level, data, source, itemId, amount)) {
                returnCargoToSource(level, data, trader, "Караван не смог отправиться: груз вернули на склад");
                trader.discard();
                return;
            }
            reservedCargo.putInt(itemId, amount);
        }
        if (!level.addFreshEntity(trader)) {
            returnCargoToSource(level, data, trader, "Караван не смог отправиться: груз вернули на склад");
            trader.discard();
            return;
        }

        source.setLastTradeDay(Math.floorDiv(level.getDayTime(), 24000L));
        source.setActiveCaravan(trader.getUUID().toString(), tag.getLong("vr_trade_expires"));
        data.addNews(source, "Караванщик отправился в соседнее поселение с грузом: "
                + String.join(", ", moved));
        data.markChanged();
    }

    private static void planGoods(VillageSavedData.Village source,
                                  VillageSavedData.Village destination,
                                  String[] goods, int reserve, int target,
                                  int limit, CompoundTag cargo, List<String> moved) {
        for (String itemId : goods) {
            if (moved.size() >= MAX_GOODS_PER_DAY) return;
            int amount = VillageTradePolicy.transferAmount(source.stock(itemId),
                    destination.stock(itemId), reserve, target, limit);
            if (amount <= 0) continue;
            cargo.putInt(itemId, amount);
            moved.add(displayName(itemId) + " ×" + amount);
        }
    }

    public static void tickCaravan(ServerLevel level, WanderingTrader trader) {
        CompoundTag tag = trader.getPersistentData();
        if (!tag.getBoolean(CARAVAN_KEY) || trader.tickCount % 20 != 0) return;

        VillageSavedData data = VillageSavedData.get(level);
        if (level.getGameTime() >= tag.getLong("vr_trade_expires")) {
            returnCargoToSource(level, data, trader, "Караван не успел добраться: груз вернули на склад");
            trader.discard();
            return;
        }

        String destinationId = tag.getString("vr_trade_destination_village");
        VillageSavedData.Village destination = data.getVillage(destinationId);
        if (destination == null || !destination.dimension().equals(level.dimension().location().toString())) {
            returnCargoToSource(level, data, trader, "Маршрут каравана отменён: груз вернули на склад");
            trader.discard();
            return;
        }

        BlockPos destinationPos = BlockPos.of(tag.getLong("vr_trade_destination_pos"));
        if (!level.hasChunkAt(destinationPos)) {
            trader.getNavigation().stop();
            return;
        }

        if (trader.distanceToSqr(destinationPos.getX() + 0.5D, destinationPos.getY(),
                destinationPos.getZ() + 0.5D) <= 64.0D) {
            deliverCargo(level, data, trader, destination);
            trader.discard();
            return;
        }

        if (trader.getNavigation().isDone() || trader.tickCount % 100 == 0) {
            trader.getNavigation().moveTo(destinationPos.getX() + 0.5D,
                    destinationPos.getY(), destinationPos.getZ() + 0.5D, 0.95D);
        }
    }

    public static void returnCargoOnDeath(ServerLevel level, WanderingTrader trader) {
        if (!trader.getPersistentData().getBoolean(CARAVAN_KEY)) return;
        returnCargoToSource(level, VillageSavedData.get(level), trader,
                "Караван был потерян, но его груз вернулся на склад отправителя");
    }

    private static void deliverCargo(ServerLevel level, VillageSavedData data,
                                     WanderingTrader trader, VillageSavedData.Village destination) {
        CompoundTag tag = trader.getPersistentData();
        CompoundTag cargo = tag.getCompound(CARGO_KEY);
        String sourceId = tag.getString("vr_trade_source_village");
        VillageSavedData.Village source = data.getVillage(sourceId);
        List<String> delivered = new ArrayList<>();
        List<String> returned = new ArrayList<>();
        for (String itemId : cargo.getAllKeys()) {
            int amount = cargo.getInt(itemId);
            if (amount <= 0) continue;

            int before = destination.stock(itemId);
            destination.addStock(itemId, amount);
            int accepted = Math.max(0, destination.stock(itemId) - before);
            if (accepted > 0) delivered.add(displayName(itemId) + " ×" + accepted);

            int overflow = amount - accepted;
            if (overflow > 0 && source != null
                    && source.dimension().equals(level.dimension().location().toString())) {
                int sourceBefore = source.stock(itemId);
                source.addStock(itemId, overflow);
                int returnedToSource = Math.max(0, source.stock(itemId) - sourceBefore);
                if (returnedToSource > 0) {
                    returned.add(displayName(itemId) + " ×" + returnedToSource);
                }
                overflow -= returnedToSource;
            }
            if (overflow > 0) {
                ResourceLocation itemIdResource = ResourceLocation.tryParse(itemId);
                Item item = itemIdResource == null ? Items.AIR : BuiltInRegistries.ITEM.get(itemIdResource);
                if (item != Items.AIR) {
                    level.addFreshEntity(new ItemEntity(level, trader.getX(), trader.getY() + 0.5D,
                            trader.getZ(), new ItemStack(item, overflow)));
                }
            }
        }

        String cargoText = delivered.isEmpty() ? "нет свободного места" : String.join(", ", delivered);
        data.addNews(destination, "Караван прибыл и доставил товары: " + cargoText);
        if (source != null) {
            data.addNews(source, returned.isEmpty()
                    ? "Караван успешно доставил груз в соседнее поселение"
                    : "Из-за заполненного склада часть груза вернулась: " + String.join(", ", returned));
            clearActiveRoute(source, trader);
        }
        data.markChanged();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, destination.center().getX() + 0.5D,
                destination.center().getY() + 1.0D, destination.center().getZ() + 0.5D,
                12, 1.5D, 0.8D, 1.5D, 0.02D);
        clearCargo(tag);
        trader.setCustomName(Component.literal("Торговец"));
        trader.getNavigation().stop();
    }

    private static void returnCargoToSource(ServerLevel level, VillageSavedData data,
                                            WanderingTrader trader, String message) {
        CompoundTag tag = trader.getPersistentData();
        CompoundTag cargo = tag.getCompound(CARGO_KEY);
        VillageSavedData.Village source = data.getVillage(tag.getString("vr_trade_source_village"));
        if (source != null && source.dimension().equals(level.dimension().location().toString())) {
            CompoundTag overflow = new CompoundTag();
            for (String itemId : cargo.getAllKeys()) {
                int amount = cargo.getInt(itemId);
                if (amount <= 0) continue;
                int before = source.stock(itemId);
                source.addStock(itemId, amount);
                int accepted = Math.max(0, source.stock(itemId) - before);
                if (amount > accepted) overflow.putInt(itemId, amount - accepted);
            }
            if (!overflow.isEmpty()) {
                dropCargoAtTrader(level, trader, overflow);
                data.addNews(source, message + "; часть груза пришлось оставить рядом с караваном");
            } else {
                data.addNews(source, message);
            }
            clearActiveRoute(source, trader);
            data.markChanged();
        } else {
            // If the source record is missing, preserve the cargo as dropped items.
            dropCargoAtTrader(level, trader, cargo);
        }
        clearCargo(tag);
    }

    private static void dropCargoAtTrader(ServerLevel level, WanderingTrader trader, CompoundTag cargo) {
        for (String itemId : cargo.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id == null) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            int amount = cargo.getInt(itemId);
            if (item == Items.AIR || amount <= 0) continue;
            level.addFreshEntity(new ItemEntity(level, trader.getX(), trader.getY() + 0.5D,
                    trader.getZ(), new ItemStack(item, amount)));
        }
    }

    private static void clearActiveRoute(VillageSavedData.Village source, WanderingTrader trader) {
        if (source != null && trader.getUUID().toString().equals(source.activeCaravanId())) {
            source.setActiveCaravan("", -1L);
        }
    }

    private static void clearCargo(CompoundTag tag) {
        tag.putBoolean(CARAVAN_KEY, false);
        tag.remove(CARGO_KEY);
        tag.remove("vr_trade_source_village");
        tag.remove("vr_trade_destination_village");
        tag.remove("vr_trade_destination_pos");
        tag.remove("vr_trade_expires");
    }

    private static boolean hasActiveCaravan(ServerLevel level, String sourceId, BlockPos center) {
        AABB area = new AABB(center).inflate(256.0D, 64.0D, 256.0D);
        return !level.getEntitiesOfClass(WanderingTrader.class, area,
                trader -> trader.getPersistentData().getBoolean(CARAVAN_KEY)
                        && sourceId.equals(trader.getPersistentData().getString("vr_trade_source_village")))
                .isEmpty();
    }

    private static BlockPos findSurfacePosition(ServerLevel level, BlockPos center, int min, int max) {
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int radius = min + level.random.nextInt(Math.max(1, max - min + 1));
            BlockPos column = new BlockPos(center.getX() + (int) Math.round(Math.cos(angle) * radius),
                    center.getY(), center.getZ() + (int) Math.round(Math.sin(angle) * radius));
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (surface.getY() > level.getMinBuildHeight() && surface.getY() < level.getMaxBuildHeight() - 1
                    && level.getBlockState(surface).isAir() && level.getFluidState(surface).isEmpty()
                    && level.getBlockState(surface.below()).isSolid()) return surface;
        }
        return null;
    }

    private static boolean routeChunksLoaded(ServerLevel level, BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) / 8.0D));
        for (int i = 0; i <= steps; i++) {
            double fraction = i / (double) steps;
            BlockPos sample = BlockPos.containing(from.getX() + dx * fraction,
                    from.getY(), from.getZ() + dz * fraction);
            if (!level.hasChunkAt(sample)) return false;
        }
        return true;
    }

    private static String displayName(String itemId) {
        int separator = itemId.indexOf(':');
        String path = separator >= 0 ? itemId.substring(separator + 1) : itemId;
        return path.replace('_', ' ');
    }

    private VillageTradeManager() {}
}
