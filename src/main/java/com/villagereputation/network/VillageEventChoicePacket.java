package com.villagereputation.network;

import com.villagereputation.system.VillageEventManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Accept/decline choice for a time-limited village request shown in its own window. */
public final class VillageEventChoicePacket {
    private final String eventId;
    private final boolean accept;

    public VillageEventChoicePacket(String eventId, boolean accept) {
        this.eventId = eventId == null ? "" : (eventId.length() <= 64 ? eventId : eventId.substring(0, 64));
        this.accept = accept;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(eventId, 64);
        buffer.writeBoolean(accept);
    }

    public static VillageEventChoicePacket decode(FriendlyByteBuf buffer) {
        return new VillageEventChoicePacket(buffer.readUtf(64), buffer.readBoolean());
    }

    public static void handle(VillageEventChoicePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            VillageEventManager.choose(player, packet.eventId, packet.accept);
            NetworkHandler.sendConversation(player, ConversationUiPacket.close());
        });
        context.setPacketHandled(true);
    }
}
