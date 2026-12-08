package com.villagereputation.entity;

import com.villagereputation.VillageReputation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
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
        event.put(VILLAGE_GUARD.get(), Villager.createAttributes().build());
    }

    private ModEntities() {}
}
