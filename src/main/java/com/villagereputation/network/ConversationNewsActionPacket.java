package com.villagereputation.network;

import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Clicks inside the in-window village chronicle. */
public final class ConversationNewsActionPacket {
    private final String villagerId;
    private final String token;
    private final int action;
    private final int value;
    private final int page;

    public ConversationNewsActionPacket(String villagerId, String token, int action, int value, int page) {
        this.villagerId = safe(villagerId, 64);
        this.token = safe(token, 64);
        this.action = Math.max(0, Math.min(1, action));
        this.value = Math.max(0, value);
        this.page = Math.max(0, page);
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(villagerId, 64);
        buffer.writeUtf(token, 64);
        buffer.writeByte(action);
        buffer.writeVarInt(value);
        buffer.writeVarInt(page);
    }

    public static ConversationNewsActionPacket decode(FriendlyByteBuf buffer) {
        return new ConversationNewsActionPacket(buffer.readUtf(64), buffer.readUtf(64),
                buffer.readUnsignedByte(), buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(ConversationNewsActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (packet.action == 0) {
                VillagerConversation.browseNews(player, packet.villagerId, packet.token, packet.value);
            } else {
                VillagerConversation.showNewsDetail(player, packet.villagerId, packet.token,
                        packet.value, packet.page);
            }
        });
        context.setPacketHandled(true);
    }
}
