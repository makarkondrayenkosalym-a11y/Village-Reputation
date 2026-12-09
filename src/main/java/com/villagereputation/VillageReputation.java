package com.villagereputation;

import com.mojang.logging.LogUtils;
import com.villagereputation.commands.ReputationCommands;
import com.villagereputation.config.ModConfig;
import com.villagereputation.entity.ModEntities;
import com.villagereputation.network.NetworkHandler;
import com.villagereputation.system.VillageSystems;
import com.villagereputation.system.VillageEventManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(VillageReputation.MOD_ID)
public final class VillageReputation {
    public static final String MOD_ID = "village_reputation";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VillageReputation() {
        ModLoadingContext.get().registerConfig(Type.SERVER, ModConfig.SERVER_SPEC);
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::registerAttributes);
        NetworkHandler.register();
        MinecraftForge.EVENT_BUS.register(new VillageSystems());
        MinecraftForge.EVENT_BUS.register(new VillageEventManager());
        MinecraftForge.EVENT_BUS.register(new ReputationCommands());
        LOGGER.info("Village Reputation initialized");
    }
}
