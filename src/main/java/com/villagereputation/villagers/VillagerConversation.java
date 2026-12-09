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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/**
 * Server-authoritative, multi-turn conversations with persistent villager pauses.
 * A fresh token is issued for every menu so an old chat button cannot skip the
 * three-second pause or replay a previous answer.
 */
public final class VillagerConversation {
    private static final String TARGET = "vr_conversation_target";
    private static final String VILLAGE = "vr_conversation_village";
    private static final String DIMENSION = "vr_conversation_dimension";
    private static final String EXPIRES = "vr_conversation_expires";
    private static final String STARTED = "vr_conversation_started";
    private static final String PROMPT_AT = "vr_conversation_prompt_at";
    private static final String PROMPT_PENDING = "vr_conversation_prompt_pending";
    private static final String WAITING = "vr_conversation_waiting";
    private static final String PROMPT_TOKEN = "vr_conversation_prompt_token";

    private static final String LOCKED = "vr_conversation_locked";
    private static final String LOCK_OWNER = "vr_conversation_lock_owner";
    private static final String LOCK_NO_AI = "vr_conversation_previous_no_ai";
    private static final String LOCK_X = "vr_conversation_lock_x";
    private static final String LOCK_Y = "vr_conversation_lock_y";
    private static final String LOCK_Z = "vr_conversation_lock_z";

    private static final long CHOICE_DELAY_TICKS = 60L;
    private static final long REPLY_WINDOW_TICKS = 20L * 15L;
    private static final long MAX_CONVERSATION_TICKS = 20L * 90L;

    private static final String[] OPTIONS = {
            "Привет! Как тебя зовут?",
            "Как у тебя дела?",
            "Что нового в деревне?",
            "Нужна ли помощь?",
            "Давай поторгуем.",
            "Ладно, не буду отвлекать.",
            "Сказать что-нибудь грубое.",
            "Что ты любишь делать в свободное время?",
            "Расскажешь о своей семье?",
            "Какую музыку ты любишь?",
            "Слышал что-нибудь интересное?",
            "Расскажи какую-нибудь историю."
    };

    public static void open(ServerPlayer player, Villager villager, VillageSavedData.Village village) {
        if (player == null || villager == null || village == null || villager.isBaby()
                || !player.isAlive() || !villager.isAlive()
                || player.distanceToSqr(villager) > 36.0D) return;

        if (player.getPersistentData().hasUUID(TARGET)) {
            UUID current = player.getPersistentData().getUUID(TARGET);
            if (current.equals(villager.getUUID())) return;
            close(player, null);
        }

        CompoundTag villagerTag = villager.getPersistentData();
        if (villagerTag.getBoolean(LOCKED)
                && (!villagerTag.hasUUID(LOCK_OWNER)
                || !villagerTag.getUUID(LOCK_OWNER).equals(player.getUUID()))) {
            player.sendSystemMessage(Component.literal("§7Этот житель уже разговаривает с кем-то."));
            return;
        }

        ServerLevel level = player.serverLevel();
        if (!village.containsResident(villager.getUUID())) {
            VillageSavedData.Village registered = VillageSavedData.get(level).registerVillager(level, villager);
            if (registered != null) village = registered;
        }
        if (!village.containsResident(villager.getUUID())) {
            player.sendSystemMessage(Component.literal("§7Этот житель пока не связан с известным поселением."));
            return;
        }

        long now = level.getGameTime();
        CompoundTag tag = player.getPersistentData();
        tag.putUUID(TARGET, villager.getUUID());
        tag.putString(VILLAGE, village.id());
        tag.putString(DIMENSION, level.dimension().location().toString());
        tag.putLong(EXPIRES, now + REPLY_WINDOW_TICKS);
        tag.putLong(STARTED, now);
        tag.putBoolean(PROMPT_PENDING, false);
        tag.putBoolean(WAITING, false);
        tag.remove(PROMPT_TOKEN);

        villagerTag.remove("vr_villager_flee_until_" + player.getUUID());
        if (!lock(villager, player)) {
            clear(tag);
            player.sendSystemMessage(Component.literal("§7Не получилось начать разговор. Попробуй ещё раз."));
            return;
        }

        player.sendSystemMessage(Component.literal("§6— " + VillagerIdentity.name(villager)
                + " остановился и внимательно смотрит на тебя."));
        showPrompt(player, villager, now);
    }

    private static ChatFormatting indexColor(int index) {
        return switch (index) {
            case 0, 1, 2, 7, 8, 9, 10, 11 -> ChatFormatting.GREEN;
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
                                .then(Commands.argument("token", StringArgumentType.word())
                                        .then(Commands.argument("choice", IntegerArgumentType.integer(0, OPTIONS.length - 1))
                                                .executes(context -> {
                                                    ServerPlayer player = (ServerPlayer) context.getSource().getEntity();
                                                    return reply(player,
                                                            StringArgumentType.getString(context, "villager"),
                                                            StringArgumentType.getString(context, "token"),
                                                            IntegerArgumentType.getInteger(context, "choice"));
                                                }))))));
    }

    public static int reply(ServerPlayer player, String villagerIdText, String token, int choice) {
        if (player == null || !player.isAlive() || choice < 0 || choice >= OPTIONS.length) return 0;
        UUID villagerId;
        try {
            villagerId = UUID.fromString(villagerIdText);
        } catch (IllegalArgumentException exception) {
            player.sendSystemMessage(Component.literal("§7Этот разговор уже закончился."));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        CompoundTag tag = player.getPersistentData();
        long now = level.getGameTime();
        if (!tag.hasUUID(TARGET) || !tag.getUUID(TARGET).equals(villagerId)
                || !tag.getBoolean(WAITING)
                || !token.equals(tag.getString(PROMPT_TOKEN))
                || now > tag.getLong(EXPIRES)
                || !level.dimension().location().toString().equals(tag.getString(DIMENSION))) {
            player.sendSystemMessage(Component.literal("§8Подожди следующего ответа жителя — старый выбор уже не действует."));
            return 0;
        }

        Entity entity = level.getEntity(villagerId);
        if (!(entity instanceof Villager villager) || !villager.isAlive() || villager.isBaby()
                || player.distanceToSqr(villager) > 81.0D) {
            close(player, "§7Житель ушёл слишком далеко. Разговор завершён.");
            return 0;
        }

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.getVillage(tag.getString(VILLAGE));
        if (village == null || !village.dimension().equals(level.dimension().location().toString())
                || !village.containsResident(villager.getUUID())) {
            close(player, "§7Поселение больше не найдено. Разговор завершён.");
            return 0;
        }

        tag.putBoolean(WAITING, false);
        tag.remove(PROMPT_TOKEN);
        hold(villager, player);
        int reputation = village.getReputation(player.getUUID());
        int personalReputation = personalReputation(villager, player, reputation);
        player.sendSystemMessage(Component.literal("§bТы: «" + playerLine(choice) + "»"));

        switch (choice) {
            case 0 -> {
                String phrase = VillagerDialogue.pick(level.random, personalReputation, "greeting");
                String response = phrase == null ? "Рад знакомству." : phrase;
                say(player, villager, "§a" + response + " Меня зовут " + VillagerIdentity.name(villager) + ".");
                VillagerPersonality.remember(villager, player.getUUID(), 2);
            }
            case 1 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "how_are_you");
                if (response == null) response = "День как день. Работа не ждёт.";
                if (VillagerPersonality.trust(villager, player.getUUID()) >= 68
                        && personalReputation >= 36) {
                    response += " " + VillagerIdentity.personalDetail(villager);
                }
                say(player, villager, VillagerDialogue.colorForConversation(personalReputation, "how_are_you") + response);
                VillagerPersonality.remember(villager, player.getUUID(), 1);
            }
            case 2 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "village_gossip");
                if (response == null) response = "Пока ничего необычного.";
                var news = village.latestNews();
                if (!news.isEmpty() && level.random.nextBoolean()) {
                    response += " Кстати, " + news.get(0) + ".";
                }
                say(player, villager, "§e" + response);
            }
            case 3 -> {
                VillagerPersonality.remember(villager, player.getUUID(), 1);
                if (!VillageEventManager.offerConversationQuest(player, villager, village)) {
                    say(player, villager, "§7Спасибо, но сейчас у нас нет срочных просьб.");
                }
            }
            case 4 -> {
                say(player, villager, "§6Конечно. Посмотрим, что у меня есть.");
                VillagerPersonality.remember(villager, player.getUUID(), 1);
                close(player, null);
                villager.setTradingPlayer(player);
                villager.openTradingScreen(player, villager.getDisplayName(), villager.getVillagerData().getLevel());
                return 1;
            }
            case 5 -> {
                say(player, villager, "§7До встречи. Береги себя.");
                close(player, null);
                return 1;
            }
            case 6 -> {
                VillagerPersonality.remember(villager, player.getUUID(), -8);
                villager.playSound(SoundEvents.VILLAGER_NO, 0.65F, 0.82F);
                String response = VillagerDialogue.pick(level.random,
                        personalReputation(villager, player, reputation), "disrespect");
                say(player, villager, "§c" + (response == null ? "Не смей так со мной разговаривать." : response));
            }
            case 7 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "free_time");
                if (response == null) response = "Когда выдаётся свободная минутка, стараюсь отдохнуть.";
                if (VillagerPersonality.trust(villager, player.getUUID()) >= 58) {
                    response += " " + VillagerIdentity.personalDetail(villager);
                }
                say(player, villager, "§7" + response);
                VillagerPersonality.remember(villager, player.getUUID(), 1);
            }
            case 8 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "family");
                if (response == null) response = "У каждого есть близкие, о которых нужно заботиться.";
                say(player, villager, "§e" + response);
                VillagerPersonality.remember(villager, player.getUUID(), 1);
            }
            case 9 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "music");
                if (response == null) response = "Мне нравятся спокойные мелодии.";
                say(player, villager, "§d" + response);
                VillagerPersonality.remember(villager, player.getUUID(), 1);
            }
            case 10 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "village_gossip");
                if (response == null) response = "Слышал кое-что, но пока не уверен.";
                say(player, villager, "§e" + response);
            }
            case 11 -> {
                String response = VillagerDialogue.pickConversation(level.random, personalReputation, "story");
                if (response == null) response = "Однажды я так долго искал дорогу домой, что встретил рассвет дважды.";
                say(player, villager, "§b" + response);
            }
            default -> {
                scheduleNextPrompt(player, now);
                return 0;
            }
        }

        scheduleNextPrompt(player, now);
        return 1;
    }

    /** Called on every server-side player tick to keep the resident in place and advance the dialogue. */
    public static void tick(ServerPlayer player) {
        if (player == null) return;
        if (!player.isAlive()) {
            close(player, null);
            return;
        }
        CompoundTag tag = player.getPersistentData();
        if (!tag.hasUUID(TARGET)) return;

        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        UUID villagerId = tag.getUUID(TARGET);
        Villager villager = findVillager(player, villagerId, tag.getString(DIMENSION));
        if (villager == null || !villager.isAlive() || villager.isBaby()
                || !level.dimension().location().toString().equals(tag.getString(DIMENSION))
                || player.distanceToSqr(villager) > 81.0D) {
            close(player, "§7Разговор завершён: житель больше не рядом.");
            return;
        }
        if (now > tag.getLong(EXPIRES)
                || now - tag.getLong(STARTED) > MAX_CONVERSATION_TICKS) {
            close(player, "§7Ты задумался, и житель решил вернуться к своим делам.");
            return;
        }
        if (!lock(villager, player)) {
            close(player, "§7Житель больше не может продолжать разговор.");
            return;
        }

        hold(villager, player);
        if (!tag.getBoolean(WAITING) && !tag.getBoolean(PROMPT_PENDING)) {
            showPrompt(player, villager, now);
        }
        if (tag.getBoolean(PROMPT_PENDING) && now >= tag.getLong(PROMPT_AT)) {
            tag.putBoolean(PROMPT_PENDING, false);
            showPrompt(player, villager, now);
        }
    }

    private static void showPrompt(ServerPlayer player, Villager villager, long now) {
        CompoundTag tag = player.getPersistentData();
        String token = UUID.randomUUID().toString();
        tag.putString(PROMPT_TOKEN, token);
        tag.putBoolean(WAITING, true);
        tag.putBoolean(PROMPT_PENDING, false);
        tag.putLong(EXPIRES, now + REPLY_WINDOW_TICKS);

        player.sendSystemMessage(Component.literal("§6— " + VillagerIdentity.name(villager)
                + " ждёт, что ты скажешь дальше:"));
        for (int index = 0; index < OPTIONS.length; index++) {
            final int choice = index;
            String command = "/villagechat reply " + villager.getUUID() + " " + token + " " + choice;
            Component option = Component.literal("  [" + (choice + 1) + ". " + OPTIONS[choice] + "]")
                    .withStyle(style -> style.withColor(indexColor(choice))
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
            player.sendSystemMessage(option);
        }
    }

    private static void scheduleNextPrompt(ServerPlayer player, long now) {
        CompoundTag tag = player.getPersistentData();
        tag.putBoolean(WAITING, false);
        tag.putBoolean(PROMPT_PENDING, true);
        tag.putLong(PROMPT_AT, now + CHOICE_DELAY_TICKS);
        tag.putLong(EXPIRES, now + CHOICE_DELAY_TICKS + REPLY_WINDOW_TICKS);
        player.sendSystemMessage(Component.literal("§8Житель обдумывает ответ... Следующую тему можно выбрать через три секунды."));
    }

    private static boolean lock(Villager villager, ServerPlayer player) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.getBoolean(LOCKED)
                && (!tag.hasUUID(LOCK_OWNER) || !tag.getUUID(LOCK_OWNER).equals(player.getUUID()))) {
            return false;
        }
        if (!tag.getBoolean(LOCKED)) {
            tag.putBoolean(LOCK_NO_AI, villager.isNoAi());
            tag.putDouble(LOCK_X, villager.getX());
            tag.putDouble(LOCK_Y, villager.getY());
            tag.putDouble(LOCK_Z, villager.getZ());
            tag.putBoolean(LOCKED, true);
            tag.putUUID(LOCK_OWNER, player.getUUID());
        }
        villager.setNoAi(true);
        hold(villager, player);
        return true;
    }

    public static void hold(Villager villager, ServerPlayer player) {
        if (villager == null || player == null || !villager.isAlive()) return;
        CompoundTag tag = villager.getPersistentData();
        if (!tag.getBoolean(LOCKED) || !tag.hasUUID(LOCK_OWNER)
                || !tag.getUUID(LOCK_OWNER).equals(player.getUUID())) return;

        villager.setNoAi(true);
        villager.getNavigation().stop();
        villager.setSprinting(false);
        villager.setPos(tag.getDouble(LOCK_X), tag.getDouble(LOCK_Y), tag.getDouble(LOCK_Z));
        villager.setDeltaMovement(0.0D, 0.0D, 0.0D);

        double dx = player.getX() - villager.getX();
        double dz = player.getZ() - villager.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        villager.setYRot(yaw);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
    }

    public static boolean isLocked(Villager villager) {
        return villager != null && villager.getPersistentData().getBoolean(LOCKED);
    }

    public static ServerPlayer talkingPlayer(Villager villager) {
        if (villager == null || !villager.getPersistentData().getBoolean(LOCKED)
                || !(villager.level() instanceof ServerLevel level)) return null;
        CompoundTag tag = villager.getPersistentData();
        if (!tag.hasUUID(LOCK_OWNER)) return null;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(tag.getUUID(LOCK_OWNER));
        if (player == null || player.serverLevel() != level
                || !player.getPersistentData().hasUUID(TARGET)
                || !player.getPersistentData().getUUID(TARGET).equals(villager.getUUID())) return null;
        return player;
    }

    /** Restore a villager if an old saved lock belongs to a player who is no longer online. */
    public static void onVillagerJoin(Villager villager, ServerLevel level) {
        if (villager == null || level == null) return;
        CompoundTag tag = villager.getPersistentData();
        if (!tag.getBoolean(LOCKED)) return;
        if (!tag.hasUUID(LOCK_OWNER)) {
            unlock(villager);
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(tag.getUUID(LOCK_OWNER));
        if (owner == null || owner.serverLevel() != level
                || !owner.getPersistentData().hasUUID(TARGET)
                || !owner.getPersistentData().getUUID(TARGET).equals(villager.getUUID())) {
            unlock(villager);
        }
    }

    public static void close(ServerPlayer player, String message) {
        if (player == null) return;
        CompoundTag tag = player.getPersistentData();
        if (tag.hasUUID(TARGET)) {
            UUID targetId = tag.getUUID(TARGET);
            Villager villager = findVillager(player, targetId, tag.getString(DIMENSION));
            if (villager != null && villager.getPersistentData().getBoolean(LOCKED)
                    && villager.getPersistentData().hasUUID(LOCK_OWNER)
                    && villager.getPersistentData().getUUID(LOCK_OWNER).equals(player.getUUID())) {
                unlock(villager);
            }
        }
        clear(tag);
        if (message != null && !message.isBlank()) {
            player.sendSystemMessage(Component.literal(message));
        }
    }

    private static void unlock(Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (!tag.getBoolean(LOCKED)) return;
        boolean wasNoAi = tag.getBoolean(LOCK_NO_AI);
        tag.remove(LOCKED);
        tag.remove(LOCK_OWNER);
        tag.remove(LOCK_NO_AI);
        tag.remove(LOCK_X);
        tag.remove(LOCK_Y);
        tag.remove(LOCK_Z);
        villager.setNoAi(wasNoAi);
        villager.setSprinting(false);
    }

    private static Villager findVillager(ServerPlayer player, UUID villagerId, String dimension) {
        if (player.getServer() == null || villagerId == null) return null;
        for (ServerLevel level : player.getServer().getAllLevels()) {
            if (!level.dimension().location().toString().equals(dimension)) continue;
            Entity entity = level.getEntity(villagerId);
            if (entity instanceof Villager villager) return villager;
        }
        return null;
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

    public static long promptDelayTicks() {
        return CHOICE_DELAY_TICKS;
    }

    public static long maxConversationTicks() {
        return MAX_CONVERSATION_TICKS;
    }

    private static void say(ServerPlayer player, Villager villager, String response) {
        player.sendSystemMessage(Component.literal("§f" + VillagerIdentity.name(villager) + ": «" + response + "»"));
    }

    private static void clear(CompoundTag tag) {
        tag.remove(TARGET);
        tag.remove(VILLAGE);
        tag.remove(DIMENSION);
        tag.remove(EXPIRES);
        tag.remove(STARTED);
        tag.remove(PROMPT_AT);
        tag.remove(PROMPT_PENDING);
        tag.remove(WAITING);
        tag.remove(PROMPT_TOKEN);
    }

    private VillagerConversation() {}
}
