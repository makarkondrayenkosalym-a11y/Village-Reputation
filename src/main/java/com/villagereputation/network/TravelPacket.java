package com.villagereputation.network;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.network.NetworkEvent;

import java.util.Set;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Server-authoritative fast travel to a village the player has actually visited. */
public final class TravelPacket {
    private static final Map<UUID, PendingTravel> PENDING = new HashMap<>();
    private static final long LOAD_TIMEOUT_TICKS = 20L * 30L;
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

            if (PENDING.containsKey(player.getUUID())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§eПеремещение уже подготавливается."), true);
                return;
            }

            // Request the destination asynchronously. The ticket lets the server load
            // the village chunk over subsequent ticks instead of blocking the packet thread.
            BlockPos center = village.center();
            ChunkPos chunkPos = new ChunkPos(center);
            targetLevel.getChunkSource().addRegionTicket(
                    TicketType.POST_TELEPORT, chunkPos, 1, player.getId());
            PENDING.put(player.getUUID(), new PendingTravel(
                    packet.villageId, player.serverLevel().dimension(),
                    targetLevel.dimension(), center, chunkPos, player.getId(),
                    player.getServer().overworld().getGameTime()));
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§eЗагружаю окрестности деревни..."), true);
        });
        context.setPacketHandled(true);
    }

    /** Called from the server tick; all chunk checks and teleporting stay on the server thread. */
    public static void tickPending(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, PendingTravel>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, PendingTravel> entry = iterator.next();
            UUID playerId = entry.getKey();
            PendingTravel pending = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            ServerLevel level = server.getLevel(pending.dimension);

            if (player == null || level == null) {
                removeTicket(level, pending);
                iterator.remove();
                continue;
            }

            // The request can take several ticks while chunks load. Revalidate it
            // before teleporting so a revoked hero status, changed dimension or
            // lost visit record cannot leave a stale authorised travel request.
            VillageSavedData currentData = VillageSavedData.get(player.serverLevel());
            VillageSavedData.Village currentVillage = currentData.getVillage(pending.villageId);
            if (!player.serverLevel().dimension().equals(pending.originDimension)
                    || currentVillage == null
                    || !currentVillage.dimension().equals(pending.dimension.location().toString())
                    || !hasVisited(player, pending.villageId)
                    || currentVillage.getReputation(player.getUUID()) < 100
                    || now < player.getPersistentData().getLong("vr_travel_cooldown")) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§eПеремещение отменено: условия больше не выполнены."), true);
                removeTicket(level, pending);
                iterator.remove();
                continue;
            }

            if (now - pending.startedAt > LOAD_TIMEOUT_TICKS) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§cНе удалось загрузить деревню. Попробуй ещё раз позже."), true);
                removeTicket(level, pending);
                iterator.remove();
                continue;
            }

            if (!level.hasChunkAt(pending.center)) continue;

            BlockPos safePos = findSafePosition(level, pending.center, player);
            if (safePos == null) continue;

            long cooldownUntil = now + 20L * 30L;
            player.getPersistentData().putLong("vr_travel_cooldown", cooldownUntil);
            player.teleportTo(level, safePos.getX() + 0.5D, safePos.getY(),
                    safePos.getZ() + 0.5D, Set.<RelativeMovement>of(),
                    player.getYRot(), player.getXRot());
            player.fallDistance = 0.0F;
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§6✦ Перемещение в деревню §f" + safePos.getX() + ", " + safePos.getZ()), false);
            removeTicket(level, pending);
            iterator.remove();
        }
    }

    private static void removeTicket(ServerLevel level, PendingTravel pending) {
        if (level != null) {
            level.getChunkSource().removeRegionTicket(
                    TicketType.POST_TELEPORT, pending.chunkPos, 1, pending.ticketId);
        }
    }

    private static final class PendingTravel {
        private final String villageId;
        private final ResourceKey<Level> originDimension;
        private final ResourceKey<Level> dimension;
        private final BlockPos center;
        private final ChunkPos chunkPos;
        private final int ticketId;
        private final long startedAt;

        private PendingTravel(String villageId, ResourceKey<Level> originDimension,
                              ResourceKey<Level> dimension, BlockPos center,
                              ChunkPos chunkPos, int ticketId, long startedAt) {
            this.villageId = villageId;
            this.originDimension = originDimension;
            this.dimension = dimension;
            this.center = center.immutable();
            this.chunkPos = chunkPos;
            this.ticketId = ticketId;
            this.startedAt = startedAt;
        }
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
        // Search a compact ring around the settlement center. Only ticket-loaded chunks are inspected.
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
