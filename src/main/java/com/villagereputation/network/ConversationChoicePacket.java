package com.villagereputation.network;

import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A choice submitted by the player through the conversation window. */
public final class ConversationChoicePacket {
    private final String villagerId;
    private final String token;
    private final int choice;

    public ConversationChoicePacket(String villagerId, String token, int choice) {
        this.villagerId = safe(villagerId, 64);
        this.token = safe(token, 64);
        this.choice = Math.max(0, Math.min(12, choice));
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(villagerId, 64);
        buffer.writeUtf(token, 64);
        buffer.writeVarInt(choice);
    }

    public static ConversationChoicePacket decode(FriendlyByteBuf buffer) {
        return new ConversationChoicePacket(buffer.readUtf(64), buffer.readUtf(64), buffer.readVarInt());
    }

    public static void handle(ConversationChoicePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) VillagerConversation.reply(player, packet.villagerId, packet.token, packet.choice);
        });
        context.setPacketHandled(true);
    }
}
