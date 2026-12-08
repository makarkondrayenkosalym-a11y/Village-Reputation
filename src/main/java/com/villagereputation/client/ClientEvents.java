package com.villagereputation.client;

import com.villagereputation.VillageReputation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = VillageReputation.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class ClientEvents {
    public static KeyMapping OPEN_MENU;

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        OPEN_MENU = new KeyMapping("key.village_reputation.menu",
                GLFW.GLFW_KEY_V, "key.categories.village_reputation");
        event.register(OPEN_MENU);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("village_reputation_hud", (gui, graphics, partialTick, screenWidth, screenHeight) -> {
            if (!ClientVillageData.hudEnabled || !ClientVillageData.hasVillage) return;
            int x = 8;
            int y = 8;
            graphics.fill(x - 3, y - 3, x + 142, y + 30, 0x990D1117);
            graphics.drawString(Minecraft.getInstance().font,
                    net.minecraft.network.chat.Component.translatable("village_reputation.hud.title"), x, y, 0xFFFFFF, false);
            graphics.drawString(Minecraft.getInstance().font,
                    net.minecraft.network.chat.Component.translatable("village_reputation.hud.reputation", ClientVillageData.reputation),
                    x, y + 11, 0xE8E8E8, false);
            graphics.fill(x, y + 25, x + 136, y + 28, 0xFF333333);
            int fill = Math.max(0, Math.min(136, ClientVillageData.reputation * 136 / 100));
            graphics.fill(x, y + 25, x + fill, y + 28, 0xFF55B86A);
        });
    }

    private ClientEvents() {}
}
