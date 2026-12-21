package com.villagereputation.quests;

import com.villagereputation.config.ModConfig;
import com.villagereputation.achievements.VillageAchievements;
import com.villagereputation.data.VillageSavedData;
import com.villagereputation.reputation.ReputationFeedback;
import com.villagereputation.network.NetworkHandler;
import com.villagereputation.villagers.VillagerIdentity;
import com.villagereputation.villagers.VillagerPersonality;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Vanilla wolf-based find-and-return quest. No marker reveals the dog's location. */
public final class LostDogQuestManager {
    private static final String VILLAGE_TAG = "vr_lost_dog_village";
    private static final String PLAYER_TAG = "vr_lost_dog_player";
    private static final String EXPIRE_TAG = "vr_lost_dog_expire_day";
    private static final String DOG_ID = "vr_order_dog";
    private static final String GIVER_ID = "vr_order_giver";
    private static final String DOG_FOUND = "vr_order_dog_found";
    private static final String[] DOG_NAMES = {
            "Шарик", "Бобик", "Рекс", "Дружок", "Тузик", "Гром", "Рыжик", "Пират"
    };

    public static boolean tryStart(ServerLevel level, VillageSavedData data,
                                   VillageSavedData.Village village, ServerPlayer player,
                                   int reputation) {
        if (level == null || data == null || village == null || player == null
                || player.getPersistentData().hasUUID(DOG_ID)
                || !player.getPersistentData().getString("vr_order_type").isBlank()) return false;
        AABB area = new AABB(village.center()).inflate(40.0D, 16.0D, 40.0D);
        boolean active = !level.getEntitiesOfClass(Wolf.class, area,
                wolf -> wolf.isAlive()
                        && village.id().equals(wolf.getPersistentData().getString(VILLAGE_TAG))
                        && !wolf.getPersistentData().getBoolean("vr_lost_dog_cancelled")).isEmpty();
        if (active) return false;

        List<Villager> givers = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(32.0D, 12.0D, 32.0D),
                v -> v.isAlive() && !v.isBaby() && village.containsResident(v.getUUID()));
        if (givers.isEmpty()) return false;
        givers.sort(Comparator.comparingDouble(v -> v.distanceToSqr(
                village.center().getX() + 0.5D, village.center().getY() + 0.5D,
                village.center().getZ() + 0.5D)));
        Villager giver = givers.get(level.random.nextInt(Math.min(givers.size(), 8)));
        BlockPos spawn = findDogPosition(level, village.center());
        if (spawn == null) return false;

        Wolf dog = EntityType.WOLF.create(level);
        if (dog == null) return false;
        String dogName = DOG_NAMES[level.random.nextInt(DOG_NAMES.length)];
        dog.moveTo(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D,
                level.random.nextFloat() * 360.0F, 0.0F);
        dog.setPersistenceRequired();
        dog.setCustomName(Component.literal(dogName));
        dog.setCustomNameVisible(true);
        long day = level.getDayTime() / 24000L;
        int deadline = Math.max(2, VillageQuestDifficulty.deadlineDays(reputation));
        int cooldown = VillageQuestDifficulty.cooldownDays(reputation);
        dog.getPersistentData().putString(VILLAGE_TAG, village.id());
        dog.getPersistentData().putUUID(PLAYER_TAG, player.getUUID());
        dog.getPersistentData().putLong(EXPIRE_TAG, day + deadline);
        if (!level.addFreshEntity(dog)) {
            dog.discard();
            return false;
        }

        var tag = player.getPersistentData();
        tag.putString("vr_order_village", village.id());
        tag.putString("vr_order_type", "dog");
        tag.putUUID(DOG_ID, dog.getUUID());
        tag.putString("vr_order_dog_name", dogName);
        tag.putUUID(GIVER_ID, giver.getUUID());
        tag.putString("vr_order_giver_name", VillagerIdentity.name(giver));
        tag.putInt("vr_order_reward", LostDogQuestPolicy.REPUTATION_REWARD);
        tag.putLong("vr_order_expire_day", day + deadline);
        tag.putLong("vr_order_next_day", day + cooldown);
        tag.putInt("vr_order_tier", VillageQuestDifficulty.tierFor(reputation));

        String giverName = VillagerIdentity.name(giver);
        NetworkHandler.sendSpeech(player, giverName,
                "У меня пропала собака по кличке " + dogName
                        + ". Последний раз её видели неподалёку от деревни. Поможешь найти её и привести обратно?", 2);
        giver.getLookControl().setLookAt(player, 10.0F, 20.0F);
        giver.playSound(SoundEvents.VILLAGER_NO, 0.45F, 1.15F);
        data.addNews(village, giverName + " попросил найти пропавшую собаку " + dogName);
        data.markChanged();
        return true;
    }

    private static BlockPos findDogPosition(ServerLevel level, BlockPos center) {
        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = LostDogQuestPolicy.MIN_SPAWN_DISTANCE
                    + level.random.nextInt(LostDogQuestPolicy.MAX_SPAWN_DISTANCE
                            - LostDogQuestPolicy.MIN_SPAWN_DISTANCE + 1);
            int x = center.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, center.getY(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            BlockPos floor = feet.below();
            BlockPos head = feet.above();
            if (!LostDogQuestPolicy.isValidSpawnDistance(feet.distSqr(center))
                    || !level.hasChunkAt(feet) || !level.hasChunkAt(floor)
                    || !level.hasChunkAt(head)) continue;
            if (!level.getBlockState(feet).isAir() || !level.getBlockState(head).isAir()
                    || !level.getFluidState(feet).isEmpty()
                    || !level.getFluidState(head).isEmpty()
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
            AABB occupied = new AABB(feet.getX(), feet.getY(), feet.getZ(),
                    feet.getX() + 1.0D, feet.getY() + 1.0D, feet.getZ() + 1.0D);
            if (!level.getEntitiesOfClass(Entity.class, occupied, Entity::isAlive).isEmpty()) continue;
            return feet.immutable();
        }
        return null;
    }

    public static boolean onEntityJoin(ServerLevel level, Entity entity) {
        if (!(entity instanceof Wolf wolf)) return false;
        var tag = wolf.getPersistentData();
        if (!tag.contains(VILLAGE_TAG)) return false;
        if (wolf.isTame()) {
            // Keep the marker while its owner still has this exact active quest.
            // If a task was cancelled while the pet was in an unloaded chunk,
            // clean the stale marker as soon as the wolf is loaded again.
            UUID ownerId = wolf.getOwnerUUID();
            ServerPlayer owner = ownerId == null ? null
                    : level.getServer().getPlayerList().getPlayer(ownerId);
            if (owner != null) {
                var ownerTag = owner.getPersistentData();
                boolean activeTask = "dog".equals(ownerTag.getString("vr_order_type"))
                        && ownerTag.hasUUID(DOG_ID) && ownerTag.getUUID(DOG_ID).equals(wolf.getUUID());
                if (!activeTask) clearWolfQuestMarker(wolf);
            }
            return false;
        }
        long day = level.getDayTime() / 24000L;
        if (tag.getBoolean("vr_lost_dog_cancelled") || day > tag.getLong(EXPIRE_TAG)) {
            wolf.discard();
            return true;
        }
        return false;
    }

    public static boolean onDogInteract(ServerLevel level, VillageSavedData data,
                                        ServerPlayer player, Wolf wolf) {
        if (level == null || data == null || player == null || wolf == null || !wolf.isAlive()) return false;
        var playerTag = player.getPersistentData();
        if (!"dog".equals(playerTag.getString("vr_order_type"))
                || !playerTag.hasUUID(DOG_ID) || !playerTag.getUUID(DOG_ID).equals(wolf.getUUID())
                || !playerTag.getString("vr_order_village")
                    .equals(wolf.getPersistentData().getString(VILLAGE_TAG))
                || wolf.isTame()) return false;

        wolf.setOwnerUUID(player.getUUID());
        wolf.setTame(true);
        wolf.setOrderedToSit(false);
        wolf.getPersistentData().putBoolean(DOG_FOUND, true);
        playerTag.putBoolean(DOG_FOUND, true);
        player.sendSystemMessage(Component.literal("§aТы нашёл "
                + playerTag.getString("vr_order_dog_name")
                + "! Собака теперь идёт за тобой. Вернись вместе с ней к "
                + playerTag.getString("vr_order_giver_name") + "."));
        wolf.getLookControl().setLookAt(player, 10.0F, 20.0F);
        wolf.playSound(SoundEvents.WOLF_AMBIENT, 0.7F, 1.1F);
        VillageSavedData.Village village = data.getVillage(playerTag.getString("vr_order_village"));
        if (village != null) data.addNews(village, "Игрок нашёл пропавшую собаку " + wolf.getName().getString());
        return true;
    }

    public static void tick(ServerLevel level, VillageSavedData data, ServerPlayer player) {
        if (level == null || data == null || player == null) return;
        var tag = player.getPersistentData();
        if (!"dog".equals(tag.getString("vr_order_type"))
                || !tag.hasUUID(DOG_ID) || !tag.hasUUID(GIVER_ID)) {
            if (player.tickCount % 200 == 0) clearInactiveOwnedDogMarkers(level, player);
            return;
        }
        String villageId = tag.getString("vr_order_village");
        VillageSavedData.Village village = data.getVillage(villageId);
        if (village == null || !village.dimension().equals(level.dimension().location().toString())) return;

        long day = level.getDayTime() / 24000L;
        if (LostDogQuestPolicy.isExpired(day, tag.getLong("vr_order_expire_day"))) {
            boolean found = tag.getBoolean(DOG_FOUND);
            cancel(level, tag);
            player.displayClientMessage(Component.literal(found
                    ? "§7Срок задания истёк. Собака остаётся твоим питомцем, но заказ закрыт."
                    : "§7Срок поиска собаки истёк. Заказ закрыт."), false);
            return;
        }
        if (!tag.getBoolean(DOG_FOUND)) return;

        Entity giverEntity = level.getEntity(tag.getUUID(GIVER_ID));
        Entity dogEntity = level.getEntity(tag.getUUID(DOG_ID));
        if (!(giverEntity instanceof Villager giver) || !giver.isAlive()
                || !(dogEntity instanceof Wolf dog) || !dog.isAlive()
                || !player.getUUID().equals(dog.getOwnerUUID())) return;
        if (!LostDogQuestPolicy.isReturned(player.distanceToSqr(giver),
                dog.distanceToSqr(giver), player.distanceToSqr(dog))) return;

        int reward = Math.max(1, Math.min(12, tag.getInt("vr_order_reward")));
        ReputationFeedback.change(level, data, village, player.getUUID(), player, reward,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS, "Возвращена пропавшая собака");
        VillagerPersonality.remember(giver, player.getUUID(), 10);
        giver.getLookControl().setLookAt(player, 10.0F, 20.0F);
        giver.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.85F, 1.05F);
        dog.getNavigation().stop();
        dog.setOrderedToSit(false);
        clearWolfQuestMarker(dog);
        level.sendParticles(ParticleTypes.HEART, giver.getX(), giver.getY() + 1.0D, giver.getZ(),
                6, 0.3D, 0.35D, 0.3D, 0.02D);
        String giverName = VillagerIdentity.name(giver);
        String dogName = tag.getString("vr_order_dog_name");
        data.addNews(village, giverName + " получил обратно собаку " + dogName);
        NetworkHandler.sendSpeech(player, giverName,
                "Спасибо! " + dogName + " вернулся домой благодаря тебе!", 1);
        player.displayClientMessage(Component.literal("§a✓ Собака возвращена хозяину! +"
                + reward + " репутации."), false);
        clearPlayerDogTask(tag);
        VillageAchievements.recordLostDogCompletion(player, village.id());
        data.markChanged();
    }

    public static void cancel(ServerLevel level, net.minecraft.nbt.CompoundTag playerTag) {
        if (playerTag == null || !"dog".equals(playerTag.getString("vr_order_type"))) return;
        if (level != null && playerTag.hasUUID(DOG_ID)) {
            Entity dogEntity = level.getEntity(playerTag.getUUID(DOG_ID));
            if (dogEntity instanceof Wolf dog) {
                if (dog.isTame()) clearWolfQuestMarker(dog);
                else dog.discard();
            }
        }
        clearPlayerDogTask(playerTag);
    }

    private static void clearInactiveOwnedDogMarkers(ServerLevel level, ServerPlayer player) {
        AABB nearby = player.getBoundingBox().inflate(80.0D, 24.0D, 80.0D);
        for (Wolf wolf : level.getEntitiesOfClass(Wolf.class, nearby,
                candidate -> candidate.isTame() && player.getUUID().equals(candidate.getOwnerUUID())
                        && candidate.getPersistentData().hasUUID(PLAYER_TAG))) {
            clearWolfQuestMarker(wolf);
        }
    }

    private static void clearPlayerDogTask(net.minecraft.nbt.CompoundTag tag) {
        tag.remove(DOG_ID);
        tag.remove("vr_order_dog_name");
        tag.remove(GIVER_ID);
        tag.remove("vr_order_giver_name");
        tag.remove(DOG_FOUND);
        tag.remove("vr_order_village");
        tag.remove("vr_order_type");
        tag.remove("vr_order_reward");
        tag.remove("vr_order_expire_day");
        tag.remove("vr_order_tier");
    }

    private static void clearWolfQuestMarker(Wolf wolf) {
        var tag = wolf.getPersistentData();
        tag.remove(VILLAGE_TAG);
        tag.remove(PLAYER_TAG);
        tag.remove(EXPIRE_TAG);
        tag.remove(DOG_FOUND);
        tag.remove("vr_lost_dog_cancelled");
    }

    public static void onEntityDeath(ServerLevel level, Entity entity) {
        if (!(entity instanceof Wolf wolf)) return;
        var wolfTag = wolf.getPersistentData();
        if (!wolfTag.hasUUID(PLAYER_TAG) || !wolfTag.contains(VILLAGE_TAG)) return;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(wolfTag.getUUID(PLAYER_TAG));
        if (player == null) return;
        var playerTag = player.getPersistentData();
        if (!"dog".equals(playerTag.getString("vr_order_type"))
                || !playerTag.hasUUID(DOG_ID) || !playerTag.getUUID(DOG_ID).equals(wolf.getUUID())) return;
        String villageId = playerTag.getString("vr_order_village");
        VillageSavedData.Village village = VillageSavedData.get(level).getVillage(villageId);
        clearPlayerDogTask(playerTag);
        player.displayClientMessage(Component.literal("§7Собака погибла. Задание закрыто."), false);
        if (village != null) VillageSavedData.get(level).addNews(village,
                "Пропавшая собака погибла до возвращения");
    }

    private LostDogQuestManager() {}
}
