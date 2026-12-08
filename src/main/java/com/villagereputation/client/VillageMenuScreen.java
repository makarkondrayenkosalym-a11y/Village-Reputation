package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.SettingsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VillageMenuScreen extends Screen {
    private final int selectedTab;

    public VillageMenuScreen() {
        this(0);
    }

    public VillageMenuScreen(int selectedTab) {
        super(Component.translatable("village_reputation.menu.title"));
        this.selectedTab = Math.max(0, Math.min(3, selectedTab));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 170;
        int top = this.height / 2 - 125;

        String[] labels = {"Репутация", "Жители", "Экономика", "События"};
        for (int i = 0; i < labels.length; i++) {
            final int tab = i;
            String label = (selectedTab == i ? "• " : "") + labels[i];
            addRenderableWidget(Button.builder(Component.literal(label),
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(tab)))
                    .bounds(left + 8 + i * 81, top + 27, 78, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Стража " + enabled(ClientVillageData.guardsEnabled)),
                button -> toggle("guards", !ClientVillageData.guardsEnabled))
                .bounds(left + 8, top + 185, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("События " + enabled(ClientVillageData.eventsEnabled)),
                button -> toggle("events", !ClientVillageData.eventsEnabled))
                .bounds(left + 90, top + 185, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ремонт " + enabled(ClientVillageData.restorationEnabled)),
                button -> toggle("restoration", !ClientVillageData.restorationEnabled))
                .bounds(left + 172, top + 185, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("HUD " + enabled(ClientVillageData.hudEnabled)),
                button -> toggle("hud", !ClientVillageData.hudEnabled))
                .bounds(left + 254, top + 185, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-50"),
                button -> changeRadius(-50)).bounds(left + 248, top + 157, 36, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+50"),
                button -> changeRadius(50)).bounds(left + 288, top + 157, 36, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(this.width / 2 - 48, top + 216, 96, 20).build());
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
        Minecraft.getInstance().setScreen(new VillageMenuScreen(selectedTab));
    }

    private void changeRadius(int amount) {
        int radius = Math.max(64, Math.min(2000, ClientVillageData.villageRadius + amount));
        NetworkHandler.sendToServer(new SettingsPacket("radius", radius));
        ClientVillageData.villageRadius = radius;
        Minecraft.getInstance().setScreen(new VillageMenuScreen(selectedTab));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = this.width / 2 - 170;
        int top = this.height / 2 - 125;
        graphics.fill(left, top, left + 340, top + 250, 0xE6192028);
        graphics.fill(left + 7, top + 7, left + 333, top + 8, 0xFF82909C);
        graphics.drawCenteredString(font, title, this.width / 2, top + 11, 0xFFFFFF);
        graphics.fill(left + 8, top + 51, left + 332, top + 52, 0xFF59636E);

        if (!ClientVillageData.hasVillage) {
            graphics.drawCenteredString(font, "Поблизости не обнаружена деревня", this.width / 2, top + 84, 0xBBBBBB);
            graphics.drawCenteredString(font, "Подойди к жителям и дождись обновления данных", this.width / 2, top + 100, 0x888888);
        } else {
            graphics.drawString(font, "Поселение: " + shortId(ClientVillageData.villageId),
                    left + 12, top + 56, 0xAFC2D5);
            switch (selectedTab) {
                case 0 -> renderReputation(graphics, left, top);
                case 1 -> renderVillagers(graphics, left, top);
                case 2 -> renderEconomy(graphics, left, top);
                case 3 -> renderEvents(graphics, left, top);
                default -> renderReputation(graphics, left, top);
            }
        }
        graphics.drawString(font, "Радиус влияния: " + ClientVillageData.villageRadius + " блоков",
                left + 16, top + 162, 0xCAD4DE);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderReputation(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Репутация: " + ClientVillageData.reputation + " / 100",
                left + 16, top + 74, 0xFFFFFF);
        graphics.drawString(font, "Статус: " + status(ClientVillageData.reputation),
                left + 16, top + 91, 0xE8D28A);
        graphics.fill(left + 16, top + 109, left + 316, top + 115, 0xFF343B43);
        int bar = Math.max(0, Math.min(300, ClientVillageData.reputation * 3));
        graphics.fill(left + 16, top + 109, left + 16 + bar, top + 115, 0xFF65B86E);
        graphics.drawString(font, "История действий:", left + 16, top + 126, 0xE8D28A);
        drawLines(graphics, ClientVillageData.reputationHistory, left + 16, top + 141, 4, 15);
    }

    private void renderVillagers(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Население: " + ClientVillageData.population,
                left + 16, top + 73, 0xFFFFFF);
        graphics.drawString(font, "Связи: " + ClientVillageData.relationships
                + "   Семейные: " + ClientVillageData.familyLinks,
                left + 16, top + 89, 0xFFFFFF);
        drawLines(graphics, ClientVillageData.residentSummary, left + 16, top + 109, 5, 16);
    }

    private void renderEconomy(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Еда: " + ClientVillageData.food + " / 100",
                left + 16, top + 73, 0xFFFFFF);
        graphics.drawString(font, "Богатство: " + ClientVillageData.wealth + " / 100",
                left + 16, top + 89, 0xFFFFFF);
        graphics.drawString(font, "Безопасность: " + ClientVillageData.safety + " / 100",
                left + 16, top + 105, 0xFFFFFF);
        graphics.drawString(font, "Благополучие: " + ClientVillageData.wellbeing + " / 100",
                left + 16, top + 121, 0xFFFFFF);
        drawLines(graphics, ClientVillageData.stockSummary, left + 16, top + 145, 3, 15);
    }

    private void renderEvents(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Последние события и слухи:",
                left + 16, top + 73, 0xE8D28A);
        drawLines(graphics, ClientVillageData.latestNews, left + 16, top + 92, 5, 16);
    }

    private void drawLines(GuiGraphics graphics, String text, int x, int y, int maxLines, int spacing) {
        if (text == null || text.isBlank()) {
            graphics.drawString(font, "Пока нет записей.", x, y, 0xAAB4BF);
            return;
        }
        String[] lines = text.split("\\n");
        for (int i = 0; i < Math.min(maxLines, lines.length); i++) {
            String line = lines[i];
            if (line.length() > 42) line = line.substring(0, 39) + "...";
            graphics.drawString(font, "• " + line, x, y + i * spacing, 0xD5DCE3);
        }
    }

    private static String shortId(String id) {
        return id.length() > 8 ? id.substring(0, 8) : id;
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
