package com.villagereputation.network;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class SettingsPacket {
    private final String key;
    private final int value;

    public SettingsPacket(String key, boolean value) {
        this(key, value ? 1 : 0);
    }

    public SettingsPacket(String key, int value) {
        this.key = key;
        this.value = value;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(key, 32);
        buffer.writeVarInt(value);
    }

    public static SettingsPacket decode(FriendlyByteBuf buffer) {
        return new SettingsPacket(buffer.readUtf(32), buffer.readVarInt());
    }

    public static void handle(SettingsPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                if (!player.isCreative()) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            "village_reputation.creative_settings_only"), true);
                    return;
                }
                VillageSavedData data = VillageSavedData.get(player.serverLevel());
                if (packet.key.equals("radius")) {
                    data.setVillageRadius(packet.value);
                } else {
                    data.setSetting(packet.key, packet.value != 0);
                }
            }
        });
        context.setPacketHandled(true);
    }
}
