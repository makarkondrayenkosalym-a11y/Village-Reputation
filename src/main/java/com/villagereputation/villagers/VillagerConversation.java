package com.villagereputation.villagers;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.villagereputation.data.VillageSavedData;
import com.villagereputation.system.VillageEventManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.sounds.SoundEvents;

import java.util.UUID;

/**
 * Player-to-resident conversations. The server owns the conversation state and
 * validates every clickable reply, so chat commands cannot be used to spoof a
 * conversation with a distant or unloaded villager.
 */
public final class VillagerConversation {
    private static final String TARGET = "vr_conversation_target";
    private static final String VILLAGE = "vr_conversation_village";
    private static final String DIMENSION = "vr_conversation_dimension";
    private static final String EXPIRES = "vr_conversation_expires";
    private static final long CONVERSATION_TTL = 20L * 30L;

    private static final String[] OPTIONS = {
            "Привет! Как тебя зовут?",
            "Как у тебя дела?",
            "Что нового в деревне?",
            "Нужна ли помощь?",
            "Давай поторгуем.",
            "Ладно, не буду отвлекать.",
            "Сказать что-нибудь грубое."
    };

    public static void open(ServerPlayer player, Villager villager, VillageSavedData.Village village) {
        if (player == null || villager == null || village == null || villager.isBaby()
                || !player.isAlive() || !villager.isAlive()
                || player.distanceToSqr(villager) > 36.0D) return;

        ServerLevel level = player.serverLevel();
        if (!village.containsResident(villager.getUUID())) {
            VillageSavedData.Village registered = VillageSavedData.get(level).registerVillager(level, villager);
            if (registered != null) village = registered;
        }
        if (!village.containsResident(villager.getUUID())) {
            player.sendSystemMessage(Component.literal("§7Этот житель пока не связан с известным поселением."));
            return;
        }
        var tag = player.getPersistentData();
        long now = level.getGameTime();
        if (now < tag.getLong("vr_conversation_prompt_next")) return;

        tag.putUUID(TARGET, villager.getUUID());
        tag.putString(VILLAGE, village.id());
        tag.putString(DIMENSION, level.dimension().location().toString());
        tag.putLong(EXPIRES, now + CONVERSATION_TTL);
        tag.putLong("vr_conversation_prompt_next", now + 10L);

        player.sendSystemMessage(Component.literal("§6— " + VillagerIdentity.name(villager)
                + " слушает тебя. Выбери, что сказать:"));
        for (int index = 0; index < OPTIONS.length; index++) {
            final int choice = index;
            String command = "/villagechat reply " + villager.getUUID() + " " + choice;
            Component option = Component.literal("  [" + (choice + 1) + ". " + OPTIONS[choice] + "]")
                    .withStyle(style -> style.withColor(indexColor(choice))
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
            player.sendSystemMessage(option);
        }
    }

    private static ChatFormatting indexColor(int index) {
        return switch (index) {
            case 0, 1, 2 -> ChatFormatting.GREEN;
            case 3, 4 -> ChatFormatting.GOLD;
            case 5 -> ChatFormatting.GRAY;
            default -> ChatFormatting.RED;
        };
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("villagechat")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .then(Commands.literal("reply")
                        .then(Commands.argument("villager", StringArgumentType.word())
                                .then(Commands.argument("choice", IntegerArgumentType.integer(0, OPTIONS.length - 1))
                                        .executes(context -> {
                                            ServerPlayer player = (ServerPlayer) context.getSource().getEntity();
                                            return reply(player,
                                                    StringArgumentType.getString(context, "villager"),
                                                    IntegerArgumentType.getInteger(context, "choice"));
                                        })))));
    }

    public static int reply(ServerPlayer player, String villagerIdText, int choice) {
        if (player == null || !player.isAlive() || choice < 0 || choice >= OPTIONS.length) return 0;
        UUID villagerId;
        try {
            villagerId = UUID.fromString(villagerIdText);
        } catch (IllegalArgumentException exception) {
            player.sendSystemMessage(Component.literal("§7Этот разговор уже закончился."));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        var tag = player.getPersistentData();
        if (!tag.hasUUID(TARGET) || !tag.getUUID(TARGET).equals(villagerId)
                || level.getGameTime() > tag.getLong(EXPIRES)
                || !level.dimension().location().toString().equals(tag.getString(DIMENSION))) {
            clear(tag);
            player.sendSystemMessage(Component.literal("§7Этот разговор уже закончился. Нажми ПКМ по жителю ещё раз."));
            return 0;
        }

        Entity entity = level.getEntity(villagerId);
        if (!(entity instanceof Villager villager) || !villager.isAlive() || villager.isBaby()
                || player.distanceToSqr(villager) > 36.0D) {
            clear(tag);
            player.sendSystemMessage(Component.literal("§7Житель уже не рядом. Подойди к нему и начни разговор снова."));
            return 0;
        }

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.getVillage(tag.getString(VILLAGE));
        if (village == null || !village.dimension().equals(level.dimension().location().toString())
                || !village.containsResident(villager.getUUID())) {
            clear(tag);
            player.sendSystemMessage(Component.literal("§7Поселение больше не найдено."));
            return 0;
        }

        clear(tag);
        int reputation = village.getReputation(player.getUUID());
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        player.sendSystemMessage(Component.literal("§bТы: «" + playerLine(choice) + "»"));

        switch (choice) {
            case 0 -> {
                VillagerPersonality.remember(villager, player.getUUID(), 2);
                int personalReputation = personalReputation(villager, player, reputation);
                String phrase = VillagerDialogue.pick(level.random, personalReputation, "greeting");
                String response = phrase == null ? "Рад знакомству." : phrase;
                say(player, villager, "§a" + response + " Меня зовут " + VillagerIdentity.name(villager) + ".");
            }
            case 1 -> {
                VillagerPersonality.remember(villager, player.getUUID(), 1);
                int personalReputation = personalReputation(villager, player, reputation);
                String profession = BuiltInRegistries.VILLAGER_PROFESSION
                        .getKey(villager.getVillagerData().getProfession()).getPath();
                String response = personalReputation < 20
                        ? VillagerDialogue.pick(level.random, personalReputation, "ambient")
                        : VillagerDialogue.pickProfession(level.random, profession);
                if (response == null) response = VillagerDialogue.pick(level.random, personalReputation, "ambient");
                if (VillagerPersonality.trust(villager, player.getUUID()) >= 72) {
                    response = (response == null ? "Рад тебя видеть." : response) + " " + VillagerIdentity.personalDetail(villager);
                }
                say(player, villager, "§7" + (response == null ? "День как день. Работа не ждёт." : response));
            }
            case 2 -> {
                int personalReputation = personalReputation(villager, player, reputation);
                var news = village.latestNews();
                String response = personalReputation < 20
                        ? "Я пока не уверен, что могу доверить тебе наши новости."
                        : news.isEmpty()
                            ? "Пока ничего необычного. Деревня живёт своим чередом."
                            : "Слышал последние новости? " + news.get(0) + ".";
                say(player, villager, "§e" + response);
            }
            case 3 -> {
                VillagerPersonality.remember(villager, player.getUUID(), 1);
                if (!VillageEventManager.offerConversationQuest(player, villager, village)) {
                    say(player, villager, "§7Спасибо, но сейчас у нас нет срочных просьб.");
                }
            }
            case 4 -> {
                VillagerPersonality.remember(villager, player.getUUID(), 1);
                say(player, villager, "§6Конечно. Посмотрим, что у меня есть.");
                villager.setTradingPlayer(player);
                villager.openTradingScreen(player, villager.getDisplayName(), villager.getVillagerData().getLevel());
            }
            case 5 -> say(player, villager, "§7До встречи. Береги себя.");
            case 6 -> {
                VillagerPersonality.remember(villager, player.getUUID(), -8);
                villager.playSound(SoundEvents.VILLAGER_NO, 0.65F, 0.82F);
                String response = VillagerDialogue.pick(level.random,
                        personalReputation(villager, player, reputation), "disrespect");
                say(player, villager, "§c" + (response == null ? "Не смей так со мной разговаривать." : response));
            }
            default -> { return 0; }
        }
        return 1;
    }

    private static int personalReputation(Villager villager, ServerPlayer player, int villageReputation) {
        int trust = VillagerPersonality.trust(villager, player.getUUID());
        return Math.max(0, Math.min(100, (villageReputation * 3 + trust) / 4));
    }

    public static String playerLine(int choice) {
        return choice >= 0 && choice < OPTIONS.length ? OPTIONS[choice] : null;
    }

    public static int optionCount() {
        return OPTIONS.length;
    }

    private static void say(ServerPlayer player, Villager villager, String response) {
        player.sendSystemMessage(Component.literal("§f" + VillagerIdentity.name(villager) + ": «" + response + "»"));
    }

    private static void clear(net.minecraft.nbt.CompoundTag tag) {
        tag.remove(TARGET);
        tag.remove(VILLAGE);
        tag.remove(DIMENSION);
        tag.remove(EXPIRES);
    }

    private VillagerConversation() {}
}
