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
    private static final String[] TAB_NAMES = {"Репутация", "Жители", "Экономика", "События"};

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

        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int tab = i;
            String label = (selectedTab == i ? "• " : "") + switch (i) {
                case 0 -> "Реп.";
                case 1 -> "Жители";
                case 2 -> "Эконом.";
                default -> "События";
            };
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
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(this.width / 2 - 48, top + 216, 96, 20).build());
    }

    private static String enabled(boolean value) {
        return value ? "ВКЛ" : "ВЫКЛ";
    }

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
            switch (selectedTab) {
                case 0 -> renderReputation(graphics, left, top);
                case 1 -> renderVillagers(graphics, left, top);
                case 2 -> renderEconomy(graphics, left, top);
                case 3 -> renderEvents(graphics, left, top);
                default -> renderReputation(graphics, left, top);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderReputation(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Репутация: " + ClientVillageData.reputation + " / 100",
                left + 16, top + 64, 0xFFFFFF);
        graphics.drawString(font, "Статус: " + status(ClientVillageData.reputation),
                left + 16, top + 82, 0xE8D28A);
        graphics.fill(left + 16, top + 101, left + 316, top + 108, 0xFF343B43);
        int bar = Math.max(0, Math.min(300, ClientVillageData.reputation * 3));
        graphics.fill(left + 16, top + 101, left + 16 + bar, top + 108, 0xFF65B86E);
        graphics.drawString(font, "Репутация рассчитывается отдельно в каждой деревне.",
                left + 16, top + 122, 0xC8D0D8);
        graphics.drawString(font, "Поступки очевидцев распространяются как слухи.",
                left + 16, top + 139, 0xC8D0D8);
        graphics.drawString(font, "Последние новости доступны во вкладке «События».",
                left + 16, top + 156, 0xAAB4BF);
    }

    private void renderVillagers(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Население: " + ClientVillageData.population,
                left + 16, top + 64, 0xFFFFFF);
        graphics.drawString(font, "Социальные связи: " + ClientVillageData.relationships,
                left + 16, top + 84, 0xFFFFFF);
        graphics.drawString(font, "Семейные связи: " + ClientVillageData.familyLinks,
                left + 16, top + 104, 0xFFFFFF);
        graphics.drawString(font, "Некоторые жители состоят в деревенской страже.",
                left + 16, top + 130, 0xC8D0D8);
        graphics.drawString(font, "Стражники сохраняют свою обычную профессию.",
                left + 16, top + 147, 0xAAB4BF);
    }

    private void renderEconomy(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Запасы еды: " + ClientVillageData.food + " / 100",
                left + 16, top + 64, 0xFFFFFF);
        graphics.drawString(font, "Богатство: " + ClientVillageData.wealth + " / 100",
                left + 16, top + 84, 0xFFFFFF);
        graphics.drawString(font, "Безопасность: " + ClientVillageData.safety + " / 100",
                left + 16, top + 104, 0xFFFFFF);
        graphics.drawString(font, "Благополучие: " + ClientVillageData.wellbeing + " / 100",
                left + 16, top + 124, 0xFFFFFF);
        graphics.drawString(font, "Цены зависят от репутации и состояния деревни.",
                left + 16, top + 151, 0xC8D0D8);
    }

    private void renderEvents(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, "Последние события и слухи:",
                left + 16, top + 62, 0xE8D28A);
        if (ClientVillageData.latestNews.isBlank()) {
            graphics.drawString(font, "Пока нет новостей.", left + 16, top + 84, 0xC8D0D8);
            return;
        }
        String[] lines = ClientVillageData.latestNews.split("\\n");
        int y = top + 83;
        for (int i = 0; i < Math.min(5, lines.length); i++) {
            String line = lines[i];
            if (line.length() > 48) line = line.substring(0, 45) + "...";
            graphics.drawString(font, "• " + line, left + 16, y, 0xD5DCE3);
            y += 17;
        }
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
