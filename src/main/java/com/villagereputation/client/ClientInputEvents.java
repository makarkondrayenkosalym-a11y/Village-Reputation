package com.villagereputation.client;

import com.villagereputation.VillageReputation;
import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client key handling is kept on the Forge event bus, separate from mod registration. */
@Mod.EventBusSubscriber(modid = VillageReputation.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class ClientInputEvents {
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ClientEvents.OPEN_DIALOGUE_LOG == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        while (ClientEvents.OPEN_DIALOGUE_LOG.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                minecraft.setScreen(new VillagerDialogueJournalScreen());
            }
        }
    }

    private ClientInputEvents() {}
}
