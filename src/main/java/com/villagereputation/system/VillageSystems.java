package com.villagereputation.system;

import com.villagereputation.config.ModConfig;
import com.villagereputation.achievements.VillageAchievements;
import com.villagereputation.entity.GuardEntity;
import com.villagereputation.entity.ModEntities;
import com.villagereputation.reputation.ReputationFeedback;
import com.villagereputation.data.VillageSavedData;
import com.villagereputation.data.RelationshipPolicy;
import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.TravelPacket;
import com.villagereputation.network.VillageSyncPacket;
import com.villagereputation.quests.VillageQuestDifficulty;
import com.villagereputation.quests.LostDogQuestManager;
import com.villagereputation.reputation.ReputationScale;
import com.villagereputation.villagers.VillagerPersonality;
import com.villagereputation.system.VillagerSchedulePolicy;
import com.villagereputation.system.VillageJobPolicy;
import com.villagereputation.system.VillagerJobsManager;
import com.villagereputation.system.VillagerStuckManager;
import com.villagereputation.villagers.VillagerIdentity;
import com.villagereputation.villagers.VillagerLifecycle;
import com.villagereputation.villagers.VillagerDialogue;
import com.villagereputation.villagers.VillagerConversation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

public final class VillageSystems {
    private static final double EXPEL_EXIT_RADIUS = ExpulsionPolicy.EXIT_RADIUS;
    private static final int EXPEL_GRACE_TICKS = ExpulsionPolicy.GRACE_TICKS;
    // Keep guard path requests local: long, repeatedly recalculated cross-chunk paths are fragile and expensive.
    private static final double MAX_GUARD_CHASE_DISTANCE_SQR = 64.0D * 64.0D;
    // A guard may be up to 64 blocks from a player who is up to 48 blocks
    // from the village center. Count the whole 112-block pursuit envelope so
    // ensureGuards does not spawn duplicates while existing guards respond.
    private static final double GUARD_TRACK_RADIUS = 120.0D;
    private static final long GUARD_PATH_REFRESH_TICKS = 20L;
    private static final long ZOMBIE_ALARM_COOLDOWN_TICKS = 20L * 60L * 5L;
    private static final long ZOMBIE_RESPONSE_TICKS = 20L * 60L;
    private static final long VILLAGER_ASSAULT_WINDOW_TICKS = 20L * 15L;
    private static final int VILLAGER_ASSAULTS_TO_CALL_GUARD = 2;
    private static final DustParticleOptions FIND_TARGET_DUST =
            new DustParticleOptions(new Vector3f(0.95F, 0.08F, 0.08F), 1.25F);
    private static final int VILLAGER_HITS_TO_CALL_GUARD = 5;
    private static final long VILLAGER_MURDER_FEAR_TICKS = 20L * 90L;
    private static final double VILLAGER_MURDER_FEAR_RADIUS_SQR = 36.0D * 36.0D;
    private final Map<UUID, ChestSnapshot> openChests = new HashMap<>();
    // A trade adjustment belongs to one exact menu instance. An old close event
    // must never roll back prices already applied to a newly opened merchant menu.
    private final Map<UUID, TradePriceSession> adjustedTrades = new HashMap<>();
    private final Map<String, Long> guardCheckTicks = new HashMap<>();
    private final Map<String, Long> dispositionCooldowns = new HashMap<>();
    private final Map<String, Long> alarmCooldowns = new HashMap<>();
    private final Map<String, Long> residentCheckTicks = new HashMap<>();
    private final Map<String, Long> gatheringDays = new HashMap<>();
    private final Map<String, Long> mayorCheckTicks = new HashMap<>();
    private final Map<UUID, BuildBurst> buildingBursts = new HashMap<>();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            TravelPacket.tickPending(event.getServer());
        }
    }

    /**
     * Safety net for menu-open event ordering: if a merchant menu is active but
     * did not receive its price adjustment during the open callback, apply it
     * on the next player tick. The exact-menu guard makes this idempotent.
     */
    @SubscribeEvent
    public void onPlayerTickTradePrices(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 10 != 0
                || !(player.containerMenu instanceof MerchantMenu menu)) return;

        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.findNearest(
                level.dimension(), player.blockPosition(), data.villageRadius());
        if (village != null) applyTradePrices(player, village, menu);
    }

    @SubscribeEvent
    public void onPlayerTickConversation(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            VillagerConversation.tick(player);
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity joined = event.getEntity();
        VillageSavedData data = VillageSavedData.get(level);
        String dimension = level.dimension().location().toString();
        long now = level.getServer().overworld().getGameTime();

        // A cancelled/expired event may have targeted an entity in an unloaded chunk.
        // Consume its saved marker when that exact UUID is loaded again; never load chunks ourselves.
        String deferredAction = data.takeEventEntityCleanup(joined.getUUID(), dimension, now);
        if (!deferredAction.isEmpty()) {
            if ("release_cat".equals(deferredAction) && joined instanceof net.minecraft.world.entity.animal.Cat cat) {
                cat.setOwnerUUID(null);
                cat.setTame(false);
                cat.setOrderedToSit(false);
            } else if ("discard".equals(deferredAction)) {
                if (joined instanceof Villager temporaryResident) {
                    VillageSavedData.Village registered = data.villageForVillager(temporaryResident);
                    if (registered != null) {
                        data.unregisterVillager(level.dimension(), temporaryResident.blockPosition(),
                                temporaryResident.getUUID(), registered.id());
                    } else {
                        data.unregisterVillager(level.dimension(), temporaryResident.blockPosition(),
                                temporaryResident.getUUID(),
                                temporaryResident.getPersistentData().getString("vr_village_id"));
                    }
                }
                joined.discard();
            }
            data.markChanged();
            return;
        }

        if (LostDogQuestManager.onEntityJoin(level, joined)) return;

        if (joined instanceof net.minecraft.world.entity.monster.Pillager pillager) {
            String raidId = pillager.getPersistentData().getString("vr_raid_event_id");
            if (!raidId.isBlank() && data.hasEventRaidCleanup(raidId, dimension, now)) {
                pillager.discard();
                return;
            }
        }
        if (joined instanceof GuardEntity) return;
        if (joined instanceof Villager villager) {
            // Remove the old prototype behaviour that turned ordinary residents into guards.
            if (villager.getPersistentData().contains("vr_guard_role")) {
                villager.getPersistentData().remove("vr_guard_role");
                villager.getPersistentData().remove("vr_next_attack");
                if (villager.getMainHandItem().is(Items.IRON_SWORD)
                        || villager.getMainHandItem().is(Items.BOW)) {
                    villager.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                }
                if (villager.getOffhandItem().is(Items.ARROW)) {
                    villager.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                }
            }

            // Village discovery is deferred to LivingTickEvent as well: chunk entity
            // loading should not query village POIs or mutate SavedData.
            VillagerPersonality.initialize(villager);
            VillagerIdentity.initialize(villager);
            VillagerLifecycle.initialize(villager, level.getGameTime());
            VillagerConversation.onVillagerJoin(villager, level);
        }
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ChunkPos chunk = event.getChunk().getPos();
        VillageSavedData data = VillageSavedData.get(level);
        long now = level.getServer().overworld().getGameTime();
        List<VillageSavedData.PendingEventBlockCleanup> cleanups =
                data.takeEventBlockCleanupsForChunk(
                        level.dimension().location().toString(), chunk.x, chunk.z, now);
        for (VillageSavedData.PendingEventBlockCleanup cleanup : cleanups) {
            if (!level.hasChunkAt(cleanup.pos())) continue;
            BlockState state = level.getBlockState(cleanup.pos());
            if ("extinguish_campfire".equals(cleanup.action())
                    && state.getBlock() instanceof CampfireBlock
                    && state.hasProperty(CampfireBlock.LIT)
                    && state.getValue(CampfireBlock.LIT)) {
                level.setBlock(cleanup.pos(),
                        state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
            }
        }
        if (!cleanups.isEmpty()) data.markChanged();
    }

    private void ensureGuards(ServerLevel level, VillageSavedData data, VillageSavedData.Village village) {
        if (!data.guardsEnabled()) return;
        String checkKey = level.dimension().location() + ":" + village.id();
        long now = level.getGameTime();
        Long lastCheck = guardCheckTicks.get(checkKey);
        if (lastCheck != null && now - lastCheck < 200L) return;
        guardCheckTicks.put(checkKey, now);

        int population = village.population();
        int desired = VillageGrowthPolicy.desiredGuards(population, ModConfig.GUARD_LIMIT.get());

        AABB villageArea = new AABB(village.center()).inflate(
                GUARD_TRACK_RADIUS, GUARD_TRACK_RADIUS, GUARD_TRACK_RADIUS);
        int existing = level.getEntitiesOfClass(GuardEntity.class, villageArea,
                guard -> guard.isAlive()
                        && village.id().equals(guard.getPersistentData().getString("vr_village_id"))).size();
        for (int index = existing; index < desired; index++) {
            boolean archer = Math.floorMod(village.id().hashCode() + index, 3) == 0;
            BlockPos spawnPos = findGuardSpawnPosition(level, village.center());
            if (spawnPos == null) break;

            GuardEntity guard = ModEntities.VILLAGE_GUARD.get().create(level);
            if (guard == null) break;
            guard.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            guard.setHealth(guard.getMaxHealth());
            guard.getPersistentData().putBoolean("vr_guard_health_scaled", true);
            guard.getPersistentData().putString("vr_guard_role", archer ? "archer" : "swordsman");
            guard.getPersistentData().putString("vr_village_id", village.id());
            guard.setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(archer ? Items.BOW : Items.IRON_SWORD));
            if (archer) {
                guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW, 24));
                village.addStock("minecraft:arrow", 8);
            }
            guard.setCustomName(Component.translatable("entity.village_reputation.guard"));
            guard.setCustomNameVisible(true);
            guard.setPersistenceRequired();
            if (level.addFreshEntity(guard)) {
                // Re-apply equipment after insertion so it is included in entity tracking
                // for players who begin watching the newly spawned guard.
                guard.setItemSlot(EquipmentSlot.MAINHAND,
                        new ItemStack(archer ? Items.BOW : Items.IRON_SWORD));
                if (archer) guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW, 24));
                data.markChanged();
                data.addNews(village, archer ? "В деревне появился лучник" : "В деревне появился стражник");
            } else {
                guard.discard();
            }
        }
    }

    private BlockPos findGuardSpawnPosition(ServerLevel level, BlockPos center) {
        for (int attempt = 0; attempt < 18; attempt++) {
            int x = center.getX() + level.random.nextInt(17) - 8;
            int z = center.getZ() + level.random.nextInt(17) - 8;
            int y = Math.max(level.getMinBuildHeight(),
                    Math.min(level.getMaxBuildHeight() - 1, center.getY()));
            BlockPos column = new BlockPos(x, y, z);
            // Never ask the heightmap to touch a chunk that is not already loaded.
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.hasChunkAt(surface) && surface.getY() > level.getMinBuildHeight()
                    && surface.getY() < level.getMaxBuildHeight() - 1
                    && level.getBlockState(surface).isAir()
                    && level.getFluidState(surface).isEmpty()
                    && level.getBlockState(surface.below()).isSolid()) {
                return surface;
            }
        }
        return null;
    }

    /**
     * Picks a patrol destination on a loaded, dry surface. Village centers are
     * averages of POIs and are not guaranteed to be walkable ground positions.
     */
    private BlockPos findGuardPatrolPosition(ServerLevel level, BlockPos center, int range) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = center.getX() + level.random.nextInt(range * 2 + 1) - range;
            int z = center.getZ() + level.random.nextInt(range * 2 + 1) - range;
            int y = Math.max(level.getMinBuildHeight(),
                    Math.min(level.getMaxBuildHeight() - 1, center.getY()));
            BlockPos column = new BlockPos(x, y, z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.hasChunkAt(surface) && surface.getY() > level.getMinBuildHeight()
                    && surface.getY() < level.getMaxBuildHeight() - 1
                    && level.getBlockState(surface).isAir()
                    && level.getFluidState(surface).isEmpty()
                    && level.getBlockState(surface.below()).isSolid()) {
                return surface;
            }
        }
        return null;
    }

    private void ensureVillageMayor(ServerLevel level, VillageSavedData data,
                                     VillageSavedData.Village village) {
        if (village.hasMayor()) return;
        String key = level.dimension().location() + ":" + village.id();
        long now = level.getGameTime();
        if (now - mayorCheckTicks.getOrDefault(key, now - 1200L) < 1200L) return;
        mayorCheckTicks.put(key, now);

        List<Villager> candidates = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(72.0D, 20.0D, 72.0D),
                resident -> resident.isAlive() && !resident.isBaby()
                        && village.containsResident(resident.getUUID()));
        Villager chosen = candidates.stream()
                .min(Comparator.comparingDouble(resident -> resident.distanceToSqr(
                        village.center().getX() + 0.5D, village.center().getY() + 0.5D,
                        village.center().getZ() + 0.5D)))
                .orElse(null);
        if (chosen != null && village.assignMayor(chosen.getUUID(), chosen.getName().getString())) {
            chosen.getPersistentData().putBoolean("vr_mayor", true);
            data.addNews(village, chosen.getName().getString() + " был(а) выбран(а) мэром деревни");
            data.markChanged();
        }
    }

    private void processResidentRelationshipBehavior(ServerLevel level, VillageSavedData data,
                                                       VillageSavedData.Village village,
                                                       Villager villager) {
        if (villager.isBaby()) return;
        if (VillageJobPolicy.shouldPrioritizeWorkOverConversation(
                village.jobFor(villager.getUUID()), level.getDayTime())) return;
        if (!VillagerSchedulePolicy.allowsFamilyInteraction(level.getDayTime())) return;
        processPartnerBehavior(level, data, village, villager);
        long timeOfDay = Math.floorMod(level.getDayTime(), 24000L);
        // During the evening home period, close family members can find each other
        // from farther away; ordinary acquaintances still use the short social radius.
        double interactionRadius = timeOfDay >= 18000L && timeOfDay < 22000L ? 12.0D : 6.0D;
        List<Villager> neighbors = level.getEntitiesOfClass(Villager.class,
                villager.getBoundingBox().inflate(interactionRadius, 3.0D, interactionRadius),
                other -> other != villager && other.isAlive()
                        && village.containsResident(other.getUUID()));
        if (neighbors.isEmpty()) return;
        neighbors.sort(Comparator.comparingDouble(villager::distanceToSqr));

        for (Villager other : neighbors) {
            int relation = village.getRelationship(villager.getUUID(), other.getUUID());
            if (village.areFamilyMembers(villager.getUUID(), other.getUUID())
                    && !RelationshipPolicy.shouldAvoid(relation)) {
                relation = Math.max(relation, 80);
            }
            // Babies are not random social partners: only a parent or another
            // strongly bonded resident should approach and check on them.
            if (other.isBaby() && !RelationshipPolicy.shouldApproach(relation)) continue;
            double distance = villager.distanceToSqr(other);
            if (distance > 36.0D && relation < 75) continue;
            if (RelationshipPolicy.shouldAvoid(relation)) {
                if (distance <= 36.0D && villager.getNavigation().isDone()) {
                    double dx = villager.getX() - other.getX();
                    double dz = villager.getZ() - other.getZ();
                    double length = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
                    villager.getNavigation().moveTo(villager.getX() + dx / length * 6.0D,
                            villager.getY(), villager.getZ() + dz / length * 6.0D, 0.95D);
                }
                String key = "vr_dislike_talk_" + other.getUUID();
                long now = level.getGameTime();
                if (now >= villager.getPersistentData().getLong(key)) {
                    villager.getPersistentData().putLong(key, now + 1200L);
                    if (level.random.nextBoolean()) {
                        for (ServerPlayer player : level.players()) {
                            if (player.distanceToSqr(villager) <= 144.0D) {
                                player.sendSystemMessage(Component.literal("§7" + VillagerIdentity.name(villager)
                                        + ": Не хочу сейчас разговаривать с " + VillagerIdentity.name(other) + "."));
                            }
                        }
                    }
                }
                return;
            }

            if (RelationshipPolicy.shouldApproach(relation)) {
                villager.getLookControl().setLookAt(other, 8.0F, 20.0F);
                if (distance > 4.0D && villager.getNavigation().isDone()) {
                    villager.getNavigation().moveTo(other, 0.72D);
                }
                if (other.isBaby()) {
                    String careKey = "vr_family_care_" + other.getUUID();
                    long now = level.getGameTime();
                    if (now >= villager.getPersistentData().getLong(careKey)) {
                        villager.getPersistentData().putLong(careKey, now + 1200L);
                        villager.playSound(SoundEvents.VILLAGER_AMBIENT, 0.28F, 1.08F);
                        level.sendParticles(ParticleTypes.HEART,
                                villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                                2, 0.25D, 0.3D, 0.25D, 0.01D);
                    }
                } else if (level.random.nextInt(5) == 0) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                            2, 0.2D, 0.25D, 0.2D, 0.01D);
                }
                return;
            }
        }
    }

    private void processPartnerBehavior(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village, Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (!tag.hasUUID("vr_partner")) return;
        UUID partnerId = tag.getUUID("vr_partner");
        // Resident records survive chunk unloads. Only a missing resident record,
        // not an unloaded entity, is evidence that the partner has left or died.
        if (!village.containsResident(partnerId)) {
            tag.remove("vr_partner");
            tag.putBoolean("vr_widowed", true);
            tag.putLong("vr_widowed_since", level.getGameTime());
            data.addNews(village, VillagerIdentity.name(villager) + " остался(ась) вдовцом/вдовой");
            data.markChanged();
            return;
        }
        Entity entity = level.getEntity(partnerId);
        if (!(entity instanceof Villager partner) || !partner.isAlive() || partner.isBaby()) return;
        double distance = villager.distanceToSqr(partner);
        if (distance > 144.0D) return;
        villager.getLookControl().setLookAt(partner, 8.0F, 20.0F);
        partner.getLookControl().setLookAt(villager, 8.0F, 20.0F);
        if (distance > 4.0D && villager.getNavigation().isDone()) {
            villager.getNavigation().moveTo(partner, 0.68D);
        }
        long now = level.getGameTime();
        long nextSocial = Math.max(tag.getLong("vr_partner_social_next"),
                partner.getPersistentData().getLong("vr_partner_social_next"));
        if (now < nextSocial) return;
        tag.putLong("vr_partner_social_next", now + 2400L);
        partner.getPersistentData().putLong("vr_partner_social_next", now + 2400L);
        data.recordRelationship(village, villager.getUUID(), partner.getUUID(), 1);
        if (distance <= 25.0D) {
            double x = (villager.getX() + partner.getX()) * 0.5D;
            double y = Math.max(villager.getY(), partner.getY()) + 1.0D;
            double z = (villager.getZ() + partner.getZ()) * 0.5D;
            level.sendParticles(ParticleTypes.HEART, x, y, z, 2, 0.25D, 0.25D, 0.25D, 0.01D);
            villager.playSound(SoundEvents.VILLAGER_AMBIENT, 0.22F, 1.12F);
        }
    }

    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || entity.tickCount % 10 != 0) return;
        if (!(entity instanceof Zombie) && !(entity instanceof net.minecraft.world.entity.animal.IronGolem)
                && !(entity instanceof GuardEntity) && !(entity instanceof Villager)
                && !(entity instanceof WanderingTrader)) return;

        VillageSavedData data = VillageSavedData.get(level);
        if (entity instanceof WanderingTrader trader) {
            VillageTradeManager.tickCaravan(level, trader);
            return;
        }
        if (entity instanceof Zombie zombie) {
            alertVillageOfZombie(level, data, zombie);
            return;
        }
        if (entity instanceof net.minecraft.world.entity.animal.IronGolem golem) {
            processGolemHostility(level, golem);
            return;
        }
        if (entity instanceof GuardEntity guard) {
            if (!guard.getPersistentData().getBoolean("vr_guard_health_scaled")) {
                guard.setHealth(guard.getMaxHealth());
                guard.getPersistentData().putBoolean("vr_guard_health_scaled", true);
            }
            String assignedVillageId = guard.getPersistentData().getString("vr_village_id");
            VillageSavedData.Village guardVillage = data.getVillage(assignedVillageId);
            if (guardVillage == null
                    || !guardVillage.dimension().equals(level.dimension().location().toString())) {
                guardVillage = data.findNearest(level.dimension(), guard.blockPosition(), data.villageRadius());
            }
            if (data.guardsEnabled() && guardVillage != null) {
                // Keep using the village that issued a pursuit order even after the
                // guard crosses the edge of its normal influence radius.
                guardCombat(level, data, guardVillage, guard);
            }
            return;
        }
        if (!(entity instanceof Villager villager)) return;

        CompoundTag residentTag = villager.getPersistentData();
        VillageSavedData.Village village = data.villageForVillager(villager);
        if (village == null && level.getGameTime() >= residentTag.getLong("vr_village_registration_retry")) {
            VillagerLifecycle.initialize(villager, level.getGameTime());
            VillagerPersonality.initialize(villager);
            village = data.registerVillager(level, villager);
            if (village != null) {
                residentTag.putBoolean("vr_village_registered", true);
                residentTag.remove("vr_village_registration_retry");
            } else {
                residentTag.putBoolean("vr_village_registered", false);
                residentTag.putLong("vr_village_registration_retry", level.getGameTime() + 200L);
            }
        }
        if (village == null) return;
        if (VillagerConversation.isLocked(villager)) {
            String workerRole = village.jobFor(villager.getUUID());
            if (VillageJobPolicy.shouldPrioritizeWorkOverConversation(workerRole, level.getDayTime())) {
                // End the dialog here, before this entity tick can return early.
                VillagerConversation.interruptForWork(villager);
            } else {
                ServerPlayer conversationPlayer = VillagerConversation.talkingPlayer(villager);
                if (conversationPlayer != null) {
                    VillagerConversation.hold(villager, conversationPlayer);
                    return;
                }
                // Recover orphaned locks if the owner changed dimension, died, or lost its
                // matching player-side conversation state without a normal logout callback.
                VillagerConversation.onVillagerJoin(villager, level);
                if (VillagerConversation.isLocked(villager)) return;
            }
        }
        if (VillagerStuckManager.tick(level, data, village, villager)) return;
        if (villager.tickCount % 40 == 0) data.refreshResident(village, villager);
        processMourning(level, village, villager);
        if (processMurderFear(level, village, villager)) return;
        if (villager.tickCount % 200 == 0) {
            VillagerJobsManager.updateAssignments(level, data, village);
            VillagerScheduleManager.update(level, village, villager);
            ensureVillageMayor(level, data, village);
            processResidentRelationshipBehavior(level, data, village, villager);
        }
        if (guideVillagerToShelter(level, villager)) return;
        String customWorkerRole = village.jobFor(villager.getUUID());
        int jobTickInterval = VillageJobPolicy.shouldRunFrequentWorkerTick(customWorkerRole) ? 10 : 20;
        if (villager.tickCount % jobTickInterval == 0) {
            VillagerJobsManager.tick(level, data, village, villager);
        }

        if (villager.tickCount % 200 == 0) {
            int age = VillagerLifecycle.updateAge(villager, level);
            data.updateResidentAge(village, villager.getUUID(), age);
            if (age >= VillagerLifecycle.lifeExpectancy(villager)) {
                data.addNews(village, "Пожилой житель " + villager.getName().getString() + " умер от старости");
                villager.hurt(level.damageSources().genericKill(), 1000.0F);
                return;
            }
            if (age >= VillagerLifecycle.ELDER_AGE
                    && !villager.getPersistentData().getBoolean("vr_elder_announced")) {
                villager.getPersistentData().putBoolean("vr_elder_announced", true);
                data.addNews(village, villager.getName().getString() + " теперь считается пожилым жителем");
            }
            maybeSpawnExtraResident(level, data, village);
            if (data.guardsEnabled()) ensureGuards(level, data, village);
        }
        processGifts(level, data, villager, village);
        if (villager.tickCount % 20 == 0) processVillagerDisposition(level, data, villager, village);
        spreadRumor(level, villager);
        if (villager.tickCount % 1200 == 0
                && VillagerSchedulePolicy.allowsSocializing(level.getDayTime())) {
            socialize(level, village, villager);
        }
    }

    private void processGolemHostility(ServerLevel level, net.minecraft.world.entity.animal.IronGolem golem) {
        VillageSavedData data = VillageSavedData.get(level);
        if (golem.tickCount % 20 != 0) return;

        VillageSavedData.Village village = data.findNearest(
                level.dimension(), golem.blockPosition(), data.villageRadius());
        if (village == null) return;

        if (golem.getTarget() instanceof ServerPlayer currentTarget) {
            if (!currentTarget.isAlive()
                    || currentTarget.distanceToSqr(golem) > 24.0D * 24.0D
                    || village.getReputation(currentTarget.getUUID()) != 0) {
                golem.setTarget(null);
            }
        } else if (golem.getTarget() != null) {
            return;
        }

        if (golem.getTarget() != null) return;
        List<ServerPlayer> enemies = level.getEntitiesOfClass(ServerPlayer.class,
                golem.getBoundingBox().inflate(12.0D),
                player -> player.isAlive() && village.getReputation(player.getUUID()) == 0);
        if (enemies.isEmpty()) return;

        ServerPlayer nearest = enemies.stream()
                .min(Comparator.comparingDouble(golem::distanceToSqr))
                .orElse(null);
        if (nearest != null) {
            golem.setTarget(nearest);
            data.addNews(village, "Железный голем заметил врага деревни");
        }
    }

    private void guardCombat(ServerLevel level, VillageSavedData data,
                             VillageSavedData.Village village, GuardEntity guard) {
        String role = guard.getPersistentData().getString("vr_guard_role");
        if (role.isEmpty()) return;

        long now = level.getGameTime();
        long nextAttack = guard.getPersistentData().getLong("vr_next_attack");
        CompoundTag guardData = guard.getPersistentData();

        // Exactly one guard receives this order for a village alarm. It rings once,
        // then follows the zombie that triggered the alarm instead of rallying at the bell.
        if (guardData.hasUUID("vr_alarm_target")) {
            long alarmUntil = guardData.getLong("vr_alarm_until");
            if (now > alarmUntil) {
                clearZombieAlarm(guard);
            } else {
                if (guardData.getBoolean("vr_alarm_ring_pending")) {
                    guardData.putBoolean("vr_alarm_ring_pending", false);
                    BlockPos alarmBell = BlockPos.of(guardData.getLong("vr_alarm_bell_pos"));
                    if (level.hasChunkAt(alarmBell)) {
                        BlockState bellState = level.getBlockState(alarmBell);
                        if (bellState.getBlock() instanceof BellBlock bellBlock) {
                            bellBlock.attemptToRing(level, alarmBell, Direction.UP);
                            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, alarmBell.getX() + 0.5D,
                                    alarmBell.getY() + 1.2D, alarmBell.getZ() + 0.5D,
                                    10, 0.8D, 0.5D, 0.8D, 0.02D);
                        }
                    }
                }

                UUID alarmTargetId = guardData.getUUID("vr_alarm_target");
                Zombie alarmTarget = level.getEntitiesOfClass(Zombie.class,
                                guard.getBoundingBox().inflate(64.0D, 32.0D, 64.0D),
                                candidate -> candidate.isAlive() && candidate.getUUID().equals(alarmTargetId))
                        .stream().findFirst().orElse(null);
                if (alarmTarget == null
                        || guard.distanceToSqr(alarmTarget) > MAX_GUARD_CHASE_DISTANCE_SQR
                        || Math.abs(guard.getY() - alarmTarget.getY()) > 5.0D
                        || !guard.hasLineOfSight(alarmTarget)) {
                    clearZombieAlarm(guard);
                } else {
                    double distance = guard.distanceToSqr(alarmTarget);
                    if (role.equals("archer") && distance > 25.0D
                            && guard.hasLineOfSight(alarmTarget)) {
                        ItemStack arrows = guard.getOffhandItem();
                        if (arrows.is(Items.ARROW) && !arrows.isEmpty() && now >= nextAttack) {
                            fireGuardArrow(level, guard, alarmTarget, arrows);
                            guardData.putLong("vr_next_attack", now + 28L);
                        } else {
                            moveGuardTo(guard, alarmTarget, 1.25D);
                        }
                    } else {
                        moveGuardTo(guard, alarmTarget, role.equals("archer") ? 1.0D : 1.35D);
                        if (distance <= 4.0D && now >= nextAttack) {
                            attackWithGuardWeapon(guard, alarmTarget);
                            guardData.putLong("vr_next_attack", now + 16L);
                        }
                    }
                    return;
                }
            }
        }

        if (guard.getPersistentData().hasUUID("vr_retaliation_target")) {
            UUID attackerId = guard.getPersistentData().getUUID("vr_retaliation_target");
            long retaliationUntil = guard.getPersistentData().getLong("vr_retaliation_until");
            ServerPlayer attacker = level.getServer().getPlayerList().getPlayer(attackerId);
            if (now > retaliationUntil || attacker == null || attacker.serverLevel() != level || !attacker.isAlive()) {
                guard.getPersistentData().remove("vr_retaliation_target");
                guard.getPersistentData().remove("vr_retaliation_until");
                guard.getPersistentData().remove("vr_retaliation_village");
                guard.getNavigation().stop();
            } else if (guard.distanceToSqr(attacker) > MAX_GUARD_CHASE_DISTANCE_SQR) {
                guard.getPersistentData().remove("vr_retaliation_target");
                guard.getPersistentData().remove("vr_retaliation_until");
                guard.getPersistentData().remove("vr_retaliation_village");
                guard.getNavigation().stop();
            } else {
                moveGuardTo(guard, attacker, 1.3D);
                if (guard.distanceToSqr(attacker) <= 4.0D && now >= nextAttack) {
                    attackWithGuardWeapon(guard, attacker);
                    guard.getPersistentData().putLong("vr_next_attack", now + 18L);
                }
                return;
            }
        }

        // A theft assigns one guard a timed pursuit order. It does not depend on
        // villager witnesses and remains active while the thief is still online.
        if (guard.getPersistentData().hasUUID("vr_pursuit_target")) {
            UUID wantedId = guard.getPersistentData().getUUID("vr_pursuit_target");
            long pursuitUntil = guard.getPersistentData().getLong("vr_pursuit_until");
            String pursuitVillage = guard.getPersistentData().getString("vr_pursuit_village");
            ServerPlayer wanted = level.getServer().getPlayerList().getPlayer(wantedId);
            if (now > pursuitUntil || !village.id().equals(pursuitVillage)
                    || wanted == null || wanted.serverLevel() != level || !wanted.isAlive()
                    || guard.distanceToSqr(wanted) > MAX_GUARD_CHASE_DISTANCE_SQR) {
                guard.getPersistentData().remove("vr_pursuit_target");
                guard.getPersistentData().remove("vr_pursuit_until");
                guard.getPersistentData().remove("vr_pursuit_village");
                guard.getNavigation().stop();
            } else {
                double distance = guard.distanceToSqr(wanted);
                if (role.equals("archer") && distance > 25.0D && guard.hasLineOfSight(wanted)) {
                    ItemStack arrows = guard.getOffhandItem();
                    if (arrows.is(Items.ARROW) && !arrows.isEmpty() && now >= nextAttack) {
                        fireGuardArrow(level, guard, wanted, arrows);
                        guard.getPersistentData().putLong("vr_next_attack", now + 28L);
                    } else {
                        moveGuardTo(guard, wanted, 1.25D);
                    }
                } else {
                    moveGuardTo(guard, wanted, 1.3D);
                    if (distance <= 4.0D && now >= nextAttack) {
                        attackWithGuardWeapon(guard, wanted);
                        guard.getPersistentData().putLong("vr_next_attack", now + 18L);
                    }
                }
                return;
            }
        }

        // Zero reputation is the true enemy state. Pursuit is kept local to prevent
        // pathfinding from repeatedly searching across distant or unloaded chunks.
        if (guard.getPersistentData().hasUUID("vr_zero_target")) {
            UUID wantedId = guard.getPersistentData().getUUID("vr_zero_target");
            ServerPlayer wanted = level.getServer().getPlayerList().getPlayer(wantedId);
            String wantedVillage = guard.getPersistentData().getString("vr_zero_target_village");
            if (wanted == null) {
                guard.getNavigation().stop();
                return; // Keep the order through logout; resume when the player returns.
            }
            if (wanted.serverLevel() != level || !village.id().equals(wantedVillage)
                    || village.getReputation(wantedId) != 0
                    || guard.distanceToSqr(wanted) > MAX_GUARD_CHASE_DISTANCE_SQR) {
                guard.getPersistentData().remove("vr_zero_target");
                guard.getPersistentData().remove("vr_zero_target_village");
                guard.getNavigation().stop();
            } else {
                moveGuardTo(guard, wanted, 1.42D);
                if (guard.distanceToSqr(wanted) <= 4.0D && now >= nextAttack) {
                    attackWithGuardWeapon(guard, wanted);
                    guard.getPersistentData().putLong("vr_next_attack", now + 16L);
                }
                return;
            }
        }

        ServerPlayer zeroReputationPlayer = level.players().stream()
                .filter(player -> player.isAlive() && village.getReputation(player.getUUID()) == 0
                        && isWithinVillageCenter(player, village, 48.0D)
                        && guard.distanceToSqr(player) <= MAX_GUARD_CHASE_DISTANCE_SQR)
                .min(Comparator.comparingDouble(guard::distanceToSqr)).orElse(null);
        if (zeroReputationPlayer != null) {
            guard.getPersistentData().putUUID("vr_zero_target", zeroReputationPlayer.getUUID());
            guard.getPersistentData().putString("vr_zero_target_village", village.id());
            moveGuardTo(guard, zeroReputationPlayer, 1.42D);
            warnPlayerToLeave(level, village, zeroReputationPlayer, now);
            return;
        }

        // Reputation from 1 to 4 means "leave now", not "attack on sight".
        // Guards escort the player out and only attack after the grace period expires.
        if (guard.getPersistentData().hasUUID("vr_expel_target")) {
            UUID unwantedId = guard.getPersistentData().getUUID("vr_expel_target");
            ServerPlayer unwanted = level.getServer().getPlayerList().getPlayer(unwantedId);
            String unwantedVillage = guard.getPersistentData().getString("vr_expel_village");
            if (unwanted == null) {
                guard.getNavigation().stop();
                return;
            }
            if (unwanted.serverLevel() != level || !village.id().equals(unwantedVillage)
                    || !ExpulsionPolicy.shouldWarn(village.getReputation(unwantedId))
                    || distanceFromVillageCenter(unwanted, village) > EXPEL_EXIT_RADIUS) {
                guard.getPersistentData().remove("vr_expel_target");
                guard.getPersistentData().remove("vr_expel_village");
                guard.getNavigation().stop();
            } else {
                beginExpulsion(unwanted, village);
                warnPlayerToLeave(level, village, unwanted, now);
                if (guard.distanceToSqr(unwanted) > MAX_GUARD_CHASE_DISTANCE_SQR) {
                    guard.getNavigation().stop();
                    return;
                }
                long elapsed = Math.max(0L, now - expulsionStartedAt(unwanted, village));
                moveGuardTo(guard, unwanted, elapsed < EXPEL_GRACE_TICKS ? 1.0D : 1.25D);
                String strikeKey = "vr_expel_next_strike_" + village.id();
                long nextSharedStrike = unwanted.getPersistentData().getLong(strikeKey);
                if (ExpulsionPolicy.shouldAttack(village.getReputation(unwantedId),
                        distanceFromVillageCenter(unwanted, village), elapsed)
                        && guard.distanceToSqr(unwanted) <= 4.0D && now >= nextAttack
                        && now >= nextSharedStrike) {
                    attackWithGuardWeapon(guard, unwanted);
                    unwanted.getPersistentData().putLong(strikeKey, now + 30L);
                    guard.getPersistentData().putLong("vr_next_attack", now + 30L);
                    unwanted.displayClientMessage(Component.literal("§cСтражи напали! Отойди минимум на 100 блоков от центра деревни."), true);
                }
                return;
            }
        }

        ServerPlayer unwantedPlayer = level.players().stream()
                .filter(player -> player.isAlive() && ExpulsionPolicy.shouldWarn(village.getReputation(player.getUUID()))
                        && isWithinVillageCenter(player, village, 48.0D)
                        && guard.distanceToSqr(player) <= MAX_GUARD_CHASE_DISTANCE_SQR)
                .min(Comparator.comparingDouble(guard::distanceToSqr)).orElse(null);
        if (unwantedPlayer != null) {
            beginExpulsion(unwantedPlayer, village);
            guard.getPersistentData().putUUID("vr_expel_target", unwantedPlayer.getUUID());
            guard.getPersistentData().putString("vr_expel_village", village.id());
            warnPlayerToLeave(level, village, unwantedPlayer, now);
            moveGuardTo(guard, unwantedPlayer, 1.0D);
            return;
        }

        // Guards only engage threats they can actually see at roughly the same
        // surface level. This prevents pathfinding toward mobs sealed underground.
        List<Monster> targets = level.getEntitiesOfClass(Monster.class,
                guard.getBoundingBox().inflate(18.0D),
                target -> target.isAlive() && !target.isRemoved()
                        && Math.abs(guard.getY() - target.getY()) <= 5.0D
                        && guard.hasLineOfSight(target));
        if (targets.isEmpty()) {
            long timeOfDay = Math.floorMod(level.getDayTime(), 24000L);
            boolean night = timeOfDay >= 13000L && timeOfDay < 23000L;
            if (guard.tickCount % 200 == 0 && guard.getNavigation().isDone()
                    && level.random.nextInt(night ? 2 : 4) == 0) {
                int patrolRange = night ? 20 : 12;
                BlockPos patrol = findGuardPatrolPosition(level, village.center(), patrolRange);
                if (patrol != null) {
                    guard.getNavigation().moveTo(patrol.getX() + 0.5D, patrol.getY(),
                            patrol.getZ() + 0.5D, night ? 0.95D : 0.8D);
                }
            }
            return;
        }

        Monster target = targets.stream().min(Comparator.comparingDouble(guard::distanceToSqr)).orElse(null);
        if (target == null) return;

        double distance = guard.distanceToSqr(target);
        if (role.equals("archer") && distance > 25.0D && guard.hasLineOfSight(target)) {
            ItemStack arrows = guard.getOffhandItem();
            if ((!arrows.is(Items.ARROW) || arrows.isEmpty())
                    && VillageStockManager.consume(level, data, village, "minecraft:arrow", 8)) {
                data.markChanged();
                guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW, 8));
                arrows = guard.getOffhandItem();
            }
            if (arrows.is(Items.ARROW) && !arrows.isEmpty() && now >= nextAttack) {
                fireGuardArrow(level, guard, target, arrows);
                guard.getPersistentData().putLong("vr_next_attack", now + 28L);
            } else {
                moveGuardTo(guard, target, 1.0D);
            }
        } else {
            moveGuardTo(guard, target, role.equals("archer") ? 1.0D : 1.25D);
            if (distance <= 4.0D && now >= nextAttack) {
                attackWithGuardWeapon(guard, target);
                guard.getPersistentData().putLong("vr_next_attack", now + 18L);
            }
        }
    }

    private boolean isWithinVillageCenter(ServerPlayer player, VillageSavedData.Village village, double radius) {
        double dx = player.getX() - (village.center().getX() + 0.5D);
        double dy = player.getY() - (village.center().getY() + 0.5D);
        double dz = player.getZ() - (village.center().getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    private void beginExpulsion(ServerPlayer player, VillageSavedData.Village village) {
        CompoundTag tag = player.getPersistentData();
        if (!village.id().equals(tag.getString("vr_expel_state_village"))) {
            tag.putString("vr_expel_state_village", village.id());
            tag.putLong("vr_expel_state_started", player.serverLevel().getGameTime());
        }
    }

    private long expulsionStartedAt(ServerPlayer player, VillageSavedData.Village village) {
        CompoundTag tag = player.getPersistentData();
        if (!village.id().equals(tag.getString("vr_expel_state_village"))) {
            return player.serverLevel().getGameTime();
        }
        return tag.getLong("vr_expel_state_started");
    }

    private double distanceFromVillageCenter(ServerPlayer player, VillageSavedData.Village village) {
        double dx = player.getX() - (village.center().getX() + 0.5D);
        double dz = player.getZ() - (village.center().getZ() + 0.5D);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void updateExpulsionProgress(ServerLevel level, VillageSavedData data, ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        String villageId = tag.getString("vr_expel_state_village");
        if (villageId.isEmpty()) return;

        VillageSavedData.Village village = data.getVillage(villageId);
        if (village == null || !village.dimension().equals(level.dimension().location().toString())
                || !ExpulsionPolicy.shouldWarn(village.getReputation(player.getUUID()))) {
            clearExpulsionState(player);
            return;
        }

        double distance = distanceFromVillageCenter(player, village);
        int remaining = Math.max(0, (int) Math.ceil(EXPEL_EXIT_RADIUS - distance));
        if (remaining <= 0) {
            clearExpulsionState(player);
            player.displayClientMessage(Component.literal("§a✓ Ты ушёл дальше 100 блоков. Стража отстала."), true);
            return;
        }

        if (player.tickCount % 20 == 0) {
            long elapsed = Math.max(0L, level.getGameTime() - expulsionStartedAt(player, village));
            long secondsLeft = Math.max(0L, (EXPEL_GRACE_TICKS - elapsed + 19L) / 20L);
            String message = secondsLeft > 0
                    ? "§eУходи от деревни: §f" + remaining + " §eблоков · до нападения §f" + secondsLeft + " §есек."
                    : "§cСтражи нападают! Уйди еще на §f" + remaining + " §cблоков.";
            player.displayClientMessage(Component.literal(message), true);
        }
    }

    private void clearExpulsionState(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        String villageId = tag.getString("vr_expel_state_village");
        if (!villageId.isEmpty()) tag.remove("vr_expel_next_strike_" + villageId);
        if (!villageId.isEmpty()) tag.remove("vr_guard_warning_" + villageId);
        tag.remove("vr_expel_state_village");
        tag.remove("vr_expel_state_started");
        tag.remove("vr_expel_state_hits");
    }

    private void warnPlayerToLeave(ServerLevel level, VillageSavedData.Village village,
                                    ServerPlayer player, long now) {
        String key = "vr_guard_warning_" + village.id();
        if (now < player.getPersistentData().getLong(key)) return;
        player.getPersistentData().putLong(key, now + 200L);
        player.displayClientMessage(Component.literal("§cСтраж: Твоя репутация ниже 20. Уходи на 100 блоков от центра деревни — у тебя есть 25 секунд."), true);
        level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO,
                net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, 0.8F);
    }

    private void attackWithGuardWeapon(GuardEntity guard, LivingEntity target) {
        guard.swing(InteractionHand.MAIN_HAND);
        guard.doHurtTarget(target);
        guard.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.85F,
                0.88F + guard.level().random.nextFloat() * 0.18F);
    }

    private void fireGuardArrow(ServerLevel level, GuardEntity guard, LivingEntity target, ItemStack arrows) {
        Vec3 origin = guard.position().add(0.0D, guard.getEyeHeight() - 0.1D, 0.0D);
        Vec3 destination = target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D);
        Vec3 direction = destination.subtract(origin);
        Arrow arrow = new Arrow(level, guard);
        arrow.setBaseDamage(5.0D);
        arrow.setPos(origin.x, origin.y, origin.z);
        arrow.shoot(direction.x, direction.y, direction.z, 2.0F, 2.0F);
        level.addFreshEntity(arrow);
        arrows.shrink(1);
        guard.swing(InteractionHand.MAIN_HAND);
        guard.playSound(SoundEvents.ARROW_SHOOT, 0.9F, 0.9F + level.random.nextFloat() * 0.15F);
    }

    private void processGifts(ServerLevel level, VillageSavedData data, Villager villager, VillageSavedData.Village village) {
        long now = level.getGameTime();
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, villager.getBoundingBox().inflate(1.7D),
                item -> item.getPersistentData().hasUUID("vr_gift_owner")
                        && !item.getPersistentData().getBoolean("vr_gift_processed")
                        && now >= item.getPersistentData().getLong("vr_gift_next_tick"));
        for (ItemEntity entity : items) {
            ItemStack stack = entity.getItem();
            if (stack.isEmpty()) {
                entity.discard();
                continue;
            }
            UUID owner = entity.getPersistentData().getUUID("vr_gift_owner");
            int reward = giftValue(villager, stack.getItem());
            if (reward <= 0) continue;

            long day = level.getDayTime() / 24000L;
            if (!data.acceptGift(village, villager.getUUID(), day)) {
                // Leave excess gifts in the world so the player can pick them back up.
                entity.getPersistentData().putBoolean("vr_gift_processed", true);
                continue;
            }

            Item giftedItem = stack.getItem();
            String itemId = BuiltInRegistries.ITEM.getKey(giftedItem).toString();
            stack.shrink(1);
            village.addStock(itemId, 1);

            ServerPlayer giftOwner = level.getServer().getPlayerList().getPlayer(owner);
            ReputationFeedback.change(level, data, village, owner, giftOwner, reward,
                    now, ModConfig.FORGIVENESS_INTERVAL_TICKS, "Подарок жителю");
            village.adjustEconomy(1, 1, 0, 2);

            int friendliness = VillagerPersonality.friendliness(villager);
            VillagerPersonality.remember(villager, owner, Math.max(2, reward * 2 + friendliness / 20));
            if (giftOwner != null) villager.getLookControl().setLookAt(giftOwner, 10.0F, 20.0F);

            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                    villager.getZ(), 7 + friendliness / 25, 0.35D, 0.45D, 0.35D, 0.02D);
            level.sendParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 1.1D,
                    villager.getZ(), 2, 0.25D, 0.3D, 0.25D, 0.01D);
            villager.playSound(net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE,
                    0.55F, 0.95F + friendliness / 500.0F);
            data.addNews(village, "Житель получил подарок");
            if (giftOwner != null) {
                sendVillagerDialogue(level, villager, giftOwner, village.getReputation(owner),
                        "gift", 20L * 12L);
            }

            if (stack.isEmpty()) {
                entity.discard();
            } else {
                // One item per toss is consumed at a time; the short cooldown prevents
                // multiple villagers from processing the same stack in one tick.
                entity.getPersistentData().putBoolean("vr_gift_processed", false);
                entity.getPersistentData().putLong("vr_gift_next_tick", now + 20L);
            }
        }
    }

    private void processVillagerDisposition(ServerLevel level, VillageSavedData data,
                                             Villager villager, VillageSavedData.Village village) {
        List<ServerPlayer> nearby = level.getEntitiesOfClass(ServerPlayer.class,
                villager.getBoundingBox().inflate(8.0D),
                player -> player.isAlive() && !player.isSpectator());
        if (nearby.isEmpty()) return;

        ServerPlayer player = nearby.stream()
                .min(Comparator.comparingDouble(villager::distanceToSqr))
                .orElse(null);
        if (player == null) return;

        long now = level.getGameTime();
        String playerKey = player.getUUID().toString();
        String fleeKey = "vr_villager_flee_until_" + playerKey;
        if (now < villager.getPersistentData().getLong(fleeKey)) {
            fleeFromPlayer(villager, player);
            return;
        }
        if (villager.getPersistentData().getLong(fleeKey) > 0L) {
            villager.getPersistentData().remove(fleeKey);
            villager.setSprinting(false);
        }

        int reputation = village.getReputation(player.getUUID());
        double distance = villager.distanceToSqr(player);

        maybeThrowDisrespectGift(level, villager, player, village, reputation, now);

        if (reputation > 70) {
            villager.getLookControl().setLookAt(player, 8.0F, 20.0F);
        } else if (reputation < 30) {
            villager.getLookControl().setLookAt(player, 8.0F, 20.0F);
            if (reputation < 20 && distance <= 49.0D) {
                String warningKey = "vr_reputation_warning_" + playerKey;
                String nextFleeKey = "vr_reputation_flee_" + playerKey;
                if (now >= villager.getPersistentData().getLong(nextFleeKey)) {
                    villager.getPersistentData().putLong(nextFleeKey, now + 100L);
                    villager.getPersistentData().putLong(fleeKey, now + 80L);
                    fleeFromPlayer(villager, player);
                    if (now >= villager.getPersistentData().getLong(warningKey)) {
                        villager.getPersistentData().putLong(warningKey, now + 400L);
                        sendVillagerDialogue(level, villager, player, reputation, "ambient", 20L * 20L);
                    }
                    return;
                }
            }

            // Very hostile, brave adults may occasionally strike back.
            int bravery = VillagerPersonality.bravery(villager);
            if (reputation < 20 && bravery >= 68 && !villager.isBaby() && distance <= 10.0D) {
                String attackKey = "vr_villager_next_attack_" + playerKey;
                if (now >= villager.getPersistentData().getLong(attackKey)) {
                    villager.getPersistentData().putLong(attackKey, now + 1200L);
                    villager.getPersistentData().putLong(fleeKey, now + 120L);
                    villager.swing(InteractionHand.MAIN_HAND);
                    boolean landedHit = player.hurt(level.damageSources().mobAttack(villager), 2.0F);
                    villager.playSound(SoundEvents.VILLAGER_NO, 0.65F, 0.75F);
                    if (landedHit) registerVillagerStrike(level, data, village, player);
                    fleeFromPlayer(villager, player);
                    return;
                }
            }
        }

        if (reputation >= 91) maybeOfferHeroGift(level, villager, player, village, reputation, now);
        maybeSpeakAmbient(level, villager, player, reputation, now);

        String effectKey = village.id() + ":" + villager.getUUID() + ":" + player.getUUID();
        if (now < dispositionCooldowns.getOrDefault(effectKey, 0L)) return;
        dispositionCooldowns.put(effectKey, now + 1200L);

        if (reputation > 70) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                    villager.getZ(), 3, 0.25D, 0.3D, 0.25D, 0.01D);
            if (reputation > 90) {
                level.sendParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 1.1D,
                        villager.getZ(), 2, 0.25D, 0.3D, 0.25D, 0.01D);
            }
            villager.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.25F, 1.05F);
        } else if (reputation < 30) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                    villager.getZ(), 2, 0.25D, 0.3D, 0.25D, 0.01D);
            villager.playSound(SoundEvents.VILLAGER_NO, 0.25F, 0.9F);
        } else {
            villager.getLookControl().setLookAt(player, 8.0F, 20.0F);
        }
    }

    private boolean hasIronArmor(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
                && player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS)
                && player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS);
    }

    private void maybeOfferHeroGift(ServerLevel level, Villager villager, ServerPlayer player,
                                    VillageSavedData.Village village, int reputation, long now) {
        String cooldownKey = "vr_hero_resident_gift_next_" + village.id();
        CompoundTag playerTag = player.getPersistentData();
        if (now < playerTag.getLong(cooldownKey) || level.random.nextInt(80) != 0) return;

        Item gift = heroResidentGift(villager, level.random);
        ItemStack stack = new ItemStack(gift, gift == Items.BREAD || gift == Items.ARROW ? 3 : 1);
        ItemEntity giftEntity = new ItemEntity(level, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), stack);
        Vec3 direction = new Vec3(player.getX() - villager.getX(), 0.22D,
                player.getZ() - villager.getZ()).normalize().scale(0.25D);
        giftEntity.setDeltaMovement(direction);
        giftEntity.setDefaultPickUpDelay();
        level.addFreshEntity(giftEntity);

        playerTag.putLong(cooldownKey, now + 20L * 60L * (5L + level.random.nextInt(6)));
        villager.swing(InteractionHand.MAIN_HAND);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        villager.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.65F, 1.08F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 5, 0.3D, 0.35D, 0.3D, 0.015D);
        String phrase = VillagerDialogue.pick(level.random, reputation, "hero_gift");
        if (phrase != null) player.sendSystemMessage(Component.literal(
                "§6" + VillagerIdentity.name(villager) + ": «" + phrase + "»"));
    }

    private Item heroResidentGift(Villager villager, net.minecraft.util.RandomSource random) {
        if (random.nextInt(4) == 0) {
            return switch (random.nextInt(4)) {
                case 0 -> Items.POPPY;
                case 1 -> Items.DANDELION;
                case 2 -> Items.BLUE_ORCHID;
                default -> Items.CORNFLOWER;
            };
        }
        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == VillagerProfession.FARMER) return Items.BREAD;
        if (profession == VillagerProfession.FISHERMAN) return Items.COOKED_COD;
        if (profession == VillagerProfession.LIBRARIAN) return Items.PAPER;
        if (profession == VillagerProfession.CLERIC) return Items.GLOWSTONE_DUST;
        if (profession == VillagerProfession.FLETCHER) return Items.ARROW;
        if (profession == VillagerProfession.ARMORER || profession == VillagerProfession.WEAPONSMITH
                || profession == VillagerProfession.TOOLSMITH) return Items.IRON_INGOT;
        if (profession == VillagerProfession.BUTCHER) return Items.COOKED_BEEF;
        if (profession == VillagerProfession.MASON) return Items.BRICK;
        if (profession == VillagerProfession.SHEPHERD) return Items.WHITE_WOOL;
        if (profession == VillagerProfession.CARTOGRAPHER) return Items.MAP;
        return Items.APPLE;
    }

    private void maybeThrowDisrespectGift(ServerLevel level, Villager villager, ServerPlayer player,
                                          VillageSavedData.Village village, int reputation, long now) {
        if (reputation <= 0 || reputation >= 30) return;
        String cooldownKey = "vr_disrespect_gift_next_" + village.id();
        CompoundTag playerTag = player.getPersistentData();
        if (now < playerTag.getLong(cooldownKey) || level.random.nextInt(100) != 0) return;

        ItemEntity insult = new ItemEntity(level, villager.getX(), villager.getY() + 0.8D,
                villager.getZ(), new ItemStack(Items.ROTTEN_FLESH));
        Vec3 direction = new Vec3(player.getX() - villager.getX(), 0.12D,
                player.getZ() - villager.getZ()).normalize().scale(0.18D);
        insult.setDeltaMovement(direction);
        insult.setDefaultPickUpDelay();
        level.addFreshEntity(insult);
        playerTag.putLong(cooldownKey, now + 20L * 60L * 8L);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        villager.playSound(SoundEvents.VILLAGER_NO, 0.55F, 0.78F);
        String phrase = VillagerDialogue.pick(level.random, reputation, "disrespect");
        if (phrase != null) player.sendSystemMessage(Component.literal(
                "§c" + VillagerIdentity.name(villager) + ": «" + phrase + "»"));
    }

    private void maybeSpeakAmbient(ServerLevel level, Villager villager,
                                   ServerPlayer player, int reputation, long now) {
        if (villager.isBaby()) return;

        double distance = villager.distanceToSqr(player);
        boolean looking = isPlayerLookingAtVillager(player, villager, distance);
        boolean closePass = distance <= 6.25D && !player.isSprinting();
        if (!looking && !closePass) return;
        if (maybeBackgroundConversation(level, villager, player, now)) return;

        VillagerIdentity.initialize(villager);
        String villagerCooldownKey = "vr_ambient_next_" + player.getUUID();
        CompoundTag villagerTag = villager.getPersistentData();
        if (now < villagerTag.getLong(villagerCooldownKey)) return;

        CompoundTag playerTag = player.getPersistentData();
        if (now < playerTag.getLong("vr_ambient_chat_next_tick")) return;

        double chance = VillagerIdentity.ambientSpeechChance(villager);
        if (!looking) chance *= 0.30D;
        if (level.random.nextDouble() >= chance) return;

        String metKey = "vr_met_player_" + player.getUUID();
        if (!villagerTag.getBoolean(metKey)) {
            villagerTag.putBoolean(metKey, true);
            VillagerPersonality.remember(villager, player.getUUID(), 3);
        }

        int personalTrust = VillagerPersonality.trust(villager, player.getUUID());
        int personalReputation = Math.max(0, Math.min(100, (reputation * 3 + personalTrust) / 4));

        String situationalContext = null;
        ItemStack heldItem = player.getMainHandItem();
        if (level.isRainingAt(player.blockPosition()) && hasIronArmor(player)) {
            situationalContext = "rain_iron";
        } else if (!heldItem.isEmpty() && level.random.nextInt(3) == 0) {
            situationalContext = "held_item";
        }
        String phrase = null;
        if (situationalContext != null && level.random.nextInt(100) < 48) {
            phrase = VillagerDialogue.pick(level.random, personalReputation, situationalContext);
            if ("held_item".equals(situationalContext) && phrase != null) {
                String itemName = Component.translatable(heldItem.getDescriptionId()).getString();
                phrase = phrase.replace("{item}", itemName);
            }
        }
        if (phrase == null) {
            // Familiar, trusted residents are more likely to talk about their actual work.
            // Hostile residents keep their reputation-based warnings instead.
            double professionSpeechChance = personalReputation >= 91 ? 0.62D
                    : personalReputation >= 71 ? 0.58D
                    : personalReputation >= 30 ? 0.50D
                    : personalReputation >= 10 ? 0.22D : 0.05D;
            String professionPhrase = VillagerDialogue.pickProfession(
                    level.random, professionDialogueKey(villager.getVillagerData().getProfession()));
            phrase = professionPhrase != null && level.random.nextDouble() < professionSpeechChance
                    ? professionPhrase
                    : VillagerDialogue.pick(level.random, personalReputation, "ambient");
        }
        if (phrase == null) return;
        if (personalTrust >= 62 && level.random.nextInt(10) == 0) {
            phrase += " " + VillagerIdentity.personalDetail(villager);
        }

        villagerTag.putLong(villagerCooldownKey, now + VillagerIdentity.ambientCooldownTicks(villager));
        // Keep the crowd readable, but let a lively village speak more often.
        playerTag.putLong("vr_ambient_chat_next_tick", now + 20L * 8L);

        player.sendSystemMessage(Component.literal(
                VillagerDialogue.colorForContext("ambient") + VillagerIdentity.name(villager) + ": " + phrase));
        villager.getLookControl().setLookAt(player, 8.0F, 20.0F);
        villager.playSound(SoundEvents.VILLAGER_AMBIENT, 0.16F,
                0.96F + level.random.nextFloat() * 0.10F);
    }


    /**
     * Occasionally let two nearby residents exchange a short line while the
     * player passes. Pair and listener cooldowns prevent a noisy chat log.
     */
    private boolean maybeBackgroundConversation(ServerLevel level, Villager speaker,
                                                 ServerPlayer listener, long now) {
        if (level.random.nextDouble() > 0.16D
                || now < listener.getPersistentData().getLong("vr_background_chat_next_tick")) return false;

        List<Villager> neighbors = level.getEntitiesOfClass(Villager.class,
                speaker.getBoundingBox().inflate(5.5D, 2.5D, 5.5D),
                other -> other != speaker && other.isAlive() && !other.isBaby()
                        && !VillagerConversation.isLocked(other)
                        && other.distanceToSqr(speaker) <= 30.25D);
        if (neighbors.isEmpty()) return false;
        neighbors.sort(Comparator.comparingDouble(speaker::distanceToSqr));

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(speaker);
        if (village == null) return false;

        Villager partner = null;
        int relationship = 50;
        for (Villager candidate : neighbors) {
            VillageSavedData.Village otherVillage = data.villageForVillager(candidate);
            if (otherVillage == null || !village.id().equals(otherVillage.id())) continue;
            partner = candidate;
            relationship = village.getRelationship(speaker.getUUID(), candidate.getUUID());
            break;
        }
        if (partner == null) return false;

        String firstId = speaker.getUUID().toString();
        String secondId = partner.getUUID().toString();
        String pairId = firstId.compareTo(secondId) < 0
                ? firstId + "_" + secondId : secondId + "_" + firstId;
        String cooldownKey = "vr_background_pair_" + pairId;
        if (now < speaker.getPersistentData().getLong(cooldownKey)
                || now < partner.getPersistentData().getLong(cooldownKey)) return false;

        boolean arguing = RelationshipPolicy.shouldAvoid(relationship) || level.random.nextInt(8) == 0;
        String first = VillagerDialogue.pickBackground(level.random,
                arguing ? "argument_start" : "chat_start");
        String second = VillagerDialogue.pickBackground(level.random,
                arguing ? "argument_reply" : "chat_reply");
        if (first == null || second == null) return false;

        boolean delivered = false;
        for (ServerPlayer viewer : level.players()) {
            if (!viewer.isAlive() || viewer.isSpectator()
                    || (viewer.distanceToSqr(speaker) > 144.0D
                    && viewer.distanceToSqr(partner) > 144.0D)
                    || (!viewer.hasLineOfSight(speaker) && !viewer.hasLineOfSight(partner))
                    || now < viewer.getPersistentData().getLong("vr_background_chat_next_tick")) continue;

            viewer.sendSystemMessage(Component.literal("§7" + VillagerIdentity.name(speaker)
                    + ": " + first));
            viewer.sendSystemMessage(Component.literal((arguing ? "§c" : "§7")
                    + VillagerIdentity.name(partner) + ": " + second));
            viewer.getPersistentData().putLong("vr_background_chat_next_tick", now + 20L * 18L);
            delivered = true;
        }
        if (!delivered) return false;

        speaker.getPersistentData().putLong(cooldownKey, now + 20L * 55L);
        partner.getPersistentData().putLong(cooldownKey, now + 20L * 55L);
        speaker.playSound(arguing ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT,
                0.20F, arguing ? 0.82F : 1.04F);
        partner.playSound(arguing ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT,
                0.18F, arguing ? 0.88F : 0.96F);
        return true;
    }

    private static String professionDialogueKey(VillagerProfession profession) {
        if (profession == VillagerProfession.FARMER) return "farmer";
        if (profession == VillagerProfession.FISHERMAN) return "fisherman";
        if (profession == VillagerProfession.SHEPHERD) return "shepherd";
        if (profession == VillagerProfession.FLETCHER) return "fletcher";
        if (profession == VillagerProfession.ARMORER) return "armorer";
        if (profession == VillagerProfession.WEAPONSMITH) return "weaponsmith";
        if (profession == VillagerProfession.TOOLSMITH) return "toolsmith";
        if (profession == VillagerProfession.BUTCHER) return "butcher";
        if (profession == VillagerProfession.LEATHERWORKER) return "leatherworker";
        if (profession == VillagerProfession.MASON) return "mason";
        if (profession == VillagerProfession.LIBRARIAN) return "librarian";
        if (profession == VillagerProfession.CARTOGRAPHER) return "cartographer";
        if (profession == VillagerProfession.CLERIC) return "cleric";
        if (profession == VillagerProfession.NITWIT) return "nitwit";
        return "unemployed";
    }

    private boolean isPlayerLookingAtVillager(ServerPlayer player, Villager villager, double distanceSquared) {
        if (distanceSquared > 12.0D * 12.0D || !player.hasLineOfSight(villager)) return false;
        Vec3 toVillager = villager.position()
                .add(0.0D, villager.getBbHeight() * 0.55D, 0.0D)
                .subtract(player.getEyePosition());
        if (toVillager.lengthSqr() < 0.001D) return true;
        return player.getLookAngle().dot(toVillager.normalize()) >= 0.965D;
    }

    private boolean sendVillagerDialogue(ServerLevel level, Villager villager,
                                         ServerPlayer player, int reputation,
                                         String context, long cooldownTicks) {
        if (player == null || !player.isAlive() || villager == null || !villager.isAlive()) return false;
        long now = level.getGameTime();
        CompoundTag tag = villager.getPersistentData();
        String key = "vr_dialogue_next_" + context + "_" + player.getUUID();
        if (now < tag.getLong(key)) return false;

        VillagerIdentity.initialize(villager);
        String metKey = "vr_met_player_" + player.getUUID();
        if ("greeting".equals(context) && !tag.getBoolean(metKey)) {
            tag.putBoolean(metKey, true);
            VillagerPersonality.remember(villager, player.getUUID(), 3);
        }
        int personalTrust = VillagerPersonality.trust(villager, player.getUUID());
        int personalReputation = Math.max(0, Math.min(100, (reputation * 3 + personalTrust) / 4));
        String phrase = VillagerDialogue.pick(level.random, personalReputation, context);
        if (phrase == null) return false;
        if ("greeting".equals(context) && personalTrust >= 62
                && level.random.nextInt(4) == 0) {
            phrase += " " + VillagerIdentity.personalDetail(villager);
        }
        tag.putLong(key, now + Math.max(20L, cooldownTicks));
        String speaker = villager.getPersistentData().getBoolean("vr_mayor")
                ? "★ Мэр " + VillagerIdentity.name(villager) : VillagerIdentity.name(villager);
        player.sendSystemMessage(Component.literal(
                VillagerDialogue.colorForContext(context) + speaker + ": " + phrase));
        villager.getLookControl().setLookAt(player, 8.0F, 20.0F);

        if (reputation < 30) {
            villager.playSound(SoundEvents.VILLAGER_NO, 0.32F, 0.88F + level.random.nextFloat() * 0.18F);
        } else if (reputation > 70) {
            villager.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.28F, 0.98F + level.random.nextFloat() * 0.16F);
        } else {
            villager.playSound(SoundEvents.VILLAGER_AMBIENT, 0.24F, 0.98F + level.random.nextFloat() * 0.12F);
        }
        return true;
    }

    private void notifyNearbyVillagers(ServerLevel level, VillageSavedData.Village village,
                                       ServerPlayer player, BlockPos position, String context,
                                       double radius, int maximumSpeakers, long cooldownTicks) {
        if (player == null || village == null || maximumSpeakers <= 0) return;
        List<Villager> witnesses = level.getEntitiesOfClass(Villager.class,
                new AABB(position).inflate(radius),
                villager -> villager.isAlive() && !villager.isBaby()
                        && (villager.distanceToSqr(player) <= radius * radius
                        || villager.hasLineOfSight(player)));
        witnesses.sort(Comparator.comparingDouble(villager -> villager.distanceToSqr(player)));

        int spoken = 0;
        int reputation = village.getReputation(player.getUUID());
        for (Villager villager : witnesses) {
            if (sendVillagerDialogue(level, villager, player, reputation, context, cooldownTicks)) {
                spoken++;
                if (spoken >= maximumSpeakers) break;
            }
        }
    }

    private void fleeFromPlayer(Villager villager, ServerPlayer player) {
        double dx = villager.getX() - player.getX();
        double dz = villager.getZ() - player.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.001D) {
            dx = villager.level().random.nextDouble() - 0.5D;
            dz = villager.level().random.nextDouble() - 0.5D;
            length = Math.sqrt(dx * dx + dz * dz);
        }
        double x = villager.getX() + dx / length * 9.0D;
        double z = villager.getZ() + dz / length * 9.0D;
        villager.setSprinting(true);
        villager.getNavigation().moveTo(x, villager.getY(), z, 1.45D);
    }

    private int giftValue(Villager villager, Item item) {
        // Emeralds are a universal village gift, regardless of the resident's job.
        if (item == Items.EMERALD) return 4;

        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == VillagerProfession.FARMER) {
            if (item == Items.BREAD || item == Items.WHEAT || item == Items.CARROT
                    || item == Items.POTATO || item == Items.BEETROOT) return 2;
        } else if (profession == VillagerProfession.WEAPONSMITH || profession == VillagerProfession.TOOLSMITH) {
            if (item == Items.IRON_INGOT || item == Items.COAL || item == Items.IRON_SWORD
                    || item == Items.DIAMOND) return 2;
        } else if (profession == VillagerProfession.ARMORER) {
            if (item == Items.IRON_INGOT || item == Items.SHIELD || item == Items.IRON_CHESTPLATE
                    || item == Items.DIAMOND) return 2;
        } else if (profession == VillagerProfession.LIBRARIAN || profession == VillagerProfession.CARTOGRAPHER) {
            if (item == Items.PAPER || item == Items.BOOK || item == Items.ENCHANTED_BOOK
                    || item == Items.COMPASS || item == Items.MAP) return 2;
        } else if (profession == VillagerProfession.CLERIC) {
            if (item == Items.REDSTONE || item == Items.LAPIS_LAZULI || item == Items.GLOWSTONE_DUST
                    || item == Items.GOLD_INGOT) return 2;
        } else if (profession == VillagerProfession.FLETCHER) {
            if (item == Items.STICK || item == Items.ARROW || item == Items.STRING || item == Items.FEATHER) return 2;
        } else if (profession == VillagerProfession.MASON) {
            if (item == Items.CLAY_BALL || item == Items.BRICK || item == Items.STONE
                    || item == Items.QUARTZ) return 2;
        } else if (profession == VillagerProfession.SHEPHERD) {
            if (item == Items.WHITE_WOOL || item == Items.STRING || item == Items.SHEARS
                    || item == Items.WHITE_DYE) return 2;
        } else if (profession == VillagerProfession.BUTCHER) {
            if (item == Items.BEEF || item == Items.PORKCHOP || item == Items.CHICKEN
                    || item == Items.MUTTON || item == Items.RABBIT) return 2;
        } else if (profession == VillagerProfession.FISHERMAN) {
            if (item == Items.COD || item == Items.SALMON || item == Items.FISHING_ROD
                    || item == Items.TROPICAL_FISH) return 2;
        } else if (profession == VillagerProfession.LEATHERWORKER) {
            if (item == Items.LEATHER || item == Items.RABBIT_HIDE || item == Items.LEATHER_BOOTS) return 2;
        } else if (profession == VillagerProfession.NONE || profession == VillagerProfession.NITWIT) {
            if (item == Items.BREAD || item == Items.APPLE || item == Items.CARROT) return 2;
        }
        // A small universal food gift is still appreciated by any villager.
        if (item == Items.BREAD || item == Items.APPLE) return 1;
        return 0;
    }

    @SubscribeEvent
    public void onItemToss(ItemTossEvent event) {
        if (event.getEntity().level().isClientSide) return;
        event.getEntity().getPersistentData().putUUID("vr_gift_owner", event.getPlayer().getUUID());
    }

    @SubscribeEvent
    public void onBabySpawn(BabyEntitySpawnEvent event) {
        if (!(event.getParentA() instanceof Villager parentA)
                || !(event.getParentB() instanceof Villager parentB)
                || !(event.getChild() instanceof Villager child)
                || !(parentA.level() instanceof ServerLevel level)) return;
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(parentA);
        if (village == null) village = data.findNearest(level.dimension(), parentA.blockPosition(), data.villageRadius());
        if (village == null) return;
        VillageSavedData.Village secondParentVillage = data.villageForVillager(parentB);
        if (secondParentVillage == null) {
            secondParentVillage = data.findNearest(level.dimension(), parentB.blockPosition(), data.villageRadius());
        }
        if (secondParentVillage != null && !village.id().equals(secondParentVillage.id())) return;
        VillagerLifecycle.initializeNewborn(child, level.getGameTime());
        data.updateResidentAge(village, child.getUUID(), 0);
        village.addFamilyLink(parentA.getUUID(), child.getUUID());
        village.addFamilyLink(parentB.getUUID(), child.getUUID());
        Set<UUID> siblings = new HashSet<>(village.childrenOf(parentA.getUUID()));
        siblings.addAll(village.childrenOf(parentB.getUUID()));
        for (UUID siblingId : siblings) {
            if (!siblingId.equals(child.getUUID())) {
                data.recordRelationship(village, child.getUUID(), siblingId, 80);
            }
        }
        data.addNews(village, "В одной из семей деревни родился ребёнок");
        level.sendParticles(ParticleTypes.HEART, child.getX(), child.getY() + 0.8D, child.getZ(),
                7, 0.45D, 0.4D, 0.45D, 0.02D);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, parentA.getX(), parentA.getY() + 1.0D,
                parentA.getZ(), 5, 0.35D, 0.4D, 0.35D, 0.02D);
        parentA.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.8F, 1.1F);
    }

    private void spreadRumor(ServerLevel level, Villager villager) {
        if (!villager.getPersistentData().hasUUID("vr_rumor_player") || level.getGameTime() % 100 != 0) return;
        long rumorTime = villager.getPersistentData().getLong("vr_rumor_time");
        if (level.getGameTime() - rumorTime > 24000L * 3L) {
            villager.getPersistentData().remove("vr_rumor_player");
            return;
        }
        VillageSavedData.Village village = VillageSavedData.get(level).villageForVillager(villager);
        if (village == null) return;
        List<Villager> neighbors = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(6.0D),
                other -> other != villager && village.containsResident(other.getUUID())
                        && !other.getPersistentData().hasUUID("vr_rumor_player"));
        if (!neighbors.isEmpty() && level.random.nextInt(4) == 0) {
            Villager recipient = neighbors.get(level.random.nextInt(neighbors.size()));
            UUID subject = villager.getPersistentData().getUUID("vr_rumor_player");
            int delta = villager.getPersistentData().getInt("vr_rumor_delta");
            recipient.getPersistentData().putUUID("vr_rumor_player", subject);
            recipient.getPersistentData().putInt("vr_rumor_delta", delta);
            recipient.getPersistentData().putLong("vr_rumor_time", rumorTime);
            VillagerPersonality.remember(recipient, subject, Math.max(-20, Math.min(20, delta)));
        }
    }

    private void socialize(ServerLevel level, VillageSavedData.Village village, Villager villager) {
        if (VillageJobPolicy.shouldPrioritizeWorkOverConversation(
                village.jobFor(villager.getUUID()), level.getDayTime())) return;
        List<Villager> friends = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(4.0D),
                other -> other != villager && other.isAlive()
                        && village.containsResident(other.getUUID()));
        int sociability = VillagerPersonality.sociability(villager);
        int friendliness = VillagerPersonality.friendliness(villager);
        int socialChance = Math.max(5, Math.min(88,
                5 + sociability / 3 + friendliness / 6 + VillagerIdentity.socialBonus(villager)));
        if (friends.isEmpty() || level.random.nextInt(100) >= socialChance) return;
        Villager other = friends.get(level.random.nextInt(friends.size()));
        villager.getLookControl().setLookAt(other, 8.0F, 20.0F);
        other.getLookControl().setLookAt(villager, 8.0F, 20.0F);
        if (villager.distanceToSqr(other) > 2.25D) villager.getNavigation().moveTo(other, 0.65D);

        int disagreementChance = Math.max(8, Math.min(28,
                12 + (100 - VillagerPersonality.friendliness(villager)) / 14
                        + (100 - VillagerPersonality.friendliness(other)) / 18));
        if (level.random.nextInt(100) < disagreementChance) {
            VillageSavedData.get(level).recordRelationship(village, villager.getUUID(), other.getUUID(), -8);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                    villager.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, other.getX(), other.getY() + 1.0D,
                    other.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
            villager.playSound(SoundEvents.VILLAGER_NO, 0.45F, 0.85F);
            other.playSound(SoundEvents.VILLAGER_NO, 0.45F, 0.9F);
            village.addNews(villager.getName().getString() + " и " + other.getName().getString()
                    + " поссорились");
        } else {
            VillageSavedData.get(level).recordRelationship(village, villager.getUUID(), other.getUUID(), 4);
            if (level.random.nextInt(3) == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                        villager.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getY() + 1.0D,
                        other.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
            }
        }
    }

    /** Shift-right-click an empty-handed chest to toggle it as a village warehouse. */
    @SubscribeEvent
    public void onMarkVillageStorage(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof ServerPlayer player)
                || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty()
                || !(event.getLevel() instanceof ServerLevel level)
                || !(level.getBlockState(event.getPos()).getBlock() instanceof ChestBlock)) return;

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.findNearest(
                level.dimension(), event.getPos(), Math.min(96, data.villageRadius()));
        if (village == null) return;

        BlockPos pos = event.getPos().immutable();
        List<BlockPos> chestParts = villageChestParts(level, pos);
        boolean alreadyMarked = chestParts.stream().anyMatch(village.storageChests()::contains);
        if (alreadyMarked) {
            for (BlockPos chestPos : chestParts) village.removeStorageChest(chestPos);
            player.displayClientMessage(Component.literal("§eСундук убран из складов деревни. Его содержимое больше не учитывается в общих запасах."), true);
            data.markChanged();
        } else {
            long missing = chestParts.stream().filter(chestPos ->
                    !village.storageChests().contains(chestPos)).count();
            if (village.storageChests().size() + missing > 8) {
                player.displayClientMessage(Component.literal(
                        "§cВ деревне уже назначено 8 складских сундуков."), true);
            } else {
                List<BlockPos> added = new ArrayList<>();
                boolean success = true;
                for (BlockPos chestPos : chestParts) {
                    if (village.storageChests().contains(chestPos)) continue;
                    if (!VillageStockManager.registerChest(level, data, village, chestPos)) {
                        success = false;
                        break;
                    }
                    added.add(chestPos);
                }
                if (!success) {
                    for (BlockPos chestPos : added) village.removeStorageChest(chestPos);
                    data.markChanged();
                    player.displayClientMessage(Component.literal("§cНе удалось зарегистрировать этот сундук."), true);
                } else {
                    player.displayClientMessage(Component.literal(
                            "§aСундук назначен складом деревни. Его содержимое добавлено в общие запасы; работники смогут приносить сюда добычу."), true);
                    data.markChanged();
                }
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static List<BlockPos> villageChestParts(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)
                || !state.hasProperty(ChestBlock.TYPE)
                || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return List.of(pos.immutable());
        }
        Direction facing = state.getValue(ChestBlock.FACING);
        ChestType type = state.getValue(ChestBlock.TYPE);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = pos.relative(direction);
            if (!level.hasChunkAt(neighborPos)) continue;
            BlockState neighbor = level.getBlockState(neighborPos);
            if (neighbor.getBlock() instanceof ChestBlock
                    && neighbor.hasProperty(ChestBlock.TYPE)
                    && neighbor.hasProperty(ChestBlock.FACING)
                    && neighbor.getValue(ChestBlock.FACING) == facing
                    && neighbor.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && neighbor.getValue(ChestBlock.TYPE) != type) {
                return List.of(pos.immutable(), neighborPos.immutable());
            }
        }
        return List.of(pos.immutable());
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState placed = event.getPlacedBlock();
        if (placed.isAir() || !placed.getFluidState().isEmpty()) return;

        BlockPos position = event.getPos();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.findNearest(
                level.dimension(), position, data.villageRadius());
        if (village == null) return;

        if (!village.hasBuildingPermit(player.getUUID())
                && position.distSqr(village.center()) <= 48L * 48L) {
            long now = level.getGameTime();
            BuildBurst burst = buildingBursts.computeIfAbsent(player.getUUID(),
                    ignored -> new BuildBurst(now));
            if (now - burst.startedAt > 600L) {
                burst.startedAt = now;
                burst.blocksPlaced = 0;
            }
            if (burst.blocksPlaced >= 8) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal(
                        "§eДля свободного строительства получи разрешение мэра: репутация выше 60 и 10 изумрудов. "
                                + "Подойди к мэру и нажми Shift + ПКМ."), true);
                notifyNearbyVillagers(level, village, player, position,
                        "building", 18.0D, 3, 20L * 20L);
                return;
            }
            burst.blocksPlaced++;
        }

        notifyNearbyVillagers(level, village, player, position,
                "building", 14.0D, 2, 20L * 45L);
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) return;

        VillageSavedData data = VillageSavedData.get(level);
        BlockPos pos = event.getPos();
        VillageSavedData.Village village = data.findNearest(level.dimension(), pos, data.villageRadius());
        if (village == null) return;

        BlockState state = event.getState();
        boolean witnessed = hasWitness(level, player, pos);
        boolean residentialDamage = isHouseBlock(level.getBlockState(pos)) && nearBed(level, pos, 9);
        int valuablesInContainer = 0;
        if (level.getBlockEntity(pos) instanceof Container container) {
            valuablesInContainer = countValuableItems(container);
        }

        // Breaking house walls close to an occupied home is a violation even when
        // no resident happened to see the player do it.
        if (!witnessed && valuablesInContainer <= 0 && !residentialDamage) return;

        int penalty = 0;
        String reason = "";
        if (valuablesInContainer > 0) {
            penalty = Math.min(30, 14 + valuablesInContainer * 2);
            reason = "Кража ценного содержимого деревенского сундука";
        } else if (isMatureCrop(state) && nearComposter(level, pos, 16)) {
            penalty = 3;
            reason = "сбор урожая без разрешения";
            village.adjustEconomy(-3, 0, 0, -1);
        } else if (state.is(BlockTags.BEDS) && nearVillageAnchor(level, pos, 10)) {
            penalty = 10;
            reason = "разрушение кровати";
            village.adjustEconomy(0, 0, -5, -3);
        } else if (isWorkstation(state.getBlock()) && nearVillageAnchor(level, pos, 10)) {
            penalty = 8;
            reason = "разрушение рабочего блока";
            village.adjustEconomy(0, -2, -3, -2);
        } else if (isHouseBlock(state) && nearBed(level, pos, 9)) {
            penalty = 3;
            reason = "разрушение дома";
            village.adjustEconomy(0, 0, -2, -1);
        }

        if (penalty <= 0) return;
        if (reason.equals("разрушение дома")) penalty = 6;
        ReputationFeedback.change(level, data, village, player.getUUID(), player, -penalty,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS, reason);
        if (witnessed) markWitnesses(level, player, pos, -penalty);
        notifyNearbyVillagers(level, village, player, pos,
                valuablesInContainer > 0 ? "theft" : "building", 18.0D, 3, 20L * 12L);

        if (valuablesInContainer > 0) {
            openChests.remove(player.getUUID());
            data.addNews(village, "Игрок разбил хранилище и украл ценные вещи");
            dispatchGuardAfterTheft(level, data, village, player);
        } else {
            data.addNews(village, "Игрок замечен за действием: " + reason);
        }

        if (data.restorationEnabled() && VillageRepairManager.isRestorable(state.getBlock()) && !isMatureCrop(state)) {
            village.queueRepair(pos, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        }
    }

    private boolean hasWitness(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(20.0D))
                .stream().anyMatch(villager -> villager.distanceToSqr(player) <= 64.0D || villager.hasLineOfSight(player));
    }

    private void markWitnesses(ServerLevel level, ServerPlayer player, BlockPos pos, int delta) {
        for (Villager witness : level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(20.0D))) {
            if (witness.distanceToSqr(player) <= 64.0D || witness.hasLineOfSight(player)) {
                VillagerPersonality.remember(witness, player.getUUID(), Math.max(-30, Math.min(10, delta * 2)));
                witness.getPersistentData().putUUID("vr_rumor_player", player.getUUID());
                witness.getPersistentData().putInt("vr_rumor_delta", delta);
                witness.getPersistentData().putLong("vr_rumor_time", level.getGameTime());
            }
        }
    }

    private boolean nearBed(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().getInRange(holder -> holder.is(PoiTypes.HOME),
                pos, radius, PoiManager.Occupancy.ANY).findAny().isPresent();
    }

    private boolean nearComposter(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().getInRange(holder -> holder.is(PoiTypes.FARMER),
                pos, radius, PoiManager.Occupancy.ANY).findAny().isPresent();
    }

    private boolean nearVillageAnchor(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().getInRange(holder -> holder.is(PoiTypeTags.VILLAGE),
                pos, radius, PoiManager.Occupancy.ANY).findAny().isPresent();
    }

    private boolean isMatureCrop(BlockState state) {
        if (!(state.getBlock() instanceof CropBlock)) return false;
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty age) {
                int current = state.getValue(age);
                int max = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                return current >= max;
            }
        }
        return false;
    }

    private boolean isWorkstation(Block block) {
        return block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE ||
                block == Blocks.SMOKER || block == Blocks.LECTERN || block == Blocks.CARTOGRAPHY_TABLE ||
                block == Blocks.FLETCHING_TABLE || block == Blocks.SMITHING_TABLE || block == Blocks.STONECUTTER ||
                block == Blocks.LOOM || block == Blocks.COMPOSTER || block == Blocks.BARREL ||
                block == Blocks.BREWING_STAND || block == Blocks.GRINDSTONE ||
                block == Blocks.CAULDRON;
    }

    private boolean isHouseBlock(BlockState state) {
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_DOORS) ||
                state.is(BlockTags.WOODEN_FENCES) || state.is(Blocks.GLASS) ||
                state.is(Blocks.GLASS_PANE) || state.is(Blocks.COBBLESTONE) ||
                state.is(Blocks.STONE_BRICKS) || state.is(Blocks.BRICKS);
    }

    @SubscribeEvent
    public void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.findNearest(level.dimension(), player.blockPosition(), data.villageRadius());
        if (village == null) return;

        if (event.getContainer() instanceof ChestMenu chestMenu) {
            Set<BlockPos> storagePositions = VillageStockManager.nearbyStoragePositions(
                    village, player.blockPosition(), 12);
            // Follow an actual marked warehouse even when it is away from the village POI ring.
            if (nearVillageAnchor(level, player.blockPosition(), 12) || !storagePositions.isEmpty()) {
                VillageStockManager.syncNearbyChests(level, data, village, player.blockPosition());
                openChests.put(player.getUUID(),
                        new ChestSnapshot(chestMenu, village.id(),
                                countItems(chestMenu.getContainer()), storagePositions));
            }
        }

        if (event.getContainer() instanceof MerchantMenu merchantMenu) {
            applyTradePrices(player, village, merchantMenu);
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            VillageAchievements.ensureRoot(player);
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            VillagerConversation.close(player, null);
            if (player.containerMenu instanceof ChestMenu chestMenu) {
                handleChestClose(player, chestMenu);
            } else {
                openChests.remove(player.getUUID());
            }
            restoreTradePrices(player.getUUID());
            buildingBursts.remove(player.getUUID());
            String playerKeySuffix = ":" + player.getUUID();
            dispositionCooldowns.keySet().removeIf(key -> key.endsWith(playerKeySuffix));
        }
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getContainer() instanceof ChestMenu chestMenu) {
            handleChestClose(player, chestMenu);
        }
        if (event.getContainer() instanceof MerchantMenu merchantMenu) {
            restoreTradePrices(player.getUUID(), merchantMenu);
        }
    }

    private void applyTradePrices(ServerPlayer player, VillageSavedData.Village village, MerchantMenu menu) {
        TradePriceSession session = adjustedTrades.get(player.getUUID());
        if (session != null && session.menu == menu) {
            // Villager restocks or offer synchronization can overwrite specialPriceDiff
            // while the same trade window remains open. Reconcile it instead of returning.
            if (reconcileTradePrices(village, player.getUUID(), menu, session)) {
                player.sendMerchantOffers(menu.containerId, menu.getOffers(), menu.getTraderLevel(),
                        menu.getTraderXp(), menu.showProgressBar(), menu.canRestock());
            }
            return;
        }

        if (session != null) {
            adjustedTrades.remove(player.getUUID());
            restoreTradePrices(session);
        }
        TradePriceSession nextSession = new TradePriceSession(menu);
        boolean changed = reconcileTradePrices(village, player.getUUID(), menu, nextSession);
        adjustedTrades.put(player.getUUID(), nextSession);
        if (changed) {
            player.sendMerchantOffers(menu.containerId, menu.getOffers(), menu.getTraderLevel(),
                    menu.getTraderXp(), menu.showProgressBar(), menu.canRestock());
        }
    }

    private boolean reconcileTradePrices(VillageSavedData.Village village, UUID playerId,
                                         MerchantMenu menu, TradePriceSession session) {
        int reputation = village.getReputation(playerId);
        boolean changed = false;
        for (MerchantOffer offer : menu.getOffers()) {
            OfferAdjustment adjustment = session.find(offer);
            if (adjustment == null) {
                double multiplier = Math.max(0.10D, Math.min(3.0D,
                        ReputationScale.priceMultiplier(reputation)
                                + economyPriceAdjustment(village, offer.getResult())));
                int baseCount = Math.max(1, offer.getBaseCostA().getCount());
                int delta = (int) Math.round(baseCount * (multiplier - 1.0D));
                delta = Math.max(1 - baseCount, Math.min(baseCount * 3, delta));
                adjustment = new OfferAdjustment(offer, offer.getSpecialPriceDiff(), delta);
                session.changes.add(adjustment);
            }

            int desired = adjustment.baseSpecialPriceDiff + adjustment.delta;
            int current = offer.getSpecialPriceDiff();
            if (current != desired) {
                offer.addToSpecialPriceDiff(desired - current);
                changed = true;
            }
        }
        return changed;
    }

    private double economyPriceAdjustment(VillageSavedData.Village village, ItemStack result) {
        Item item = result.getItem();
        double adjustment = (50.0D - village.wealth()) / 500.0D;
        if (isFoodItem(item)) {
            adjustment += (50.0D - village.food()) / 180.0D;
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId != null) {
                adjustment += VillageEconomyPolicy.stockPriceAdjustment(village.stock(itemId.toString()));
            }
        }
        if (isGearItem(item)) adjustment += (50.0D - village.safety()) / 180.0D;
        return adjustment;
    }

    private boolean isFoodItem(Item item) {
        return item == Items.BREAD || item == Items.COOKED_BEEF || item == Items.COOKED_PORKCHOP
                || item == Items.COOKED_CHICKEN || item == Items.COOKED_MUTTON || item == Items.COOKED_COD
                || item == Items.COOKED_SALMON || item == Items.BAKED_POTATO || item == Items.CARROT
                || item == Items.POTATO || item == Items.APPLE || item == Items.COD
                || item == Items.SALMON || item == Items.BEEF || item == Items.PORKCHOP
                || item == Items.CHICKEN || item == Items.MUTTON || item == Items.RABBIT;
    }

    private boolean isGearItem(Item item) {
        return item instanceof ArmorItem || item instanceof TieredItem || item instanceof BowItem
                || item instanceof CrossbowItem || item instanceof ShieldItem;
    }

    private void restoreTradePrices(UUID playerId) {
        TradePriceSession session = adjustedTrades.remove(playerId);
        if (session != null) restoreTradePrices(session);
    }

    private void restoreTradePrices(UUID playerId, MerchantMenu closingMenu) {
        TradePriceSession session = adjustedTrades.get(playerId);
        // Container close events can arrive after a new window has already opened.
        // Only undo the prices belonging to the exact menu that is being closed.
        if (session == null || session.menu != closingMenu) return;
        adjustedTrades.remove(playerId);
        restoreTradePrices(session);
    }

    private void restoreTradePrices(TradePriceSession session) {
        for (OfferAdjustment change : session.changes) {
            int current = change.offer.getSpecialPriceDiff();
            if (current != change.baseSpecialPriceDiff) {
                change.offer.addToSpecialPriceDiff(change.baseSpecialPriceDiff - current);
            }
        }
    }

    private void handleChestClose(ServerPlayer player, ChestMenu menu) {
        ChestSnapshot snapshot = openChests.get(player.getUUID());
        // Ignore a delayed close callback from a previous chest window.
        if (snapshot == null || snapshot.menu != menu) return;
        openChests.remove(player.getUUID());

        Map<String, Integer> after = countItems(menu.getContainer());
        int removed = 0;
        int emeralds = 0;
        int bread = 0;
        int valuables = 0;
        for (Map.Entry<String, Integer> entry : snapshot.items.entrySet()) {
            int difference = Math.max(0, entry.getValue() - after.getOrDefault(entry.getKey(), 0));
            removed += difference;
            if (entry.getKey().equals("minecraft:emerald")) emeralds += difference;
            if (entry.getKey().equals("minecraft:bread")) bread += difference;
            if (isValuable(entry.getKey())) valuables += difference;
        }
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.getVillage(snapshot.villageId);
        if (village != null) {
            for (BlockPos storagePos : snapshot.storagePositions) {
                VillageStockManager.syncChest(level, data, village, storagePos);
            }
            VillageStockManager.syncNearbyChests(level, data, village, player.blockPosition());
            // Refresh only another menu backed by the exact same Container instance.
            // Nearby marked chests are not evidence that two unrelated chest windows match.
            for (ChestSnapshot other : openChests.values()) {
                if (other == snapshot || !other.villageId.equals(snapshot.villageId)
                        || other.menu.getContainer() != snapshot.menu.getContainer()) continue;
                other.items = countItems(other.menu.getContainer());
            }
        }
        if (removed == 0 || village == null) return;

        int penalty = valuables > 0
                ? Math.min(30, 14 + valuables * 2)
                : bread > 0 ? 2 : 5;
        String reason = valuables > 0
                ? "Кража ценных вещей из деревенского сундука"
                : "Кража из деревенского сундука";
        ReputationFeedback.change(level, data, village, player.getUUID(), player, -penalty,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS, reason);
        village.adjustEconomy(-Math.min(12, removed), -Math.min(8, removed), -2, -2);
        data.addNews(village, valuables > 0
                ? "Из деревенского хранилища украли ценные вещи"
                : "Из деревенского сундука пропали предметы");
        notifyNearbyVillagers(level, village, player, player.blockPosition(),
                "theft", 18.0D, 3, 20L * 12L);

        // Valuable theft is treated as a crime even when no villager witnessed it.
        if (valuables > 0) {
            dispatchGuardAfterTheft(level, data, village, player);
        }
        markWitnesses(level, player, player.blockPosition(), -penalty);
    }

    private void dispatchGuardAfterTheft(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village, ServerPlayer thief) {
        dispatchGuardToPlayer(level, data, village, thief,
                "§c⚔ Деревня отправила стража за тобой за кражу ценных вещей!",
                "Деревня отправила стража в погоню за вором",
                "Деревня объявила тебя вором, но страж не смог выйти на маршрут.",
                "Страж не смог начать погоню за вором");
    }

    private boolean dispatchGuardToPlayer(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village village, ServerPlayer target,
                                          String playerMessage, String newsMessage,
                                          String failureMessage, String failureNews) {
        if (!data.guardsEnabled()) return false;

        ensureGuards(level, data, village);
        AABB searchArea = new AABB(village.center()).inflate(112.0D, 32.0D, 112.0D);
        GuardEntity guard = level.getEntitiesOfClass(GuardEntity.class, searchArea,
                candidate -> candidate.isAlive()
                        && candidate.getPersistentData().getString("vr_village_id").equals(village.id())
                        && candidate.distanceToSqr(target) <= MAX_GUARD_CHASE_DISTANCE_SQR)
                .stream()
                .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(target)))
                .orElse(null);

        if (guard == null) {
            // Spawn close to the incident, not at a possibly distant village centre.
            BlockPos spawnPos = findGuardSpawnPosition(level, target.blockPosition());
            if (spawnPos != null) {
                GuardEntity created = ModEntities.VILLAGE_GUARD.get().create(level);
                if (created != null) {
                    created.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(),
                            spawnPos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
                    created.setHealth(created.getMaxHealth());
                    created.getPersistentData().putBoolean("vr_guard_health_scaled", true);
                    created.getPersistentData().putString("vr_guard_role", "swordsman");
                    created.getPersistentData().putString("vr_village_id", village.id());
                    created.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                    created.setCustomName(Component.translatable("entity.village_reputation.guard"));
                    created.setCustomNameVisible(true);
                    created.setPersistenceRequired();
                    if (level.addFreshEntity(created)) {
                        created.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                        data.markChanged();
                        guard = created;
                    } else {
                        created.discard();
                    }
                }
            }
        }

        if (guard == null) {
            target.displayClientMessage(Component.literal(failureMessage), true);
            data.addNews(village, failureNews);
            return false;
        }

        guard.getPersistentData().remove("vr_retaliation_target");
        guard.getPersistentData().remove("vr_retaliation_until");
        guard.getPersistentData().remove("vr_retaliation_village");
        guard.getPersistentData().remove("vr_zero_target");
        guard.getPersistentData().remove("vr_zero_target_village");
        guard.getPersistentData().remove("vr_expel_target");
        guard.getPersistentData().remove("vr_expel_village");
        guard.getNavigation().stop();
        guard.getPersistentData().putUUID("vr_pursuit_target", target.getUUID());
        guard.getPersistentData().putLong("vr_pursuit_until", level.getGameTime() + 20L * 90L);
        guard.getPersistentData().putString("vr_pursuit_village", village.id());
        guard.getPersistentData().putLong("vr_next_path_refresh", 0L);
        moveGuardTo(guard, target, 1.3D);
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, guard.getX(), guard.getY() + 1.0D,
                guard.getZ(), 8, 0.35D, 0.45D, 0.35D, 0.02D);
        guard.playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.8F, 0.9F);
        target.displayClientMessage(Component.literal(playerMessage), true);
        data.addNews(village, newsMessage);
        return true;
    }

    private void registerVillagerStrike(ServerLevel level, VillageSavedData data,
                                        VillageSavedData.Village village, ServerPlayer player) {
        ReputationFeedback.change(level, data, village,
                player.getUUID(), player, -5, level.getGameTime(),
                ModConfig.FORGIVENESS_INTERVAL_TICKS, "Удар жителя");

        String hitKey = "vr_villager_strikes_" + village.id();
        int hits = Math.min(VILLAGER_HITS_TO_CALL_GUARD,
                player.getPersistentData().getInt(hitKey) + 1);
        player.getPersistentData().putInt(hitKey, hits);

        if (hits >= VILLAGER_HITS_TO_CALL_GUARD) {
            boolean dispatched = dispatchGuardToPlayer(level, data, village, player,
                    "§c⚔ Пять ударов жителей! Деревня вызвала стражу!",
                    "Жители вызвали стражу после пяти ударов по игроку",
                    "§cЖители позвали стражу, но стражник пока не смог выйти на маршрут.",
                    "Жители вызвали стражу, но она не смогла начать погоню");
            if (dispatched) {
                player.getPersistentData().remove(hitKey);
            }
        } else {
            player.sendSystemMessage(Component.literal(
                    "§cУдар жителя: −5 репутации. Удары до вызова стражи: "
                            + hits + "/" + VILLAGER_HITS_TO_CALL_GUARD));
        }
    }

    private void moveGuardTo(GuardEntity guard, LivingEntity target, double speed) {
        long now = guard.level().getGameTime();
        long nextRefresh = guard.getPersistentData().getLong("vr_next_path_refresh");
        if (now < nextRefresh) return;
        guard.getPersistentData().putLong("vr_next_path_refresh", now + GUARD_PATH_REFRESH_TICKS);
        guard.getNavigation().moveTo(target, speed);
    }

    private void moveGuardTo(GuardEntity guard, double x, double y, double z, double speed) {
        long now = guard.level().getGameTime();
        long nextRefresh = guard.getPersistentData().getLong("vr_next_path_refresh");
        if (now < nextRefresh) return;
        guard.getPersistentData().putLong("vr_next_path_refresh", now + GUARD_PATH_REFRESH_TICKS);
        guard.getNavigation().moveTo(x, y, z, speed);
    }

    private Map<String, Integer> countItems(Container container) {
        Map<String, Integer> result = new HashMap<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                String key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                result.merge(key, stack.getCount(), Integer::sum);
            }
        }
        return result;
    }

    private int countValuableItems(Container container) {
        int total = 0;
        for (Map.Entry<String, Integer> entry : countItems(container).entrySet()) {
            if (isValuable(entry.getKey())) total += entry.getValue();
        }
        return total;
    }

    private boolean isValuable(String itemId) {
        return itemId.contains("diamond") || itemId.contains("emerald")
                || itemId.contains("netherite") || itemId.contains("gold_ingot")
                || itemId.contains("iron_ingot") || itemId.contains("raw_gold")
                || itemId.contains("raw_iron") || itemId.contains("ancient_debris")
                || itemId.contains("amethyst_shard") || itemId.contains("enchanted_book")
                || itemId.contains("totem_of_undying") || itemId.contains("elytra")
                || itemId.contains("trident") || itemId.contains("nether_star")
                || itemId.contains("beacon") || itemId.contains("shulker_box")
                || itemId.contains("music_disc") || itemId.contains("lapis_lazuli");
    }

    @SubscribeEvent
    public void onTradeWithVillager(TradeWithVillagerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getAbstractVillager() instanceof Villager villager)) return;

        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(villager);
        if (village == null) village = data.findNearest(
                level.dimension(), villager.blockPosition(), data.villageRadius());
        if (village == null) return;

        long day = level.getDayTime() / 24000L;
        if (!data.acceptTrade(village, player.getUUID(), day)) return;

        ReputationFeedback.change(level, data, village, player.getUUID(), player, 1,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                "Удачная торговля с жителем");
        VillagerPersonality.remember(villager, player.getUUID(), 2);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 4, 0.3D, 0.35D, 0.3D, 0.015D);
        village.adjustEconomy(0, 1, 0, 1);
        data.addNews(village, "Житель доволен торговлей с игроком");
        sendVillagerDialogue(level, villager, player, village.getReputation(player.getUUID()),
                "trade", 20L * 10L);
    }

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getAmount() <= 0.0F) return;
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;

        ServerPlayer attacker = null;
        Entity source = event.getSource().getEntity();
        if (event.getEntity() instanceof ServerPlayer hurtPlayer
                && source instanceof Villager attackingVillager
                && hurtPlayer.serverLevel() == level) {
            CompoundTag defenseMemory = hurtPlayer.getPersistentData();
            defenseMemory.putUUID("vr_last_defensive_attacker", attackingVillager.getUUID());
            defenseMemory.putLong("vr_last_defensive_attack_tick", level.getGameTime());
        }
        if (source instanceof ServerPlayer player) attacker = player;
        if (attacker == null) {
            Entity direct = event.getSource().getDirectEntity();
            if (direct instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer shooter) {
                attacker = shooter;
            }
        }

        // The previous handler returned for every non-guard victim, so player hits
        // on ordinary villagers were never recorded or charged to village reputation.
        if (attacker != null && event.getEntity() instanceof Villager villager
                && attacker.isAlive() && !attacker.isCreative() && !attacker.isSpectator()
                && attacker.serverLevel() == level) {
            registerPlayerAssaultOnVillager(level, villager, attacker);
        }

        if (!(event.getEntity() instanceof GuardEntity guard)) return;
        if (attacker == null || !attacker.isAlive() || attacker.serverLevel() != guard.level()) return;
        long now = guard.level().getGameTime();
        guard.getPersistentData().putUUID("vr_retaliation_target", attacker.getUUID());
        guard.getPersistentData().putLong("vr_retaliation_until", now + 20L * 30L);
        guard.getPersistentData().putString("vr_retaliation_village",
                guard.getPersistentData().getString("vr_village_id"));
    }

    private void registerPlayerAssaultOnVillager(ServerLevel level, Villager villager,
                                                  ServerPlayer player) {
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(villager);
        if (village == null) village = data.findNearest(
                level.dimension(), villager.blockPosition(), data.villageRadius());
        if (village == null) return;

        long now = level.getGameTime();
        ReputationFeedback.change(level, data, village, player.getUUID(), player, -5,
                now, ModConfig.FORGIVENESS_INTERVAL_TICKS, "Нападение на жителя");
        VillagerPersonality.remember(villager, player.getUUID(), -20);
        village.adjustEconomy(0, 0, -1, -1);
        data.addNews(village,
                player.getName().getString() + " ударил жителя " + VillagerIdentity.name(villager),
                player.getName().getString() + " напал на жителя " + VillagerIdentity.name(villager)
                        + ". Житель испугался, потерял доверие к игроку и сообщил о нападении соседям.");
        int newReputation = village.getReputation(player.getUUID());
        sendVillagerDialogue(level, villager, player, newReputation, "assault", 20L * 5L);
        notifyNearbyVillagers(level, village, player, villager.blockPosition(),
                "assault", 12.0D, 2, 20L * 5L);

        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 5, 0.3D, 0.4D, 0.3D, 0.02D);
        villager.playSound(SoundEvents.VILLAGER_NO, 0.75F, 0.8F);

        String countKey = "vr_player_assault_count_" + village.id();
        String lastHitKey = "vr_player_assault_last_" + village.id();
        CompoundTag playerData = player.getPersistentData();
        long lastHit = playerData.getLong(lastHitKey);
        int hits = now - lastHit > VILLAGER_ASSAULT_WINDOW_TICKS
                ? 1 : playerData.getInt(countKey) + 1;
        playerData.putInt(countKey, hits);
        playerData.putLong(lastHitKey, now);

        if (hits < VILLAGER_ASSAULTS_TO_CALL_GUARD) {
            player.sendSystemMessage(Component.literal(
                    "§cЖитель сообщил о нападении. Ещё один удар по жителю — и вызовут стражу."));
            return;
        }

        playerData.remove(countKey);
        playerData.remove(lastHitKey);
        if (!data.guardsEnabled()) {
            player.sendSystemMessage(Component.literal("§cЖители разгневаны, но стража отключена в настройках мира."));
            return;
        }

        dispatchGuardToPlayer(level, data, village, player,
                "§c⚔ Ты напал на жителей дважды! Деревня вызвала стражу!",
                "Стража вызвана после двух нападений игрока на жителей",
                "§cЖители позвали стражу, но она пока не смогла выйти на маршрут.",
                "Жители вызвали стражу после нападения игрока, но она не смогла начать погоню");
    }

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof Villager hunter)) return;
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(hunter);
        if (village == null || !village.containsResident(hunter.getUUID())
                || !VillageJobPolicy.HUNTER.equals(village.jobFor(hunter.getUUID()))) return;

        boolean changed = false;
        for (ItemEntity drop : event.getDrops()) {
            if (drop == null || !drop.isAlive()) continue;
            ItemStack original = drop.getItem();
            if (original.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(original.getItem());
            if (id == null) continue;
            int capacity = Math.max(0, VillageEconomyPolicy.MAX_STOCK_PER_ITEM
                    - village.stock(id.toString()));
            int accepted = Math.min(capacity, original.getCount());
            if (accepted <= 0) continue;
            ItemStack remainder = original.copy();
            remainder.shrink(accepted);
            village.addStock(id.toString(), accepted);
            if (remainder.isEmpty()) drop.discard();
            else drop.setItem(remainder);
            changed = true;
        }
        if (changed) {
            data.markChanged();
            data.addNews(village, "Охотник принёс в деревню добычу");
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;

        Entity victim = event.getEntity();
        ServerPlayer deathAttacker = resolvePlayerAttacker(event);
        LostDogQuestManager.onEntityDeath(level, victim);
        if (victim instanceof ServerPlayer deadPlayer) {
            VillagerConversation.close(deadPlayer, null);
        }
        if (victim instanceof Villager deadVillager && VillagerConversation.isLocked(deadVillager)) {
            ServerPlayer conversationOwner = VillagerConversation.talkingPlayer(deadVillager);
            if (conversationOwner != null) {
                VillagerConversation.close(conversationOwner, "§7Житель не может продолжить разговор.");
            }
        }
        if (victim instanceof WanderingTrader trader
                && trader.getPersistentData().getBoolean("vr_regional_caravan")) {
            VillageTradeManager.returnCargoOnDeath(level, trader);
            return;
        }
        VillageSavedData data = VillageSavedData.get(level);
        boolean guardKilled = victim instanceof GuardEntity;
        boolean villagerKilled = victim instanceof Villager && !guardKilled;
        if (villagerKilled) {
            String villagerKeyMarker = ":" + victim.getUUID() + ":";
            dispositionCooldowns.keySet().removeIf(key -> key.contains(villagerKeyMarker));
        }
        boolean golemKilled = victim instanceof net.minecraft.world.entity.animal.IronGolem;
        VillageSavedData.Village village = null;

        if (guardKilled || villagerKilled || golemKilled) {
            if (victim instanceof Villager deceased) village = data.villageForVillager(deceased);
            if (village == null) village = data.findNearest(level.dimension(), victim.blockPosition(), data.villageRadius());
            if (village != null) {
                if (villagerKilled) {
                    Villager deceased = (Villager) victim;
                    if (village.releaseHouseBuildBuilder(deceased.getUUID())) data.markChanged();
                    VillagerJobsManager.dropCargoOnDeath(level, deceased);
                    level.sendParticles(ParticleTypes.SOUL, deceased.getX(), deceased.getY() + 0.6D,
                            deceased.getZ(), 8, 0.35D, 0.35D, 0.35D, 0.015D);
                    if (deceased.getPersistentData().hasUUID("vr_partner")) {
                        UUID partnerId = deceased.getPersistentData().getUUID("vr_partner");
                        List<Villager> bereaved = level.getEntitiesOfClass(Villager.class,
                                deceased.getBoundingBox().inflate(24.0D), resident -> resident.getUUID().equals(partnerId));
                        for (Villager partner : bereaved) {
                            partner.getPersistentData().remove("vr_partner");
                            partner.getPersistentData().putBoolean("vr_widowed", true);
                            partner.getPersistentData().putLong("vr_widowed_since", level.getGameTime());
                            partner.playSound(SoundEvents.VILLAGER_NO, 0.8F, 0.75F);
                        }
                        data.addNews(village, "Супруг или супруга жителя погиб(ла); семья скорбит");
                    }
                    if (village.clearMayor(deceased.getUUID())) {
                        data.addNews(village, "В деревне временно нет мэра; жители выберут нового");
                    }
                    data.unregisterVillager(level.dimension(), victim.blockPosition(), victim.getUUID(),
                            deceased.getPersistentData().getString("vr_village_id"));
                    village.adjustEconomy(0, -1, -4, -3);
                    String deceasedName = VillagerIdentity.name(deceased);
                    boolean minerDied = VillageJobPolicy.MINER.equals(
                            deceased.getPersistentData().getString("vr_job_role"));
                    String headline = minerDied
                            ? "Шахтёр " + deceasedName + " погиб во время работы; деревня скорбит"
                            : deceasedName + " погиб; жители деревни скорбят";
                    String causeName = event.getSource().getEntity() == null
                            ? event.getSource().getMsgId()
                            : event.getSource().getEntity().getName().getString();
                    String details = deathAttacker != null
                            ? deceasedName + " был убит игроком " + deathAttacker.getGameProfile().getName()
                                + (minerDied ? " во время работы в шахте." : ".")
                                + " Жители узнали о гибели соседа; те, кто увидел убийство, будут помнить поступок игрока."
                            : deceasedName + (minerDied ? " погиб во время работы шахтёром. " : " погиб. ")
                                + "Источник гибели: " + causeName + ". Жители деревни собрались скорбеть.";
                    data.addNews(village, headline, details);
                    notifyVillagersOfLoss(level, village, deceased);
                } else if (guardKilled) {
                    village.adjustEconomy(0, -2, -8, -5);
                    data.addNews(village, "Погиб деревенский стражник");
                } else {
                    village.adjustEconomy(0, -2, -8, -5);
                    data.addNews(village, "Железный голем деревни погиб");
                }
            }
        }

        ServerPlayer player = deathAttacker;
        if (player == null) return;

        if (guardKilled || villagerKilled || golemKilled) {
            if (village == null) return;
            CompoundTag playerMemory = player.getPersistentData();
            int reputationBeforeKilling = village.getReputation(player.getUUID());
            long lastDefensiveHit = playerMemory.getLong("vr_last_defensive_attack_tick");
            boolean recentlyAttackedByVictim = villagerKilled
                    && playerMemory.hasUUID("vr_last_defensive_attacker")
                    && victim.getUUID().equals(playerMemory.getUUID("vr_last_defensive_attacker"))
                    && level.getGameTime() - lastDefensiveHit <= 20L * 60L;
            boolean excusedSelfDefense = recentlyAttackedByVictim
                    && reputationBeforeKilling >= 70;
            if (villagerKilled && !excusedSelfDefense) {
                VillageAchievements.recordVillagerMurder(player, village);
            }
            if (!hasWitness(level, player, victim.blockPosition())) return;
            playerMemory.remove("vr_last_defensive_attacker");
            playerMemory.remove("vr_last_defensive_attack_tick");

            int penalty = excusedSelfDefense ? 0 : villagerKilled ? 30 : 25;
            if (penalty > 0) {
                ReputationFeedback.change(level, data, village, player.getUUID(), player, -penalty,
                        level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                        guardKilled ? "Убийство деревенского стражника"
                                : villagerKilled ? "Убийство жителя" : "Уничтожение железного голема");
                markWitnesses(level, player, victim.blockPosition(), -penalty);
            }
            if (excusedSelfDefense) {
                data.addNews(village, "Жители признали, что игрок защищался от напавшего на него жителя");
                player.sendSystemMessage(Component.literal("§aЖители видели, что житель напал первым. Они считают это самообороной."));
                notifyNearbyVillagers(level, village, player, victim.blockPosition(),
                        "self_defense", 20.0D, 4, 20L * 8L);
            } else {
                if (villagerKilled) {
                    notifyVillagersOfMurder(level, village, player, (Villager) victim,
                            reputationBeforeKilling);
                } else {
                    data.addNews(village, guardKilled
                            ? "Игрок убил деревенского стражника"
                            : "Игрок уничтожил железного голема");
                    notifyNearbyVillagers(level, village, player, victim.blockPosition(),
                            "assault", 20.0D, 3, 20L * 5L);
                }
            }
            return;
        }

        if (victim instanceof Monster) {
            VillageSavedData.Village nearbyVillage = data.findNearest(
                    level.dimension(), victim.blockPosition(), data.villageRadius());
            if (nearbyVillage == null) return;
            boolean protectedVillagerNearby = !level.getEntitiesOfClass(Villager.class,
                    new AABB(victim.blockPosition()).inflate(10.0D),
                    resident -> resident.isAlive() && nearbyVillage.containsResident(resident.getUUID())).isEmpty();
            if (protectedVillagerNearby) {
                ReputationFeedback.change(level, data, nearbyVillage, player.getUUID(), player, 3,
                        level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                        "Защита жителей от монстра");
                nearbyVillage.adjustEconomy(0, 0, 3, 2);
                markWitnesses(level, player, victim.blockPosition(), 3);
                data.addNews(nearbyVillage, "Игрок помог защитить деревню");
                notifyNearbyVillagers(level, nearbyVillage, player, victim.blockPosition(),
                        "help", 16.0D, 2, 20L * 15L);
            }
        }
    }

    private void processMourning(ServerLevel level, VillageSavedData.Village village, Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        long now = level.getGameTime();
        long until = tag.getLong("vr_mourning_until");
        if (until <= now) {
            if (until > 0L) {
                tag.remove("vr_mourning_until");
                tag.remove("vr_mourning_next_effect");
                tag.remove("vr_mourning_village");
            }
            return;
        }
        if (!village.id().equals(tag.getString("vr_mourning_village"))
                || now < tag.getLong("vr_mourning_next_effect")) return;

        tag.putLong("vr_mourning_next_effect", now + 600L);
        villager.playSound(SoundEvents.VILLAGER_NO, 0.22F, 0.78F + level.random.nextFloat() * 0.12F);
        level.sendParticles(ParticleTypes.SOUL, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 1, 0.12D, 0.18D, 0.12D, 0.003D);
        ServerPlayer nearby = level.getEntitiesOfClass(ServerPlayer.class,
                villager.getBoundingBox().inflate(9.0D),
                player -> player.isAlive()).stream()
                .min(Comparator.comparingDouble(villager::distanceToSqr)).orElse(null);
        if (nearby != null && level.random.nextInt(3) == 0) {
            String phrase = VillagerDialogue.pick(level.random, village.getReputation(nearby.getUUID()), "mourning");
            if (phrase != null) nearby.sendSystemMessage(Component.literal(
                    "§7" + VillagerIdentity.name(villager) + ": «" + phrase + "»"));
        }
    }

    /**
     * Stores a short-lived personal memory of a witnessed murder on every
     * currently loaded resident in the settlement. Residents outside the
     * killer's immediate range keep the memory and react if the player
     * approaches them later; no unloaded chunk is forced to load.
     */
    private void notifyVillagersOfMurder(ServerLevel level, VillageSavedData.Village village,
                                         ServerPlayer killer, Villager deceased,
                                         int reputationBeforeKilling) {
        if (village == null || killer == null || deceased == null) return;

        long now = level.getGameTime();
        AABB villageArea = new AABB(village.center()).inflate(80.0D, 24.0D, 80.0D);
        List<Villager> residents = level.getEntitiesOfClass(Villager.class, villageArea,
                resident -> resident.isAlive() && resident != deceased
                        && village.containsResident(resident.getUUID()));
        AABB incidentArea = deceased.getBoundingBox().inflate(32.0D, 16.0D, 32.0D);
        for (Villager witness : level.getEntitiesOfClass(Villager.class, incidentArea,
                resident -> resident.isAlive() && resident != deceased
                        && village.containsResident(resident.getUUID()))) {
            if (residents.stream().noneMatch(resident -> resident.getUUID().equals(witness.getUUID()))) {
                residents.add(witness);
            }
        }

        for (Villager resident : residents) {
            CompoundTag memory = resident.getPersistentData();
            memory.putUUID("vr_murder_fear_player", killer.getUUID());
            memory.putString("vr_murder_fear_village", village.id());
            memory.putInt("vr_murder_fear_reputation", Math.max(0, Math.min(100, reputationBeforeKilling)));
            memory.putLong("vr_murder_fear_until", now + VILLAGER_MURDER_FEAR_TICKS);
            memory.putLong("vr_murder_next_flee", now + level.random.nextInt(6));
            memory.putLong("vr_murder_next_speech", now + 30L + level.random.nextInt(70));
            memory.putBoolean("vr_murder_has_pleaded", false);
            VillagerConversation.interruptForWork(resident);
            resident.playSound(SoundEvents.VILLAGER_NO, 0.65F, 0.72F + level.random.nextFloat() * 0.18F);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    resident.getX(), resident.getY() + 1.0D, resident.getZ(),
                    2, 0.22D, 0.28D, 0.22D, 0.01D);
            resident.getLookControl().setLookAt(killer, 12.0F, 20.0F);
            if (resident.distanceToSqr(killer) <= VILLAGER_MURDER_FEAR_RADIUS_SQR) {
                memory.putLong("vr_murder_next_flee", now + 30L);
                fleeFromPlayer(resident, killer);
            }
        }

        String deceasedName = VillagerIdentity.name(deceased);
        String headline = "Жители стали свидетелями убийства " + deceasedName;
        String attitude = VillagerMurderReactionPolicy.mayBeTreatedAsAccident(reputationBeforeKilling)
                ? "До этого игрок пользовался доверием, поэтому некоторые жители надеются, что всё произошло случайно."
                : "Свидетели испугались игрока и считают его опасным.";
        dataSafeAddMurderNews(level, village, headline,
                killer.getGameProfile().getName() + " убил жителя " + deceasedName + ". "
                        + residents.size() + " жителей получили память об убийстве. "
                        + attitude + " В течение полутора минут они будут избегать убийцу, а при встрече могут высказать страх или возмущение.");

        level.playSound(null, deceased.blockPosition(), SoundEvents.VILLAGER_NO,
                net.minecraft.sounds.SoundSource.NEUTRAL, 0.9F, 0.72F);
        for (ServerPlayer listener : level.players()) {
            if (listener.isAlive() && listener.distanceToSqr(deceased) <= 128.0D * 128.0D) {
                listener.sendSystemMessage(Component.literal("§c⚠ Жители увидели, как " 
                        + killer.getGameProfile().getName() + " убил " + deceasedName
                        + ". Поселение охватила тревога."));
            }
        }
    }

    private void dataSafeAddMurderNews(ServerLevel level, VillageSavedData.Village village,
                                       String headline, String details) {
        VillageSavedData.get(level).addNews(village, headline, details);
    }

    /**
     * Residents run away while the killer is close and occasionally speak
     * directly to players nearby. The line tier is based on reputation before
     * the death penalty, so trusted players get shocked, doubtful reactions
     * rather than an instant switch to the hostile script.
     */
    private boolean processMurderFear(ServerLevel level, VillageSavedData.Village village,
                                      Villager villager) {
        CompoundTag memory = villager.getPersistentData();
        long now = level.getGameTime();
        long until = memory.getLong("vr_murder_fear_until");
        if (until <= 0L) return false;
        if (now >= until || !village.id().equals(memory.getString("vr_murder_fear_village"))) {
            memory.remove("vr_murder_fear_player");
            memory.remove("vr_murder_fear_village");
            memory.remove("vr_murder_fear_reputation");
            memory.remove("vr_murder_fear_until");
            memory.remove("vr_murder_next_flee");
            memory.remove("vr_murder_next_speech");
            memory.remove("vr_murder_has_pleaded");
            villager.setSprinting(false);
            return false;
        }
        if (!memory.hasUUID("vr_murder_fear_player")) return false;
        ServerPlayer killer = level.getServer().getPlayerList()
                .getPlayer(memory.getUUID("vr_murder_fear_player"));
        if (killer == null || !killer.isAlive() || killer.serverLevel() != level) return false;

        double distance = villager.distanceToSqr(killer);
        if (distance > VILLAGER_MURDER_FEAR_RADIUS_SQR) return false;

        villager.getLookControl().setLookAt(killer, 12.0F, 20.0F);
        if (now >= memory.getLong("vr_murder_next_flee")) {
            memory.putLong("vr_murder_next_flee", now + 30L);
            fleeFromPlayer(villager, killer);
        }

        if (!villager.isBaby() && now >= memory.getLong("vr_murder_next_speech")) {
            memory.putLong("vr_murder_next_speech", now + 160L + level.random.nextInt(101));
            int reputationBeforeKilling = memory.getInt("vr_murder_fear_reputation");
            // The first time a frightened resident speaks to the killer, they beg
            // to be spared. Later lines mix pleas with anger and shocked disbelief.
            boolean hasPleaded = memory.getBoolean("vr_murder_has_pleaded");
            boolean isPleading = !hasPleaded || level.random.nextInt(3) == 0;
            String reaction = isPleading
                    ? VillagerMurderReactionPolicy.pleadingReaction(
                            reputationBeforeKilling, level.random.nextInt(4))
                    : VillagerMurderReactionPolicy.reaction(
                            reputationBeforeKilling, level.random.nextInt(4));
            if (isPleading) memory.putBoolean("vr_murder_has_pleaded", true);
            Component speech = Component.literal("§c" + VillagerIdentity.name(villager)
                    + ": «" + reaction + "»");
            for (ServerPlayer listener : level.players()) {
                if (listener.isAlive() && (listener == killer
                        || listener.distanceToSqr(villager) <= 28.0D * 28.0D)) {
                    listener.sendSystemMessage(speech);
                }
            }
            villager.playSound(SoundEvents.VILLAGER_NO, 0.45F, 0.7F + level.random.nextFloat() * 0.2F);
        }

        if (villager.tickCount % 40 == 0) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                    1, 0.18D, 0.25D, 0.18D, 0.008D);
        }
        return true;
    }

    private void notifyVillagersOfLoss(ServerLevel level, VillageSavedData.Village village, Villager deceased) {
        // A miner can die far below ground, dozens of blocks from the village.
        // Mourning is therefore announced to the settlement, not only to entities
        // standing beside the death position.
        BlockPos villageCenter = village.center();
        AABB villageArea = new AABB(villageCenter).inflate(56.0D, 20.0D, 56.0D);
        List<Villager> mourners = level.getEntitiesOfClass(Villager.class, villageArea,
                resident -> resident.isAlive() && resident != deceased && !resident.isBaby()
                        && village.containsResident(resident.getUUID()));
        if (mourners.size() < 5) {
            List<Villager> nearbyMourners = level.getEntitiesOfClass(Villager.class,
                    deceased.getBoundingBox().inflate(22.0D, 8.0D, 22.0D),
                    resident -> resident.isAlive() && resident != deceased && !resident.isBaby()
                            && village.containsResident(resident.getUUID()));
            for (Villager resident : nearbyMourners) {
                if (!mourners.contains(resident)) mourners.add(resident);
            }
        }
        mourners.sort(Comparator.comparingDouble((Villager resident) ->
                resident.distanceToSqr(villageCenter.getX() + 0.5D,
                        villageCenter.getY() + 0.5D, villageCenter.getZ() + 0.5D)));
        for (int i = 0; i < Math.min(8, mourners.size()); i++) {
            Villager mourner = mourners.get(i);
            mourner.getPersistentData().putLong("vr_mourning_until", level.getGameTime() + 20L * 60L * 3L);
            mourner.getPersistentData().putLong("vr_mourning_next_effect", level.getGameTime() + 100L);
            mourner.getPersistentData().putString("vr_mourning_village", village.id());
            mourner.getLookControl().setLookAt(villageCenter.getX() + 0.5D,
                    villageCenter.getY() + 1.0D, villageCenter.getZ() + 0.5D, 8.0F, 20.0F);
            mourner.playSound(SoundEvents.VILLAGER_NO, 0.45F, 0.72F + level.random.nextFloat() * 0.12F);
            level.sendParticles(ParticleTypes.SOUL, mourner.getX(), mourner.getY() + 1.0D,
                    mourner.getZ(), 2, 0.18D, 0.25D, 0.18D, 0.005D);
        }

        String deceasedName = VillagerIdentity.name(deceased);
        boolean minerDied = VillageJobPolicy.MINER.equals(
                deceased.getPersistentData().getString("vr_job_role"));
        String announcement = minerDied
                ? "§c§lТрагедия в деревне! Шахтёр " + deceasedName
                    + " погиб в шахте. Жители собрались скорбеть."
                : "§c§lТрагедия в деревне! " + deceasedName
                    + " погиб. Жители собрались скорбеть.";
        level.playSound(null, villageCenter, SoundEvents.VILLAGER_NO, net.minecraft.sounds.SoundSource.NEUTRAL,
                1.0F, 0.8F);
        level.sendParticles(ParticleTypes.SOUL, villageCenter.getX() + 0.5D,
                villageCenter.getY() + 1.0D, villageCenter.getZ() + 0.5D,
                18, 3.0D, 1.0D, 3.0D, 0.02D);
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().distSqr(villageCenter) <= 128L * 128L) {
                player.displayClientMessage(Component.literal(announcement), false);
            }
        }
    }

    private ServerPlayer resolvePlayerAttacker(LivingDeathEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof ServerPlayer player) return player;
        Entity direct = event.getSource().getDirectEntity();
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer player) return player;
        return null;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        if (player.tickCount % 10 == 0) {
            updateExpulsionProgress(level, data, player);
            updateFindTargetMarker(level, player);
            LostDogQuestManager.tick(level, data, player);
        }
        if (player.tickCount % 40 != 0) return;
        VillageSavedData.Village village = data.findNearest(level.dimension(), player.blockPosition(), data.villageRadius());
        if (village != null && player.blockPosition().distSqr(village.center()) <= 48L * 48L) {
            rememberVisitedVillage(player, village);
        }
        String visitedVillages = visitedVillageSummary(player, data);
        if (village == null) {
            NetworkHandler.sendToPlayer(player, VillageSyncPacket.empty(data.villageRadius(), data.guardsEnabled(), data.eventsEnabled(),
                    data.restorationEnabled(), data.hudEnabled(), visitedVillages));
            return;
        }
        if (village.getReputation(player.getUUID()) == 0 && data.guardsEnabled()) {
            String reinforcementKey = "vr_zero_reinforcements_" + village.id();
            if (!player.getPersistentData().getBoolean(reinforcementKey)
                    && ensureZeroReputationReinforcements(level, data, village)) {
                player.getPersistentData().putBoolean(reinforcementKey, true);
            }
        }
        processVillageOrder(level, data, village, player);
        String news = String.join("\n", village.latestNews().stream().limit(8).toList());
        String residents = String.join("\n", village.residentSummaries(30));
        String history = String.join("\n", village.reputationHistory(player.getUUID(), 6));
        String stocks = village.stockSummary();
        String warehouse = village.warehouseSummary();
        String orderSummary = "";
        CompoundTag orderTag = player.getPersistentData();
        if (village.id().equals(orderTag.getString("vr_order_village"))
                && "find".equals(orderTag.getString("vr_order_type"))
                && orderTag.hasUUID("vr_order_target")) {
            orderSummary = "Задание: найти жителя"
                    + "\nИмя: " + orderTag.getString("vr_order_target_name")
                    + "\nПодойди к нему — над ним появится красная метка"
                    + "\nНажми ПКМ по нужному жителю"
                    + "\nНаграда: +" + Math.max(1, orderTag.getInt("vr_order_reward")) + " репутации";
        } else if (village.id().equals(orderTag.getString("vr_order_village"))
                && "dog".equals(orderTag.getString("vr_order_type"))
                && orderTag.hasUUID("vr_order_dog")) {
            long daysLeft = Math.max(0L, orderTag.getLong("vr_order_expire_day")
                    - level.getDayTime() / 24000L);
            orderSummary = "Задание: найти пропавшую собаку"
                    + "\nКличка: " + orderTag.getString("vr_order_dog_name")
                    + "\nХозяин: " + orderTag.getString("vr_order_giver_name")
                    + (orderTag.getBoolean("vr_order_dog_found")
                        ? "\nСобака найдена. Вернись вместе с ней к хозяину."
                        : "\nИсследуй окрестности деревни и найди собаку сам.")
                    + "\nНаграда: +" + Math.max(1, orderTag.getInt("vr_order_reward")) + " репутации"
                    + "\nОсталось: " + daysLeft + " игровых дн.";
        } else if (village.id().equals(orderTag.getString("vr_order_village"))
                && !orderTag.getString("vr_order_item").isEmpty()) {
            String orderItem = orderTag.getString("vr_order_item");
            int orderAmount = Math.max(1, orderTag.getInt("vr_order_amount"));
            int orderReward = orderTag.contains("vr_order_reward")
                    ? Math.max(1, orderTag.getInt("vr_order_reward")) : 5;
            long daysLeft = Math.max(0L, orderTag.getLong("vr_order_expire_day") - level.getDayTime() / 24000L);
            int orderTier = orderTag.contains("vr_order_tier") ? orderTag.getInt("vr_order_tier")
                    : VillageQuestDifficulty.tierFor(village.getReputation(player.getUUID()));
            String category = orderTag.getString("vr_order_category");
            if (category.isBlank()) category = "Поставка для деревни";
            String rewardItem = orderTag.getString("vr_order_reward_item");
            if (rewardItem.isBlank()) rewardItem = "minecraft:bread"; // compatibility with orders from older worlds
            int rewardAmount = orderTag.contains("vr_order_reward_amount")
                    ? Math.max(1, Math.min(64, orderTag.getInt("vr_order_reward_amount"))) : 4;
            orderSummary = category
                    + "\nПринеси: " + orderAmount + " × " + orderItemName(orderItem)
                    + "\nНаграда: " + rewardAmount + " × " + orderItemName(rewardItem)
                    + " и +" + orderReward + " репутации"
                    + "\nОсталось: " + daysLeft + " игровых дн."
                    + "\nСдача: Shift + ПКМ по взрослому жителю";
        }
        if (news.length() > 500) news = news.substring(0, 500);
        if (residents.length() > 7900) residents = residents.substring(0, 7900);
        if (history.length() > 500) history = history.substring(0, 500);
        int guardCount = level.getEntitiesOfClass(GuardEntity.class,
                new AABB(village.center()).inflate(72.0D, 24.0D, 72.0D),
                guard -> guard.isAlive()
                        && village.id().equals(guard.getPersistentData().getString("vr_village_id"))).size();
        NetworkHandler.sendToPlayer(player, new VillageSyncPacket(true, village.id(),
                village.getReputation(player.getUUID()), village.population(), guardCount, village.mayorName(),
                village.relationshipCount(), village.familyLinkCount(), village.food(), village.wealth(),
                village.safety(), village.wellbeing(), data.villageRadius(), news, residents, history, stocks, warehouse,
                orderSummary, visitedVillages,
                data.guardsEnabled(), data.eventsEnabled(), data.restorationEnabled(), data.hudEnabled()));
    }

    private void updateFindTargetMarker(ServerLevel level, ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        if (!"find".equals(tag.getString("vr_order_type"))
                || !tag.hasUUID("vr_order_target")) return;

        long day = level.getDayTime() / 24000L;
        if (day > tag.getLong("vr_order_expire_day")) {
            clearVillageOrder(level, tag);
            player.displayClientMessage(Component.literal("§7Задание на поиск жителя просрочено."), true);
            return;
        }

        Entity targetEntity = level.getEntity(tag.getUUID("vr_order_target"));
        if (!(targetEntity instanceof Villager target) || !target.isAlive()) return;
        if (player.distanceToSqr(target) > 24.0D * 24.0D
                || !player.hasLineOfSight(target)) return;

        level.sendParticles(player, FIND_TARGET_DUST, true,
                target.getX(), target.getY() + target.getBbHeight() + 0.35D, target.getZ(),
                5, 0.24D, 0.18D, 0.24D, 0.01D);
    }

    private void rememberVisitedVillage(ServerPlayer player, VillageSavedData.Village village) {
        CompoundTag tag = player.getPersistentData();
        ListTag visited = tag.getList("vr_visited_villages", Tag.TAG_STRING);
        String id = village.id();
        for (int i = 0; i < visited.size(); i++) {
            if (id.equals(visited.getString(i))) return;
        }
        visited.add(StringTag.valueOf(id));
        while (visited.size() > 100) visited.remove(0);
        tag.put("vr_visited_villages", visited);
    }

    private String visitedVillageSummary(ServerPlayer player, VillageSavedData data) {
        ListTag visited = player.getPersistentData().getList("vr_visited_villages", Tag.TAG_STRING);
        List<String> entries = new ArrayList<>();
        int start = Math.max(0, visited.size() - 30);
        for (int i = start; i < visited.size(); i++) {
            VillageSavedData.Village village = data.getVillage(visited.getString(i));
            if (village == null) continue;
            BlockPos center = village.center();
            int score = village.getReputation(player.getUUID());
            entries.add(village.id() + "|" + village.dimension() + "|" + center.getX()
                    + "|" + center.getZ() + "|" + score);
        }
        return String.join("\n", entries);
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        long gameTime = level.getGameTime();
        VillageSavedData data = VillageSavedData.get(level);

        if (level.dimension() == Level.OVERWORLD) {
            Map<UUID, VillageSavedData.Village> trackedVillages = new HashMap<>();
            Map<UUID, Integer> previousScores = new HashMap<>();
            for (ServerPlayer online : level.players()) {
                VillageSavedData.Village nearby = data.findNearest(
                        level.dimension(), online.blockPosition(), data.villageRadius());
                if (nearby != null) {
                    trackedVillages.put(online.getUUID(), nearby);
                    previousScores.put(online.getUUID(), nearby.getReputation(online.getUUID()));
                }
            }

            data.processForgiveness(gameTime, ModConfig.FORGIVENESS_INTERVAL_TICKS);

            for (ServerPlayer online : level.players()) {
                VillageSavedData.Village nearby = trackedVillages.get(online.getUUID());
                Integer previous = previousScores.get(online.getUUID());
                if (nearby == null || previous == null) continue;
                int current = nearby.getReputation(online.getUUID());
                if (current > previous) {
                    ReputationFeedback.show(level, online, current - previous, current,
                            "Жители постепенно простили тебя");
                }
            }
        }
        long timeOfDay = Math.floorMod(level.getDayTime(), 24000L);
        // Daily economy and settlement news are processed during the village meeting period,
        // not at midnight when residents are expected to sleep.
        if (gameTime % 100L == 0L && timeOfDay >= 9000L && timeOfDay < 11000L) {
            runDailyEvents(level, data);
        }
        // Informal resident gatherings happen later during leisure time.
        if (gameTime % 200L == 0L && timeOfDay >= 12000L && timeOfDay < 18000L) {
            runSocialGatherings(level, data);
        }
        if (gameTime % 200L != 0L) return;
        if (data.restorationEnabled()) VillageRepairManager.process(level, data);
    }

    private void alertVillageOfZombie(ServerLevel level, VillageSavedData data, Zombie zombie) {
        VillageSavedData.Village village = data.findNearest(level.dimension(), zombie.blockPosition(), 64);
        if (village == null || !isWithinVillageCenter(zombie, village, 40.0D)) return;

        long now = level.getGameTime();
        String key = level.dimension().location() + ":" + village.id();
        if (now < alarmCooldowns.getOrDefault(key, 0L)) return;
        alarmCooldowns.put(key, now + ZOMBIE_ALARM_COOLDOWN_TICKS);

        GuardEntity responder = null;
        BlockPos bell = null;
        if (data.guardsEnabled()) {
            ensureGuards(level, data, village);

            AABB guardArea = new AABB(zombie.blockPosition()).inflate(64.0D, 32.0D, 64.0D);
            // A zombie buried underground must not summon guards through solid terrain.
            // Only a guard with direct sight and a small height difference can respond.
            List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, guardArea,
                    candidate -> candidate.isAlive()
                            && village.id().equals(candidate.getPersistentData().getString("vr_village_id"))
                            && candidate.distanceToSqr(zombie) <= MAX_GUARD_CHASE_DISTANCE_SQR
                            && Math.abs(candidate.getY() - zombie.getY()) <= 5.0D
                            && candidate.hasLineOfSight(zombie));
            responder = guards.stream()
                    .filter(candidate -> {
                        CompoundTag tag = candidate.getPersistentData();
                        return !tag.hasUUID("vr_alarm_target")
                                && !tag.hasUUID("vr_pursuit_target")
                                && !tag.hasUUID("vr_zero_target")
                                && !tag.hasUUID("vr_expel_target")
                                && !tag.hasUUID("vr_retaliation_target");
                    })
                    .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(zombie)))
                    .orElseGet(() -> guards.stream()
                            .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(zombie)))
                            .orElse(null));

            if (responder != null) {
                AABB bellSearch = new AABB(village.center()).inflate(32.0D, 10.0D, 32.0D);
                bell = BlockPos.betweenClosedStream(bellSearch)
                        // betweenClosedStream reuses a MutableBlockPos; copy candidates before retaining one.
                        .map(BlockPos::immutable)
                        .filter(pos -> level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.BELL))
                        .min(Comparator.comparingDouble(pos -> pos.distToCenterSqr(
                                village.center().getX() + 0.5D, village.center().getY() + 0.5D,
                                village.center().getZ() + 0.5D)))
                        .orElse(null);

                CompoundTag tag = responder.getPersistentData();
                // Give this alarm priority over any previous guard order, but do not modify other guards.
                tag.remove("vr_retaliation_target");
                tag.remove("vr_retaliation_until");
                tag.remove("vr_retaliation_village");
                tag.remove("vr_pursuit_target");
                tag.remove("vr_pursuit_until");
                tag.remove("vr_pursuit_village");
                tag.remove("vr_zero_target");
                tag.remove("vr_zero_target_village");
                tag.remove("vr_expel_target");
                tag.remove("vr_expel_village");
                responder.getNavigation().stop();
                tag.putUUID("vr_alarm_target", zombie.getUUID());
                tag.putLong("vr_alarm_until", now + ZOMBIE_RESPONSE_TICKS);
                tag.putLong("vr_next_path_refresh", 0L);
                tag.putBoolean("vr_alarm_ring_pending", bell != null);
                if (bell != null) {
                    tag.putLong("vr_alarm_bell_pos", bell.asLong());
                } else {
                    tag.remove("vr_alarm_bell_pos");
                }
            }
        }

        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(40.0D, 12.0D, 40.0D), Villager::isAlive);
        for (Villager resident : residents) {
            resident.getPersistentData().putLong("vr_shelter_until", now + 300L);
            resident.getPersistentData().putLong("vr_shelter_next_path", now);
            resident.playSound(SoundEvents.VILLAGER_NO, 0.45F, 0.8F);
        }

        boolean willRing = responder != null && bell != null;
        String news = willRing
                ? "Зомби замечен рядом с деревней — один страж подал тревогу и вступил в бой"
                : responder != null
                    ? "Зомби замечен рядом с деревней — страж отправился на помощь"
                    : "Зомби замечен рядом с деревней! Жители подняли тревогу";
        data.addNews(village, news);

        for (ServerPlayer player : level.players()) {
            if (isWithinVillageCenter(player, village, 64.0D)) {
                String message = willRing
                        ? "§c⚠ ТРЕВОГА! Один страж звонит в колокол и идёт сражаться с зомби!"
                        : responder != null
                            ? "§c⚠ ТРЕВОГА! Страж отправился сражаться с зомби!"
                            : "§c⚠ Зомби рядом с деревней! Жители подняли тревогу!";
                player.displayClientMessage(Component.literal(message), false);
            }
        }
    }

    private void clearZombieAlarm(GuardEntity guard) {
        CompoundTag tag = guard.getPersistentData();
        tag.remove("vr_alarm_target");
        tag.remove("vr_alarm_until");
        tag.remove("vr_alarm_ring_pending");
        tag.remove("vr_alarm_bell_pos");
        guard.getNavigation().stop();
    }

    private boolean guideVillagerToShelter(ServerLevel level, Villager villager) {
        long now = level.getGameTime();
        long shelterUntil = villager.getPersistentData().getLong("vr_shelter_until");
        if (shelterUntil <= now) {
            villager.getPersistentData().remove("vr_shelter_until");
            villager.getPersistentData().remove("vr_shelter_next_path");
            return false;
        }

        long nextPath = villager.getPersistentData().getLong("vr_shelter_next_path");
        if (now >= nextPath) {
            villager.getPersistentData().putLong("vr_shelter_next_path", now + 60L);
            Optional<BlockPos> home = level.getPoiManager().findClosest(
                    holder -> holder.is(PoiTypes.HOME), villager.blockPosition(), 32, PoiManager.Occupancy.ANY);
            if (home.isPresent()) {
                BlockPos bed = home.get();
                villager.getNavigation().moveTo(bed.getX() + 0.5D, bed.getY(), bed.getZ() + 0.5D, 1.15D);
            } else {
                List<Zombie> threats = level.getEntitiesOfClass(Zombie.class,
                        villager.getBoundingBox().inflate(24.0D), Zombie::isAlive);
                Zombie nearest = threats.stream().min(Comparator.comparingDouble(villager::distanceToSqr)).orElse(null);
                if (nearest != null) {
                    double dx = villager.getX() - nearest.getX();
                    double dz = villager.getZ() - nearest.getZ();
                    double length = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
                    villager.getNavigation().moveTo(villager.getX() + dx / length * 10.0D,
                            villager.getY(), villager.getZ() + dz / length * 10.0D, 1.2D);
                }
            }
        }
        return true;
    }

    private boolean isWithinVillageCenter(LivingEntity entity, VillageSavedData.Village village, double radius) {
        double dx = entity.getX() - (village.center().getX() + 0.5D);
        double dy = entity.getY() - (village.center().getY() + 0.5D);
        double dz = entity.getZ() - (village.center().getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    private void maybeSpawnExtraResident(ServerLevel level, VillageSavedData data,
                                         VillageSavedData.Village village) {
        String key = level.dimension().location() + ":" + village.id();
        long now = level.getGameTime();
        // Recheck every five in-game minutes. Growth is still batched to avoid
        // creating a large burst of villagers in one tick.
        if (now - residentCheckTicks.getOrDefault(key,
                now - VillageGrowthPolicy.RESIDENT_CHECK_INTERVAL_TICKS)
                < VillageGrowthPolicy.RESIDENT_CHECK_INTERVAL_TICKS) return;
        residentCheckTicks.put(key, now);

        // Add one authentic vanilla building at a time; progress is saved per village.
        VillageExpansionManager.tryExpand(level, data, village);

        long beds = level.getPoiManager().getInRange(holder -> holder.is(PoiTypes.HOME),
                village.center(), 96, PoiManager.Occupancy.ANY).count();
        if (beds <= 0) return;

        long villagePoints = level.getPoiManager().getInRange(holder -> holder.is(PoiTypeTags.VILLAGE),
                village.center(), 96, PoiManager.Occupancy.ANY).count();
        boolean largeVillage = beds >= 18 || villagePoints >= 24
                || village.expandedBuildingCount() >= 4;
        // A village should become a believable settlement, not an endless crowd.
        int targetPopulation = VillageGrowthPolicy.targetPopulation(largeVillage);
        if (village.population() >= targetPopulation) return;

        int created = 0;
        while (created < VillageGrowthPolicy.MAX_RESIDENTS_PER_CHECK
                && village.population() < targetPopulation) {
            BlockPos spawnPos = findResidentSpawnPosition(level, village.center());
            if (spawnPos == null) break;

            Villager newcomer = EntityType.VILLAGER.create(level);
            if (newcomer == null) break;
            newcomer.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            newcomer.getPersistentData().putBoolean("vr_extra_resident", true);
            newcomer.setVillagerData(newcomer.getVillagerData()
                    .setProfession(extraResidentProfession(village.population())));
            newcomer.setPersistenceRequired();
            VillagerPersonality.initialize(newcomer);
            VillagerIdentity.initialize(newcomer);
            VillagerLifecycle.initialize(newcomer, now);

            if (!level.addFreshEntity(newcomer)) {
                newcomer.discard();
                break;
            }
            data.registerVillager(level, newcomer);
            newcomer.getPersistentData().putBoolean("vr_village_registered", true);
            created++;
        }

        if (created > 0) {
            data.addNews(village, created == 1
                    ? "В деревне поселился новый житель"
                    : "В деревне появились новые жители");
            village.adjustEconomy(created, created, 0, created);
            data.markChanged();
        }
    }

    private VillagerProfession extraResidentProfession(int residentIndex) {
        VillagerProfession[] professions = {
                VillagerProfession.FARMER,
                VillagerProfession.FISHERMAN,
                VillagerProfession.SHEPHERD,
                VillagerProfession.FLETCHER,
                VillagerProfession.ARMORER,
                VillagerProfession.WEAPONSMITH,
                VillagerProfession.TOOLSMITH,
                VillagerProfession.BUTCHER,
                VillagerProfession.LEATHERWORKER,
                VillagerProfession.MASON,
                VillagerProfession.LIBRARIAN,
                VillagerProfession.CARTOGRAPHER,
                VillagerProfession.CLERIC
        };
        return professions[Math.floorMod(residentIndex, professions.length)];
    }

    private BlockPos findResidentSpawnPosition(ServerLevel level, BlockPos center) {
        for (int attempt = 0; attempt < 36; attempt++) {
            int x = center.getX() + level.random.nextInt(113) - 56;
            int z = center.getZ() + level.random.nextInt(113) - 56;
            BlockPos column = new BlockPos(x, center.getY(), z);
            // Do not force-load terrain just to populate a village.
            if (!level.hasChunkAt(column)) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!level.hasChunkAt(surface) || surface.getY() <= level.getMinBuildHeight()
                    || surface.getY() >= level.getMaxBuildHeight() - 1) continue;
            if (!level.getBlockState(surface).isAir()
                    || !level.getFluidState(surface).isEmpty()
                    || !level.getBlockState(surface.below()).isSolid()) continue;
            AABB spawnBox = new AABB(surface.getX() + 0.1D, surface.getY(), surface.getZ() + 0.1D,
                    surface.getX() + 0.9D, surface.getY() + 1.95D, surface.getZ() + 0.9D);
            if (!level.getEntitiesOfClass(Villager.class, spawnBox.inflate(0.15D)).isEmpty()) continue;
            return surface;
        }
        return null;
    }

    private boolean ensureZeroReputationReinforcements(ServerLevel level, VillageSavedData data,
                                                        VillageSavedData.Village village) {
        AABB area = new AABB(village.center()).inflate(72.0D, 24.0D, 72.0D);
        boolean hasExtraGolem = !level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class,
                area, golem -> village.id().equals(golem.getPersistentData().getString("vr_zero_guard_village"))).isEmpty();
        boolean hasExtraGuard = !level.getEntitiesOfClass(GuardEntity.class, area,
                guard -> village.id().equals(guard.getPersistentData().getString("vr_zero_guard_village"))).isEmpty();
        boolean spawnedAny = false;
        boolean golemReady = hasExtraGolem;
        boolean guardReady = hasExtraGuard;

        if (!hasExtraGolem) {
            BlockPos pos = findGuardSpawnPosition(level, village.center());
            if (pos != null) {
                net.minecraft.world.entity.animal.IronGolem golem =
                        EntityType.IRON_GOLEM.create(level);
                if (golem != null) {
                    golem.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
                    golem.getPersistentData().putString("vr_zero_guard_village", village.id());
                    golem.setPersistenceRequired();
                    if (level.addFreshEntity(golem)) {
                        spawnedAny = true;
                        golemReady = true;
                    }
                }
            }
        }

        if (!hasExtraGuard) {
            BlockPos pos = findGuardSpawnPosition(level, village.center());
            if (pos != null) {
                GuardEntity guard = ModEntities.VILLAGE_GUARD.get().create(level);
                if (guard != null) {
                    guard.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                            level.random.nextFloat() * 360.0F, 0.0F);
                    guard.setHealth(guard.getMaxHealth());
                    guard.getPersistentData().putBoolean("vr_guard_health_scaled", true);
                    guard.getPersistentData().putBoolean("vr_zero_reinforcement", true);
                    guard.getPersistentData().putString("vr_zero_guard_village", village.id());
                    guard.getPersistentData().putString("vr_village_id", village.id());
                    guard.getPersistentData().putString("vr_guard_role", "swordsman");
                    guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                    guard.setCustomName(Component.translatable("entity.village_reputation.guard"));
                    guard.setCustomNameVisible(true);
                    guard.setPersistenceRequired();
                    if (level.addFreshEntity(guard)) {
                        spawnedAny = true;
                        guardReady = true;
                    }
                }
            }
        }
        if (spawnedAny) {
            data.addNews(village, "Из-за вражды с игроком деревня усилила оборону");
            data.markChanged();
        }
        return golemReady && guardReady;
    }

    private void processVillageOrder(ServerLevel level, VillageSavedData data,
                                     VillageSavedData.Village village, ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        long day = level.getDayTime() / 24000L;
        String orderVillage = tag.getString("vr_order_village");
        if (!orderVillage.isEmpty() && !orderVillage.equals(village.id())) return;

        if (!orderVillage.isEmpty() && day > tag.getLong("vr_order_expire_day")) {
            clearVillageOrder(level, tag);
            player.displayClientMessage(Component.literal("§7Заказ деревни просрочен. Новый появится позже."), true);
            orderVillage = "";
        }

        if (orderVillage.isEmpty() && day >= tag.getLong("vr_order_next_day")) {
            int reputation = village.getReputation(player.getUUID());
            List<Villager> possibleTargets = level.getEntitiesOfClass(Villager.class,
                    new AABB(village.center()).inflate(48.0D, 16.0D, 48.0D),
                    resident -> resident.isAlive() && !resident.isBaby()
                            && village.containsResident(resident.getUUID()));
            int questRoll = level.random.nextInt(10);
            if (!possibleTargets.isEmpty() && questRoll < 2) {
                Villager target = possibleTargets.get(level.random.nextInt(possibleTargets.size()));
                VillagerIdentity.initialize(target);
                int deadline = Math.max(2, VillageQuestDifficulty.deadlineDays(reputation));
                int cooldown = VillageQuestDifficulty.cooldownDays(reputation);
                tag.putString("vr_order_village", village.id());
                tag.putString("vr_order_type", "find");
                tag.putUUID("vr_order_target", target.getUUID());
                tag.putString("vr_order_target_name", VillagerIdentity.name(target));
                tag.putInt("vr_order_reward", 5);
                tag.putLong("vr_order_expire_day", day + deadline);
                tag.putLong("vr_order_next_day", day + cooldown);
                tag.putInt("vr_order_tier", VillageQuestDifficulty.tierFor(reputation));
                player.displayClientMessage(Component.literal("§e🔎 Задание деревни: найди жителя "
                        + VillagerIdentity.name(target) + ". Подойди поближе — над ним появится красная метка, "
                        + "затем нажми ПКМ по нему. Награда: +5 репутации. Срок: " + deadline + " игровых дн."), false);
                data.addNews(village, "Жители попросили игрока найти " + VillagerIdentity.name(target));
                return;
            }
            if (questRoll == 2 && LostDogQuestManager.tryStart(level, data, village, player, reputation)) {
                return;
            }

            VillageQuestDifficulty.Contract[] contracts = VillageQuestDifficulty.contractsFor(reputation);
            String previousContract = tag.getString("vr_order_last_contract");
            int choice = level.random.nextInt(contracts.length);
            // Do not hand out the exact same contract twice in a row when the tier has alternatives.
            if (contracts.length > 1 && contracts[choice].key().equals(previousContract)) {
                choice = (choice + 1 + level.random.nextInt(contracts.length - 1)) % contracts.length;
            }
            VillageQuestDifficulty.Contract contract = contracts[choice];
            int deadline = VillageQuestDifficulty.deadlineDays(reputation);
            int cooldown = VillageQuestDifficulty.cooldownDays(reputation);

            tag.putString("vr_order_village", village.id());
            tag.putString("vr_order_type", "items");
            tag.putString("vr_order_category", contract.category());
            tag.putString("vr_order_item", contract.itemId());
            tag.putInt("vr_order_amount", contract.amount());
            tag.putInt("vr_order_reward", contract.reputationReward());
            tag.putString("vr_order_reward_item", contract.rewardItemId());
            tag.putInt("vr_order_reward_amount", contract.rewardAmount());
            tag.putString("vr_order_last_contract", contract.key());
            tag.putLong("vr_order_expire_day", day + deadline);
            tag.putLong("vr_order_next_day", day + cooldown);
            tag.putInt("vr_order_tier", VillageQuestDifficulty.tierFor(reputation));
            orderVillage = village.id();
            player.displayClientMessage(Component.literal("§e📜 " + VillageQuestDifficulty.tierName(reputation)
                    + " · " + contract.category() + ": принеси " + contract.amount() + " × "
                    + orderItemName(contract.itemId()) + ". Награда: " + contract.rewardAmount()
                    + " × " + orderItemName(contract.rewardItemId()) + " и +" + contract.reputationReward()
                    + " репутации. Срок: " + deadline + " игровых дн."
                    + " Сдача: Shift + ПКМ по взрослому жителю."), false);
            data.addNews(village, "Жители выдали контракт «" + contract.category() + "» на "
                    + contract.amount() + " × " + orderItemName(contract.itemId()));
        }
    }

    private String orderItemName(String itemId) {
        return switch (itemId) {
            case "minecraft:bread" -> "хлеба";
            case "minecraft:oak_planks" -> "дубовых досок";
            case "minecraft:iron_ingot" -> "железных слитков";
            case "minecraft:iron_nugget" -> "железных самородков";
            case "minecraft:carrot" -> "моркови";
            case "minecraft:torch" -> "факелов";
            case "minecraft:coal" -> "угля";
            case "minecraft:wheat" -> "пшеницы";
            case "minecraft:potato" -> "картофеля";
            case "minecraft:baked_potato" -> "печёного картофеля";
            case "minecraft:cobblestone" -> "булыжника";
            case "minecraft:gold_ingot" -> "золотых слитков";
            case "minecraft:gold_block" -> "золотых блоков";
            case "minecraft:cooked_beef" -> "жареной говядины";
            case "minecraft:cooked_porkchop" -> "жареной свинины";
            case "minecraft:cooked_chicken" -> "жареной курицы";
            case "minecraft:white_wool" -> "белой шерсти";
            case "minecraft:leather" -> "кожи";
            case "minecraft:arrow" -> "стрел";
            case "minecraft:glass" -> "стекла";
            case "minecraft:lantern" -> "фонарей";
            case "minecraft:bookshelf" -> "книжных полок";
            case "minecraft:book" -> "книг";
            case "minecraft:diamond" -> "алмазов";
            case "minecraft:emerald" -> "изумрудов";
            case "minecraft:obsidian" -> "обсидиана";
            case "minecraft:crying_obsidian" -> "плачущего обсидиана";
            case "minecraft:ender_pearl" -> "жемчуга Края";
            case "minecraft:iron_block" -> "железных блоков";
            case "minecraft:golden_carrot" -> "золотой моркови";
            case "minecraft:golden_apple" -> "золотых яблок";
            case "minecraft:enchanted_book" -> "зачарованных книг";
            case "minecraft:netherite_ingot" -> "незеритовых слитков";
            case "minecraft:netherite_scrap" -> "незеритового лома";
            case "minecraft:blaze_rod" -> "огненных стержней";
            case "minecraft:crossbow" -> "арбалетов";
            default -> itemId;
        };
    }

    private void clearVillageOrder(ServerLevel level, CompoundTag tag) {
        LostDogQuestManager.cancel(level, tag);
        tag.remove("vr_order_village");
        tag.remove("vr_order_type");
        tag.remove("vr_order_target");
        tag.remove("vr_order_target_name");
        tag.remove("vr_order_item");
        tag.remove("vr_order_amount");
        tag.remove("vr_order_reward");
        tag.remove("vr_order_category");
        tag.remove("vr_order_reward_item");
        tag.remove("vr_order_reward_amount");
        tag.remove("vr_order_expire_day");
        tag.remove("vr_order_tier");
        tag.remove("vr_order_dog");
        tag.remove("vr_order_dog_name");
        tag.remove("vr_order_giver");
        tag.remove("vr_order_giver_name");
        tag.remove("vr_order_dog_found");
    }

    @SubscribeEvent
    public void onLostDogInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof Wolf wolf)
                || player.level().isClientSide
                || event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = player.serverLevel();
        if (LostDogQuestManager.onDogInteract(level, VillageSavedData.get(level), player, wolf)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public void onVillagerOrderDelivery(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof Villager villager)
                || player.level().isClientSide
                || event.getHand() != InteractionHand.MAIN_HAND
                || villager.isBaby()) return;

        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.Village village = data.villageForVillager(villager);
        if (village == null) village = data.findNearest(
                level.dimension(), villager.blockPosition(), data.villageRadius());
        if (village == null) return;

        CompoundTag tag = player.getPersistentData();
        VillagerIdentity.initialize(villager);
        String greetingKey = "vr_interaction_greeted_" + player.getUUID();
        CompoundTag villagerTag = villager.getPersistentData();
        if (!villagerTag.getBoolean(greetingKey)) {
            if (sendVillagerDialogue(level, villager, player,
                    village.getReputation(player.getUUID()), "greeting", 20L * 45L)) {
                villagerTag.putBoolean(greetingKey, true);
            }
        }

        // Permit purchase takes priority over unrelated active orders when the player
        // crouch-clicks the mayor. The exact resident requested by a find-person task
        // remains interactable so that quest can still be completed normally.
        boolean isActiveFindTarget = "find".equals(tag.getString("vr_order_type"))
                && tag.hasUUID("vr_order_target")
                && villager.getUUID().equals(tag.getUUID("vr_order_target"));
        if (player.isCrouching() && village.isMayor(villager.getUUID()) && !isActiveFindTarget) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            commissionMayorHouse(level, data, village, player, villager);
            return;
        }

        if ("dog".equals(tag.getString("vr_order_type"))
                && village.id().equals(tag.getString("vr_order_village"))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            player.displayClientMessage(Component.literal("§eНайди собаку "
                    + tag.getString("vr_order_dog_name") + " и приведи её к "
                    + tag.getString("vr_order_giver_name") + "."), true);
            return;
        }

        // A person-search assignment is completed by right-clicking the exact resident.
        if ("find".equals(tag.getString("vr_order_type"))
                && village.id().equals(tag.getString("vr_order_village"))
                && tag.hasUUID("vr_order_target")
                && villager.getUUID().equals(tag.getUUID("vr_order_target"))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            completeFindPersonQuest(level, data, village, player, villager);
            return;
        }

        if (!player.isCrouching()) {
            // Ordinary right-click starts a real conversation instead of silently
            // opening the vanilla trade screen. Trading remains available as a dialogue choice.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            VillagerConversation.open(player, villager, village);
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        // A pending village-wide search requires the player to locate its named target.
        if ("find".equals(tag.getString("vr_order_type"))
                && village.id().equals(tag.getString("vr_order_village"))) {
            player.displayClientMessage(Component.literal("§eСначала найди жителя "
                    + tag.getString("vr_order_target_name") + " и нажми ПКМ по нему."), true);
            return;
        }

        // Preserve the existing village supply quest: Shift + right-click any adult resident to deliver.
        if (village.id().equals(tag.getString("vr_order_village"))
                && !tag.getString("vr_order_item").isEmpty()) {
            deliverVillageSupplyOrder(level, data, village, player, villager, tag);
            return;
        }

        handleVillagerExchangeRequest(level, data, village, player, villager);
    }

    private void completeFindPersonQuest(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village village,
                                          ServerPlayer player, Villager target) {
        CompoundTag tag = player.getPersistentData();
        int reward = Math.max(1, Math.min(10, tag.getInt("vr_order_reward")));
        ReputationFeedback.change(level, data, village, player.getUUID(), player, reward,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                "Найден житель по просьбе деревни");
        VillageAchievements.recordVillageQuestCompletion(player, village.id(), "find_order");
        VillagerPersonality.remember(target, player.getUUID(), 8);
        target.getLookControl().setLookAt(player, 10.0F, 20.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY() + 1.0D,
                target.getZ(), 10, 0.35D, 0.4D, 0.35D, 0.02D);
        level.sendParticles(ParticleTypes.HEART, target.getX(), target.getY() + 1.1D,
                target.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.02D);
        target.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.75F, 1.08F);
        data.addNews(village, "Игрок нашёл жителя " + VillagerIdentity.name(target));
        player.displayClientMessage(Component.literal("§a✓ Ты нашёл " + VillagerIdentity.name(target)
                + "! +" + reward + " репутации."), false);
        clearVillageOrder(level, tag);
        data.markChanged();
    }

    private void deliverVillageSupplyOrder(ServerLevel level, VillageSavedData data,
                                            VillageSavedData.Village village, ServerPlayer player,
                                            Villager villager, CompoundTag tag) {
        long day = level.getDayTime() / 24000L;
        if (day > tag.getLong("vr_order_expire_day")) {
            clearVillageOrder(level, tag);
            player.displayClientMessage(Component.literal("§7Срок заказа истёк. Новый появится позже."), false);
            return;
        }

        String itemId = tag.getString("vr_order_item");
        ResourceLocation resource = ResourceLocation.tryParse(itemId);
        if (resource == null) return;
        Item requested = BuiltInRegistries.ITEM.get(resource);
        if (requested == Items.AIR) return;
        int amount = Math.max(1, tag.getInt("vr_order_amount"));
        int available = countInventoryItem(player, requested);
        if (available < amount) {
            player.displayClientMessage(Component.literal("§eДля заказа нужно ещё "
                    + (amount - available) + " × " + orderItemName(itemId) + "."), false);
            return;
        }

        consumeInventoryItem(player, requested, amount);
        int reward = tag.contains("vr_order_reward")
                ? Math.max(1, Math.min(15, tag.getInt("vr_order_reward"))) : 5;
        String rewardItemId = tag.getString("vr_order_reward_item");
        if (rewardItemId.isBlank()) rewardItemId = "minecraft:bread"; // old active orders remain completable
        ResourceLocation rewardResource = ResourceLocation.tryParse(rewardItemId);
        Item rewardItem = rewardResource == null ? Items.AIR : BuiltInRegistries.ITEM.get(rewardResource);
        int rewardAmount = tag.contains("vr_order_reward_amount")
                ? Math.max(1, Math.min(64, tag.getInt("vr_order_reward_amount"))) : 4;
        village.addStock(itemId, amount);
        village.adjustEconomy(3, 2, 1, 3);
        ReputationFeedback.change(level, data, village, player.getUUID(), player, reward,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS, "Выполнен заказ деревни");
        VillageAchievements.recordVillageQuestCompletion(player, village.id(), "supply_order");
        if (rewardItem != Items.AIR) {
            ItemStack rewardStack = new ItemStack(rewardItem, rewardAmount);
            if (!player.getInventory().add(rewardStack) && !rewardStack.isEmpty()) {
                player.drop(rewardStack, false);
            }
        }
        VillagerPersonality.remember(villager, player.getUUID(), 8);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 8, 0.35D, 0.4D, 0.35D, 0.02D);
        String category = tag.getString("vr_order_category");
        if (category.isBlank()) category = "Поставка для деревни";
        data.addNews(village, "Игрок выполнил контракт «" + category + "»");
        player.displayClientMessage(Component.literal("§a✓ " + category + " выполнен! Получено "
                + rewardAmount + " × " + orderItemName(rewardItemId) + " и +" + reward
                + " репутации. Запасы деревни пополнены."), false);
        clearVillageOrder(level, tag);
        data.markChanged();
    }

    private void commissionMayorHouse(ServerLevel level, VillageSavedData data,
                                       VillageSavedData.Village village, ServerPlayer player,
                                       Villager mayor) {
        int reputation = village.getReputation(player.getUUID());
        if (village.hasBuildingPermit(player.getUUID())) {
            player.displayClientMessage(Component.literal("§aУ тебя уже есть постоянное разрешение на строительство в этой деревне."), true);
            return;
        }
        int emeralds = countInventoryItem(player, Items.EMERALD);
        if (!VillageBuildingPermitPolicy.canPurchasePermit(reputation, emeralds)) {
            if (reputation <= VillageBuildingPermitPolicy.MIN_REPUTATION_EXCLUSIVE) {
                player.displayClientMessage(Component.literal("§eМэр пока не одобряет строительство. "
                        + "Нужно больше 60 репутации и 10 изумрудов."), true);
                sendVillagerDialogue(level, mayor, player, reputation, "building", 20L * 15L);
            } else {
                player.displayClientMessage(Component.literal("§eНужно 10 изумрудов. Возьми их в руку или инвентарь и нажми Shift + ПКМ по мэру."), true);
            }
            return;
        }

        consumeInventoryItem(player, Items.EMERALD, 10);
        village.grantBuildingPermit(player.getUUID());
        data.markChanged();
        mayor.getLookControl().setLookAt(player, 10.0F, 20.0F);
        mayor.playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mayor.getX(), mayor.getY() + 1.0D,
                mayor.getZ(), 10, 0.35D, 0.4D, 0.35D, 0.02D);
        level.sendParticles(ParticleTypes.HEART, mayor.getX(), mayor.getY() + 1.1D,
                mayor.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.01D);
        player.displayClientMessage(Component.literal("§a✓ Мэр принял 10 изумрудов и одобрил строительство! "
                + "Теперь ты можешь свободно ставить блоки в этой деревне."), false);
        data.addNews(village, player.getName().getString() + " получил разрешение на строительство");
    }

    private boolean offerSmallResidentGift(ServerLevel level, Villager villager, ServerPlayer player) {
        long now = level.getGameTime();
        String cooldownKey = "vr_small_gift_next_" + player.getUUID();
        CompoundTag residentTag = villager.getPersistentData();
        if (now < residentTag.getLong(cooldownKey)) return false;

        int friendliness = VillagerPersonality.friendliness(villager);
        Item gift = friendliness >= 55 ? Items.APPLE : Items.ROTTEN_FLESH;
        int amount = friendliness >= 80 ? 2 : 1;
        ItemStack stack = new ItemStack(gift, amount);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        residentTag.putLong(cooldownKey, now + 24000L);

        String line = gift == Items.APPLE
                ? VillagerIdentity.name(villager) + ": «Держи яблочко. Сегодня у меня хорошее настроение!»"
                : VillagerIdentity.name(villager) + ": «Нашёл это возле дома. Тебе, наверное, пригодится…»";
        player.sendSystemMessage(Component.literal("§a" + line));
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        villager.playSound(gift == Items.APPLE ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_AMBIENT,
                0.55F, gift == Items.APPLE ? 1.12F : 0.82F);
        level.sendParticles(gift == Items.APPLE ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE,
                villager.getX(), villager.getY() + 1.0D, villager.getZ(),
                4, 0.25D, 0.3D, 0.25D, 0.01D);
        return true;
    }

    private void handleVillagerExchangeRequest(ServerLevel level, VillageSavedData data,
                                               VillageSavedData.Village village, ServerPlayer player,
                                               Villager villager) {
        CompoundTag playerTag = player.getPersistentData();
        String requestKey = "vr_exchange_request_" + villager.getUUID();

        if (playerTag.hasUUID("vr_exchange_villager")) {
            UUID requestedVillager = playerTag.getUUID("vr_exchange_villager");
            long expires = playerTag.getLong("vr_exchange_expires");
            if (expires < level.getGameTime()) {
                clearVillagerExchange(playerTag);
            } else if (requestedVillager.equals(villager.getUUID())) {
                finishVillagerExchange(level, data, village, player, villager, playerTag);
                return;
            } else {
                Entity promisedTo = level.getEntity(requestedVillager);
                if (promisedTo != null) {
                    player.displayClientMessage(Component.literal("§eСначала выполни обещание для другого жителя."), true);
                    return;
                }
                clearVillagerExchange(playerTag);
            }
        }

        long now = level.getGameTime();
        if (now < villager.getPersistentData().getLong(requestKey)) {
            player.displayClientMessage(Component.literal("§7" + VillagerIdentity.name(villager)
                    + " пока больше ничего не просит."), true);
            return;
        }
        villager.getPersistentData().putLong(requestKey, now + 20L * 60L * 10L);

        VillagerExchange exchange = exchangeForProfession(villager.getVillagerData().getProfession());
        playerTag.putUUID("vr_exchange_villager", villager.getUUID());
        playerTag.putString("vr_exchange_village", village.id());
        playerTag.putString("vr_exchange_item", BuiltInRegistries.ITEM.getKey(exchange.requested).toString());
        playerTag.putInt("vr_exchange_amount", exchange.requestedAmount);
        playerTag.putString("vr_exchange_reward", BuiltInRegistries.ITEM.getKey(exchange.reward).toString());
        playerTag.putInt("vr_exchange_reward_amount", exchange.rewardAmount);
        playerTag.putLong("vr_exchange_expires", now + 20L * 60L * 30L);

        player.displayClientMessage(Component.literal("§e" + VillagerIdentity.name(villager)
                + ": Не принесёшь мне " + exchange.requestedAmount + " × "
                + Component.translatable(exchange.requested.getDescriptionId()).getString()
                + "? Взамен отдам " + exchange.rewardAmount + " × "
                + Component.translatable(exchange.reward.getDescriptionId()).getString()
                + ". Вернись ко мне с Shift + ПКМ."), false);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
    }

    private VillagerExchange exchangeForProfession(VillagerProfession profession) {
        if (profession == VillagerProfession.FARMER) {
            return new VillagerExchange(Items.WHEAT, 12, Items.BREAD, 6);
        }
        if (profession == VillagerProfession.FISHERMAN) {
            return new VillagerExchange(Items.COD, 6, Items.COOKED_COD, 4);
        }
        if (profession == VillagerProfession.FLETCHER) {
            return new VillagerExchange(Items.STICK, 16, Items.ARROW, 16);
        }
        if (profession == VillagerProfession.WEAPONSMITH || profession == VillagerProfession.TOOLSMITH) {
            return new VillagerExchange(Items.OAK_LOG, 8,
                    profession == VillagerProfession.WEAPONSMITH ? Items.IRON_SWORD : Items.IRON_AXE, 1);
        }
        if (profession == VillagerProfession.ARMORER) {
            return new VillagerExchange(Items.IRON_INGOT, 4, Items.IRON_HELMET, 1);
        }
        if (profession == VillagerProfession.SHEPHERD) {
            return new VillagerExchange(Items.WHITE_WOOL, 8, Items.SHEARS, 1);
        }
        if (profession == VillagerProfession.MASON) {
            return new VillagerExchange(Items.COBBLESTONE, 16, Items.BRICKS, 8);
        }
        if (profession == VillagerProfession.BUTCHER) {
            return new VillagerExchange(Items.BEEF, 6, Items.COOKED_BEEF, 4);
        }
        if (profession == VillagerProfession.LEATHERWORKER) {
            return new VillagerExchange(Items.LEATHER, 8, Items.LEATHER_BOOTS, 1);
        }
        if (profession == VillagerProfession.CARTOGRAPHER) {
            return new VillagerExchange(Items.PAPER, 12, Items.COMPASS, 1);
        }
        return new VillagerExchange(Items.OAK_LOG, 8, Items.IRON_AXE, 1);
    }

    private void finishVillagerExchange(ServerLevel level, VillageSavedData data,
                                        VillageSavedData.Village village, ServerPlayer player,
                                        Villager villager, CompoundTag playerTag) {
        ResourceLocation requiredId = ResourceLocation.tryParse(playerTag.getString("vr_exchange_item"));
        ResourceLocation rewardId = ResourceLocation.tryParse(playerTag.getString("vr_exchange_reward"));
        if (requiredId == null || rewardId == null) {
            clearVillagerExchange(playerTag);
            return;
        }
        Item requested = BuiltInRegistries.ITEM.get(requiredId);
        Item reward = BuiltInRegistries.ITEM.get(rewardId);
        if (requested == Items.AIR || reward == Items.AIR) {
            clearVillagerExchange(playerTag);
            return;
        }
        int amount = Math.max(1, playerTag.getInt("vr_exchange_amount"));
        if (countInventoryItem(player, requested) < amount) {
            player.displayClientMessage(Component.literal("§eНе хватает ещё "
                    + (amount - countInventoryItem(player, requested)) + " × "
                    + Component.translatable(requested.getDescriptionId()).getString() + "."), true);
            return;
        }

        consumeInventoryItem(player, requested, amount);
        int rewardAmount = Math.max(1, Math.min(64, playerTag.getInt("vr_exchange_reward_amount")));
        ItemStack rewardStack = new ItemStack(reward, rewardAmount);
        if (!player.getInventory().add(rewardStack)) {
            player.drop(rewardStack, false);
        }
        ReputationFeedback.change(level, data, village, player.getUUID(), player, 2,
                level.getGameTime(), ModConfig.FORGIVENESS_INTERVAL_TICKS,
                "Помощь жителю по личной просьбе");
        VillagerPersonality.remember(villager, player.getUUID(), 6);
        villager.getLookControl().setLookAt(player, 10.0F, 20.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.0D,
                villager.getZ(), 7, 0.35D, 0.4D, 0.35D, 0.02D);
        villager.playSound(SoundEvents.VILLAGER_YES, 0.75F, 1.1F);
        player.displayClientMessage(Component.literal("§a✓ " + VillagerIdentity.name(villager)
                + " обменялся с тобой! +2 репутации."), false);
        data.addNews(village, VillagerIdentity.name(villager) + " получил помощь от игрока");
        clearVillagerExchange(playerTag);
        data.markChanged();
    }

    private int countInventoryItem(ServerPlayer player, Item requested) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(requested)) count += stack.getCount();
        }
        return count;
    }

    private void consumeInventoryItem(ServerPlayer player, Item requested, int amount) {
        int remaining = Math.max(0, amount);
        for (int slot = 0; slot < player.getInventory().getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.is(requested)) continue;
            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
        player.getInventory().setChanged();
    }

    private void clearVillagerExchange(CompoundTag tag) {
        tag.remove("vr_exchange_villager");
        tag.remove("vr_exchange_village");
        tag.remove("vr_exchange_item");
        tag.remove("vr_exchange_amount");
        tag.remove("vr_exchange_reward");
        tag.remove("vr_exchange_reward_amount");
        tag.remove("vr_exchange_expires");
    }

    private void runSocialGatherings(ServerLevel level, VillageSavedData data) {
        long day = level.getDayTime() / 24000L;
        for (VillageSavedData.Village village : data.villages()) {
            if (!village.dimension().equals(level.dimension().location().toString())) continue;
            String key = level.dimension().location() + ":" + village.id();
            if (gatheringDays.getOrDefault(key, -1L) >= day) continue;
            gatheringDays.put(key, day);
            gatherResidents(level, village);
            gatherChildren(level, village);
        }
    }

    private void gatherResidents(ServerLevel level, VillageSavedData.Village village) {
        List<Villager> residents = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(48.0D, 16.0D, 48.0D),
                resident -> resident.isAlive() && !resident.isBaby()
                        && village.containsResident(resident.getUUID()));
        if (residents.size() < 3) return;
        Collections.shuffle(residents, new Random(level.getGameTime() ^ village.id().hashCode()));
        int groupSize = Math.min(residents.size(), 3 + level.random.nextInt(Math.min(3, residents.size() - 2)));
        double baseX = village.center().getX() + 0.5D;
        double baseZ = village.center().getZ() + 0.5D;
        for (int i = 0; i < groupSize; i++) {
            Villager resident = residents.get(i);
            double angle = Math.PI * 2.0D * i / groupSize;
            double x = baseX + Math.cos(angle) * (2.5D + level.random.nextDouble() * 2.0D);
            double z = baseZ + Math.sin(angle) * (2.5D + level.random.nextDouble() * 2.0D);
            resident.getNavigation().moveTo(x, village.center().getY(), z, 0.72D);
            resident.getPersistentData().putLong("vr_social_gathering_until", level.getGameTime() + 900L);
            resident.playSound(SoundEvents.VILLAGER_AMBIENT, 0.25F, 0.95F + level.random.nextFloat() * 0.1F);
        }
    }

    private void gatherChildren(ServerLevel level, VillageSavedData.Village village) {
        List<Villager> children = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(48.0D, 16.0D, 48.0D),
                child -> child.isAlive() && child.isBaby()
                        && village.containsResident(child.getUUID()));
        if (children.isEmpty()) return;
        Collections.shuffle(children, new Random(level.getGameTime() ^ village.id().hashCode() ^ 0x51A7L));
        int playmates = Math.min(2, children.size());
        for (int i = 0; i < playmates; i++) {
            Villager child = children.get(i);
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double radius = 3.0D + level.random.nextDouble() * 3.0D;
            double x = village.center().getX() + 0.5D + Math.cos(angle) * radius;
            double z = village.center().getZ() + 0.5D + Math.sin(angle) * radius;
            child.getNavigation().moveTo(x, village.center().getY(), z, 0.9D);
            child.playSound(SoundEvents.VILLAGER_AMBIENT, 0.25F, 1.15F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, child.getX(), child.getY() + 0.8D,
                    child.getZ(), 2, 0.25D, 0.25D, 0.25D, 0.01D);
            // A child gathering is also a family moment: invite one recorded parent
            // when that parent is loaded nearby.
            for (UUID parentId : village.parentsOf(child.getUUID())) {
                Entity parentEntity = level.getEntity(parentId);
                if (!(parentEntity instanceof Villager parent) || !parent.isAlive() || parent.isBaby()) continue;
                parent.getLookControl().setLookAt(child, 10.0F, 20.0F);
                if (parent.getNavigation().isDone()) parent.getNavigation().moveTo(child, 0.78D);
                level.sendParticles(ParticleTypes.HEART, parent.getX(), parent.getY() + 1.0D,
                        parent.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
                break;
            }
        }
    }

    private void runVillageFestival(ServerLevel level, VillageSavedData.Village village) {
        double x = village.center().getX() + 0.5D;
        double y = village.center().getY() + 1.0D;
        double z = village.center().getZ() + 0.5D;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 36, 5.0D, 1.0D, 5.0D, 0.06D);
        level.sendParticles(ParticleTypes.HEART, x, y + 0.3D, z, 10, 4.0D, 0.8D, 4.0D, 0.03D);
        gatherResidents(level, village);
        gatherChildren(level, village);
        level.playSound(null, village.center(), SoundEvents.VILLAGER_CELEBRATE,
                net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private void runVillageMarket(ServerLevel level, VillageSavedData.Village village) {
        village.addStock("minecraft:bread", 6);
        village.addStock("minecraft:emerald", 3);
        village.addStock("minecraft:iron_ingot", 2);
        village.adjustEconomy(2, 8, 1, 4);
        gatherResidents(level, village);
        gatherChildren(level, village);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                village.center().getX() + 0.5D, village.center().getY() + 1.0D,
                village.center().getZ() + 0.5D, 20, 4.0D, 0.8D, 4.0D, 0.04D);
    }

    private boolean arrangeVillageWedding(ServerLevel level, VillageSavedData data,
                                          VillageSavedData.Village village) {
        List<Villager> adults = level.getEntitiesOfClass(Villager.class,
                new AABB(village.center()).inflate(48.0D, 16.0D, 48.0D),
                resident -> resident.isAlive() && !resident.isBaby()
                        && village.containsResident(resident.getUUID())
                        && resident.getPersistentData().getInt("vr_age_years") >= 18);
        for (Villager resident : adults) {
            CompoundTag tag = resident.getPersistentData();
            if (tag.hasUUID("vr_partner") && !village.containsResident(tag.getUUID("vr_partner"))) {
                tag.remove("vr_partner");
                tag.putBoolean("vr_widowed", true);
                tag.putLong("vr_widowed_since", level.getGameTime());
            }
        }
        List<Villager> available = new ArrayList<>(adults.stream()
                .filter(resident -> !resident.getPersistentData().hasUUID("vr_partner"))
                .toList());
        if (available.size() < 2) return false;
        Collections.shuffle(available, new Random(level.random.nextLong()));
        Villager first = available.get(0);
        Villager second = available.get(1);
        first.getPersistentData().putUUID("vr_partner", second.getUUID());
        second.getPersistentData().putUUID("vr_partner", first.getUUID());
        first.getPersistentData().putBoolean("vr_widowed", false);
        second.getPersistentData().putBoolean("vr_widowed", false);
        first.getPersistentData().remove("vr_widowed_since");
        second.getPersistentData().remove("vr_widowed_since");
        data.recordRelationship(village, first.getUUID(), second.getUUID(), 30);
        first.getLookControl().setLookAt(second, 10.0F, 20.0F);
        second.getLookControl().setLookAt(first, 10.0F, 20.0F);
        first.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.9F, 1.05F);
        second.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.9F, 1.15F);
        level.sendParticles(ParticleTypes.HEART, first.getX(), first.getY() + 1.0D,
                first.getZ(), 10, 0.5D, 0.7D, 0.5D, 0.03D);
        level.sendParticles(ParticleTypes.HEART, second.getX(), second.getY() + 1.0D,
                second.getZ(), 10, 0.5D, 0.7D, 0.5D, 0.03D);
        village.adjustEconomy(0, -1, 0, 9);
        gatherResidents(level, village);
        return true;
    }

    private void runDailyEvents(ServerLevel level, VillageSavedData data) {
        long day = level.getDayTime() / 24000L;
        for (VillageSavedData.Village village : data.villages()) {
            if (!village.dimension().equals(level.dimension().location().toString()) || village.lastEventDay() >= day) continue;
            village.setLastEventDay(day);
            data.markChanged();
            advanceDailyEconomy(level, village, data);
            VillageTradeManager.processDailyTrade(level, data, village);
            if (!data.eventsEnabled() || level.random.nextFloat() > 0.34F) continue;

            String message;
            switch (level.random.nextInt(8)) {
                case 0 -> {
                    message = "В деревне хороший урожай";
                    AABB farmArea = new AABB(village.center()).inflate(96.0D, 24.0D, 96.0D);
                    List<Villager> farmers = level.getEntitiesOfClass(Villager.class, farmArea,
                            resident -> resident.getVillagerData().getProfession() == VillagerProfession.FARMER
                                    && village.containsResident(resident.getUUID()));
                    int averageDiligence = farmers.isEmpty() ? 50
                            : (int) farmers.stream().mapToInt(VillagerPersonality::diligence).average().orElse(50);
                    int harvest = 5 + averageDiligence / 20;
                    village.adjustEconomy(harvest, 3, 0, 4);
                    village.addStock("minecraft:wheat", harvest);
                    village.addStock("minecraft:bread", Math.max(1, harvest / 3));
                }
                case 1 -> {
                    message = "В деревне не хватает еды";
                    village.adjustEconomy(-12, 0, 0, -6);
                }
                case 2 -> {
                    message = "В деревне проходит праздник: жители собрались на площади";
                    runVillageFestival(level, village);
                    village.adjustEconomy(-1, -2, 0, 10);
                }
                case 3 -> {
                    message = "В деревню приехала торговая ярмарка";
                    runVillageMarket(level, village);
                }
                case 4 -> {
                    message = "Путешественник привёз товары";
                    village.adjustEconomy(0, 8, 1, 3);
                    village.addStock("minecraft:emerald", 2);
                }
                case 5 -> {
                    boolean wedding = arrangeVillageWedding(level, data, village);
                    message = wedding ? "В деревне сыграли свадьбу!" : "Жители устроили вечерний праздник";
                    if (!wedding) runVillageFestival(level, village);
                }
                case 6 -> {
                    message = "Жители собрались у колодца и общались";
                    gatherResidents(level, village);
                }
                default -> {
                    message = "Жители заметили опасность неподалёку";
                    village.adjustEconomy(0, 0, -6, -3);
                }
            }
            data.addNews(village, message);
            for (ServerPlayer player : level.players()) {
                if (player.blockPosition().distSqr(village.center()) <= (long) data.villageRadius() * data.villageRadius()) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("§e[Деревня] " + message), false);
                }
            }
        }
    }

    private void advanceDailyEconomy(ServerLevel level, VillageSavedData.Village village,
                                     VillageSavedData data) {
        int population = village.population();
        if (population <= 0) return;

        int farmers = village.professionCount("minecraft:farmer");
        int fishermen = village.professionCount("minecraft:fisherman");
        int butchers = village.professionCount("minecraft:butcher");
        AABB workArea = new AABB(village.center()).inflate(96.0D, 24.0D, 96.0D);
        List<Villager> loadedFarmers = level.getEntitiesOfClass(Villager.class, workArea,
                resident -> resident.getVillagerData().getProfession() == VillagerProfession.FARMER
                        && village.containsResident(resident.getUUID()));
        int diligence = loadedFarmers.isEmpty() ? 50
                : (int) loadedFarmers.stream().mapToInt(VillagerPersonality::diligence).average().orElse(50);
        int production = VillageEconomyPolicy.dailyFoodProduction(
                population, farmers, fishermen + butchers, diligence);

        int remaining = production;
        int edibleProduction = 0;
        int before = village.stock("minecraft:bread");
        for (int i = 0; i < farmers && remaining > 0; i++, remaining--) {
            village.addStock("minecraft:bread", 1);
        }
        edibleProduction += Math.max(0, village.stock("minecraft:bread") - before);

        for (int i = 0; i < farmers && remaining > 0; i++, remaining--) {
            village.addStock("minecraft:wheat", 1);
        }

        before = village.stock("minecraft:cod");
        for (int i = 0; i < fishermen && remaining > 0; i++, remaining--) {
            village.addStock("minecraft:cod", 1);
        }
        edibleProduction += Math.max(0, village.stock("minecraft:cod") - before);

        before = village.stock("minecraft:beef");
        for (int i = 0; i < butchers && remaining > 0; i++, remaining--) {
            village.addStock("minecraft:beef", 1);
        }
        edibleProduction += Math.max(0, village.stock("minecraft:beef") - before);

        before = village.stock("minecraft:carrot");
        for (int i = 0; i < farmers && remaining > 0 && diligence >= 75; i++, remaining--) {
            village.addStock("minecraft:carrot", 1);
        }
        edibleProduction += Math.max(0, village.stock("minecraft:carrot") - before);

        // Other professions produce trade goods as well as food specialists producing rations.
        int masons = village.professionCount("minecraft:mason");
        int fletchers = village.professionCount("minecraft:fletcher");
        int blacksmiths = village.professionCount("minecraft:armorer")
                + village.professionCount("minecraft:toolsmith")
                + village.professionCount("minecraft:weaponsmith");
        int leatherworkers = village.professionCount("minecraft:leatherworker");
        int shepherds = village.professionCount("minecraft:shepherd");
        int paperWorkers = village.professionCount("minecraft:librarian")
                + village.professionCount("minecraft:cartographer");
        village.addStock("minecraft:stone_bricks", masons);
        village.addStock("minecraft:arrow", fletchers * 2);
        village.addStock("minecraft:iron_ingot", blacksmiths);
        village.addStock("minecraft:leather", leatherworkers);
        village.addStock("minecraft:white_wool", shepherds);
        village.addStock("minecraft:paper", paperWorkers);

        // Wheat is a raw ingredient, not a ready-to-eat ration. Convert only complete
        // groups of three and respect the shared bread stock cap before consuming wheat.
        int breadCapacity = VillageEconomyPolicy.MAX_STOCK_PER_ITEM - village.stock("minecraft:bread");
        int processedLoaves = Math.min(breadCapacity,
                VillageEconomyPolicy.breadFromWheat(village.stock("minecraft:wheat")));
        if (processedLoaves > 0 && VillageStockManager.consume(
                level, data, village, "minecraft:wheat", processedLoaves * 3)) {
            int breadBeforeProcessing = village.stock("minecraft:bread");
            village.addStock("minecraft:bread", processedLoaves);
            edibleProduction += Math.max(0, village.stock("minecraft:bread") - breadBeforeProcessing);
        }

        // Books are crafted from three paper and one leather; unused materials remain in stock.
        int bookCapacity = VillageEconomyPolicy.MAX_STOCK_PER_ITEM - village.stock("minecraft:book");
        int processedBooks = Math.min(bookCapacity,
                VillageEconomyPolicy.booksFromMaterials(
                        village.stock("minecraft:paper"), village.stock("minecraft:leather")));
        if (processedBooks > 0) {
            boolean paperRemoved = VillageStockManager.consume(
                    level, data, village, "minecraft:paper", processedBooks * 3);
            boolean leatherRemoved = paperRemoved
                    && VillageStockManager.consume(level, data, village,
                            "minecraft:leather", processedBooks);
            if (paperRemoved && leatherRemoved) {
                village.addStock("minecraft:book", processedBooks);
            } else if (paperRemoved) {
                village.addStock("minecraft:paper", processedBooks * 3);
            }
        }

        // Only stock actually added to edible goods counts as ready food in the daily balance.
        int required = VillageEconomyPolicy.dailyFoodRequired(population);
        int consumed = 0;
        String[] foodItems = {
                "minecraft:bread", "minecraft:carrot", "minecraft:potato",
                "minecraft:beetroot", "minecraft:apple", "minecraft:cod",
                "minecraft:salmon", "minecraft:beef", "minecraft:porkchop",
                "minecraft:mutton", "minecraft:rabbit"
        };
        for (String itemId : foodItems) {
            while (consumed < required
                    && VillageStockManager.consume(level, data, village, itemId, 1)) consumed++;
            if (consumed >= required) break;
        }

        int previousFood = village.food();
        VillageEconomyPolicy.FoodOutcome outcome =
                VillageEconomyPolicy.dailyFoodOutcome(edibleProduction, required, consumed);
        village.adjustEconomy(outcome.foodDelta(), outcome.wealthDelta(), 0, outcome.wellbeingDelta());
        if (consumed < required && previousFood >= 25 && village.food() < 25) {
            data.addNews(village, "В деревне заканчиваются запасы еды");
        }
        data.markChanged();
    }

    private static final class ChestSnapshot {
        private final ChestMenu menu;
        private final String villageId;
        private final Set<BlockPos> storagePositions;
        private Map<String, Integer> items;
        private ChestSnapshot(ChestMenu menu, String villageId, Map<String, Integer> items,
                              Set<BlockPos> storagePositions) {
            this.menu = menu;
            this.villageId = villageId;
            this.items = new HashMap<>(items);
            this.storagePositions = Set.copyOf(storagePositions);
        }
    }

    private static final class TradePriceSession {
        private final MerchantMenu menu;
        private final List<OfferAdjustment> changes = new ArrayList<>();

        private TradePriceSession(MerchantMenu menu) {
            this.menu = menu;
        }

        private OfferAdjustment find(MerchantOffer offer) {
            for (OfferAdjustment adjustment : changes) {
                if (adjustment.offer == offer) return adjustment;
            }
            return null;
        }
    }

    private static final class OfferAdjustment {
        private final MerchantOffer offer;
        private final int baseSpecialPriceDiff;
        private final int delta;
        private OfferAdjustment(MerchantOffer offer, int baseSpecialPriceDiff, int delta) {
            this.offer = offer;
            this.baseSpecialPriceDiff = baseSpecialPriceDiff;
            this.delta = delta;
        }
    }

    private static final class BuildBurst {
        private long startedAt;
        private int blocksPlaced;
        private BuildBurst(long startedAt) {
            this.startedAt = startedAt;
        }
    }

    private static final class VillagerExchange {
        private final Item requested;
        private final int requestedAmount;
        private final Item reward;
        private final int rewardAmount;
        private VillagerExchange(Item requested, int requestedAmount, Item reward, int rewardAmount) {
            this.requested = requested;
            this.requestedAmount = requestedAmount;
            this.reward = reward;
            this.rewardAmount = rewardAmount;
        }
    }
}
