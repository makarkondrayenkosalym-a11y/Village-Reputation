package com.villagereputation.system;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.villagereputation.config.ModConfig;
import com.villagereputation.achievements.VillageAchievements;
import com.villagereputation.data.VillageSavedData;
import com.villagereputation.reputation.ReputationFeedback;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class VillageEventManager {
    private static final String PENDING = "vr_event_pending_id";
    private static final String ACTIVE = "vr_event_active_id";
    private static final long PROMPT_TICKS = 20L * 60L;
    private static final long QUEST_TICKS = 20L * 60L * 10L;
    private static final String[] CAT_NAMES = {
            "Муся", "Буся", "Дымка", "Плюша", "Ириска", "Лапка", "Мурка", "Соня",
            "Кнопка", "Белка", "Искра", "Тучка", "Снежка", "Клякса", "Маркиза", "Ночка"
    };
    private static final String[] LOST_RESIDENT_NAMES = {
            "Ирина Каменева", "Алексей Берёзов", "Мария Соколова", "Никита Ветров",
            "Анна Рябинина", "Дмитрий Орлов", "София Морозова", "Роман Лесной",
            "Елена Кузнецова", "Павел Тихонов", "Дарья Волкова", "Илья Мельников"
    };

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime() % 200L != 0L) return;

        VillageSavedData data = VillageSavedData.get(level);
        if (!data.eventsEnabled()) return;
        String dimension = level.dimension().location().toString();
        // Public life belongs to the settlement, not to the player's proximity.
        // Only loaded village centers are processed, keeping this cheap and chunk-safe.
        for (VillageSavedData.Village village : data.villages()) {
            if (!dimension.equals(village.dimension()) || village.population() < 2
                    || !level.hasChunkAt(village.center())) continue;
            communitySchedule(level, data, village);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        expirePending(player, level);
        tickQuest(player, level, data);
        if (!data.eventsEnabled()) return;

        VillageSavedData.Village village = data.findNearest(
                level.dimension(), player.blockPosition(), data.villageRadius());
        if (village == null || village.population() < 2
                || player.blockPosition().distSqr(village.center()) > 72L * 72L
                || !level.hasChunkAt(village.center())) return;

        if (!player.getPersistentData().getString(ACTIVE).isEmpty()
                || !player.getPersistentData().getString(PENDING).isEmpty()) return;
        rareSchedule(player, level, data, village);
        if (!player.getPersistentData().getString(ACTIVE).isEmpty()
                || !player.getPersistentData().getString(PENDING).isEmpty()) return;
        personalRequest(player, level, data, village);
    }

    @SubscribeEvent
    public void onRightClickQuestTarget(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().isClientSide
                || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;

        var tag = player.getPersistentData();
        String type = tag.getString("vr_event_type");
        if (!List.of("cat", "lost_villager").contains(type)
                || !tag.hasUUID("vr_event_target")
                || !tag.getUUID("vr_event_target").equals(event.getTarget().getUUID())) return;

        ServerLevel level = player.serverLevel();
        if (!event.getTarget().isAlive()) return;
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.getVillage(tag.getString("vr_event_village"));
        if (village == null || !village.dimension().equals(level.dimension().location().toString())) return;

        if ("cat".equals(type) && event.getTarget() instanceof Cat) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            finish(player, level, data, 3, "Ты нашёл кошку " + tag.getString("vr_event_target_name") + " и вернул её хозяину");
        } else if ("lost_villager".equals(type) && event.getTarget() instanceof Villager) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            finish(player, level, data, 3, "Ты нашёл пропавшего жителя " + tag.getString("vr_event_target_name"));
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)
                || !"fire".equals(player.getPersistentData().getString("vr_event_type"))) return;
        var tag = player.getPersistentData();
        String expectedDimension = tag.getString("vr_event_dimension");
        if (!expectedDimension.isBlank()
                && !expectedDimension.equals(level.dimension().location().toString())) return;
        if (player.getServer() == null
                || player.getServer().overworld().getGameTime() > tag.getLong("vr_event_expiry")) {
            cleanupUnfinishedEvent(player, tag);
            clearActive(tag);
            player.sendSystemMessage(Component.literal("§7Срок события истёк."));
            return;
        }
        BlockPos target = BlockPos.of(tag.getLong("vr_event_fire_pos"));
        if (!target.equals(event.getPos()) || !player.getItemInHand(event.getHand()).is(Items.WATER_BUCKET)) return;
        var state = level.getBlockState(target);
        if (!state.hasProperty(CampfireBlock.LIT) || !state.getValue(CampfireBlock.LIT)) return;
        if (!level.setBlock(target, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL)) return;
        if (!player.getAbilities().instabuild) {
            player.getItemInHand(event.getHand()).shrink(1);
            if (!player.getInventory().add(new ItemStack(Items.BUCKET))) {
                player.drop(new ItemStack(Items.BUCKET), false);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        finish(player, level, VillageSavedData.get(level), 5, "Ты потушил пожар в деревне");
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("villageevent")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .then(Commands.literal("accept").then(Commands.argument("id", StringArgumentType.word())
                        .executes(ctx -> choose((ServerPlayer) ctx.getSource().getEntity(),
                                StringArgumentType.getString(ctx, "id"), true))))
                .then(Commands.literal("decline").then(Commands.argument("id", StringArgumentType.word())
                        .executes(ctx -> choose((ServerPlayer) ctx.getSource().getEntity(),
                                StringArgumentType.getString(ctx, "id"), false))))
                .then(Commands.literal("deliver")
                        .executes(ctx -> deliver((ServerPlayer) ctx.getSource().getEntity())))
                .then(Commands.literal("abandon")
                        .executes(ctx -> abandon((ServerPlayer) ctx.getSource().getEntity())))
                .then(Commands.literal("status")
                        .executes(ctx -> status((ServerPlayer) ctx.getSource().getEntity()))));
    }

    private static int choose(ServerPlayer player, String id, boolean accept) {
        var tag = player.getPersistentData();
        if (!id.equals(tag.getString(PENDING)) || player.getServer().overworld().getGameTime()
                > tag.getLong("vr_event_pending_until")) {
            clearPending(tag);
            player.sendSystemMessage(Component.literal("§7Это предложение уже недействительно."));
            return 0;
        }
        String type = tag.getString("vr_event_pending_type");
        String villageId = tag.getString("vr_event_pending_village");
        UUID requester = tag.hasUUID("vr_event_pending_requester")
                ? tag.getUUID("vr_event_pending_requester") : null;
        clearPending(tag);
        if (!accept) {
            player.sendSystemMessage(Component.literal("§7Ты отказался. Житель понимает — репутация не изменится."));
            return 1;
        }

        VillageSavedData data = VillageSavedData.get(player.serverLevel());
        VillageSavedData.Village village = data.getVillage(villageId);
        if (village == null || !village.dimension().equals(player.serverLevel().dimension().location().toString())) {
            player.sendSystemMessage(Component.literal("§cДеревня больше не найдена."));
            return 0;
        }
        tag.putString(ACTIVE, id);
        tag.putString("vr_event_type", type);
        tag.putString("vr_event_village", villageId);
        tag.putString("vr_event_dimension", player.serverLevel().dimension().location().toString());
        if (requester != null) tag.putUUID("vr_event_requester", requester);
        tag.putLong("vr_event_expiry", player.getServer().overworld().getGameTime() + QUEST_TICKS);
        tag.putInt("vr_event_stage", 0);
        if (!startObjective(player, player.serverLevel(), village, type, id)) {
            clearActive(tag);
            player.sendSystemMessage(Component.literal("§7Событие не удалось начать. Попробуй в другой раз."));
            return 0;
        }
        data.addNews(village, newsFor(type));
        player.sendSystemMessage(Component.literal("§a✓ Ты согласился помочь. Отказаться позже можно через /villageevent abandon."));
        showInstructions(player, type);
        return 1;
    }

    /**
     * Offers a small personal request when the player deliberately talks to a resident twice.
     * Uses the existing event acceptance/decline flow, so declining never costs reputation.
     */
    public static boolean offerConversationQuest(ServerPlayer player, Villager requester,
                                                  VillageSavedData.Village village) {
        var tag = player.getPersistentData();
        if (!player.isAlive() || requester == null || !requester.isAlive() || requester.isBaby()
                || !tag.getString(ACTIVE).isEmpty() || !tag.getString(PENDING).isEmpty()
                || !VillageSavedData.get(player.serverLevel()).eventsEnabled()) return false;

        String cooldownKey = "vr_conversation_quest_next_" + player.getUUID();
        long now = player.serverLevel().getGameTime();
        if (now < requester.getPersistentData().getLong(cooldownKey)) return false;

        List<String> choices = new ArrayList<>(List.of("food", "farm", "cat", "lost_villager"));
        if (!player.serverLevel().getEntitiesOfClass(IronGolem.class,
                new AABB(village.center()).inflate(56.0D), IronGolem::isAlive).isEmpty()) {
            choices.add("golem");
        }
        String type = choices.get(player.serverLevel().random.nextInt(choices.size()));
        requester.getPersistentData().putLong(cooldownKey, now + 24000L);
        requester.getLookControl().setLookAt(player, 10.0F, 20.0F);
        prompt(player, type, village.id(), requester.getUUID(), personalText(type, requester));
        return true;
    }

    private static void personalRequest(ServerPlayer player, ServerLevel level,
                                        VillageSavedData data, VillageSavedData.Village village) {
        var tag = player.getPersistentData();
        String cooldown = "vr_event_next_personal_" + village.id();
        long now = level.getGameTime();
        long next = tag.getLong(cooldown);
        if (next == 0L) {
            tag.putLong(cooldown, now + 2400L + level.random.nextInt(4800));
            return;
        }
        if (now < next || !tag.getString(ACTIVE).isEmpty() || !tag.getString(PENDING).isEmpty()) return;
        Villager requester = level.getEntitiesOfClass(Villager.class,
                new AABB(player.blockPosition()).inflate(8.0D, 5.0D, 8.0D),
                v -> v.isAlive() && !v.isBaby()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (requester == null) return;
        List<String> choices = new ArrayList<>(List.of("food", "cat", "lost_villager", "farm"));
        if (!level.getEntitiesOfClass(IronGolem.class, new AABB(village.center()).inflate(56.0D),
                IronGolem::isAlive).isEmpty()) choices.add("golem");
        String type = choices.get(level.random.nextInt(choices.size()));
        tag.putLong(cooldown, now + 24000L * (2 + level.random.nextInt(3)));
        requester.getLookControl().setLookAt(player, 10.0F, 20.0F);
        requester.getNavigation().moveTo(player, 0.82D);
        prompt(player, type, village.id(), requester.getUUID(), personalText(type, requester));
    }

    private static void communitySchedule(ServerLevel level,
                                          VillageSavedData data, VillageSavedData.Village village) {
        long now = level.getGameTime();
        long next = village.nextCommunityEventTick();
        if (next < 0L) {
            village.setNextCommunityEventTick(now + 6000L + level.random.nextInt(6000));
            data.markChanged();
            return;
        }
        if (now < next) return;
        long timeOfDay = Math.floorMod(level.getDayTime(), 24000L);
        // Public gatherings are held during the village meeting window, not during work or sleep.
        if (timeOfDay < 9000L || timeOfDay >= 11000L) return;
        boolean cold = level.getBiome(village.center()).value().getBaseTemperature() < 0.15F;
        int roll = level.random.nextInt(cold ? 4 : 3);
        String type = switch (roll) {
            case 0 -> "market";
            case 1 -> "feast";
            case 2 -> "wedding";
            default -> "winter";
        };
        if ("winter".equals(type) && !cold) type = "feast";
        village.setNextCommunityEventTick(now + 24000L * (5 + level.random.nextInt(4)));
        gatherResidents(level, village);
        BlockPos center = village.center();
        if ("market".equals(type)) {
            spawnTrader(level, center, 7, "Ярмарочный торговец");
            village.addStock("minecraft:bread", 6);
            village.addStock("minecraft:emerald", 3);
            village.adjustEconomy(2, 8, 1, 4);
        } else if ("wedding".equals(type)) {
            List<Villager> adults = level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(48.0D, 16.0D, 48.0D),
                    v -> v.isAlive() && !v.isBaby() && village.containsResident(v.getUUID())
                            && v.getPersistentData().getInt("vr_age_years") >= 18);
            for (Villager adult : adults) {
                CompoundTag tag = adult.getPersistentData();
                if (tag.hasUUID("vr_partner") && !village.containsResident(tag.getUUID("vr_partner"))) {
                    tag.remove("vr_partner");
                    tag.putBoolean("vr_widowed", true);
                    tag.putLong("vr_widowed_since", now);
                }
            }
            adults = new ArrayList<>(adults.stream()
                    .filter(v -> !v.getPersistentData().hasUUID("vr_partner"))
                    .toList());
            if (adults.size() >= 2) {
                java.util.Collections.shuffle(adults);
                Villager a = adults.get(0);
                Villager b = adults.get(1);
                a.getPersistentData().putUUID("vr_partner", b.getUUID());
                b.getPersistentData().putUUID("vr_partner", a.getUUID());
                a.getPersistentData().putBoolean("vr_widowed", false);
                b.getPersistentData().putBoolean("vr_widowed", false);
                a.getPersistentData().remove("vr_widowed_since");
                b.getPersistentData().remove("vr_widowed_since");
                data.recordRelationship(village, a.getUUID(), b.getUUID(), 25);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                        a.getX(), a.getY() + 1.0D, a.getZ(), 8, 0.4D, 0.5D, 0.4D, 0.03D);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                        b.getX(), b.getY() + 1.0D, b.getZ(), 8, 0.4D, 0.5D, 0.4D, 0.03D);
            } else type = "feast";
        } else if ("winter".equals(type)) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                    center.getX() + 0.5D, center.getY() + 2.0D, center.getZ() + 0.5D,
                    45, 5.0D, 2.0D, 5.0D, 0.03D);
            village.adjustEconomy(0, -2, 0, 10);
        } else {
            level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level,
                    center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() + 0.5D,
                    new ItemStack(Items.BREAD, 3)));
            village.adjustEconomy(0, -1, 0, 8);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                    center.getX() + 0.5D, center.getY() + 1.5D, center.getZ() + 0.5D,
                    12, 3.0D, 0.8D, 3.0D, 0.02D);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() + 0.5D,
                24, 4.0D, 0.8D, 4.0D, 0.04D);
        level.playSound(null, center, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.8F, 1.0F);
        String message = switch (type) {
            case "market" -> "На площади открылась ярмарка! Приехал торговец";
            case "wedding" -> "В деревне празднуют свадьбу!";
            case "winter" -> "В деревне начался зимний праздник";
            default -> "Жители собрались на праздничный пир";
        };
        data.addNews(village, message);
        for (ServerPlayer online : level.players()) {
            if (online.blockPosition().distSqr(center) <= 72L * 72L)
                online.sendSystemMessage(Component.literal("§e[Деревня] " + message + " §7(участвовать необязательно)"));
        }
        data.markChanged();
    }

    private static void rareSchedule(ServerPlayer player, ServerLevel level,
                                     VillageSavedData data, VillageSavedData.Village village) {
        long now = level.getGameTime();
        long next = village.nextRareEventTick();
        if (next < 0L) {
            village.setNextRareEventTick(now + 12000L + level.random.nextInt(8000));
            data.markChanged();
            return;
        }
        if (now < next) return;
        String[] types = {"caravan", "fire", "missing_trader", "raid", "traveler"};
        String type = types[level.random.nextInt(types.length)];
        village.setNextRareEventTick(now + 24000L * (12 + level.random.nextInt(13)));
        data.markChanged();
        prompt(player, type, village.id(), null, rareText(type));
    }

    private static void gatherResidents(ServerLevel level, VillageSavedData.Village village) {
        BlockPos center = village.center();
        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(center).inflate(48.0D, 16.0D, 48.0D),
                v -> v.isAlive() && !v.isBaby() && village.containsResident(v.getUUID()));
        java.util.Collections.shuffle(residents);
        int count = Math.min(residents.size(), 3 + level.random.nextInt(4));
        for (int i = 0; i < count; i++) {
            Villager v = residents.get(i);
            double angle = Math.PI * 2.0D * i / Math.max(1, count);
            v.getNavigation().moveTo(center.getX() + 0.5D + Math.cos(angle) * 3.5D,
                    center.getY(), center.getZ() + 0.5D + Math.sin(angle) * 3.5D, 0.75D);
            v.playSound(SoundEvents.VILLAGER_AMBIENT, 0.25F, 1.0F);
        }
    }

    private static boolean startObjective(ServerPlayer player, ServerLevel level,
                                          VillageSavedData.Village village, String type, String id) {
        var tag = player.getPersistentData();
        if ("food".equals(type)) {
            tag.putString("vr_event_item", "bread"); tag.putInt("vr_event_amount", 4);
        } else if ("farm".equals(type)) {
            tag.putString("vr_event_item", "seeds"); tag.putInt("vr_event_amount", 5);
        } else if ("golem".equals(type)) {
            IronGolem golem = level.getEntitiesOfClass(IronGolem.class,
                    new AABB(village.center()).inflate(56.0D, 20.0D, 56.0D),
                    candidate -> candidate.isAlive() && candidate.getHealth() < candidate.getMaxHealth())
                    .stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(village.center().getX(),
                            village.center().getY(), village.center().getZ()))).orElse(null);
            if (golem == null) return false;
            tag.putUUID("vr_event_target", golem.getUUID());
            tag.putString("vr_event_item", "iron"); tag.putInt("vr_event_amount", 3);
        } else if ("cat".equals(type)) {
            BlockPos pos = safePosition(level, village.center(), 42, 58);
            if (pos == null) return false;
            Cat cat = EntityType.CAT.create(level);
            if (cat == null) return false;
            Villager requester = tag.hasUUID("vr_event_requester")
                    && level.getEntity(tag.getUUID("vr_event_requester")) instanceof Villager v ? v : null;
            String name = requester == null ? CAT_NAMES[level.random.nextInt(CAT_NAMES.length)] : catName(requester);
            cat.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
            cat.setTame(false);
            cat.setOrderedToSit(false);
            cat.setCustomName(Component.literal(name));
            cat.setCustomNameVisible(true);
            cat.setPersistenceRequired();
            if (!level.addFreshEntity(cat)) return false;
            tag.putUUID("vr_event_target", cat.getUUID());
            tag.putString("vr_event_target_name", name);
        } else if ("lost_villager".equals(type) || "traveler".equals(type)) {
            BlockPos pos = safePosition(level, village.center(), 34, 48);
            if (pos == null) return false;
            Villager lost = EntityType.VILLAGER.create(level);
            if (lost == null) return false;
            Villager requester = tag.hasUUID("vr_event_requester")
                    && level.getEntity(tag.getUUID("vr_event_requester")) instanceof Villager v ? v : null;
            String lostName = "traveler".equals(type) ? "Заблудившийся путешественник"
                    : requester == null ? LOST_RESIDENT_NAMES[level.random.nextInt(LOST_RESIDENT_NAMES.length)]
                    : lostResidentName(requester);
            lost.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
            lost.setCustomName(Component.literal(lostName));
            lost.setCustomNameVisible(true);
            lost.setPersistenceRequired();
            if (!level.addFreshEntity(lost)) return false;
            tag.putUUID("vr_event_target", lost.getUUID());
            tag.putString("vr_event_target_name", lostName);
            if ("traveler".equals(type)) {
                player.sendSystemMessage(Component.literal("§7Примерные координаты: §f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
                tag.putString("vr_event_item", "bread");
                tag.putInt("vr_event_amount", 2);
            }
        } else if ("missing_trader".equals(type)) {
            BlockPos pos = safePosition(level, village.center(), 38, 52);
            if (pos == null) return false;
            WanderingTrader trader = spawnTrader(level, pos, 0, "Пропавший торговец");
            if (trader == null) return false;
            tag.putUUID("vr_event_target", trader.getUUID());
            player.sendSystemMessage(Component.literal("§7Торговца видели примерно здесь: §f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
        } else if ("caravan".equals(type)) {
            BlockPos pos = safePosition(level, village.center(), 8, 14);
            if (pos == null) pos = village.center().above();
            WanderingTrader trader = spawnTrader(level, pos, 0, "Караванщик");
            if (trader == null) return false;
            tag.putUUID("vr_event_target", trader.getUUID());
        } else if ("fire".equals(type)) {
            BlockPos pos = safePosition(level, village.center(), 5, 12);
            if (pos == null) return false;
            BlockPos fire = pos;
            if (!level.getBlockState(fire).isAir()) return false;
            if (!level.setBlock(fire,
                    Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL)) {
                return false;
            }
            tag.putLong("vr_event_fire_pos", fire.asLong());
        } else if ("raid".equals(type)) {
            int spawned = 0;
            for (int i = 0; i < 3; i++) {
                BlockPos pos = safePosition(level, village.center(), 24 + i * 3, 34 + i * 3);
                if (pos == null) continue;
                Pillager pillager = EntityType.PILLAGER.create(level);
                if (pillager == null) continue;
                pillager.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
                pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                Villager victim = level.getEntitiesOfClass(Villager.class, new AABB(village.center()).inflate(48.0D, 16.0D, 48.0D), v -> v.isAlive())
                        .stream().min(Comparator.comparingDouble(pillager::distanceToSqr)).orElse(null);
                if (victim != null) pillager.setTarget(victim);
                pillager.getPersistentData().putString("vr_raid_event_id", id);
                pillager.setPersistenceRequired();
                if (level.addFreshEntity(pillager)) spawned++;
            }
            if (spawned == 0) return false;
            tag.putInt("vr_event_raid_spawned", spawned);
        }
        return true;
    }

    private static BlockPos safePosition(ServerLevel level, BlockPos center, int min, int max) {
        for (int i = 0; i < 48; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int radius = min + level.random.nextInt(Math.max(1, max - min + 1));
            BlockPos column = new BlockPos(center.getX() + (int) (Math.cos(angle) * radius),
                    center.getY(), center.getZ() + (int) (Math.sin(angle) * radius));
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (surface.getY() > level.getMinBuildHeight() && surface.getY() < level.getMaxBuildHeight() - 1
                    && level.getBlockState(surface).isAir() && level.getFluidState(surface).isEmpty()
                    && level.getBlockState(surface.below()).isSolid()) return surface;
        }
        return null;
    }

    private static WanderingTrader spawnTrader(ServerLevel level, BlockPos near, int radius, String name) {
        BlockPos pos = radius <= 0 ? near : safePosition(level, near, radius, radius + 8);
        if (pos == null) return null;
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) return null;
        trader.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        trader.setCustomName(Component.literal(name)); trader.setCustomNameVisible(true); trader.setPersistenceRequired();
        if (level.addFreshEntity(trader)) return trader;
        trader.discard(); return null;
    }

    private static void prompt(ServerPlayer player, String type, String village,
                               UUID requester, String message) {
        var tag = player.getPersistentData();
        String id = UUID.randomUUID().toString();
        tag.putString(PENDING, id);
        tag.putString("vr_event_pending_type", type);
        tag.putString("vr_event_pending_village", village);
        if (requester != null) tag.putUUID("vr_event_pending_requester", requester);
        tag.putLong("vr_event_pending_until", player.getServer().overworld().getGameTime() + PROMPT_TICKS);
        player.sendSystemMessage(Component.literal("§6✦ Событие деревни"));
        player.sendSystemMessage(Component.literal("§e§l❗ " + message));
        var yes = Component.literal("§a[Согласиться]").withStyle(s -> s.withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/villageevent accept " + id))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Принять просьбу"))));
        var no = Component.literal("§c[Отказать]").withStyle(s -> s.withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/villageevent decline " + id))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Отказаться без штрафа"))));
        player.sendSystemMessage(yes.append(Component.literal("   ")).append(no));
    }

    private static String personalText(String type, Villager v) {
        String name = v.getName().getString();
        return switch (type) {
            case "food" -> name + ": «У меня закончилась еда. Не принесёшь 4 хлеба?»";
            case "cat" -> {
                String cat = catName(v);
                yield name + ": «Моя кошка " + cat + " убежала! Найди кошку " + cat + " и верни её домой»";
            }
            case "lost_villager" -> {
                String missing = lostResidentName(v);
                yield name + ": «Наш сосед " + missing + " ушёл за деревню и не вернулся. Поможешь найти " + missing + "?»";
            }
            case "farm" -> name + ": «На ферме не хватает семян. Принесёшь 5 пшеничных семян?»";
            default -> name + ": «Наш голем повреждён. Не принесёшь 3 железных слитка для ремонта?»";
        };
    }

    private static String catName(Villager requester) {
        var tag = requester.getPersistentData();
        String name = tag.getString("vr_request_cat_name");
        if (name.isBlank()) {
            name = CAT_NAMES[requester.getRandom().nextInt(CAT_NAMES.length)];
            tag.putString("vr_request_cat_name", name);
        }
        return name;
    }

    private static String lostResidentName(Villager requester) {
        var tag = requester.getPersistentData();
        String name = tag.getString("vr_request_missing_resident");
        if (name.isBlank()) {
            name = LOST_RESIDENT_NAMES[requester.getRandom().nextInt(LOST_RESIDENT_NAMES.length)];
            tag.putString("vr_request_missing_resident", name);
        }
        return name;
    }

    private static String rareText(String type) {
        return switch (type) {
            case "caravan" -> "На дороге заметили караван. Поможешь встретить торговца?";
            case "fire" -> "У деревенской постройки разгорелся костёр. Поможешь потушить огонь?";
            case "missing_trader" -> "Торговец не вернулся в деревню. Поможешь найти его и проводить обратно?";
            case "raid" -> "Разбойники приближаются к деревне. Поможешь защитить жителей?";
            default -> "За деревней заблудился путешественник. Поможешь ему добраться до людей?";
        };
    }

    private static void showInstructions(ServerPlayer player, String type) {
        if (List.of("food", "farm", "golem", "traveler").contains(type)) {
            player.sendSystemMessage(Component.literal("§7Подойди к нужному жителю/путнику с предметами и нажми "));
            player.sendSystemMessage(Component.literal("§e[Сдать предметы]").withStyle(s -> s.withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/villageevent deliver"))));
        } else if ("cat".equals(type)) {
            player.sendSystemMessage(Component.literal("§7Найди кошку " + player.getPersistentData().getString("vr_event_target_name")
                    + " и нажми ПКМ по ней. Прислушивайся: она будет мяукать неподалёку."));
        } else if ("lost_villager".equals(type)) {
            player.sendSystemMessage(Component.literal("§7Найди жителя " + player.getPersistentData().getString("vr_event_target_name")
                    + " и нажми ПКМ по нему."));
        } else if ("missing_trader".equals(type)) {
            player.sendSystemMessage(Component.literal("§7Найди торговца и проводи его обратно в деревню."));
        } else if ("fire".equals(type)) {
            player.sendSystemMessage(Component.literal("§7Используй ведро воды на отмеченном костре."));
        } else if ("raid".equals(type)) {
            player.sendSystemMessage(Component.literal("§7Отрази нападение разбойников."));
        } else {
            player.sendSystemMessage(Component.literal("§7Найди караванщика и подойди к нему."));
        }
    }

    private void expirePending(ServerPlayer player, ServerLevel level) {
        var tag = player.getPersistentData();
        if (!tag.getString(PENDING).isEmpty()
                && player.getServer().overworld().getGameTime() > tag.getLong("vr_event_pending_until")) {
            clearPending(tag);
            player.sendSystemMessage(Component.literal("§7Предложение жителя больше неактуально."));
        }
    }

    private void tickQuest(ServerPlayer player, ServerLevel level, VillageSavedData data) {
        var tag = player.getPersistentData();
        String id = tag.getString(ACTIVE);
        if (id.isEmpty()) return;
        if (player.getServer().overworld().getGameTime() > tag.getLong("vr_event_expiry")) {
            cleanupUnfinishedEvent(player, tag);
            clearActive(tag);
            player.sendSystemMessage(Component.literal("§7Время на событие закончилось. Репутация не изменилась."));
            return;
        }
        String eventDimension = tag.getString("vr_event_dimension");
        if (!eventDimension.isBlank()
                && !eventDimension.equals(level.dimension().location().toString())) return;
        VillageSavedData.Village village = data.getVillage(tag.getString("vr_event_village"));
        if (village == null || !village.dimension().equals(level.dimension().location().toString())) return;
        String type = tag.getString("vr_event_type");
        Entity target = tag.hasUUID("vr_event_target") ? level.getEntity(tag.getUUID("vr_event_target")) : null;
        Entity requester = tag.hasUUID("vr_event_requester") ? level.getEntity(tag.getUUID("vr_event_requester")) : null;

        // A small green marker shows which villager asked for the active order.
        if (requester instanceof Villager villager && villager.isAlive()) {
            level.sendParticles(player, net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, false,
                    villager.getX(), villager.getY() + villager.getBbHeight() + 0.20D, villager.getZ(),
                    3, 0.16D, 0.08D, 0.16D, 0.0D);
        }

        // The lost cat periodically meows; the louder positional sound helps players home in on it.
        if ("cat".equals(type) && target instanceof Cat cat && cat.isAlive()
                && player.tickCount % 100 == 0) {
            level.playSound(null, cat.blockPosition(), SoundEvents.CAT_AMBIENT,
                    SoundSource.NEUTRAL, 2.2F, 0.92F + level.random.nextFloat() * 0.16F);
        }
        // Cat and missing-resident requests are completed by right-clicking the exact target.
        if ("cat".equals(type) || "lost_villager".equals(type)) return;
        if (List.of("missing_trader", "traveler").contains(type) && target instanceof Mob mob) {
            if (tag.getInt("vr_event_stage") == 0 && mob.distanceToSqr(player) <= 100.0D) {
                tag.putInt("vr_event_stage", 1);
                player.sendSystemMessage(Component.literal("§aТы нашёл его! Теперь проводи обратно к деревне."));
            }
            if (tag.getInt("vr_event_stage") == 1) {
                if (player.tickCount % 40 == 0) mob.getNavigation().moveTo(player, 0.9D);
                if (player.blockPosition().distSqr(village.center()) <= 22L * 22L
                        && mob.blockPosition().distSqr(village.center()) <= 24L * 24L) {
                    finish(player, level, data, "traveler".equals(type) ? 5 : 4,
                            "Ты помог ему вернуться в деревню");
                }
            }
            return;
        }
        if ("caravan".equals(type) && target != null && target.isAlive() && target.distanceToSqr(player) <= 36.0D) {
            finish(player, level, data, 3, "Ты встретил караванщика");
            return;
        }
        if ("raid".equals(type)) {
            int alive = level.getEntitiesOfClass(Pillager.class, new AABB(village.center()).inflate(72.0D, 24.0D, 72.0D),
                    p -> id.equals(p.getPersistentData().getString("vr_raid_event_id")) && p.isAlive()).size();
            if (alive == 0 && tag.getInt("vr_event_raid_spawned") > 0)
                finish(player, level, data, 7, "Ты защитил деревню от разбойников");
        }
    }

    private static int deliver(ServerPlayer player) {
        var tag = player.getPersistentData();
        if (tag.getString(ACTIVE).isEmpty()) {
            player.sendSystemMessage(Component.literal("§7У тебя нет активной просьбы с предметами."));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        String eventDimension = tag.getString("vr_event_dimension");
        if (!eventDimension.isBlank() && !eventDimension.equals(level.dimension().location().toString())) {
            player.sendSystemMessage(Component.literal("§cВернись в измерение, где началось задание, чтобы сдать предметы."));
            return 0;
        }
        Entity recipient = tag.hasUUID("vr_event_requester")
                ? level.getEntity(tag.getUUID("vr_event_requester")) : null;
        if (recipient == null && tag.hasUUID("vr_event_target"))
            recipient = level.getEntity(tag.getUUID("vr_event_target"));
        if (recipient == null || recipient.distanceToSqr(player) > 64.0D) {
            player.sendSystemMessage(Component.literal("§cПодойди ближе к тому, кому нужно передать предметы."));
            return 0;
        }
        String type = tag.getString("vr_event_type");
        String itemId = tag.getString("vr_event_item");
        int amount = tag.getInt("vr_event_amount");
        Item item = itemFor(itemId);
        if (item == Items.AIR || amount <= 0 || countItems(player, item) < amount) {
            player.sendSystemMessage(Component.literal("§cНужно: " + itemName(itemId) + " ×" + amount + "."));
            return 0;
        }
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.getVillage(tag.getString("vr_event_village"));
        if (village == null || !village.dimension().equals(level.dimension().location().toString())) {
            player.sendSystemMessage(Component.literal("§cДеревня задания больше не найдена."));
            return 0;
        }
        if ("golem".equals(type)) {
            Entity golemEntity = tag.hasUUID("vr_event_target") ? level.getEntity(tag.getUUID("vr_event_target")) : null;
            if (!(golemEntity instanceof IronGolem golem) || !golem.isAlive()
                    || golem.getHealth() >= golem.getMaxHealth()) {
                player.sendSystemMessage(Component.literal(
                        "§cПовреждённый голем больше не найден или уже полностью восстановлен. Предметы не потрачены."));
                return 0;
            }
        }
        List<BlockPos> farmPlots = new ArrayList<>();
        if ("farm".equals(type)) {
            BlockPos center = village.center();
            BlockState wheat = Blocks.WHEAT.defaultBlockState();
            for (int x = -10; x <= 10 && farmPlots.size() < 5; x++) {
                for (int z = -10; z <= 10 && farmPlots.size() < 5; z++) {
                    for (int y = -3; y <= 3 && farmPlots.size() < 5; y++) {
                        BlockPos farmland = center.offset(x, y, z);
                        BlockPos cropPos = farmland.above();
                        if (!level.hasChunkAt(farmland) || !level.hasChunkAt(cropPos)
                                || !level.getBlockState(farmland).is(Blocks.FARMLAND)
                                || !level.getBlockState(cropPos).isAir()
                                || !wheat.canSurvive(level, cropPos)) continue;
                        farmPlots.add(cropPos.immutable());
                    }
                }
            }
            if (farmPlots.size() < 5) {
                player.sendSystemMessage(Component.literal("§cРядом с деревней нет пяти свободных грядок. Семена не потрачены."));
                return 0;
            }
        }
        // Farm seeds are removed only after every planned crop block has been placed.
        if (!"farm".equals(type)) removeItems(player, item, amount);
        if ("traveler".equals(type)) {
            tag.putInt("vr_event_stage", 1);
            player.sendSystemMessage(Component.literal("§aПутник благодарит за еду. Теперь проводи его в деревню."));
            return 1;
        }
        if ("farm".equals(type)) {
            BlockState wheat = Blocks.WHEAT.defaultBlockState();
            List<BlockPos> planted = new ArrayList<>();
            for (BlockPos cropPos : farmPlots) {
                if (!level.hasChunkAt(cropPos) || !level.getBlockState(cropPos).isAir()
                        || !wheat.canSurvive(level, cropPos)
                        || !level.setBlock(cropPos, wheat, Block.UPDATE_ALL)) {
                    // Roll back the partial planting; no seeds have been consumed yet.
                    for (BlockPos rollback : planted) {
                        if (level.hasChunkAt(rollback) && level.getBlockState(rollback).is(Blocks.WHEAT)) {
                            level.setBlock(rollback, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                    player.sendSystemMessage(Component.literal("§cНе удалось засадить пять грядок. Семена не потрачены."));
                    return 0;
                }
                planted.add(cropPos);
            }
            if (planted.size() != 5) {
                for (BlockPos rollback : planted) {
                    if (level.hasChunkAt(rollback) && level.getBlockState(rollback).is(Blocks.WHEAT)) {
                        level.setBlock(rollback, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                player.sendSystemMessage(Component.literal("§cНе удалось засадить пять грядок. Семена не потрачены."));
                return 0;
            }
            removeItems(player, item, amount);
            // The seeds are now planted in the village's farmland; do not also
            // credit them back into the warehouse.
            village.adjustEconomy(4, 1, 0, 3);
        } else if ("food".equals(type)) {
            village.adjustEconomy(5, 0, 0, 3);
            village.addStock("minecraft:bread", amount);
        } else if ("golem".equals(type) && tag.hasUUID("vr_event_target")) {
            Entity golemEntity = level.getEntity(tag.getUUID("vr_event_target"));
            if (golemEntity instanceof IronGolem golem) {
                golem.heal(20.0F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        golem.getX(), golem.getY() + 1.0D, golem.getZ(), 12, 0.5D, 0.7D, 0.5D, 0.03D);
            }
        }
        finish(player, level, data, "farm".equals(type) ? 4 : 3, "Ты выполнил просьбу жителя");
        return 1;
    }

    private static Item itemFor(String id) {
        return switch (id) {
            case "bread" -> Items.BREAD;
            case "seeds" -> Items.WHEAT_SEEDS;
            case "iron" -> Items.IRON_INGOT;
            default -> Items.AIR;
        };
    }

    private static String itemName(String id) {
        return switch (id) {
            case "bread" -> "хлеб";
            case "seeds" -> "пшеничные семена";
            case "iron" -> "железные слитки";
            default -> "предметы";
        };
    }

    private static int countItems(ServerPlayer player, Item item) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    private static void removeItems(ServerPlayer player, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : player.getInventory().items) {
            if (remaining <= 0) break;
            if (stack.is(item)) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }
        player.getInventory().setChanged();
    }

    private static void finish(ServerPlayer player, ServerLevel level, VillageSavedData data,
                               int reward, String reason) {
        var tag = player.getPersistentData();
        VillageSavedData.Village village = data.getVillage(tag.getString("vr_event_village"));
        if (village == null) {
            cleanupUnfinishedEvent(player, tag);
            clearActive(tag);
            return;
        }
        if ("fire".equals(tag.getString("vr_event_type"))) {
            BlockPos fire = BlockPos.of(tag.getLong("vr_event_fire_pos"));
            var state = level.getBlockState(fire);
            if (state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT))
                level.setBlock(fire, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
        }
        if ("cat".equals(tag.getString("vr_event_type")) && tag.hasUUID("vr_event_target")) {
            Entity entity = level.getEntity(tag.getUUID("vr_event_target"));
            if (entity instanceof Cat cat) {
                cat.setOwnerUUID(null);
                cat.setTame(false);
                cat.setOrderedToSit(false);
            }
        }
        ReputationFeedback.change(level, data, village, player.getUUID(), player, reward,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS, reason);
        VillageAchievements.recordEventCompletion(player, tag.getString("vr_event_type"), village.id());
        data.addNews(village, reason);
        village.adjustEconomy(1, 1, 0, 2);
        level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_CELEBRATE,
                SoundSource.PLAYERS, 0.7F, 1.05F);
        clearActive(tag);
    }

    private static int abandon(ServerPlayer player) {
        var tag = player.getPersistentData();
        if (tag.getString(ACTIVE).isEmpty()) {
            player.sendSystemMessage(Component.literal("§7У тебя нет принятого события."));
            return 0;
        }
        cleanupUnfinishedEvent(player, tag);
        clearActive(tag);
        player.sendSystemMessage(Component.literal("§7Ты отказался от события. Штрафа за отказ нет."));
        return 1;
    }

    private static int status(ServerPlayer player) {
        var tag = player.getPersistentData();
        if (tag.getString(ACTIVE).isEmpty()) {
            player.sendSystemMessage(Component.literal("§7Сейчас у тебя нет активного события."));
            return 0;
        }
        player.sendSystemMessage(Component.literal("§eАктивное событие: §f" + tag.getString("vr_event_type")
                + " §7· отказ: /villageevent abandon"));
        return 1;
    }

    private static void cleanupUnfinishedEvent(ServerPlayer player, net.minecraft.nbt.CompoundTag tag) {
        if (player == null || player.getServer() == null) return;
        ServerLevel referenceLevel = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(referenceLevel);
        ServerLevel level = resolveEventLevel(player, tag);
        String dimension = tag.getString("vr_event_dimension");
        if (dimension.isBlank()) {
            dimension = level != null ? level.dimension().location().toString()
                    : referenceLevel.dimension().location().toString();
        }
        long now = player.getServer().overworld().getGameTime();
        long entityExpiry = now + 20L * 24000L * 30L;
        long raidExpiry = now + 20L * 24000L * 14L;
        long blockExpiry = now + 20L * 24000L * 7L;
        String type = tag.getString("vr_event_type");

        if ("fire".equals(type) && tag.contains("vr_event_fire_pos")) {
            BlockPos fire = BlockPos.of(tag.getLong("vr_event_fire_pos"));
            if (level != null && level.hasChunkAt(fire)) {
                var state = level.getBlockState(fire);
                if (state.getBlock() instanceof CampfireBlock
                        && state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT)) {
                    level.setBlock(fire, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
                }
            } else {
                data.queueEventBlockCleanup(fire, dimension, "extinguish_campfire", blockExpiry);
            }
        }

        if (List.of("lost_villager", "traveler", "missing_trader", "caravan").contains(type)
                && tag.hasUUID("vr_event_target")) {
            UUID targetId = tag.getUUID("vr_event_target");
            Entity target = level == null ? null : level.getEntity(targetId);
            if (target != null && target.isAlive()) {
                discardTemporaryEventTarget(level, data, target);
            } else {
                data.queueEventEntityCleanup(targetId, dimension, "discard", entityExpiry);
            }
        }

        if ("raid".equals(type)) {
            String eventId = tag.getString(ACTIVE);
            VillageSavedData.Village village = data.getVillage(tag.getString("vr_event_village"));
            if (level != null && village != null) {
                AABB area = new AABB(village.center()).inflate(128.0D, 40.0D, 128.0D);
                for (Pillager pillager : level.getEntitiesOfClass(Pillager.class, area,
                        candidate -> eventId.equals(candidate.getPersistentData().getString("vr_raid_event_id")))) {
                    pillager.discard();
                }
            }
            // Pillagers in unloaded chunks are removed when they join again.
            data.queueEventRaidCleanup(eventId, dimension, raidExpiry);
        }

        if ("cat".equals(type) && tag.hasUUID("vr_event_target")) {
            UUID catId = tag.getUUID("vr_event_target");
            Entity target = level == null ? null : level.getEntity(catId);
            if (target instanceof Cat cat) {
                releaseCat(cat);
            } else {
                data.queueEventEntityCleanup(catId, dimension, "release_cat", entityExpiry);
            }
        }
        data.markChanged();
    }

    private static void discardTemporaryEventTarget(ServerLevel level, VillageSavedData data, Entity target) {
        if (target instanceof Villager temporaryResident) {
            VillageSavedData.Village registeredVillage = data.villageForVillager(temporaryResident);
            if (registeredVillage != null) {
                data.unregisterVillager(level.dimension(), temporaryResident.blockPosition(),
                        temporaryResident.getUUID(), registeredVillage.id());
            } else {
                data.unregisterVillager(level.dimension(), temporaryResident.blockPosition(),
                        temporaryResident.getUUID(),
                        temporaryResident.getPersistentData().getString("vr_village_id"));
            }
        }
        target.discard();
    }

    private static void releaseCat(Cat cat) {
        cat.setOwnerUUID(null);
        cat.setTame(false);
        cat.setOrderedToSit(false);
    }

    private static ServerLevel resolveEventLevel(ServerPlayer player, net.minecraft.nbt.CompoundTag tag) {
        String dimension = tag.getString("vr_event_dimension");
        if (dimension.isBlank()) return player.serverLevel(); // Backward compatibility for 1.1 saves.
        net.minecraft.resources.ResourceLocation location = net.minecraft.resources.ResourceLocation.tryParse(dimension);
        if (location == null || player.getServer() == null) return null;
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key =
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, location);
        return player.getServer().getLevel(key);
    }

    private static void releaseCatIfNeeded(ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
        if (!"cat".equals(tag.getString("vr_event_type")) || !tag.hasUUID("vr_event_target")) return;
        Entity entity = level.getEntity(tag.getUUID("vr_event_target"));
        if (entity instanceof Cat cat) releaseCat(cat);
    }

    private static void clearPending(net.minecraft.nbt.CompoundTag tag) {
        for (String key : List.of(PENDING, "vr_event_pending_type", "vr_event_pending_village",
                "vr_event_pending_requester", "vr_event_pending_until")) tag.remove(key);
    }

    private static void clearActive(net.minecraft.nbt.CompoundTag tag) {
        for (String key : List.of(ACTIVE, "vr_event_type", "vr_event_village", "vr_event_dimension",
                "vr_event_requester", "vr_event_target", "vr_event_item", "vr_event_amount",
                "vr_event_expiry", "vr_event_stage", "vr_event_fire_pos", "vr_event_raid_spawned",
                "vr_event_target_name")) tag.remove(key);
    }

    private static String newsFor(String type) {
        return switch (type) {
            case "food" -> "Житель попросил принести еду";
            case "cat" -> "Житель ищет потерявшуюся кошку";
            case "lost_villager" -> "Жители ищут пропавшего соседа";
            case "farm" -> "Фермеру нужны семена";
            case "golem" -> "Жители собирают железо для голема";
            case "caravan" -> "К деревне прибыл караван";
            case "fire" -> "В деревне начался небольшой пожар";
            case "missing_trader" -> "Жители ищут торговца";
            case "raid" -> "Разбойники угрожают деревне";
            default -> "В деревне появился заблудившийся путешественник";
        };
    }
}
