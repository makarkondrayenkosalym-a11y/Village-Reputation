package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.SettingsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VillageMenuScreen extends Screen {
    public VillageMenuScreen() {
        super(Component.translatable("village_reputation.menu.title"));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 150;
        int top = this.height / 2 - 85;
        addRenderableWidget(Button.builder(Component.literal("Стража: " + enabled(ClientVillageData.guardsEnabled)),
                button -> toggle("guards", !ClientVillageData.guardsEnabled)).bounds(left, top + 88, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("События: " + enabled(ClientVillageData.eventsEnabled)),
                button -> toggle("events", !ClientVillageData.eventsEnabled)).bounds(left + 155, top + 88, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Восстановление: " + enabled(ClientVillageData.restorationEnabled)),
                button -> toggle("restoration", !ClientVillageData.restorationEnabled)).bounds(left, top + 113, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("HUD: " + enabled(ClientVillageData.hudEnabled)),
                button -> toggle("hud", !ClientVillageData.hudEnabled)).bounds(left + 155, top + 113, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(this.width / 2 - 50, top + 145, 100, 20).build());
    }

    private static String enabled(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }

    private void toggle(String key, boolean value) {
        NetworkHandler.sendToServer(new SettingsPacket(key, value));
        switch (key) {
            case "guards" -> ClientVillageData.guardsEnabled = value;
            case "events" -> ClientVillageData.eventsEnabled = value;
            case "restoration" -> ClientVillageData.restorationEnabled = value;
            case "hud" -> ClientVillageData.hudEnabled = value;
        }
        Minecraft.getInstance().setScreen(new VillageMenuScreen());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = this.width / 2 - 160;
        int top = this.height / 2 - 105;
        graphics.fill(left, top, left + 320, top + 190, 0xDD20252B);
        graphics.drawCenteredString(font, title, this.width / 2, top + 10, 0xFFFFFF);

        if (!ClientVillageData.hasVillage) {
            graphics.drawCenteredString(font, "Деревня поблизости не обнаружена", this.width / 2, top + 36, 0xAAAAAA);
        } else {
            graphics.drawString(font, "Репутация: " + ClientVillageData.reputation + "/100", left + 14, top + 34, 0xFFFFFF);
            graphics.drawString(font, "Статус: " + status(ClientVillageData.reputation), left + 14, top + 48, 0xE0D090);
            graphics.drawString(font, "Население: " + ClientVillageData.population, left + 14, top + 62, 0xFFFFFF);
            graphics.drawString(font, "Еда: " + ClientVillageData.food + "   Богатство: " + ClientVillageData.wealth, left + 14, top + 76, 0xFFFFFF);
            graphics.drawString(font, "Безопасность: " + ClientVillageData.safety + "   Благополучие: " + ClientVillageData.wellbeing, left + 14, top + 90, 0xFFFFFF);
            if (!ClientVillageData.latestNews.isEmpty()) {
                graphics.drawString(font, "Последнее событие: " + ClientVillageData.latestNews, left + 14, top + 105, 0xD0D0D0, false);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static String status(int reputation) {
        if (reputation <= 10) return "Враг";
        if (reputation <= 25) return "Нежеланный";
        if (reputation <= 49) return "Подозрительный";
        if (reputation <= 74) return "Нейтральный";
        if (reputation <= 89) return "Друг";
        if (reputation <= 99) return "Уважаемый";
        return "Герой";
    }
}
