package com.villagereputation.reputation;

import com.villagereputation.data.VillageSavedData;
import com.villagereputation.achievements.VillageAchievements;
import com.villagereputation.reputation.ReputationScale;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.UUID;

public final class ReputationFeedback {
    public static int change(ServerLevel level, VillageSavedData data,
                             VillageSavedData.Village village, UUID playerId,
                             ServerPlayer onlinePlayer, int requestedChange,
                             long gameTime, int forgivenessInterval, String reason) {
        if (village == null || requestedChange == 0) return village == null ? 50 : village.getReputation(playerId);

        int before = village.getReputation(playerId);
        int adjustedChange = ReputationScale.applyPositiveGain(before, requestedChange);
        int after = data.changeReputation(village, playerId, adjustedChange, gameTime, forgivenessInterval);
        int applied = after - before;
        if (onlinePlayer != null) {
            VillageAchievements.onReputationChanged(onlinePlayer, village, before, after);
        }
        if (onlinePlayer != null && applied != 0) {
            show(level, onlinePlayer, applied, after, reason);
            if (before < 100 && after >= 100) celebrateHero(level, data, village, onlinePlayer);
        }
        return after;
    }

    public static void show(ServerLevel level, ServerPlayer player, int applied, int after, String reason) {
        if (applied == 0) return;
        double x = player.getX();
        double y = player.getY() + 1.0D;
        double z = player.getZ();

        if (applied > 0) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z,
                    Math.min(24, 10 + applied), 0.5D, 0.65D, 0.5D, 0.045D);
            level.sendParticles(ParticleTypes.HEART, x, y + 0.25D, z,
                    Math.min(8, 3 + applied / 2), 0.35D, 0.5D, 0.35D, 0.025D);
            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_CELEBRATE,
                    SoundSource.PLAYERS, 0.8F, 0.96F + level.random.nextFloat() * 0.2F);
            player.displayClientMessage(Component.literal(
                    "§a✦ +" + applied + " репутации §7◆ " + reason + " §8[" + after + "/100]"), true);
        } else {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, x, y, z,
                    Math.min(24, 10 + Math.abs(applied)), 0.5D, 0.65D, 0.5D, 0.015D);
            level.sendParticles(ParticleTypes.SMOKE, x, y - 0.15D, z,
                    7, 0.3D, 0.3D, 0.3D, 0.02D);
            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 0.85F, 0.82F + level.random.nextFloat() * 0.16F);
            player.displayClientMessage(Component.literal(
                    "§c▼ " + applied + " репутации §7◆ " + reason + " §8[" + after + "/100]"), true);
        }
    }

    private static void celebrateHero(ServerLevel level, VillageSavedData data,
                                       VillageSavedData.Village village, ServerPlayer player) {
        player.sendSystemMessage(Component.literal("§6★ Ты стал героем деревни! Жители приготовили подарки!"));
        level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 0.9F, 1.0F);

        int[][] palettes = {
                {0xFF3FA9F5, 0xFFFFD84D}, {0xFF58D68D, 0xFFFF79C6},
                {0xFFB38CFF, 0xFFFF9F43}, {0xFFFF5B5B, 0xFFFFFFFF}
        };
        for (int i = 0; i < 4; i++) {
            ItemStack rocketStack = new ItemStack(Items.FIREWORK_ROCKET);
            CompoundTag explosion = new CompoundTag();
            explosion.putByte("Type", (byte) (i % 5));
            explosion.putIntArray("Colors", palettes[i]);
            explosion.putIntArray("FadeColors", new int[]{0xFFFFFFFF, 0xFFFFD76A});
            explosion.putBoolean("Trail", true);
            explosion.putBoolean("Flicker", true);
            ListTag explosions = new ListTag();
            explosions.add(explosion);
            CompoundTag fireworks = new CompoundTag();
            fireworks.putByte("Flight", (byte) 1);
            fireworks.put("Explosions", explosions);
            rocketStack.getOrCreateTagElement("Fireworks").merge(fireworks);
            double angle = Math.PI * 2.0D * i / 4.0D;
            FireworkRocketEntity rocket = new FireworkRocketEntity(level,
                    player.getX() + Math.cos(angle) * 2.0D, player.getY() + 1.1D,
                    player.getZ() + Math.sin(angle) * 2.0D, rocketStack);
            level.addFreshEntity(rocket);
        }

        String giftKey = "vr_hero_gift_" + village.id() + "_" + player.getUUID();
        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(96.0D, 32.0D, 96.0D),
                villager -> villager.isAlive() && !villager.isBaby()
                        && !villager.getPersistentData().getBoolean(giftKey));
        int gifts = 0;
        for (Villager villager : residents) {
            villager.getPersistentData().putBoolean(giftKey, true);
            ItemStack stack = heroGift(villager);
            if (stack.isEmpty()) continue;
            ItemEntity gift = new ItemEntity(level, villager.getX(), villager.getY() + 1.0D,
                    villager.getZ(), stack);
            Vec3 direction = new Vec3(player.getX() - villager.getX(), 0.25D,
                    player.getZ() - villager.getZ()).normalize().scale(0.24D);
            gift.setDeltaMovement(direction);
            gift.setDefaultPickUpDelay();
            level.addFreshEntity(gift);
            villager.swing(InteractionHand.MAIN_HAND);
            villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
            villager.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.6F, 1.05F);
            gifts++;
        }
        data.addNews(village, "Жители поздравили героя деревни и подарили ему вещи");
        player.displayClientMessage(Component.literal("§eПодарки от жителей: " + gifts), true);
    }

    private static ItemStack heroGift(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == VillagerProfession.FARMER) return new ItemStack(Items.BREAD, 3);
        if (profession == VillagerProfession.FISHERMAN) return new ItemStack(Items.COOKED_SALMON, 2);
        if (profession == VillagerProfession.LIBRARIAN) return new ItemStack(Items.BOOK, 2);
        if (profession == VillagerProfession.CLERIC) return new ItemStack(Items.GLOWSTONE_DUST, 3);
        if (profession == VillagerProfession.FLETCHER) return new ItemStack(Items.ARROW, 8);
        if (profession == VillagerProfession.ARMORER || profession == VillagerProfession.WEAPONSMITH
                || profession == VillagerProfession.TOOLSMITH) return new ItemStack(Items.IRON_INGOT, 2);
        if (profession == VillagerProfession.BUTCHER) return new ItemStack(Items.COOKED_BEEF, 2);
        if (profession == VillagerProfession.MASON) return new ItemStack(Items.BRICK, 4);
        if (profession == VillagerProfession.SHEPHERD) return new ItemStack(Items.WHITE_WOOL, 2);
        if (profession == VillagerProfession.CARTOGRAPHER) return new ItemStack(Items.MAP, 1);
        return new ItemStack(Items.APPLE, 2);
    }

    private ReputationFeedback() {}
}
