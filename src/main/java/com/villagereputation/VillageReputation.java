package com.villagereputation;

import com.mojang.logging.LogUtils;
import com.villagereputation.config.ModConfig;
import com.villagereputation.network.NetworkHandler;
import com.villagereputation.system.VillageSystems;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import org.slf4j.Logger;

@Mod(VillageReputation.MOD_ID)
public final class VillageReputation {
    public static final String MOD_ID = "village_reputation";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VillageReputation() {
        ModLoadingContext.get().registerConfig(Type.SERVER, ModConfig.SERVER_SPEC);
        NetworkHandler.register();
        MinecraftForge.EVENT_BUS.register(new VillageSystems());
        LOGGER.info("Village Reputation initialized");
    }
}
