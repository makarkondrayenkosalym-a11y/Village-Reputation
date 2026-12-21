package com.villagereputation.network;

import com.villagereputation.VillageReputation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

import java.util.Optional;

public final class NetworkHandler {
    private static final String PROTOCOL = "4";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VillageReputation.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(nextId++, VillageSyncPacket.class,
                VillageSyncPacket::encode, VillageSyncPacket::decode, VillageSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, TravelPacket.class,
                TravelPacket::encode, TravelPacket::decode, TravelPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, SettingsPacket.class,
                SettingsPacket::encode, SettingsPacket::decode, SettingsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, VillagerSpeechPacket.class,
                VillagerSpeechPacket::encode, VillagerSpeechPacket::decode, VillagerSpeechPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, ConversationUiPacket.class,
                ConversationUiPacket::encode, ConversationUiPacket::decode, ConversationUiPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, ConversationChoicePacket.class,
                ConversationChoicePacket::encode, ConversationChoicePacket::decode, ConversationChoicePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ConversationClosePacket.class,
                ConversationClosePacket::encode, ConversationClosePacket::decode, ConversationClosePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ConversationNewsActionPacket.class,
                ConversationNewsActionPacket::encode, ConversationNewsActionPacket::decode, ConversationNewsActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, VillageEventChoicePacket.class,
                VillageEventChoicePacket::encode, VillageEventChoicePacket::decode, VillageEventChoicePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendSpeech(net.minecraft.server.level.ServerPlayer player,
                                  String speaker, String message, int tone) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new VillagerSpeechPacket(speaker, message, tone));
    }

    public static void sendConversation(net.minecraft.server.level.ServerPlayer player, ConversationUiPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToPlayer(net.minecraft.server.level.ServerPlayer player, VillageSyncPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToServer(SettingsPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(TravelPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(ConversationChoicePacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(ConversationClosePacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(ConversationNewsActionPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(VillageEventChoicePacket packet) {
        CHANNEL.sendToServer(packet);
    }

    private NetworkHandler() {}
}
