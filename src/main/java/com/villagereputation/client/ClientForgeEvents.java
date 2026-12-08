package com.villagereputation.client;

import com.villagereputation.VillageReputation;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VillageReputation.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ClientEvents.OPEN_MENU == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        while (ClientEvents.OPEN_MENU.consumeClick()) {
            if (minecraft.screen == null && minecraft.player != null) {
                minecraft.setScreen(new VillageMenuScreen());
            }
        }
    }

    private ClientForgeEvents() {}
}
