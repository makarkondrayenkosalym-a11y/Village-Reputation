package com.villagereputation.entity;

import com.villagereputation.VillageReputation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, VillageReputation.MOD_ID);

    public static final RegistryObject<EntityType<GuardEntity>> VILLAGE_GUARD =
            ENTITY_TYPES.register("village_guard", () -> EntityType.Builder
                    .of(GuardEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("village_guard"));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(VILLAGE_GUARD.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.58D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .build());
    }

    private ModEntities() {}
}
