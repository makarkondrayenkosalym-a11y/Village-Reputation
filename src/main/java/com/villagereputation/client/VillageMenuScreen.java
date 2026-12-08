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
    private static final String[] TAB_KEYS = {
            "village_reputation.tab.reputation",
            "village_reputation.tab.villagers",
            "village_reputation.tab.economy",
            "village_reputation.tab.events"
    };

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

        for (int i = 0; i < TAB_KEYS.length; i++) {
            final int tab = i;
            Component label = Component.literal(selectedTab == i ? "• " : "")
                    .append(Component.translatable(TAB_KEYS[i]));
            addRenderableWidget(Button.builder(label,
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(tab)))
                    .bounds(left + 8 + i * 81, top + 27, 78, 20).build());
        }

        boolean canEditSettings = Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.isCreative();
        if (canEditSettings) {
            addRenderableWidget(settingButton("guards", ClientVillageData.guardsEnabled, left + 8, top + 185));
            addRenderableWidget(settingButton("events", ClientVillageData.eventsEnabled, left + 90, top + 185));
            addRenderableWidget(settingButton("restoration", ClientVillageData.restorationEnabled, left + 172, top + 185));
            addRenderableWidget(settingButton("hud", ClientVillageData.hudEnabled, left + 254, top + 185));

            addRenderableWidget(Button.builder(Component.literal("-50"),
                    button -> changeRadius(-50)).bounds(left + 248, top + 157, 36, 20).build());
            addRenderableWidget(Button.builder(Component.literal("+50"),
                    button -> changeRadius(50)).bounds(left + 288, top + 157, 36, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("village_reputation.close"), button -> onClose())
                .bounds(this.width / 2 - 48, top + 216, 96, 20).build());
    }

    private Button settingButton(String key, boolean value, int x, int y) {
        return Button.builder(Component.translatable("village_reputation.setting." + key,
                        Component.translatable(value ? "village_reputation.enabled" : "village_reputation.disabled")),
                button -> toggle(key, !value))
                .bounds(x, y, 78, 20).build();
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
            graphics.drawCenteredString(font, Component.translatable("village_reputation.no_village"),
                    this.width / 2, top + 84, 0xBBBBBB);
            graphics.drawCenteredString(font, Component.translatable("village_reputation.approach_villagers"),
                    this.width / 2, top + 100, 0x888888);
        } else {
            graphics.drawString(font, Component.translatable("village_reputation.village",
                    shortId(ClientVillageData.villageId)), left + 12, top + 56, 0xAFC2D5);
            switch (selectedTab) {
                case 0 -> renderReputation(graphics, left, top);
                case 1 -> renderVillagers(graphics, left, top);
                case 2 -> renderEconomy(graphics, left, top);
                case 3 -> renderEvents(graphics, left, top);
                default -> renderReputation(graphics, left, top);
            }
        }
        graphics.drawString(font, Component.translatable("village_reputation.radius", ClientVillageData.villageRadius),
                left + 16, top + 162, 0xCAD4DE);
        if (Minecraft.getInstance().player == null || !Minecraft.getInstance().player.isCreative()) {
            graphics.drawCenteredString(font, Component.translatable("village_reputation.creative_settings_only"),
                    this.width / 2, top + 191, 0xE2B66A);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderReputation(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, Component.translatable("village_reputation.reputation",
                ClientVillageData.reputation), left + 16, top + 74, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("village_reputation.status_label",
                status(ClientVillageData.reputation)), left + 16, top + 91, 0xE8D28A);
        graphics.fill(left + 16, top + 109, left + 316, top + 115, 0xFF343B43);
        int bar = Math.max(0, Math.min(300, ClientVillageData.reputation * 3));
        graphics.fill(left + 16, top + 109, left + 16 + bar, top + 115, 0xFF65B86E);
        graphics.drawString(font, Component.translatable("village_reputation.history"),
                left + 16, top + 126, 0xE8D28A);
        drawLines(graphics, ClientVillageData.reputationHistory, left + 16, top + 141, 4, 15);
    }

    private void renderVillagers(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, Component.translatable("village_reputation.population",
                ClientVillageData.population), left + 16, top + 73, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("village_reputation.relationships",
                ClientVillageData.relationships, ClientVillageData.familyLinks),
                left + 16, top + 89, 0xFFFFFF);
        drawLines(graphics, ClientVillageData.residentSummary, left + 16, top + 109, 5, 16);
    }

    private void renderEconomy(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, Component.translatable("village_reputation.food",
                ClientVillageData.food), left + 16, top + 73, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("village_reputation.wealth",
                ClientVillageData.wealth), left + 16, top + 89, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("village_reputation.safety",
                ClientVillageData.safety), left + 16, top + 105, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("village_reputation.wellbeing",
                ClientVillageData.wellbeing), left + 16, top + 121, 0xFFFFFF);
        drawLines(graphics, ClientVillageData.stockSummary, left + 16, top + 145, 3, 15);
    }

    private void renderEvents(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, Component.translatable("village_reputation.latest_events"),
                left + 16, top + 73, 0xE8D28A);
        drawLines(graphics, ClientVillageData.latestNews, left + 16, top + 92, 5, 16);
    }

    private void drawLines(GuiGraphics graphics, String text, int x, int y, int maxLines, int spacing) {
        if (text == null || text.isBlank()) {
            graphics.drawString(font, Component.translatable("village_reputation.no_entries"),
                    x, y, 0xAAB4BF);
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

    private static Component status(int reputation) {
        if (reputation <= 10) return Component.translatable("village_reputation.status.enemy");
        if (reputation <= 25) return Component.translatable("village_reputation.status.unwelcome");
        if (reputation <= 49) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 74) return Component.translatable("village_reputation.status.neutral");
        if (reputation <= 89) return Component.translatable("village_reputation.status.friend");
        if (reputation <= 99) return Component.translatable("village_reputation.status.respected");
        return Component.translatable("village_reputation.status.hero");
    }
}
