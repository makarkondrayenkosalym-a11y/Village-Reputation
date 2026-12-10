package com.villagereputation.network;

import com.villagereputation.client.ClientVillageData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class VillageSyncPacket {
    private final boolean hasVillage;
    private final String villageId;
    private final int reputation;
    private final int population;
    private final int guardCount;
    private final String mayorName;
    private final int relationships;
    private final int familyLinks;
    private final int food;
    private final int wealth;
    private final int safety;
    private final int wellbeing;
    private final int villageRadius;
    private final String latestNews;
    private final String residentSummary;
    private final String reputationHistory;
    private final String stockSummary;
    private final String warehouseSummary;
    private final String orderSummary;
    private final String visitedVillages;
    private final boolean guardsEnabled;
    private final boolean eventsEnabled;
    private final boolean restorationEnabled;
    private final boolean hudEnabled;

    public VillageSyncPacket(boolean hasVillage, String villageId, int reputation, int population,
                             int guardCount, String mayorName, int relationships, int familyLinks,
                             int food, int wealth, int safety, int wellbeing, int villageRadius,
                             String latestNews, String residentSummary, String reputationHistory, String stockSummary,
                             String warehouseSummary, String orderSummary, String visitedVillages,
                             boolean guardsEnabled, boolean eventsEnabled,
                             boolean restorationEnabled, boolean hudEnabled) {
        this.hasVillage = hasVillage;
        this.villageId = villageId;
        this.reputation = reputation;
        this.population = population;
        this.guardCount = guardCount;
        this.mayorName = mayorName == null ? "" : mayorName;
        this.relationships = relationships;
        this.familyLinks = familyLinks;
        this.food = food;
        this.wealth = wealth;
        this.safety = safety;
        this.wellbeing = wellbeing;
        this.villageRadius = villageRadius;
        this.latestNews = latestNews;
        this.residentSummary = residentSummary;
        this.reputationHistory = reputationHistory;
        this.stockSummary = stockSummary;
        this.warehouseSummary = warehouseSummary == null ? "" : warehouseSummary;
        this.orderSummary = orderSummary;
        this.visitedVillages = visitedVillages == null ? "" : visitedVillages;
        this.guardsEnabled = guardsEnabled;
        this.eventsEnabled = eventsEnabled;
        this.restorationEnabled = restorationEnabled;
        this.hudEnabled = hudEnabled;
    }

    public static VillageSyncPacket empty(int villageRadius, boolean guards, boolean events,
                                           boolean restoration, boolean hud, String visitedVillages) {
        return new VillageSyncPacket(false, "", 50, 0, 0, "", 0, 0, 0, 0, 0, 0, villageRadius,
                "", "", "", "", "", "", visitedVillages, guards, events, restoration, hud);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeBoolean(hasVillage);
        buffer.writeUtf(villageId, 64);
        buffer.writeVarInt(reputation);
        buffer.writeVarInt(population);
        buffer.writeVarInt(guardCount);
        buffer.writeUtf(mayorName, 64);
        buffer.writeVarInt(relationships);
        buffer.writeVarInt(familyLinks);
        buffer.writeVarInt(food);
        buffer.writeVarInt(wealth);
        buffer.writeVarInt(safety);
        buffer.writeVarInt(wellbeing);
        buffer.writeVarInt(villageRadius);
        buffer.writeUtf(latestNews, 512);
        buffer.writeUtf(residentSummary, 8192);
        buffer.writeUtf(reputationHistory, 512);
        buffer.writeUtf(stockSummary, 256);
        buffer.writeUtf(warehouseSummary, 32767);
        buffer.writeUtf(orderSummary, 1024);
        buffer.writeUtf(visitedVillages, 8192);
        buffer.writeBoolean(guardsEnabled);
        buffer.writeBoolean(eventsEnabled);
        buffer.writeBoolean(restorationEnabled);
        buffer.writeBoolean(hudEnabled);
    }

    public static VillageSyncPacket decode(FriendlyByteBuf buffer) {
        return new VillageSyncPacket(buffer.readBoolean(), buffer.readUtf(64),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(64),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUtf(512), buffer.readUtf(8192), buffer.readUtf(512), buffer.readUtf(256),
                buffer.readUtf(32767), buffer.readUtf(1024),
                buffer.readUtf(8192), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean());
    }

    public static void handle(VillageSyncPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientVillageData.accept(packet)));
        context.setPacketHandled(true);
    }

    public boolean hasVillage() { return hasVillage; }
    public String villageId() { return villageId; }
    public int reputation() { return reputation; }
    public int population() { return population; }
    public int guardCount() { return guardCount; }
    public String mayorName() { return mayorName; }
    public int relationships() { return relationships; }
    public int familyLinks() { return familyLinks; }
    public int food() { return food; }
    public int wealth() { return wealth; }
    public int safety() { return safety; }
    public int wellbeing() { return wellbeing; }
    public int villageRadius() { return villageRadius; }
    public String latestNews() { return latestNews; }
    public String residentSummary() { return residentSummary; }
    public String reputationHistory() { return reputationHistory; }
    public String stockSummary() { return stockSummary; }
    public String warehouseSummary() { return warehouseSummary; }
    public String orderSummary() { return orderSummary; }
    public String visitedVillages() { return visitedVillages; }
    public boolean guardsEnabled() { return guardsEnabled; }
    public boolean eventsEnabled() { return eventsEnabled; }
    public boolean restorationEnabled() { return restorationEnabled; }
    public boolean hudEnabled() { return hudEnabled; }
}
