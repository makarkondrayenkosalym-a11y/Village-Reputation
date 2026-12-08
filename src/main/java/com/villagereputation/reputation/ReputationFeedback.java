package com.villagereputation.reputation;

import com.villagereputation.data.VillageSavedData;
import net.minecraft.core.particles.ParticleTypes;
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
        int after = data.changeReputation(village, playerId, requestedChange, gameTime, forgivenessInterval);
        int applied = after - before;
        if (onlinePlayer != null && applied != 0) {
            show(level, onlinePlayer, applied, after, reason);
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
                    Math.min(18, 7 + applied), 0.42D, 0.55D, 0.42D, 0.035D);
            level.sendParticles(ParticleTypes.HEART, x, y + 0.2D, z,
                    Math.min(7, 2 + applied / 2), 0.35D, 0.45D, 0.35D, 0.02D);
            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_CELEBRATE,
                    SoundSource.PLAYERS, 0.75F, 1.0F + level.random.nextFloat() * 0.18F);
            player.displayClientMessage(Component.literal(
                    "§a+" + applied + " репутации §7— " + reason + " §8(" + after + "/100)"), true);
        } else {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, x, y, z,
                    Math.min(18, 7 + Math.abs(applied)), 0.42D, 0.55D, 0.42D, 0.015D);
            level.sendParticles(ParticleTypes.SMOKE, x, y - 0.15D, z,
                    5, 0.25D, 0.25D, 0.25D, 0.015D);
            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 0.8F, 0.85F + level.random.nextFloat() * 0.12F);
            player.displayClientMessage(Component.literal(
                    "§c" + applied + " репутации §7— " + reason + " §8(" + after + "/100)"), true);
        }
    }

    private ReputationFeedback() {}
}
