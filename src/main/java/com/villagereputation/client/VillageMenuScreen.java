package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.SettingsPacket;
import com.villagereputation.network.TravelPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VillageMenuScreen extends Screen {
    private static final int PANEL_WIDTH = 420;
    private static final int PANEL_HEIGHT = 320;
    private static final int GOLD = 0xFFFFC45B;
    private static final int TEXT = 0xFFE7E9EC;
    private static final int MUTED = 0xFF9BA7B3;
    private final int selectedTab;
    private final int villagePage;

    private static final String[] TAB_KEYS = {
            "village_reputation.tab.reputation",
            "village_reputation.tab.villagers",
            "village_reputation.tab.economy",
            "village_reputation.tab.events",
            "village_reputation.tab.orders",
            "village_reputation.tab.villages"
    };

    public VillageMenuScreen() { this(0, 0); }

    public VillageMenuScreen(int selectedTab) { this(selectedTab, 0); }

    public VillageMenuScreen(int selectedTab, int villagePage) {
        super(Component.translatable("village_reputation.menu.title"));
        this.selectedTab = Math.max(0, Math.min(5, selectedTab));
        int maxPage = Math.max(0, (villageEntryCount() - 1) / 6);
        this.villagePage = Math.max(0, Math.min(maxPage, villagePage));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - PANEL_WIDTH / 2;
        int top = this.height / 2 - PANEL_HEIGHT / 2;

        for (int i = 0; i < TAB_KEYS.length; i++) {
            final int tab = i;
            Component label = Component.literal(selectedTab == i ? "◆ " : "")
                    .append(Component.translatable(TAB_KEYS[i]));
            addRenderableWidget(Button.builder(label,
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(tab)))
                    .bounds(left + 8 + i * 68, top + 31, 66, 20).build());
        }

        boolean canEditSettings = Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.isCreative();
        if (canEditSettings) {
            addRenderableWidget(settingButton("guards", ClientVillageData.guardsEnabled, left + 8, top + 255));
            addRenderableWidget(settingButton("events", ClientVillageData.eventsEnabled, left + 89, top + 255));
            addRenderableWidget(settingButton("restoration", ClientVillageData.restorationEnabled, left + 170, top + 255));
            addRenderableWidget(settingButton("hud", ClientVillageData.hudEnabled, left + 251, top + 255));

            addRenderableWidget(Button.builder(Component.literal("−50"),
                    button -> changeRadius(-50)).bounds(left + 325, top + 228, 38, 20).build());
            addRenderableWidget(Button.builder(Component.literal("+50"),
                    button -> changeRadius(50)).bounds(left + 366, top + 228, 38, 20).build());
        }

        if (selectedTab == 5) {
            addVillageTravelButtons(left, top);
            int pages = Math.max(1, (villageEntryCount() + 5) / 6);
            if (pages > 1) {
                if (villagePage > 0) {
                    addRenderableWidget(Button.builder(Component.literal("‹"),
                            button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(5, villagePage - 1)))
                            .bounds(left + 326, top + 84, 36, 18).build());
                }
                if (villagePage + 1 < pages) {
                    addRenderableWidget(Button.builder(Component.literal("›"),
                            button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(5, villagePage + 1)))
                            .bounds(left + 366, top + 84, 36, 18).build());
                }
            }
        }
        addRenderableWidget(Button.builder(Component.translatable("village_reputation.close"),
                button -> onClose()).bounds(this.width / 2 - 48, top + 290, 96, 20).build());
    }

    private void addVillageTravelButtons(int left, int top) {
        String summary = ClientVillageData.visitedVillages;
        if (summary == null || summary.isBlank()) return;
        String[] entries = summary.split("\\n");
        int start = villagePage * 6;
        int shown = 0;
        for (int index = start; index < entries.length && shown < 6; index++) {
            String entry = entries[index];
            String[] fields = entry.split("\\|", -1);
            if (fields.length < 5 || fields[0].isBlank()) continue;
            String villageId = fields[0];
            int reputation;
            try {
                reputation = Integer.parseInt(fields[4]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            Button travel = Button.builder(Component.literal(reputation >= 100 ? "Перейти" : "Закрыто"),
                    button -> NetworkHandler.sendToServer(new TravelPacket(villageId)))
                    .bounds(left + 326, top + 119 + shown * 15, 78, 18).build();
            travel.active = reputation >= 100;
            addRenderableWidget(travel);
            shown++;
        }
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
        int left = this.width / 2 - PANEL_WIDTH / 2;
        int top = this.height / 2 - PANEL_HEIGHT / 2;

        // Layered dark stone frame with the warm trim used by vanilla inventory screens.
        graphics.fill(left - 3, top - 3, left + PANEL_WIDTH + 3, top + PANEL_HEIGHT + 3, 0xFF080B0F);
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, 0xFF75818C);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xF0131A22);
        graphics.fill(left + 3, top + 3, left + PANEL_WIDTH - 3, top + PANEL_HEIGHT - 3, 0xF01B242E);
        graphics.fill(left + 6, top + 6, left + PANEL_WIDTH - 6, top + 8, 0xFFFFC45B);
        graphics.fill(left + 6, top + 9, left + PANEL_WIDTH - 6, top + 10, 0xFF5A4930);

        graphics.drawCenteredString(font, title, this.width / 2, top + 13, 0xFFF4E4C1);
        graphics.drawString(font, "◆", left + 12, top + 14, GOLD);
        graphics.fill(left + 8, top + 55, left + PANEL_WIDTH - 8, top + 56, 0xFF56616D);

        if (!ClientVillageData.hasVillage && selectedTab != 5) {
            drawCard(graphics, left + 12, top + 68, PANEL_WIDTH - 24, 106);
            graphics.drawCenteredString(font, Component.translatable("village_reputation.no_village"),
                    this.width / 2, top + 105, TEXT);
            graphics.drawCenteredString(font, Component.translatable("village_reputation.approach_villagers"),
                    this.width / 2, top + 124, MUTED);
        } else if (selectedTab == 5) {
            renderVillages(graphics, left, top);
        } else {
            graphics.drawString(font, Component.translatable("village_reputation.village",
                    shortId(ClientVillageData.villageId)), left + 14, top + 62, 0xFFB8C7D6);
            switch (selectedTab) {
                case 0 -> renderReputation(graphics, left, top);
                case 1 -> renderVillagers(graphics, left, top);
                case 2 -> renderEconomy(graphics, left, top);
                case 3 -> renderEvents(graphics, left, top);
                case 4 -> renderOrders(graphics, left, top);
                case 5 -> renderVillages(graphics, left, top);
                default -> renderReputation(graphics, left, top);
            }
        }

        graphics.drawString(font, Component.translatable("village_reputation.radius", ClientVillageData.villageRadius),
                left + 14, top + 233, 0xFFD6DCE2);
        if (Minecraft.getInstance().player == null || !Minecraft.getInstance().player.isCreative()) {
            graphics.drawCenteredString(font, Component.translatable("village_reputation.creative_settings_only"),
                    this.width / 2, top + 263, 0xFFE8B86A);
        } else {
            graphics.drawString(font, "◆", left + 10, top + 263, GOLD);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderReputation(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 101);
        int score = Math.max(0, Math.min(100, ClientVillageData.reputation));
        graphics.drawString(font, Component.translatable("village_reputation.reputation", score),
                left + 22, top + 86, TEXT);
        graphics.drawString(font, Component.translatable("village_reputation.status_label",
                status(score)), left + 22, top + 104, statusColor(score));
        graphics.drawString(font, score >= 75 ? "✦" : score <= 25 ? "!" : "◆",
                left + 300, top + 87, statusColor(score));

        int barX = left + 22;
        int barY = top + 126;
        graphics.fill(barX - 1, barY - 1, barX + 296, barY + 9, 0xFF090D12);
        graphics.fill(barX, barY, barX + 294, barY + 7, 0xFF333B45);
        int filled = score * 294 / 100;
        graphics.fill(barX, barY, barX + filled, barY + 7, statusColor(score));
        for (int i = 1; i < 20; i++) {
            int divider = barX + i * 294 / 20;
            graphics.fill(divider, barY, divider + 1, barY + 7, 0x66303A45);
        }
        graphics.drawString(font, Component.translatable("village_reputation.history"),
                left + 22, top + 143, GOLD);
        drawLines(graphics, ClientVillageData.reputationHistory, left + 22, top + 158, 1, 12);
    }

    private void renderVillagers(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 132);
        graphics.drawString(font, Component.translatable("village_reputation.population",
                ClientVillageData.population), left + 22, top + 86, TEXT);
        graphics.drawString(font, Component.translatable("village_reputation.relationships",
                ClientVillageData.relationships, ClientVillageData.familyLinks),
                left + 22, top + 105, 0xFFCAD5DF);
        graphics.drawString(font, Component.translatable("village_reputation.residents_header"),
                left + 22, top + 126, GOLD);
        drawResidentsGrid(graphics, left, top);
    }

    private void drawResidentsGrid(GuiGraphics graphics, int left, int top) {
        String summary = ClientVillageData.residentSummary;
        if (summary == null || summary.isBlank()) {
            graphics.drawString(font, Component.translatable("village_reputation.no_entries"),
                    left + 22, top + 145, MUTED);
            return;
        }
        String[] residents = summary.split("\\n");
        for (int i = 0; i < Math.min(10, residents.length); i++) {
            int column = i % 2;
            int row = i / 2;
            String line = residents[i];
            if (line.length() > 25) line = line.substring(0, 22) + "...";
            graphics.drawString(font, line, left + 22 + column * 148,
                    top + 144 + row * 13, 0xFFD6DCE2);
        }
    }

    private void renderEconomy(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 101);
        drawMetric(graphics, left + 22, top + 87, "village_reputation.food", ClientVillageData.food, 0xFF75B96B);
        drawMetric(graphics, left + 174, top + 87, "village_reputation.wealth", ClientVillageData.wealth, 0xFFFFC45B);
        drawMetric(graphics, left + 22, top + 114, "village_reputation.safety", ClientVillageData.safety, 0xFF73A9D7);
        drawMetric(graphics, left + 174, top + 114, "village_reputation.wellbeing", ClientVillageData.wellbeing, 0xFFC28ADC);
        graphics.drawString(font, Component.translatable("village_reputation.stock_header"),
                left + 22, top + 143, GOLD);
        drawLines(graphics, ClientVillageData.stockSummary, left + 22, top + 158, 1, 12);
    }

    private void renderEvents(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 101);
        graphics.drawString(font, Component.translatable("village_reputation.latest_events"),
                left + 22, top + 86, GOLD);
        drawLines(graphics, ClientVillageData.latestNews, left + 22, top + 105, 4, 16);
    }

    private static int villageEntryCount() {
        String summary = ClientVillageData.visitedVillages;
        return summary == null || summary.isBlank() ? 0 : summary.split("\\n").length;
    }

    private void renderVillages(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, PANEL_WIDTH - 24, 137);
        graphics.drawString(font, Component.translatable("village_reputation.visited.title"),
                left + 22, top + 86, GOLD);
        graphics.drawString(font, Component.translatable("village_reputation.visited.unlock"),
                left + 22, top + 101, MUTED);

        String summary = ClientVillageData.visitedVillages;
        if (summary == null || summary.isBlank()) {
            graphics.drawString(font, Component.translatable("village_reputation.visited.empty"),
                    left + 22, top + 132, TEXT);
            return;
        }

        String[] entries = summary.split("\\n");
        int start = villagePage * 6;
        int row = 0;
        for (int index = start; index < entries.length && row < 6; index++) {
            String entry = entries[index];
            String[] fields = entry.split("\\|", -1);
            if (fields.length < 5) continue;
            try {
                int x = Integer.parseInt(fields[2]);
                int z = Integer.parseInt(fields[3]);
                int reputation = Math.max(0, Math.min(100, Integer.parseInt(fields[4])));
                String dimension = switch (fields[1]) {
                    case "minecraft:overworld" -> "Обычный мир";
                    case "minecraft:the_nether" -> "Незер";
                    case "minecraft:the_end" -> "Энд";
                    default -> fields[1].length() > 14 ? fields[1].substring(0, 11) + "..." : fields[1];
                };
                String label = "Деревня " + x + ", " + z + " · " + dimension
                        + " · " + status(reputation).getString() + " · " + reputation + "/100";
                graphics.drawString(font, label, left + 22, top + 124 + row * 15,
                        statusColor(reputation));
                row++;
            } catch (NumberFormatException ignored) {
                // Ignore malformed directory entries rather than breaking the screen.
            }
        }
        if (row == 0) {
            graphics.drawString(font, Component.translatable("village_reputation.visited.empty"),
                    left + 22, top + 132, TEXT);
        }
        int pages = Math.max(1, (villageEntryCount() + 5) / 6);
        graphics.drawString(font, "Страница " + (villagePage + 1) + "/" + pages,
                left + 22, top + 221, MUTED);
        graphics.drawString(font, Component.translatable("village_reputation.visited.footer"),
                left + 110, top + 221, MUTED);
    }

    private void renderOrders(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 122);
        graphics.drawString(font, "Заказ деревни", left + 22, top + 86, GOLD);
        if (ClientVillageData.orderSummary == null || ClientVillageData.orderSummary.isBlank()) {
            graphics.drawString(font, "Сейчас активных заказов нет.", left + 22, top + 108, TEXT);
            graphics.drawString(font, "Новый заказ появится автоматически.", left + 22, top + 126, MUTED);
            graphics.drawString(font, "Проверь меню чуть позже.", left + 22, top + 144, MUTED);
        } else {
            drawLines(graphics, ClientVillageData.orderSummary, left + 22, top + 108, 4, 17);
            graphics.drawString(font, "Подойди к взрослому жителю этой деревни.", left + 22, top + 174, 0xFFD6DCE2);
        }
    }

    private void drawMetric(GuiGraphics graphics, int x, int y, String translationKey, int value, int color) {
        graphics.drawString(font, Component.translatable(translationKey, value), x, y, TEXT);
        int bounded = Math.max(0, Math.min(100, value));
        graphics.fill(x, y + 13, x + 132, y + 17, 0xFF303943);
        graphics.fill(x, y + 13, x + bounded * 132 / 100, y + 17, color);
    }

    private void drawCard(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, 0xFF0B1017);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF252F3A);
        graphics.fill(x + 5, y + 5, x + width - 5, y + 6, 0xFF586674);
    }

    private void drawLines(GuiGraphics graphics, String text, int x, int y, int maxLines, int spacing) {
        if (text == null || text.isBlank()) {
            graphics.drawString(font, Component.translatable("village_reputation.no_entries"), x, y, MUTED);
            return;
        }
        String[] lines = text.split("\\n");
        for (int i = 0; i < Math.min(maxLines, lines.length); i++) {
            String line = lines[i];
            if (line.length() > 44) line = line.substring(0, 41) + "...";
            graphics.drawString(font, "• " + line, x, y + i * spacing, 0xFFD6DCE2);
        }
    }

    private static String shortId(String id) { return id.length() > 8 ? id.substring(0, 8) : id; }

    private static Component status(int reputation) {
        if (reputation == 0) return Component.translatable("village_reputation.status.enemy");
        if (reputation < 20) return Component.translatable("village_reputation.status.unwelcome");
        if (reputation <= 25) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 49) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 74) return Component.translatable("village_reputation.status.neutral");
        if (reputation <= 89) return Component.translatable("village_reputation.status.friend");
        if (reputation <= 99) return Component.translatable("village_reputation.status.respected");
        return Component.translatable("village_reputation.status.hero");
    }

    private static int statusColor(int reputation) {
        if (reputation == 0) return 0xFFE35C55;
        if (reputation < 20) return 0xFFD98654;
        if (reputation <= 25) return 0xFFE0B85A;
        if (reputation <= 49) return 0xFFC9B77A;
        if (reputation <= 74) return 0xFFB9C2CA;
        if (reputation <= 89) return 0xFF79C879;
        if (reputation <= 99) return 0xFF55D4A0;
        return 0xFFFFD76A;
    }
}
