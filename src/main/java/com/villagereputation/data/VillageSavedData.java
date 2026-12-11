package com.villagereputation.data;

import com.villagereputation.config.ModConfig;
import com.villagereputation.system.VillageEconomyPolicy;
import com.villagereputation.system.VillageChroniclePolicy;
import com.villagereputation.system.VillageJobPolicy;
import com.villagereputation.reputation.ReputationScale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

public final class VillageSavedData extends SavedData {
    private static final String DATA_NAME = "village_reputation";
    private final Map<String, Village> villages = new LinkedHashMap<>();
    private final Map<String, PendingEventEntityCleanup> pendingEventEntityCleanups = new LinkedHashMap<>();
    private final Map<String, PendingEventRaidCleanup> pendingEventRaidCleanups = new LinkedHashMap<>();
    private final Map<String, PendingEventBlockCleanup> pendingEventBlockCleanups = new LinkedHashMap<>();
    private boolean guardsEnabled = true;
    private boolean eventsEnabled = true;
    private boolean restorationEnabled = true;
    private boolean hudEnabled = true;
    private int villageRadius;

    public VillageSavedData() {
        villageRadius = ModConfig.VILLAGE_RADIUS.get();
        guardsEnabled = ModConfig.GUARDS_ENABLED.get();
        eventsEnabled = ModConfig.EVENTS_ENABLED.get();
        restorationEnabled = ModConfig.RESTORATION_ENABLED.get();
    }

    public static VillageSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(VillageSavedData::load, VillageSavedData::new, DATA_NAME);
    }

    public Collection<Village> villages() {
        return Collections.unmodifiableCollection(villages.values());
    }

    public record PendingEventEntityCleanup(UUID entityId, String dimension, String action,
                                            long expiresAt) {}
    public record PendingEventRaidCleanup(String eventId, String dimension, long expiresAt) {}
    public record PendingEventBlockCleanup(BlockPos pos, String dimension, String action,
                                           long expiresAt) {}

    private static String cleanupKey(String dimension, String id) {
        return (dimension == null ? "" : dimension) + "|" + (id == null ? "" : id);
    }

    public void queueEventEntityCleanup(UUID entityId, String dimension, String action, long expiresAt) {
        if (entityId == null || dimension == null || dimension.isBlank()
                || action == null || action.isBlank()) return;
        String key = cleanupKey(dimension, entityId.toString());
        pendingEventEntityCleanups.put(key,
                new PendingEventEntityCleanup(entityId, dimension, action, expiresAt));
        while (pendingEventEntityCleanups.size() > 2048) {
            pendingEventEntityCleanups.remove(pendingEventEntityCleanups.keySet().iterator().next());
        }
        setDirty();
    }

    /** Takes an exact UUID cleanup marker once; old markers expire without loading their chunks. */
    public String takeEventEntityCleanup(UUID entityId, String dimension, long now) {
        if (entityId == null || dimension == null) return "";
        String key = cleanupKey(dimension, entityId.toString());
        PendingEventEntityCleanup cleanup = pendingEventEntityCleanups.get(key);
        if (cleanup == null) return "";
        pendingEventEntityCleanups.remove(key);
        setDirty();
        return cleanup.expiresAt() > 0L && now > cleanup.expiresAt() ? "" : cleanup.action();
    }

    public void queueEventRaidCleanup(String eventId, String dimension, long expiresAt) {
        if (eventId == null || eventId.isBlank() || dimension == null || dimension.isBlank()) return;
        String key = cleanupKey(dimension, eventId);
        pendingEventRaidCleanups.put(key, new PendingEventRaidCleanup(eventId, dimension, expiresAt));
        while (pendingEventRaidCleanups.size() > 512) {
            pendingEventRaidCleanups.remove(pendingEventRaidCleanups.keySet().iterator().next());
        }
        setDirty();
    }

    /** Raid markers remain active until expiry because several pillagers may load at different times. */
    public boolean hasEventRaidCleanup(String eventId, String dimension, long now) {
        if (eventId == null || eventId.isBlank() || dimension == null) return false;
        String key = cleanupKey(dimension, eventId);
        PendingEventRaidCleanup cleanup = pendingEventRaidCleanups.get(key);
        if (cleanup == null) return false;
        if (cleanup.expiresAt() > 0L && now > cleanup.expiresAt()) {
            pendingEventRaidCleanups.remove(key);
            setDirty();
            return false;
        }
        return true;
    }

    public void queueEventBlockCleanup(BlockPos pos, String dimension, String action, long expiresAt) {
        if (pos == null || dimension == null || dimension.isBlank()
                || action == null || action.isBlank()) return;
        String key = cleanupKey(dimension, Long.toString(pos.asLong()));
        pendingEventBlockCleanups.put(key,
                new PendingEventBlockCleanup(pos.immutable(), dimension, action, expiresAt));
        while (pendingEventBlockCleanups.size() > 512) {
            pendingEventBlockCleanups.remove(pendingEventBlockCleanups.keySet().iterator().next());
        }
        setDirty();
    }

    /** Returns and removes matching chunk markers, dropping expired markers as well. */
    public List<PendingEventBlockCleanup> takeEventBlockCleanupsForChunk(
            String dimension, int chunkX, int chunkZ, long now) {
        if (dimension == null) return List.of();
        List<PendingEventBlockCleanup> result = new ArrayList<>();
        var iterator = pendingEventBlockCleanups.entrySet().iterator();
        boolean changed = false;
        while (iterator.hasNext()) {
            PendingEventBlockCleanup cleanup = iterator.next().getValue();
            boolean expired = cleanup.expiresAt() > 0L && now > cleanup.expiresAt();
            boolean inChunk = dimension.equals(cleanup.dimension())
                    && (cleanup.pos().getX() >> 4) == chunkX
                    && (cleanup.pos().getZ() >> 4) == chunkZ;
            if (expired) {
                iterator.remove();
                changed = true;
            } else if (inChunk) {
                result.add(cleanup);
                iterator.remove();
                changed = true;
            }
        }
        if (changed) setDirty();
        return List.copyOf(result);
    }

    /**
     * Resolves the village a resident was registered in. The persistent village ID is
     * authoritative; the resident set is used to migrate worlds created before IDs existed.
     */
    public Village villageForVillager(Villager villager) {
        if (villager == null) return null;
        CompoundTag tag = villager.getPersistentData();
        String dimension = villager.level().dimension().location().toString();
        String savedId = tag.getString("vr_village_id");
        Village village = savedId.isBlank() ? null : villages.get(savedId);
        if (village != null && village.dimension().equals(dimension)
                && village.containsResident(villager.getUUID())) return village;

        village = findVillageForResident(villager.getUUID());
        if (village != null && !village.dimension().equals(dimension)) return null;
        if (village != null) tag.putString("vr_village_id", village.id());
        return village;
    }

    public Village findVillageForResident(UUID residentId) {
        if (residentId == null) return null;
        for (Village village : villages.values()) {
            if (village.containsResident(residentId)) return village;
        }
        return null;
    }

    public Village registerVillager(ServerLevel level, Villager villager) {
        String dimension = level.dimension().location().toString();
        Village knownVillage = findVillageForResident(villager.getUUID());
        // A resident temporarily seen in another dimension must not be duplicated
        // into a second settlement; their original record remains until they return.
        if (knownVillage != null && !knownVillage.dimension.equals(dimension)) return null;
        BlockPos pos = villager.blockPosition();
        CompoundTag residentTag = villager.getPersistentData();
        List<BlockPos> villagePois = level.getPoiManager()
                .getInRange(holder -> holder.is(PoiTypeTags.VILLAGE), pos, 96, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos)
                .toList();
        BlockPos detectedCenter = villagePois.isEmpty() ? pos : averagePosition(villagePois);

        Village closest = villageForVillager(villager);
        double bestDistance = 128.0D * 128.0D;
        if (closest == null) {
            for (Village candidate : villages.values()) {
                if (!candidate.dimension.equals(dimension)) continue;
                double distance = candidate.center().distToCenterSqr(
                        detectedCenter.getX() + 0.5D, detectedCenter.getY() + 0.5D, detectedCenter.getZ() + 0.5D);
                if (distance < bestDistance) {
                    closest = candidate;
                    bestDistance = distance;
                }
            }
        }

        // A lone wandering villager without village POIs must not create a fake village.
        if (closest == null && villagePois.isEmpty()) return null;
        if (closest == null) {
            closest = new Village(UUID.randomUUID().toString(), dimension, detectedCenter);
            villages.put(closest.id, closest);
        }
        closest.observe(villager.getUUID(), pos, level.getGameTime(),
                residentIdentityName(villager), residentProfession(villager), villagePois.isEmpty());
        residentTag.putString("vr_village_id", closest.id());
        if (!villager.isBaby()) closest.assignMayor(villager.getUUID(), residentIdentityName(villager));
        if (closest.isMayor(villager.getUUID())) residentTag.putBoolean("vr_mayor", true);
        closest.updateResidentAge(villager.getUUID(), residentTag.getInt("vr_age_years"));
        if (!villagePois.isEmpty()) closest.updateCenterFromPois(villagePois);
        setDirty();
        return closest;
    }

    private static BlockPos averagePosition(List<BlockPos> positions) {
        long x = 0;
        long y = 0;
        long z = 0;
        for (BlockPos pos : positions) {
            x += pos.getX();
            y += pos.getY();
            z += pos.getZ();
        }
        int count = Math.max(1, positions.size());
        return BlockPos.containing(x / (double) count, y / (double) count, z / (double) count);
    }

    public void unregisterVillager(ResourceKey<Level> dimension, BlockPos pos, UUID villagerId) {
        unregisterVillager(dimension, pos, villagerId, "");
    }

    public void unregisterVillager(ResourceKey<Level> dimension, BlockPos pos, UUID villagerId, String villageId) {
        String dimensionId = dimension.location().toString();
        Village village = villageId == null || villageId.isBlank() ? null : getVillage(villageId);
        if (village == null || !village.dimension().equals(dimensionId)
                || !village.containsResident(villagerId)) {
            village = findVillageForResident(villagerId);
        }
        if (village == null || !village.dimension().equals(dimensionId)) {
            village = findNearest(dimension, pos, 128);
        }
        if (village != null && village.removeResident(villagerId)) setDirty();
    }

    public void updateResidentAge(Village village, UUID villagerId, int age) {
        if (village != null && village.updateResidentAge(villagerId, Math.max(0, age))) setDirty();
    }

    /** Refreshes saved identity and the custom occupation without storing the visible nameplate. */
    public void refreshResident(Village village, Villager villager) {
        if (village != null && villager != null
                && village.refreshResident(villager.getUUID(), residentIdentityName(villager),
                residentProfession(villager))) {
            setDirty();
        }
    }

    private static String residentIdentityName(Villager villager) {
        String saved = villager.getPersistentData().getString("vr_identity_name");
        return saved.isBlank() ? villager.getName().getString() : saved;
    }

    private static String residentProfession(Villager villager) {
        String role = villager.getPersistentData().getString("vr_job_role");
        return role.isBlank() ? String.valueOf(villager.getVillagerData().getProfession())
                : "village_reputation:" + role;
    }

    public Village findNearest(ResourceKey<Level> dimension, BlockPos pos, int radius) {
        String dimensionId = dimension.location().toString();
        double radiusSquared = (double) radius * radius;
        Village result = null;
        double bestDistance = radiusSquared;
        for (Village village : villages.values()) {
            if (!village.dimension.equals(dimensionId)) continue;
            double distance = village.center().distToCenterSqr(
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (distance <= bestDistance) {
                result = village;
                bestDistance = distance;
            }
        }
        return result;
    }

    public Village getVillage(String id) { return villages.get(id); }
    public int villageRadius() { return villageRadius; }
    public boolean guardsEnabled() { return guardsEnabled; }
    public boolean eventsEnabled() { return eventsEnabled; }
    public boolean restorationEnabled() { return restorationEnabled; }
    public boolean hudEnabled() { return hudEnabled; }

    public void setSetting(String key, boolean value) {
        switch (key) {
            case "guards" -> guardsEnabled = value;
            case "events" -> eventsEnabled = value;
            case "restoration" -> restorationEnabled = value;
            case "hud" -> hudEnabled = value;
            default -> { return; }
        }
        setDirty();
    }

    public void setVillageRadius(int value) {
        villageRadius = clamp(value, 64, 2000);
        setDirty();
    }

    public int changeReputation(Village village, UUID playerId, int amount, long gameTime, int forgivenessInterval) {
        if (village == null || amount == 0) return village == null ? 50 : village.getReputation(playerId);
        ReputationEntry entry = village.reputation.computeIfAbsent(playerId, ignored -> new ReputationEntry());
        int previousScore = entry.score;
        entry.score = ReputationScale.applyChange(entry.score, amount);
        village.addReputationHistory(playerId, entry.score - previousScore, gameTime);
        if (amount < 0) {
            entry.lastCrimeTick = gameTime;
            entry.nextForgivenessTick = gameTime + Math.max(1, forgivenessInterval);
        }
        setDirty();
        return entry.score;
    }

    public void processForgiveness(long gameTime, int interval) {
        boolean changed = false;
        int safeInterval = Math.max(1, interval);
        for (Village village : villages.values()) {
            for (ReputationEntry entry : village.reputation.values()) {
                if (entry.score < 50 && entry.nextForgivenessTick > 0 && gameTime >= entry.nextForgivenessTick) {
                    long elapsedSteps = 1L + (gameTime - entry.nextForgivenessTick) / safeInterval;
                    int gain = (int) Math.min(50 - entry.score, elapsedSteps);
                    entry.score += gain;
                    entry.nextForgivenessTick = entry.score < 50
                            ? entry.nextForgivenessTick + elapsedSteps * safeInterval : 0;
                    changed = true;
                }
            }
        }
        if (changed) setDirty();
    }

    public void addNews(Village village, String message) {
        addNews(village, message, VillageChroniclePolicy.defaultDetails(message));
    }

    public void addNews(Village village, String message, String details) {
        if (village == null || message == null || message.isBlank()) return;
        village.addNews(message, details);
        setDirty();
    }

    public void recordRelationship(Village village, UUID first, UUID second, int amount) {
        if (village == null) return;
        village.addRelationship(first, second, amount);
        setDirty();
    }

    public void markChanged() {
        setDirty();
    }

    public boolean acceptGift(Village village, UUID villagerId, long day) {
        if (village == null || villagerId == null) return false;
        GiftUsage usage = village.giftUsage.computeIfAbsent(villagerId, ignored -> new GiftUsage());
        if (usage.day != day) {
            usage.day = day;
            usage.count = 0;
        }
        // Every resident can accept two gifts per Minecraft day.
        if (usage.count >= 2) return false;
        usage.count++;
        setDirty();
        return true;
    }

    public boolean acceptTrade(Village village, UUID playerId, long day) {
        if (village == null) return false;
        TradeUsage usage = village.tradeUsage.computeIfAbsent(playerId, ignored -> new TradeUsage());
        if (usage.day != day) {
            usage.day = day;
            usage.count = 0;
        }
        if (usage.count >= 5) return false;
        usage.count++;
        setDirty();
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("guardsEnabled", guardsEnabled);
        tag.putBoolean("eventsEnabled", eventsEnabled);
        tag.putBoolean("restorationEnabled", restorationEnabled);
        tag.putBoolean("hudEnabled", hudEnabled);
        tag.putInt("villageRadius", villageRadius);
        ListTag villageList = new ListTag();
        for (Village village : villages.values()) villageList.add(village.save());
        tag.put("villages", villageList);

        ListTag entityCleanupTag = new ListTag();
        for (PendingEventEntityCleanup cleanup : pendingEventEntityCleanups.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("entity", cleanup.entityId());
            entry.putString("dimension", cleanup.dimension());
            entry.putString("action", cleanup.action());
            entry.putLong("expiresAt", cleanup.expiresAt());
            entityCleanupTag.add(entry);
        }
        tag.put("pendingEventEntityCleanups", entityCleanupTag);

        ListTag raidCleanupTag = new ListTag();
        for (PendingEventRaidCleanup cleanup : pendingEventRaidCleanups.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("event", cleanup.eventId());
            entry.putString("dimension", cleanup.dimension());
            entry.putLong("expiresAt", cleanup.expiresAt());
            raidCleanupTag.add(entry);
        }
        tag.put("pendingEventRaidCleanups", raidCleanupTag);

        ListTag blockCleanupTag = new ListTag();
        for (PendingEventBlockCleanup cleanup : pendingEventBlockCleanups.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", cleanup.pos().asLong());
            entry.putString("dimension", cleanup.dimension());
            entry.putString("action", cleanup.action());
            entry.putLong("expiresAt", cleanup.expiresAt());
            blockCleanupTag.add(entry);
        }
        tag.put("pendingEventBlockCleanups", blockCleanupTag);
        return tag;
    }

    public static VillageSavedData load(CompoundTag tag) {
        VillageSavedData data = new VillageSavedData();
        if (tag.contains("guardsEnabled")) data.guardsEnabled = tag.getBoolean("guardsEnabled");
        if (tag.contains("eventsEnabled")) data.eventsEnabled = tag.getBoolean("eventsEnabled");
        if (tag.contains("restorationEnabled")) data.restorationEnabled = tag.getBoolean("restorationEnabled");
        if (tag.contains("hudEnabled")) data.hudEnabled = tag.getBoolean("hudEnabled");
        if (tag.contains("villageRadius")) data.villageRadius = clamp(tag.getInt("villageRadius"), 64, 2000);
        ListTag villageList = tag.getList("villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < villageList.size(); i++) {
            Village village = Village.load(villageList.getCompound(i));
            data.villages.put(village.id, village);
        }

        ListTag entityCleanupTag = tag.getList("pendingEventEntityCleanups", Tag.TAG_COMPOUND);
        for (int i = 0; i < entityCleanupTag.size() && data.pendingEventEntityCleanups.size() < 2048; i++) {
            CompoundTag entry = entityCleanupTag.getCompound(i);
            if (!entry.hasUUID("entity")) continue;
            String dimension = entry.getString("dimension");
            String action = entry.getString("action");
            if (dimension.isBlank() || action.isBlank()) continue;
            PendingEventEntityCleanup cleanup = new PendingEventEntityCleanup(
                    entry.getUUID("entity"), dimension, action, entry.getLong("expiresAt"));
            data.pendingEventEntityCleanups.put(cleanupKey(dimension, cleanup.entityId().toString()), cleanup);
        }

        ListTag raidCleanupTag = tag.getList("pendingEventRaidCleanups", Tag.TAG_COMPOUND);
        for (int i = 0; i < raidCleanupTag.size() && data.pendingEventRaidCleanups.size() < 512; i++) {
            CompoundTag entry = raidCleanupTag.getCompound(i);
            String eventId = entry.getString("event");
            String dimension = entry.getString("dimension");
            if (eventId.isBlank() || dimension.isBlank()) continue;
            PendingEventRaidCleanup cleanup = new PendingEventRaidCleanup(
                    eventId, dimension, entry.getLong("expiresAt"));
            data.pendingEventRaidCleanups.put(cleanupKey(dimension, eventId), cleanup);
        }

        ListTag blockCleanupTag = tag.getList("pendingEventBlockCleanups", Tag.TAG_COMPOUND);
        for (int i = 0; i < blockCleanupTag.size() && data.pendingEventBlockCleanups.size() < 512; i++) {
            CompoundTag entry = blockCleanupTag.getCompound(i);
            String dimension = entry.getString("dimension");
            String action = entry.getString("action");
            if (dimension.isBlank() || action.isBlank()) continue;
            BlockPos pos = BlockPos.of(entry.getLong("pos"));
            PendingEventBlockCleanup cleanup = new PendingEventBlockCleanup(
                    pos, dimension, action, entry.getLong("expiresAt"));
            data.pendingEventBlockCleanups.put(cleanupKey(dimension, Long.toString(pos.asLong())), cleanup);
        }
        return data;
    }

    public static final class Village {
        private final String id;
        private final String dimension;
        private double x;
        private double y;
        private double z;
        private int centerSamples = 0;
        private long lastSeen;
        private final Set<UUID> residents = new LinkedHashSet<>();
        private final Map<UUID, String> residentNames = new LinkedHashMap<>();
        private final Map<UUID, String> residentProfessions = new LinkedHashMap<>();
        private final Map<UUID, Integer> residentAges = new LinkedHashMap<>();
        private final Map<UUID, String> jobAssignments = new LinkedHashMap<>();
        private final List<BlockPos> storageChests = new ArrayList<>();
        private final Map<BlockPos, Map<String, Integer>> storageChestInventories = new LinkedHashMap<>();
        private final Map<BlockPos, Map<String, Integer>> storageChestAccountedInventories = new LinkedHashMap<>();
        private final Map<UUID, ReputationEntry> reputation = new HashMap<>();
        private final Map<UUID, List<String>> reputationHistory = new HashMap<>();
        private final Map<UUID, GiftUsage> giftUsage = new HashMap<>();
        private final Map<UUID, TradeUsage> tradeUsage = new HashMap<>();
        private final Set<UUID> buildingPermits = new LinkedHashSet<>();
        private final Map<String, Integer> stock = new LinkedHashMap<>();
        private final Map<String, Integer> relationships = new LinkedHashMap<>();
        private final Map<String, FamilyLink> familyLinks = new LinkedHashMap<>();
        private final List<String> news = new ArrayList<>();
        private final List<String> newsDetails = new ArrayList<>();
        private final List<RepairEntry> repairs = new ArrayList<>();
        private int food = 55;
        private int wealth = 50;
        private int safety = 75;
        private int wellbeing = 55;
        private long lastEventDay = -1;
        private long lastTradeDay = -1L;
        private String activeCaravanId = "";
        private long activeCaravanExpires = -1L;
        private long nextCommunityEventTick = -1L;
        private long nextRareEventTick = -1L;
        private long nextExpansionTick = -1L;
        private UUID mayorId;
        private String mayorName = "";
        private final List<BlockPos> expandedBuildings = new ArrayList<>();
        private final Set<String> expandedBuildingTemplates = new LinkedHashSet<>();
        private String houseBuildTemplate = "";
        private long houseBuildOrigin;
        private long houseBuildCenter;
        private int houseBuildIndex;
        private UUID houseBuildBuilder;
        private String houseBuildWoodItem = "";
        private int houseBuildStoneAmount;
        private int houseBuildCobblestoneAmount;
        private long houseBuildRetryTick;
        private long houseBuildNextAttemptTick;
        private long shepherdPenCenter;
        private boolean shepherdPenBuilt;
        private boolean shepherdInitialSheepSpawned;
        private long shepherdNextHerdTick;
        private long shepherdNextBreedTick;
        private long shepherdNextShearTick;

        private Village(String id, String dimension, BlockPos center) {
            this.id = id;
            this.dimension = dimension;
            x = center.getX();
            y = center.getY();
            z = center.getZ();
            stock.put("minecraft:oak_planks", 24);
            stock.put("minecraft:cobblestone", 20);
            stock.put("minecraft:oak_log", 8);
            stock.put("minecraft:glass", 8);
            stock.put("minecraft:torch", 8);
            stock.put("minecraft:wheat", 8);
            stock.put("minecraft:bread", 8);
        }

        private void observe(UUID villagerId, BlockPos pos, long gameTime,
                             String name, String profession, boolean updateCenterFromResidents) {
            if (residents.add(villagerId)) {
                centerSamples++;
                if (updateCenterFromResidents) {
                    x += (pos.getX() - x) / centerSamples;
                    y += (pos.getY() - y) / centerSamples;
                    z += (pos.getZ() - z) / centerSamples;
                }
            }
            residentNames.put(villagerId, name);
            residentProfessions.put(villagerId, profession);
            lastSeen = gameTime;
        }

        private boolean refreshResident(UUID villagerId, String name, String profession) {
            if (!residents.contains(villagerId)) return false;
            boolean changed = !Objects.equals(residentNames.get(villagerId), name)
                    || !Objects.equals(residentProfessions.get(villagerId), profession);
            if (changed) {
                residentNames.put(villagerId, name);
                residentProfessions.put(villagerId, profession);
            }
            return changed;
        }

        private void updateCenterFromPois(List<BlockPos> points) {
            if (points.isEmpty()) return;
            long totalX = 0;
            long totalY = 0;
            long totalZ = 0;
            for (BlockPos point : points) {
                totalX += point.getX();
                totalY += point.getY();
                totalZ += point.getZ();
            }
            x = totalX / (double) points.size();
            y = totalY / (double) points.size();
            z = totalZ / (double) points.size();
        }

        private boolean removeResident(UUID villagerId) {
            residentNames.remove(villagerId);
            residentProfessions.remove(villagerId);
            residentAges.remove(villagerId);
            jobAssignments.remove(villagerId);
            return residents.remove(villagerId);
        }

        public String id() { return id; }
        public String dimension() { return dimension; }
        public BlockPos center() { return BlockPos.containing(x, y, z); }
        public int population() { return residents.size(); }
        public int professionCount(String professionId) {
            if (professionId == null || professionId.isBlank()) return 0;
            int count = 0;
            for (String profession : residentProfessions.values()) {
                if (professionId.equals(profession)) count++;
            }
            return count;
        }
        public List<UUID> parentsOf(UUID childId) {
            if (childId == null) return List.of();
            List<UUID> parents = new ArrayList<>();
            for (FamilyLink link : familyLinks.values()) {
                if (childId.equals(link.child)) parents.add(link.parent);
            }
            return List.copyOf(parents);
        }

        public List<UUID> childrenOf(UUID parentId) {
            if (parentId == null) return List.of();
            List<UUID> children = new ArrayList<>();
            for (FamilyLink link : familyLinks.values()) {
                if (parentId.equals(link.parent)) children.add(link.child);
            }
            return List.copyOf(children);
        }

        public boolean areFamilyMembers(UUID firstId, UUID secondId) {
            if (firstId == null || secondId == null || firstId.equals(secondId)) return false;
            List<UUID> firstParents = parentsOf(firstId);
            List<UUID> secondParents = parentsOf(secondId);
            if (firstParents.contains(secondId) || secondParents.contains(firstId)) return true;
            for (UUID parent : firstParents) {
                if (secondParents.contains(parent)) return true;
            }
            return false;
        }

        /** Returns true when the resident is recorded as either a parent or a child. */
        public boolean hasFamily(UUID residentId) {
            if (residentId == null) return false;
            for (FamilyLink link : familyLinks.values()) {
                if (residentId.equals(link.parent) || residentId.equals(link.child)) return true;
            }
            return false;
        }
        public boolean containsResident(UUID residentId) { return residentId != null && residents.contains(residentId); }
        public boolean hasMayor() { return mayorId != null; }
        public boolean isMayor(UUID residentId) { return mayorId != null && mayorId.equals(residentId); }
        public String mayorName() { return mayorName == null || mayorName.isBlank() ? "Не выбран" : mayorName; }
        public boolean assignMayor(UUID residentId, String name) {
            if (residentId == null || mayorId != null) return false;
            mayorId = residentId;
            mayorName = name == null ? "Житель" : name;
            return true;
        }
        public boolean clearMayor(UUID residentId) {
            if (!isMayor(residentId)) return false;
            mayorId = null;
            mayorName = "";
            return true;
        }
        private boolean updateResidentAge(UUID residentId, int age) {
            Integer previous = residentAges.put(residentId, age);
            return previous == null || previous != age;
        }
        public int food() { return food; }
        public int wealth() { return wealth; }
        public int safety() { return safety; }
        public int wellbeing() { return wellbeing; }
        public long lastEventDay() { return lastEventDay; }
        public void setLastEventDay(long day) { lastEventDay = day; }
        public long lastTradeDay() { return lastTradeDay; }
        public void setLastTradeDay(long day) { lastTradeDay = day; }
        public String activeCaravanId() { return activeCaravanId; }
        public long activeCaravanExpires() { return activeCaravanExpires; }
        public void setActiveCaravan(String id, long expires) {
            activeCaravanId = id == null ? "" : id;
            activeCaravanExpires = expires;
        }
        public long nextCommunityEventTick() { return nextCommunityEventTick; }
        public void setNextCommunityEventTick(long tick) { nextCommunityEventTick = tick; }
        public long nextRareEventTick() { return nextRareEventTick; }
        public void setNextRareEventTick(long tick) { nextRareEventTick = tick; }
        public long nextExpansionTick() { return nextExpansionTick; }
        public void setNextExpansionTick(long tick) { nextExpansionTick = tick; }
        public boolean hasHouseBuild() { return houseBuildTemplate != null && !houseBuildTemplate.isBlank(); }
        public String houseBuildTemplate() { return houseBuildTemplate == null ? "" : houseBuildTemplate; }
        public BlockPos houseBuildOrigin() { return BlockPos.of(houseBuildOrigin); }
        public BlockPos houseBuildCenter() { return BlockPos.of(houseBuildCenter); }
        public int houseBuildIndex() { return Math.max(0, houseBuildIndex); }
        public UUID houseBuildBuilder() { return houseBuildBuilder; }
        public String houseBuildWoodItem() { return houseBuildWoodItem == null ? "" : houseBuildWoodItem; }
        public int houseBuildStoneAmount() { return Math.max(0, houseBuildStoneAmount); }
        public int houseBuildCobblestoneAmount() { return Math.max(0, houseBuildCobblestoneAmount); }
        public long houseBuildRetryTick() { return Math.max(0L, houseBuildRetryTick); }
        public void setHouseBuildRetryTick(long tick) { houseBuildRetryTick = Math.max(0L, tick); }
        public long houseBuildNextAttemptTick() { return Math.max(0L, houseBuildNextAttemptTick); }
        public void setHouseBuildNextAttemptTick(long tick) { houseBuildNextAttemptTick = Math.max(0L, tick); }
        public boolean shepherdPenBuilt() { return shepherdPenBuilt; }
        public BlockPos shepherdPenCenter() { return BlockPos.of(shepherdPenCenter); }
        public void setShepherdPenCenter(BlockPos center) {
            if (center == null) return;
            shepherdPenCenter = center.asLong();
            shepherdPenBuilt = true;
        }
        public boolean shepherdInitialSheepSpawned() { return shepherdInitialSheepSpawned; }
        public void setShepherdInitialSheepSpawned(boolean value) { shepherdInitialSheepSpawned = value; }
        public long shepherdNextHerdTick() { return Math.max(0L, shepherdNextHerdTick); }
        public void setShepherdNextHerdTick(long value) { shepherdNextHerdTick = Math.max(0L, value); }
        public long shepherdNextBreedTick() { return Math.max(0L, shepherdNextBreedTick); }
        public void setShepherdNextBreedTick(long value) { shepherdNextBreedTick = Math.max(0L, value); }
        public long shepherdNextShearTick() { return Math.max(0L, shepherdNextShearTick); }
        public void setShepherdNextShearTick(long value) { shepherdNextShearTick = Math.max(0L, value); }

        public void startHouseBuild(String template, BlockPos origin, BlockPos center, UUID builder,
                                    VillageEconomyPolicy.HouseMaterialCost cost) {
            if (template == null || template.isBlank() || origin == null || center == null
                    || builder == null || cost == null) return;
            houseBuildTemplate = template;
            houseBuildOrigin = origin.asLong();
            houseBuildCenter = center.asLong();
            houseBuildIndex = 0;
            houseBuildBuilder = builder;
            houseBuildWoodItem = cost.woodItemId();
            houseBuildStoneAmount = cost.stoneAmount();
            houseBuildCobblestoneAmount = cost.cobblestoneAmount();
            houseBuildRetryTick = 0L;
        }

        public void setHouseBuildBuilder(UUID builder) { houseBuildBuilder = builder; }
        public void setHouseBuildIndex(int index) { houseBuildIndex = Math.max(0, index); }
        public boolean releaseHouseBuildBuilder(UUID builder) {
            if (builder == null || !builder.equals(houseBuildBuilder)) return false;
            houseBuildBuilder = null;
            return true;
        }
        public void clearHouseBuild() {
            houseBuildTemplate = "";
            houseBuildOrigin = 0L;
            houseBuildCenter = 0L;
            houseBuildIndex = 0;
            houseBuildBuilder = null;
            houseBuildWoodItem = "";
            houseBuildStoneAmount = 0;
            houseBuildCobblestoneAmount = 0;
            houseBuildRetryTick = 0L;
        }

        public int expandedBuildingCount() { return expandedBuildings.size(); }
        public boolean hasExpandedBuildingNear(BlockPos pos, int radius) {
            double limit = (double) radius * radius;
            for (BlockPos building : expandedBuildings) {
                if (building.distSqr(pos) <= limit) return true;
            }
            return false;
        }
        public boolean hasExpandedBuildingTemplate(String template) {
            return template != null && expandedBuildingTemplates.contains(template);
        }
        public void recordExpandedBuilding(BlockPos pos, String template) {
            if (pos != null && !expandedBuildings.contains(pos)) expandedBuildings.add(pos.immutable());
            if (template != null && !template.isBlank()) expandedBuildingTemplates.add(template);
        }
        public List<String> latestNews() { return List.copyOf(news); }
        public List<String> latestNewsDetails() { return List.copyOf(newsDetails); }
        public int relationshipCount() { return relationships.size(); }
        public int familyLinkCount() { return familyLinks.size(); }
        public List<RepairEntry> repairs() { return repairs; }

        public List<String> residentSummaries(int limit) {
            List<String> summaries = new ArrayList<>();
            for (UUID resident : residents) {
                if (summaries.size() >= limit) break;
                String fullName = residentNames.getOrDefault(resident, "Житель");
                String shortName = shortResidentName(fullName);
                if (isMayor(resident)) shortName = "★ " + shortName;
                int age = Math.max(0, residentAges.getOrDefault(resident, 0));
                String profession = professionLabel(residentProfessions.getOrDefault(resident, "minecraft:none"));
                summaries.add(resident + "|" + shortName + "|" + profession + "|" + age
                        + "|" + fullName + "|" + residentLinks(resident));
            }
            return summaries;
        }

        private String residentLinks(UUID resident) {
            List<String> links = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : relationships.entrySet()) {
                String[] pair = entry.getKey().split("\\|", -1);
                if (pair.length != 2 || entry.getValue() < 15) continue;
                String otherId = pair[0].equals(resident.toString()) ? pair[1]
                        : pair[1].equals(resident.toString()) ? pair[0] : null;
                if (otherId == null) continue;
                try {
                    String otherName = residentNames.get(UUID.fromString(otherId));
                    if (otherName != null) links.add(otherName + " (" + relationLabel(entry.getValue()) + ")");
                } catch (IllegalArgumentException ignored) {}
                if (links.size() >= 3) break;
            }
            for (FamilyLink link : familyLinks.values()) {
                if (link.parent.equals(resident)) {
                    String child = residentNames.get(link.child);
                    if (child != null) links.add(child + " (ребёнок)");
                } else if (link.child.equals(resident)) {
                    String parent = residentNames.get(link.parent);
                    if (parent != null) links.add(parent + " (родитель)");
                }
                if (links.size() >= 4) break;
            }
            return String.join(", ", links);
        }

        private String relationLabel(int value) {
            if (value >= 75) return "близкие";
            if (value >= 40) return "дружат";
            return "знакомы";
        }

        private String shortResidentName(String name) {
            if (name == null || name.isBlank()) return "Житель";
            String[] parts = name.trim().split("\\s+");
            if (parts.length < 2) return parts[0];
            return parts[0] + " " + parts[1].substring(0, 1).toUpperCase(Locale.ROOT) + ".";
        }

        private String professionLabel(String professionId) {
            if (professionId == null) return "Безработный";
            String key = professionId.substring(professionId.lastIndexOf(':') + 1);
            return switch (key) {
                case "farmer" -> "Фермер";
                case "fisherman" -> "Рыбак";
                case "shepherd" -> "Пастух";
                case "fletcher" -> "Лучник";
                case "armorer" -> "Бронник";
                case "weaponsmith" -> "Оружейник";
                case "toolsmith" -> "Инструментальщик";
                case "butcher" -> "Мясник";
                case "leatherworker" -> "Кожевник";
                case "mason" -> "Каменщик";
                case "librarian" -> "Библиотекарь";
                case "cartographer" -> "Картограф";
                case "cleric" -> "Священник";
                case "nitwit" -> "Непутёвый";
                case "miner" -> "Шахтёр";
                case "forester" -> "Лесник";
                case "builder" -> "Строитель";
                default -> "Безработный";
            };
        }

        private String ageWord(int age) {
            int lastTwo = age % 100;
            if (lastTwo >= 11 && lastTwo <= 14) return "лет";
            return switch (age % 10) {
                case 1 -> "год";
                case 2, 3, 4 -> "года";
                default -> "лет";
            };
        }

        public List<String> reputationHistory(UUID playerId, int limit) {
            List<String> entries = reputationHistory.getOrDefault(playerId, List.of());
            return entries.stream().limit(limit).toList();
        }

        /** One item per line (registry ID|amount), for the paginated warehouse view. */
        public String warehouseSummary() {
            return stock.entrySet().stream()
                    .filter(entry -> entry.getValue() > 0)
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> entry.getKey() + "|" + entry.getValue())
                    .collect(java.util.stream.Collectors.joining("\n"));
        }

        public String stockSummary() {
            return "Хлеб: " + stock("minecraft:bread")
                    + ", пшеница: " + stock("minecraft:wheat")
                    + ", овощи: " + (stock("minecraft:carrot") + stock("minecraft:potato")
                    + stock("minecraft:beetroot"))
                    + ", рыба: " + stock("minecraft:cod")
                    + ", мясо: " + stock("minecraft:beef")
                    + ", доски: " + stock("minecraft:oak_planks")
                    + ", камень: " + stock("minecraft:cobblestone")
                    + ", стрелы: " + stock("minecraft:arrow");
        }

        private void addReputationHistory(UUID playerId, int delta, long gameTime) {
            if (delta == 0) return;
            List<String> entries = reputationHistory.computeIfAbsent(playerId, ignored -> new ArrayList<>());
            String prefix = delta > 0 ? "+" : "";
            entries.add(0, prefix + delta + " репутации (время мира " + gameTime + ")");
            while (entries.size() > 10) entries.remove(entries.size() - 1);
        }

        public int getReputation(UUID playerId) {
            ReputationEntry entry = reputation.get(playerId);
            return entry == null ? 50 : entry.score;
        }

        public boolean hasBuildingPermit(UUID playerId) {
            return playerId != null && buildingPermits.contains(playerId);
        }

        public boolean grantBuildingPermit(UUID playerId) {
            return playerId != null && buildingPermits.add(playerId);
        }

        public void addStock(String itemId, int amount) {
            if (itemId == null || itemId.isBlank() || amount <= 0) return;
            int current = stock.getOrDefault(itemId, 0);
            stock.put(itemId, VillageEconomyPolicy.addToStock(current, amount));
        }

        /** Removes up to the requested amount; used when a physical storage source disappears. */
        public int removeStock(String itemId, int amount) {
            if (itemId == null || itemId.isBlank() || amount <= 0) return 0;
            int current = Math.max(0, stock.getOrDefault(itemId, 0));
            int removed = Math.min(current, amount);
            if (removed > 0) {
                int remaining = current - removed;
                if (remaining == 0) stock.remove(itemId);
                else stock.put(itemId, remaining);
            }
            return removed;
        }

        public boolean consumeStock(String itemId, int amount) {
            int current = stock.getOrDefault(itemId, 0);
            if (amount <= 0 || current < amount) return false;
            stock.put(itemId, current - amount);
            return true;
        }

        public int stock(String itemId) { return stock.getOrDefault(itemId, 0); }
        public Map<String, Integer> stockItems() { return Map.copyOf(stock); }

        /** True if every currently registered physical chest has a saved inventory baseline. */
        public boolean storageChestLedgerReady() {
            for (BlockPos pos : storageChests) {
                if (!storageChestInventories.containsKey(pos)
                        || !storageChestAccountedInventories.containsKey(pos)) return false;
            }
            return true;
        }

        public boolean hasStorageChestInventory(BlockPos pos) {
            return pos != null && storageChestInventories.containsKey(pos);
        }

        public Map<String, Integer> storageChestInventory(BlockPos pos) {
            if (pos == null) return Map.of();
            return Map.copyOf(storageChestInventories.getOrDefault(pos, Map.of()));
        }

        public void setStorageChestInventory(BlockPos pos, Map<String, Integer> items) {
            if (pos == null || !storageChests.contains(pos)) return;
            storageChestInventories.put(pos.immutable(), safeStorageItems(items));
        }

        public boolean hasStorageChestAccountedInventory(BlockPos pos) {
            return pos != null && storageChestAccountedInventories.containsKey(pos);
        }

        public Map<String, Integer> storageChestAccountedInventory(BlockPos pos) {
            if (pos == null) return Map.of();
            return Map.copyOf(storageChestAccountedInventories.getOrDefault(pos, Map.of()));
        }

        public void setStorageChestAccountedInventory(BlockPos pos, Map<String, Integer> items) {
            if (pos == null || !storageChests.contains(pos)) return;
            storageChestAccountedInventories.put(pos.immutable(), safeStorageItems(items));
        }

        public void adjustStorageChestAccountedInventory(BlockPos pos, String itemId, int delta) {
            if (pos == null || itemId == null || itemId.isBlank() || delta == 0
                    || !storageChests.contains(pos)) return;
            Map<String, Integer> inventory = storageChestAccountedInventories.computeIfAbsent(
                    pos.immutable(), ignored -> new LinkedHashMap<>());
            int current = Math.max(0, inventory.getOrDefault(itemId, 0));
            int next = Math.max(0, current + delta);
            if (next == 0) inventory.remove(itemId);
            else inventory.put(itemId, next);
        }

        private static Map<String, Integer> safeStorageItems(Map<String, Integer> items) {
            Map<String, Integer> safe = new LinkedHashMap<>();
            if (items != null) {
                for (Map.Entry<String, Integer> entry : items.entrySet()) {
                    String id = entry.getKey();
                    Integer amount = entry.getValue();
                    if (id == null || id.isBlank() || amount == null || amount <= 0) continue;
                    safe.put(id, Math.min(64 * 64, amount));
                }
            }
            return safe;
        }

        public int trackedStorageStock(String itemId) {
            if (itemId == null || itemId.isBlank()) return 0;
            long total = 0L;
            for (Map<String, Integer> inventory : storageChestAccountedInventories.values()) {
                total += inventory.getOrDefault(itemId, 0);
                if (total >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
            }
            return (int) total;
        }

        public String jobFor(UUID residentId) {
            return residentId == null ? "" : jobAssignments.getOrDefault(residentId, "");
        }

        public int jobCount(String role) {
            if (role == null || role.isBlank()) return 0;
            int count = 0;
            for (String assigned : jobAssignments.values()) if (role.equals(assigned)) count++;
            return count;
        }

        public boolean assignJob(UUID residentId, String role) {
            if (residentId == null || !residents.contains(residentId)
                    || !VillageJobPolicy.isValidRole(role)
                    || jobAssignments.containsKey(residentId)) return false;
            jobAssignments.put(residentId, role);
            return true;
        }

        public boolean addStorageChest(BlockPos pos) {
            if (pos == null || storageChests.size() >= 8 || storageChests.contains(pos)) return false;
            storageChests.add(pos.immutable());
            return true;
        }

        public boolean removeStorageChest(BlockPos pos) {
            if (pos == null || !storageChests.remove(pos)) return false;
            storageChestInventories.remove(pos);
            Map<String, Integer> accountedInventory = storageChestAccountedInventories.remove(pos);
            if (accountedInventory != null) {
                accountedInventory.forEach(this::removeStock);
            }
            return true;
        }

        public List<BlockPos> storageChests() {
            return List.copyOf(storageChests);
        }

        public void adjustEconomy(int foodDelta, int wealthDelta, int safetyDelta, int wellbeingDelta) {
            food = clamp(food + foodDelta, 0, 100);
            wealth = clamp(wealth + wealthDelta, 0, 100);
            safety = clamp(safety + safetyDelta, 0, 100);
            wellbeing = clamp(wellbeing + wellbeingDelta, 0, 100);
        }

        public void addRelationship(UUID first, UUID second, int amount) {
            if (first == null || second == null || first.equals(second)) return;
            String a = first.toString();
            String b = second.toString();
            String key = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            relationships.put(key, RelationshipPolicy.applyChange(
                    relationships.getOrDefault(key, 0), amount));
        }

        public int getRelationship(UUID first, UUID second) {
            if (first == null || second == null || first.equals(second)) return 0;
            String a = first.toString();
            String b = second.toString();
            String key = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            return relationships.getOrDefault(key, 0);
        }

        public void addFamilyLink(UUID parent, UUID child) {
            if (parent.equals(child)) return;
            String key = parent + "|" + child;
            familyLinks.putIfAbsent(key, new FamilyLink(parent, child));
            addRelationship(parent, child, 100);
        }

        public void addNews(String message) {
            addNews(message, VillageChroniclePolicy.defaultDetails(message));
        }

        public void addNews(String message, String details) {
            if (message == null || message.isBlank()) return;
            String safeHeadline = message.length() > 180 ? message.substring(0, 177) + "..." : message;
            String detailText = details == null || details.isBlank()
                    ? VillageChroniclePolicy.defaultDetails(safeHeadline) : details;
            if (detailText.length() > 640) detailText = detailText.substring(0, 637) + "...";
            news.add(0, safeHeadline);
            newsDetails.add(0, detailText);
            while (news.size() > VillageChroniclePolicy.MAX_ENTRIES) news.remove(news.size() - 1);
            while (newsDetails.size() > news.size()) newsDetails.remove(newsDetails.size() - 1);
        }

        public void queueRepair(BlockPos pos, String blockId) {
            for (RepairEntry entry : repairs) if (entry.pos.equals(pos)) return;
            repairs.add(new RepairEntry(pos, blockId));
            if (repairs.size() > 128) repairs.remove(0);
        }

        public void removeRepair(RepairEntry entry) { repairs.remove(entry); }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", id);
            tag.putString("dimension", dimension);
            tag.putDouble("x", x);
            tag.putDouble("y", y);
            tag.putDouble("z", z);
            tag.putInt("centerSamples", centerSamples);
            tag.putLong("lastSeen", lastSeen);
            tag.putInt("food", food);
            tag.putInt("wealth", wealth);
            tag.putInt("safety", safety);
            tag.putInt("wellbeing", wellbeing);
            tag.putLong("lastEventDay", lastEventDay);
            tag.putLong("lastTradeDay", lastTradeDay);
            tag.putString("activeCaravanId", activeCaravanId);
            tag.putLong("activeCaravanExpires", activeCaravanExpires);
            tag.putLong("nextCommunityEventTick", nextCommunityEventTick);
            tag.putLong("nextRareEventTick", nextRareEventTick);
            tag.putLong("nextExpansionTick", nextExpansionTick);
            tag.putString("houseBuildTemplate", houseBuildTemplate == null ? "" : houseBuildTemplate);
            tag.putLong("houseBuildOrigin", houseBuildOrigin);
            tag.putLong("houseBuildCenter", houseBuildCenter);
            tag.putInt("houseBuildIndex", houseBuildIndex);
            if (houseBuildBuilder != null) tag.putUUID("houseBuildBuilder", houseBuildBuilder);
            tag.putString("houseBuildWoodItem", houseBuildWoodItem == null ? "" : houseBuildWoodItem);
            tag.putInt("houseBuildStoneAmount", houseBuildStoneAmount);
            tag.putInt("houseBuildCobblestoneAmount", houseBuildCobblestoneAmount);
            tag.putLong("houseBuildRetryTick", houseBuildRetryTick);
            tag.putLong("houseBuildNextAttemptTick", houseBuildNextAttemptTick);
            tag.putLong("shepherdPenCenter", shepherdPenCenter);
            tag.putBoolean("shepherdPenBuilt", shepherdPenBuilt);
            tag.putBoolean("shepherdInitialSheepSpawned", shepherdInitialSheepSpawned);
            tag.putLong("shepherdNextHerdTick", shepherdNextHerdTick);
            tag.putLong("shepherdNextBreedTick", shepherdNextBreedTick);
            tag.putLong("shepherdNextShearTick", shepherdNextShearTick);
            if (mayorId != null) tag.putUUID("mayorId", mayorId);
            tag.putString("mayorName", mayorName == null ? "" : mayorName);
            ListTag buildingPermitsTag = new ListTag();
            for (UUID playerId : buildingPermits) {
                buildingPermitsTag.add(StringTag.valueOf(playerId.toString()));
            }
            tag.put("buildingPermits", buildingPermitsTag);
            ListTag expandedBuildingsTag = new ListTag();
            for (BlockPos building : expandedBuildings) {
                expandedBuildingsTag.add(LongTag.valueOf(building.asLong()));
            }
            tag.put("expandedBuildings", expandedBuildingsTag);
            ListTag expandedTemplatesTag = new ListTag();
            for (String template : expandedBuildingTemplates) {
                expandedTemplatesTag.add(StringTag.valueOf(template));
            }
            tag.put("expandedBuildingTemplates", expandedTemplatesTag);

            ListTag residentTag = new ListTag();
            for (UUID resident : residents) residentTag.add(StringTag.valueOf(resident.toString()));
            tag.put("residents", residentTag);

            ListTag residentInfoTag = new ListTag();
            for (UUID resident : residents) {
                CompoundTag info = new CompoundTag();
                info.putUUID("id", resident);
                info.putString("name", residentNames.getOrDefault(resident, "Житель"));
                info.putString("profession", residentProfessions.getOrDefault(resident, "minecraft:none"));
                info.putInt("age", residentAges.getOrDefault(resident, 0));
                residentInfoTag.add(info);
            }
            tag.put("residentInfo", residentInfoTag);

            ListTag jobTag = new ListTag();
            jobAssignments.forEach((residentId, role) -> {
                CompoundTag value = new CompoundTag();
                value.putUUID("resident", residentId);
                value.putString("role", role);
                jobTag.add(value);
            });
            tag.put("jobAssignments", jobTag);

            ListTag reputationTag = new ListTag();
            reputation.forEach((uuid, entry) -> {
                CompoundTag value = new CompoundTag();
                value.putUUID("player", uuid);
                value.putInt("score", entry.score);
                value.putLong("lastCrimeTick", entry.lastCrimeTick);
                value.putLong("nextForgivenessTick", entry.nextForgivenessTick);
                reputationTag.add(value);
            });
            tag.put("reputation", reputationTag);

            ListTag historyTag = new ListTag();
            reputationHistory.forEach((playerId, entries) -> {
                CompoundTag history = new CompoundTag();
                history.putUUID("player", playerId);
                ListTag actions = new ListTag();
                for (String action : entries) actions.add(StringTag.valueOf(action));
                history.put("actions", actions);
                historyTag.add(history);
            });
            tag.put("reputationHistory", historyTag);

            ListTag giftTag = new ListTag();
            giftUsage.forEach((uuid, usage) -> {
                CompoundTag value = new CompoundTag();
                value.putUUID("villager", uuid);
                value.putLong("day", usage.day);
                value.putInt("count", usage.count);
                giftTag.add(value);
            });
            tag.put("giftUsage", giftTag);

            ListTag tradeTag = new ListTag();
            tradeUsage.forEach((uuid, usage) -> {
                CompoundTag value = new CompoundTag();
                value.putUUID("player", uuid);
                value.putLong("day", usage.day);
                value.putInt("count", usage.count);
                tradeTag.add(value);
            });
            tag.put("tradeUsage", tradeTag);

            CompoundTag stockTag = new CompoundTag();
            stock.forEach(stockTag::putInt);
            tag.put("stock", stockTag);

            ListTag relationshipTag = new ListTag();
            relationships.forEach((key, value) -> {
                CompoundTag relation = new CompoundTag();
                relation.putString("pair", key);
                relation.putInt("value", value);
                relationshipTag.add(relation);
            });
            tag.put("relationships", relationshipTag);

            ListTag familyTag = new ListTag();
            familyLinks.values().forEach(link -> {
                CompoundTag family = new CompoundTag();
                family.putUUID("child", link.child);
                family.putUUID("parent", link.parent);
                familyTag.add(family);
            });
            tag.put("families", familyTag);

            ListTag newsTag = new ListTag();
            for (String item : news) newsTag.add(StringTag.valueOf(item));
            tag.put("news", newsTag);
            ListTag newsDetailsTag = new ListTag();
            for (String item : newsDetails) newsDetailsTag.add(StringTag.valueOf(item));
            tag.put("newsDetails", newsDetailsTag);

            ListTag repairTag = new ListTag();
            for (RepairEntry repair : repairs) {
                CompoundTag value = new CompoundTag();
                value.putLong("pos", repair.pos.asLong());
                value.putString("block", repair.blockId);
                repairTag.add(value);
            }
            tag.put("repairs", repairTag);
            ListTag storageTag = new ListTag();
            for (BlockPos storage : storageChests) storageTag.add(LongTag.valueOf(storage.asLong()));
            tag.put("jobStorageChests", storageTag);

            ListTag chestInventoryTag = new ListTag();
            for (Map.Entry<BlockPos, Map<String, Integer>> chestEntry : storageChestInventories.entrySet()) {
                CompoundTag chest = new CompoundTag();
                chest.putLong("pos", chestEntry.getKey().asLong());
                ListTag itemTag = new ListTag();
                for (Map.Entry<String, Integer> itemEntry : chestEntry.getValue().entrySet()) {
                    if (itemEntry.getValue() <= 0) continue;
                    CompoundTag item = new CompoundTag();
                    item.putString("id", itemEntry.getKey());
                    item.putInt("count", itemEntry.getValue());
                    itemTag.add(item);
                }
                chest.put("items", itemTag);
                chestInventoryTag.add(chest);
            }
            tag.put("jobStorageChestInventories", chestInventoryTag);

            ListTag accountedChestTag = new ListTag();
            for (Map.Entry<BlockPos, Map<String, Integer>> chestEntry : storageChestAccountedInventories.entrySet()) {
                CompoundTag chest = new CompoundTag();
                chest.putLong("pos", chestEntry.getKey().asLong());
                ListTag itemTag = new ListTag();
                for (Map.Entry<String, Integer> itemEntry : chestEntry.getValue().entrySet()) {
                    if (itemEntry.getValue() <= 0) continue;
                    CompoundTag item = new CompoundTag();
                    item.putString("id", itemEntry.getKey());
                    item.putInt("count", itemEntry.getValue());
                    itemTag.add(item);
                }
                chest.put("items", itemTag);
                accountedChestTag.add(chest);
            }
            tag.put("jobStorageChestAccountedInventories", accountedChestTag);
            return tag;
        }

        private static Village load(CompoundTag tag) {
            Village village = new Village(
                    tag.getString("id"), tag.getString("dimension"),
                    BlockPos.containing(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"))
            );
            village.x = tag.getDouble("x");
            village.y = tag.getDouble("y");
            village.z = tag.getDouble("z");
            village.centerSamples = Math.max(0, tag.getInt("centerSamples"));
            village.lastSeen = tag.getLong("lastSeen");
            village.food = clamp(tag.getInt("food"), 0, 100);
            village.wealth = clamp(tag.getInt("wealth"), 0, 100);
            village.safety = clamp(tag.getInt("safety"), 0, 100);
            village.wellbeing = clamp(tag.getInt("wellbeing"), 0, 100);
            village.lastEventDay = tag.getLong("lastEventDay");
            village.lastTradeDay = tag.contains("lastTradeDay") ? tag.getLong("lastTradeDay") : -1L;
            village.activeCaravanId = tag.contains("activeCaravanId") ? tag.getString("activeCaravanId") : "";
            village.activeCaravanExpires = tag.contains("activeCaravanExpires") ? tag.getLong("activeCaravanExpires") : -1L;
            village.nextCommunityEventTick = tag.contains("nextCommunityEventTick")
                    ? tag.getLong("nextCommunityEventTick") : -1L;
            village.nextRareEventTick = tag.contains("nextRareEventTick")
                    ? tag.getLong("nextRareEventTick") : -1L;
            village.nextExpansionTick = tag.contains("nextExpansionTick")
                    ? tag.getLong("nextExpansionTick") : -1L;
            village.houseBuildTemplate = tag.getString("houseBuildTemplate");
            village.houseBuildOrigin = tag.getLong("houseBuildOrigin");
            village.houseBuildCenter = tag.getLong("houseBuildCenter");
            village.houseBuildIndex = Math.max(0, tag.getInt("houseBuildIndex"));
            if (tag.hasUUID("houseBuildBuilder")) village.houseBuildBuilder = tag.getUUID("houseBuildBuilder");
            village.houseBuildWoodItem = tag.getString("houseBuildWoodItem");
            village.houseBuildStoneAmount = Math.max(0, tag.getInt("houseBuildStoneAmount"));
            village.houseBuildCobblestoneAmount = Math.max(0, tag.getInt("houseBuildCobblestoneAmount"));
            village.houseBuildRetryTick = Math.max(0L, tag.getLong("houseBuildRetryTick"));
            village.houseBuildNextAttemptTick = Math.max(0L, tag.getLong("houseBuildNextAttemptTick"));
            village.shepherdPenCenter = tag.getLong("shepherdPenCenter");
            village.shepherdPenBuilt = tag.getBoolean("shepherdPenBuilt");
            village.shepherdInitialSheepSpawned = tag.getBoolean("shepherdInitialSheepSpawned");
            village.shepherdNextHerdTick = Math.max(0L, tag.getLong("shepherdNextHerdTick"));
            village.shepherdNextBreedTick = Math.max(0L, tag.getLong("shepherdNextBreedTick"));
            village.shepherdNextShearTick = Math.max(0L, tag.getLong("shepherdNextShearTick"));
            if (tag.hasUUID("mayorId")) village.mayorId = tag.getUUID("mayorId");
            village.mayorName = tag.getString("mayorName");
            ListTag buildingPermitsTag = tag.getList("buildingPermits", Tag.TAG_STRING);
            for (int i = 0; i < buildingPermitsTag.size(); i++) {
                try { village.buildingPermits.add(UUID.fromString(buildingPermitsTag.getString(i))); }
                catch (IllegalArgumentException ignored) {}
            }
            ListTag expandedBuildingsTag = tag.getList("expandedBuildings", Tag.TAG_LONG);
            for (int i = 0; i < expandedBuildingsTag.size(); i++) {
                village.expandedBuildings.add(BlockPos.of(((LongTag) expandedBuildingsTag.get(i)).getAsLong()));
            }
            ListTag expandedTemplatesTag = tag.getList("expandedBuildingTemplates", Tag.TAG_STRING);
            for (int i = 0; i < expandedTemplatesTag.size(); i++) {
                String template = expandedTemplatesTag.getString(i);
                if (!template.isBlank()) village.expandedBuildingTemplates.add(template);
            }

            ListTag residentTag = tag.getList("residents", Tag.TAG_STRING);
            for (int i = 0; i < residentTag.size(); i++) {
                try { village.residents.add(UUID.fromString(residentTag.getString(i))); }
                catch (IllegalArgumentException ignored) {}
            }

            ListTag residentInfoTag = tag.getList("residentInfo", Tag.TAG_COMPOUND);
            for (int i = 0; i < residentInfoTag.size(); i++) {
                CompoundTag info = residentInfoTag.getCompound(i);
                if (!info.hasUUID("id")) continue;
                UUID id = info.getUUID("id");
                village.residentNames.put(id, info.getString("name"));
                village.residentProfessions.put(id, info.getString("profession"));
                village.residentAges.put(id, Math.max(0, info.getInt("age")));
            }

            ListTag jobTag = tag.getList("jobAssignments", Tag.TAG_COMPOUND);
            for (int i = 0; i < jobTag.size(); i++) {
                CompoundTag value = jobTag.getCompound(i);
                if (!value.hasUUID("resident")) continue;
                UUID residentId = value.getUUID("resident");
                String role = value.getString("role");
                if (village.residents.contains(residentId) && VillageJobPolicy.isValidRole(role)) {
                    village.jobAssignments.put(residentId, role);
                }
            }

            ListTag reputationTag = tag.getList("reputation", Tag.TAG_COMPOUND);
            for (int i = 0; i < reputationTag.size(); i++) {
                CompoundTag value = reputationTag.getCompound(i);
                if (!value.hasUUID("player")) continue;
                ReputationEntry entry = new ReputationEntry();
                entry.score = clamp(value.getInt("score"), 0, 100);
                entry.lastCrimeTick = value.getLong("lastCrimeTick");
                entry.nextForgivenessTick = value.getLong("nextForgivenessTick");
                village.reputation.put(value.getUUID("player"), entry);
            }

            ListTag historyTag = tag.getList("reputationHistory", Tag.TAG_COMPOUND);
            for (int i = 0; i < historyTag.size(); i++) {
                CompoundTag history = historyTag.getCompound(i);
                if (!history.hasUUID("player")) continue;
                List<String> actions = new ArrayList<>();
                ListTag actionTag = history.getList("actions", Tag.TAG_STRING);
                for (int j = 0; j < actionTag.size() && j < 10; j++) actions.add(actionTag.getString(j));
                village.reputationHistory.put(history.getUUID("player"), actions);
            }

            ListTag giftTag = tag.getList("giftUsage", Tag.TAG_COMPOUND);
            for (int i = 0; i < giftTag.size(); i++) {
                CompoundTag value = giftTag.getCompound(i);
                // Read the new villager-scoped key; keep compatibility with old worlds
                // where the daily gift counter was stored under the player's UUID.
                UUID recipientId = value.hasUUID("villager") ? value.getUUID("villager")
                        : value.hasUUID("player") ? value.getUUID("player") : null;
                if (recipientId == null) continue;
                GiftUsage usage = new GiftUsage();
                usage.day = value.getLong("day");
                usage.count = Math.max(0, Math.min(2, value.getInt("count")));
                village.giftUsage.put(recipientId, usage);
            }

            ListTag tradeTag = tag.getList("tradeUsage", Tag.TAG_COMPOUND);
            for (int i = 0; i < tradeTag.size(); i++) {
                CompoundTag value = tradeTag.getCompound(i);
                if (!value.hasUUID("player")) continue;
                TradeUsage usage = new TradeUsage();
                usage.day = value.getLong("day");
                usage.count = Math.max(0, Math.min(5, value.getInt("count")));
                village.tradeUsage.put(value.getUUID("player"), usage);
            }

            CompoundTag stockTag = tag.getCompound("stock");
            for (String key : stockTag.getAllKeys()) {
                int amount = Math.max(0, Math.min(VillageEconomyPolicy.MAX_STOCK_PER_ITEM,
                        stockTag.getInt(key)));
                if (amount > 0) village.stock.put(key, amount);
            }

            ListTag relationshipTag = tag.getList("relationships", Tag.TAG_COMPOUND);
            for (int i = 0; i < relationshipTag.size(); i++) {
                CompoundTag relation = relationshipTag.getCompound(i);
                village.relationships.put(relation.getString("pair"),
                        RelationshipPolicy.clamp(relation.getInt("value")));
            }

            ListTag familyTag = tag.getList("families", Tag.TAG_COMPOUND);
            for (int i = 0; i < familyTag.size(); i++) {
                CompoundTag family = familyTag.getCompound(i);
                if (family.hasUUID("child") && family.hasUUID("parent")) {
                    UUID child = family.getUUID("child");
                    UUID parent = family.getUUID("parent");
                    village.familyLinks.put(parent + "|" + child, new FamilyLink(parent, child));
                }
            }

            ListTag newsTag = tag.getList("news", Tag.TAG_STRING);
            ListTag newsDetailsTag = tag.getList("newsDetails", Tag.TAG_STRING);
            for (int i = 0; i < newsTag.size() && i < VillageChroniclePolicy.MAX_ENTRIES; i++) {
                String headline = newsTag.getString(i);
                village.news.add(headline);
                // Older saves only stored headlines. Treat those as their own detail text.
                String details = i < newsDetailsTag.size() ? newsDetailsTag.getString(i) : headline;
                village.newsDetails.add(details.isBlank() ? headline : details);
            }

            ListTag repairTag = tag.getList("repairs", Tag.TAG_COMPOUND);
            for (int i = 0; i < repairTag.size(); i++) {
                CompoundTag value = repairTag.getCompound(i);
                village.repairs.add(new RepairEntry(BlockPos.of(value.getLong("pos")), value.getString("block")));
            }
            ListTag storageTag = tag.getList("jobStorageChests", Tag.TAG_LONG);
            for (int i = 0; i < storageTag.size() && village.storageChests.size() < 8; i++) {
                BlockPos storage = BlockPos.of(((LongTag) storageTag.get(i)).getAsLong());
                if (!village.storageChests.contains(storage)) village.storageChests.add(storage);
            }
            ListTag chestInventoryTag = tag.getList("jobStorageChestInventories", Tag.TAG_COMPOUND);
            for (int i = 0; i < chestInventoryTag.size(); i++) {
                CompoundTag chest = chestInventoryTag.getCompound(i);
                BlockPos pos = BlockPos.of(chest.getLong("pos"));
                if (!village.storageChests.contains(pos)) continue;
                ListTag itemTag = chest.getList("items", Tag.TAG_COMPOUND);
                Map<String, Integer> inventory = new LinkedHashMap<>();
                for (int j = 0; j < itemTag.size(); j++) {
                    CompoundTag item = itemTag.getCompound(j);
                    String id = item.getString("id");
                    int count = item.getInt("count");
                    if (!id.isBlank() && count > 0) inventory.put(id, Math.min(4096, count));
                }
                village.storageChestInventories.put(pos, inventory);
            }

            ListTag accountedChestTag = tag.getList("jobStorageChestAccountedInventories", Tag.TAG_COMPOUND);
            for (int i = 0; i < accountedChestTag.size(); i++) {
                CompoundTag chest = accountedChestTag.getCompound(i);
                BlockPos pos = BlockPos.of(chest.getLong("pos"));
                if (!village.storageChests.contains(pos)) continue;
                ListTag itemTag = chest.getList("items", Tag.TAG_COMPOUND);
                Map<String, Integer> inventory = new LinkedHashMap<>();
                for (int j = 0; j < itemTag.size(); j++) {
                    CompoundTag item = itemTag.getCompound(j);
                    String id = item.getString("id");
                    int count = item.getInt("count");
                    if (!id.isBlank() && count > 0) inventory.put(id, Math.min(4096, count));
                }
                village.storageChestAccountedInventories.put(pos, inventory);
            }
            return village;
        }
    }

    private static final class FamilyLink {
        private final UUID parent;
        private final UUID child;
        private FamilyLink(UUID parent, UUID child) {
            this.parent = parent;
            this.child = child;
        }
    }

    public static final class RepairEntry {
        public final BlockPos pos;
        public final String blockId;
        public RepairEntry(BlockPos pos, String blockId) {
            this.pos = pos.immutable();
            this.blockId = blockId;
        }
    }

    private static final class ReputationEntry {
        private int score = 50;
        private long lastCrimeTick;
        private long nextForgivenessTick;
    }

    private static final class GiftUsage {
        private long day = -1;
        private int count;
    }

    private static final class TradeUsage {
        private long day = -1;
        private int count;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
