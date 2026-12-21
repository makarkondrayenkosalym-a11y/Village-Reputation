package com.villagereputation.network;

import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Lets the server release the resident if the player closes the conversation window. */
public final class ConversationClosePacket {
    public void encode(FriendlyByteBuf buffer) {}
    public static ConversationClosePacket decode(FriendlyByteBuf buffer) { return new ConversationClosePacket(); }

    public static void handle(ConversationClosePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) VillagerConversation.close(player, null);
        });
        context.setPacketHandled(true);
    }
}
