package com.villagereputation.client;

import com.villagereputation.network.VillageSyncPacket;

public final class ClientVillageData {
    public static boolean hasVillage;
    public static String villageId = "";
    public static int reputation = 50;
    public static int population;
    public static int guardCount;
    public static String mayorName = "";
    public static int relationships;
    public static int familyLinks;
    public static int food;
    public static int wealth;
    public static int safety;
    public static int wellbeing;
    public static int villageRadius = 500;
    public static String latestNews = "";
    public static String residentSummary = "";
    public static String reputationHistory = "";
    public static String stockSummary = "";
    public static String warehouseSummary = "";
    public static String orderSummary = "";
    public static String visitedVillages = "";
    public static boolean guardsEnabled = true;
    public static boolean eventsEnabled = true;
    public static boolean restorationEnabled = true;
    public static boolean hudEnabled = true;

    public static void accept(VillageSyncPacket packet) {
        hasVillage = packet.hasVillage();
        villageId = packet.villageId();
        reputation = packet.reputation();
        population = packet.population();
        guardCount = packet.guardCount();
        mayorName = packet.mayorName();
        relationships = packet.relationships();
        familyLinks = packet.familyLinks();
        food = packet.food();
        wealth = packet.wealth();
        safety = packet.safety();
        wellbeing = packet.wellbeing();
        villageRadius = packet.villageRadius();
        latestNews = packet.latestNews();
        residentSummary = packet.residentSummary();
        reputationHistory = packet.reputationHistory();
        stockSummary = packet.stockSummary();
        warehouseSummary = packet.warehouseSummary();
        orderSummary = packet.orderSummary();
        visitedVillages = packet.visitedVillages();
        guardsEnabled = packet.guardsEnabled();
        eventsEnabled = packet.eventsEnabled();
        restorationEnabled = packet.restorationEnabled();
        hudEnabled = packet.hudEnabled();
    }

    private ClientVillageData() {}
}
