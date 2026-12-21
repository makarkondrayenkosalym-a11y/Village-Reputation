package com.villagereputation.network;

import com.villagereputation.client.DialogueClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A passive, non-interactive villager line shown in the dialogue feed instead of chat. */
public final class VillagerSpeechPacket {
    private final String speaker;
    private final String message;
    private final int tone;

    public VillagerSpeechPacket(String speaker, String message, int tone) {
        this.speaker = safe(speaker, 64);
        this.message = safe(message, 512);
        this.tone = Math.max(0, Math.min(4, tone));
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(speaker, 64);
        buffer.writeUtf(message, 512);
        buffer.writeByte(tone);
    }

    public static VillagerSpeechPacket decode(FriendlyByteBuf buffer) {
        return new VillagerSpeechPacket(buffer.readUtf(64), buffer.readUtf(512), buffer.readUnsignedByte());
    }

    public static void handle(VillagerSpeechPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DialogueClientState.addPassive(packet.speaker, packet.message, packet.tone)));
        context.setPacketHandled(true);
    }

    public String speaker() { return speaker; }
    public String message() { return message; }
    public int tone() { return tone; }
}
