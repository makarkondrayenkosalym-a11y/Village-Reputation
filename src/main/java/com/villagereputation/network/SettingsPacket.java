package com.villagereputation.network;

import com.villagereputation.config.ModConfig;
import com.villagereputation.data.VillageSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class SettingsPacket {
    private final String key;
    private final boolean value;

    public SettingsPacket(String key, boolean value) {
        this.key = key;
        this.value = value;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(key, 32);
        buffer.writeBoolean(value);
    }

    public static SettingsPacket decode(FriendlyByteBuf buffer) {
        return new SettingsPacket(buffer.readUtf(32), buffer.readBoolean());
    }

    public static void handle(SettingsPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() instanceof ServerPlayer player) {
                VillageSavedData data = VillageSavedData.get(player.serverLevel());
                data.setSetting(packet.key, packet.value);
                if (packet.key.equals("radius")) {
                    data.setVillageRadius(ModConfig.VILLAGE_RADIUS.get());
                }
            }
        });
        context.setPacketHandled(true);
    }
}
