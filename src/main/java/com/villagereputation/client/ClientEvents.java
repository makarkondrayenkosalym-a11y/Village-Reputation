package com.villagereputation.client;

import com.villagereputation.VillageReputation;
import com.villagereputation.client.DialogueClientState;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = VillageReputation.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class ClientEvents {
    public static KeyMapping OPEN_MENU;
    public static KeyMapping OPEN_DIALOGUE_LOG;

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        OPEN_MENU = new KeyMapping("key.village_reputation.menu",
                GLFW.GLFW_KEY_V, "key.categories.village_reputation");
        event.register(OPEN_MENU);
        OPEN_DIALOGUE_LOG = new KeyMapping("key.village_reputation.dialogue_log",
                GLFW.GLFW_KEY_J, "key.categories.village_reputation");
        event.register(OPEN_DIALOGUE_LOG);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("village_reputation_dialogue_feed", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                DialogueClientState.renderFeed(graphics, screenWidth, screenHeight));
        event.registerAboveAll("village_reputation_hud", (gui, graphics, partialTick, screenWidth, screenHeight) -> {
            if (!ClientVillageData.hudEnabled || !ClientVillageData.hasVillage) return;

            int x = 9;
            int y = 9;
            int reputation = Math.max(0, Math.min(100, ClientVillageData.reputation));
            int accent = reputationColor(reputation);
            graphics.fill(x - 4, y - 4, x + 226, y + 39, 0xCC080C11);
            graphics.fill(x - 3, y - 3, x + 225, y + 38, 0xFF66727E);
            graphics.fill(x - 2, y - 2, x + 224, y + 37, 0xE8172029);
            graphics.fill(x - 2, y - 2, x, y + 37, accent);

            graphics.drawString(Minecraft.getInstance().font,
                    Component.translatable("village_reputation.hud.title"), x + 4, y + 1, 0xFFFFC45B, false);
            graphics.drawString(Minecraft.getInstance().font,
                    Component.translatable("village_reputation.reputation", reputation),
                    x + 4, y + 13, 0xFFE7E9EC, false);
            graphics.drawString(Minecraft.getInstance().font,
                    hudStatus(reputation), x + 122, y + 13, accent, false);

            int barX = x + 4;
            int barY = y + 28;
            graphics.fill(barX - 1, barY - 1, barX + 211, barY + 5, 0xFF070A0E);
            graphics.fill(barX, barY, barX + 209, barY + 3, 0xFF39434E);
            graphics.fill(barX, barY, barX + reputation * 209 / 100, barY + 3, accent);
            for (int i = 1; i < 20; i++) {
                int divider = barX + i * 209 / 20;
                graphics.fill(divider, barY, divider + 1, barY + 3, 0x55303A45);
            }
        });
    }

    private static int reputationColor(int reputation) {
        if (reputation == 0) return 0xFFE35C55;
        if (reputation <= 10) return 0xFFD98654;
        if (reputation <= 25) return 0xFFE0B85A;
        if (reputation <= 49) return 0xFFC9B77A;
        if (reputation <= 74) return 0xFFB9C2CA;
        if (reputation <= 89) return 0xFF79C879;
        if (reputation <= 99) return 0xFF55D4A0;
        return 0xFFFFD76A;
    }

    private static Component hudStatus(int reputation) {
        if (reputation == 0) return Component.translatable("village_reputation.status.enemy");
        if (reputation <= 10) return Component.translatable("village_reputation.status.unwelcome");
        if (reputation <= 25) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 49) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 74) return Component.translatable("village_reputation.status.neutral");
        if (reputation <= 89) return Component.translatable("village_reputation.status.friend");
        if (reputation <= 99) return Component.translatable("village_reputation.status.respected");
        return Component.translatable("village_reputation.status.hero");
    }

    private ClientEvents() {}
}
