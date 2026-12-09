package com.villagereputation.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.villagereputation.config.ModConfig;
import com.villagereputation.data.VillageSavedData;
import com.villagereputation.reputation.ReputationFeedback;
import com.villagereputation.system.VillageEventManager;
import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class ReputationCommands {
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand("vrep"));
        event.getDispatcher().register(buildCommand("village_reputation"));
        VillageEventManager.registerCommands(event.getDispatcher());
        VillagerConversation.registerCommands(event.getDispatcher());
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildCommand(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("add")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100))
                                        .executes(context -> adjust(context, true)))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100))
                                        .executes(context -> adjust(context, false)))));
    }

    private int adjust(CommandContext<CommandSourceStack> context, boolean increase)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        int amount = IntegerArgumentType.getInteger(context, "amount");
        ServerLevel level = target.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.findNearest(
                level.dimension(), target.blockPosition(), data.villageRadius());

        if (village == null) {
            context.getSource().sendFailure(Component.literal(
                    "Игрок не находится в радиусе известной деревни."));
            return 0;
        }

        int delta = increase ? amount : -amount;
        int result = ReputationFeedback.change(level, data, village, target.getUUID(), target, delta,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                "Изменение репутации командой");
        context.getSource().sendSuccess(() -> Component.literal(
                "Репутация " + target.getGameProfile().getName() + ": " + result + "/100"), true);
        return 1;
    }
}
