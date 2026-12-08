package com.villagereputation.network;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.network.NetworkEvent;

import java.util.Set;
import java.util.function.Supplier;

/** Server-authoritative fast travel to a village the player has actually visited. */
public final class TravelPacket {
    private final String villageId;

    public TravelPacket(String villageId) {
        this.villageId = villageId == null ? "" : villageId;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(villageId, 64);
    }

    public static TravelPacket decode(FriendlyByteBuf buffer) {
        return new TravelPacket(buffer.readUtf(64));
    }

    public static void handle(TravelPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || packet.villageId.isBlank() || player.getServer() == null) return;

            VillageSavedData data = VillageSavedData.get(player.serverLevel());
            VillageSavedData.Village village = data.getVillage(packet.villageId);
            if (village == null || !hasVisited(player, packet.villageId)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§cЭту деревню ещё нужно посетить лично."), true);
                return;
            }
            if (village.getReputation(player.getUUID()) < 100) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§eБыстрое перемещение откроется при репутации 100/100."), true);
                return;
            }

            long now = player.getServer().overworld().getGameTime();
            long cooldownUntil = player.getPersistentData().getLong("vr_travel_cooldown");
            if (now < cooldownUntil) {
                long seconds = Math.max(1L, (cooldownUntil - now + 19L) / 20L);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§7Передышка перед следующим перемещением: " + seconds + " сек."), true);
                return;
            }

            ResourceLocation dimensionId = ResourceLocation.tryParse(village.dimension());
            if (dimensionId == null) return;
            ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, dimensionId);
            ServerLevel targetLevel = player.getServer().getLevel(dimensionKey);
            if (targetLevel == null) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§cИзмерение этой деревни сейчас недоступно."), true);
                return;
            }

            // Never synchronously generate/load destination chunks from a network packet.
            // That can stall the integrated server for a long time on distant villages.
            if (!targetLevel.hasChunkAt(village.center())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§eЧанки этой деревни сейчас не загружены. Чтобы не подвесить мир, "
                                + "перемещение отменено. Посети деревню пешком и попробуй позже."), true);
                return;
            }

            BlockPos safePos = findSafePosition(targetLevel, village.center(), player);
            if (safePos == null) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§cРядом нет загруженного безопасного места. Подойди к деревне пешком и попробуй снова."), true);
                return;
            }

            player.getPersistentData().putLong("vr_travel_cooldown", now + 20L * 30L);
            player.teleportTo(targetLevel, safePos.getX() + 0.5D, safePos.getY(),
                    safePos.getZ() + 0.5D, Set.<RelativeMovement>of(),
                    player.getYRot(), player.getXRot());
            player.fallDistance = 0.0F;
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§6✦ Перемещение в деревню §f" + safePos.getX() + ", " + safePos.getZ()), false);
        });
        context.setPacketHandled(true);
    }

    private static boolean hasVisited(ServerPlayer player, String villageId) {
        net.minecraft.nbt.ListTag visited = player.getPersistentData()
                .getList("vr_visited_villages", net.minecraft.nbt.Tag.TAG_STRING);
        for (int i = 0; i < visited.size(); i++) {
            if (villageId.equals(visited.getString(i))) return true;
        }
        return false;
    }

    private static BlockPos findSafePosition(ServerLevel level, BlockPos center, ServerPlayer player) {
        // Search a compact ring around the settlement center. Heightmap access loads
        // the destination chunk through the normal server chunk source.
        for (int radius = 2; radius <= 8; radius++) {
            for (int x = -radius; x <= radius; x++) {
                BlockPos found = tryColumn(level, center.getX() + x, center.getZ() - radius, player);
                if (found != null) return found;
                found = tryColumn(level, center.getX() + x, center.getZ() + radius, player);
                if (found != null) return found;
            }
            for (int z = -radius + 1; z < radius; z++) {
                BlockPos found = tryColumn(level, center.getX() - radius, center.getZ() + z, player);
                if (found != null) return found;
                found = tryColumn(level, center.getX() + radius, center.getZ() + z, player);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static BlockPos tryColumn(ServerLevel level, int x, int z, ServerPlayer player) {
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, level.getMinBuildHeight(), z))) return null;
        // getHeight can trigger chunk loading; only inspect chunks already present.
        if (!level.hasChunkAt(new BlockPos(x, level.getMinBuildHeight(), z))) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight()) return null;
        BlockPos feet = new BlockPos(x, y, z);
        BlockPos head = feet.above();
        BlockPos floor = feet.below();
        if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return null;
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                || !level.getBlockState(head).getCollisionShape(level, head).isEmpty()) return null;
        if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(head).isEmpty()) return null;
        double dx = x + 0.5D - player.getX();
        double dy = y - player.getY();
        double dz = z + 0.5D - player.getZ();
        if (!level.noCollision(player, player.getBoundingBox().move(dx, dy, dz))) return null;
        return feet;
    }

    private TravelPacket() {
        this("");
    }
}
