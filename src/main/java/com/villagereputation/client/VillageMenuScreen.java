package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.SettingsPacket;
import com.villagereputation.network.TravelPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;

public final class VillageMenuScreen extends Screen {
    private static final int PANEL_WIDTH = 420;
    private static final int PANEL_HEIGHT = 320;
    private static final int GOLD = 0xFFFFC45B;
    private static final int TEXT = 0xFFE7E9EC;
    private static final int MUTED = 0xFF9BA7B3;
    private final int selectedTab;
    private final int villagePage;
    private final int selectedResident;

    private static final String[] TAB_KEYS = {
            "village_reputation.tab.reputation",
            "village_reputation.tab.villagers",
            "village_reputation.tab.economy",
            "village_reputation.tab.events",
            "village_reputation.tab.orders",
            "village_reputation.tab.villages"
    };

    public VillageMenuScreen() { this(0, 0, -1); }

    public VillageMenuScreen(int selectedTab) { this(selectedTab, 0, -1); }

    public VillageMenuScreen(int selectedTab, int villagePage) { this(selectedTab, villagePage, -1); }

    public VillageMenuScreen(int selectedTab, int villagePage, int selectedResident) {
        super(Component.translatable("village_reputation.menu.title"));
        this.selectedTab = Math.max(0, Math.min(5, selectedTab));
        int pageSize = this.selectedTab == 1 ? 10 : this.selectedTab == 2 ? 12 : 6;
        int entryCount = this.selectedTab == 1 ? residentEntryCount()
                : this.selectedTab == 2 ? warehouseEntryCount() : villageEntryCount();
        int maxPage = Math.max(0, (entryCount - 1) / pageSize);
        this.villagePage = Math.max(0, Math.min(maxPage, villagePage));
        this.selectedResident = selectedResident;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - PANEL_WIDTH / 2;
        int top = this.height / 2 - PANEL_HEIGHT / 2;

        for (int i = 0; i < TAB_KEYS.length; i++) {
            final int tab = i;
            // The selected tab is highlighted by its gold accent; keep the label itself clean.
            Component label = Component.translatable(TAB_KEYS[i]);
            addRenderableWidget(stoneButton(label,
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(tab)),
                    left + 8 + i * 68, top + 31, 66, 20,
                    selectedTab == i ? GOLD : 0xFF71808D));
        }

        boolean canEditSettings = Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.isCreative();
        if (canEditSettings) {
            addRenderableWidget(settingButton("guards", ClientVillageData.guardsEnabled, left + 8, top + 255));
            addRenderableWidget(settingButton("events", ClientVillageData.eventsEnabled, left + 89, top + 255));
            addRenderableWidget(settingButton("restoration", ClientVillageData.restorationEnabled, left + 170, top + 255));
            addRenderableWidget(settingButton("hud", ClientVillageData.hudEnabled, left + 251, top + 255));

            addRenderableWidget(stoneButton(Component.literal("−50"),
                    button -> changeRadius(-50), left + 325, top + 228, 38, 20, 0xFF8EA6B8));
            addRenderableWidget(stoneButton(Component.literal("+50"),
                    button -> changeRadius(50), left + 366, top + 228, 38, 20, 0xFF8EA6B8));
        }

        if (selectedTab == 5) addVillageTravelButtons(left, top);
        if (selectedTab == 1 && selectedResident < 0) addResidentButtons(left, top);
        if (selectedTab == 1 && selectedResident >= 0) {
            addRenderableWidget(stoneButton(Component.literal("‹ Назад к жителям"),
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(1, villagePage)),
                    left + 22, top + 214, 132, 20, GOLD));
        }
        if (selectedTab == 1 || selectedTab == 2 || selectedTab == 5) {
            int entries = selectedTab == 1 ? residentEntryCount()
                    : selectedTab == 2 ? warehouseEntryCount() : villageEntryCount();
            int pageSize = selectedTab == 1 ? 10 : selectedTab == 2 ? 12 : 6;
            int pages = Math.max(1, (entries + pageSize - 1) / pageSize);
            if (pages > 1) {
                int pagerX = selectedTab == 2 ? left + 336 : left + 326;
                int pagerY = selectedTab == 2 ? top + 214 : top + 84;
                if (villagePage > 0) {
                    addRenderableWidget(stoneButton(Component.literal("‹"),
                            button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(selectedTab, villagePage - 1)),
                            pagerX, pagerY, 28, 18, GOLD));
                }
                if (villagePage + 1 < pages) {
                    addRenderableWidget(stoneButton(Component.literal("›"),
                            button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(selectedTab, villagePage + 1)),
                            pagerX + 32, pagerY, 28, 18, GOLD));
                }
            }
        }
        addRenderableWidget(stoneButton(Component.translatable("village_reputation.close"),
                button -> onClose(), this.width / 2 - 48, top + 290, 96, 20, 0xFF8A929A));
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
            Button travel = stoneButton(Component.literal(reputation >= 100 ? "Перейти" : "Закрыто"),
                    button -> NetworkHandler.sendToServer(new TravelPacket(villageId)),
                    left + 326, top + 119 + shown * 15, 78, 18,
                    reputation >= 100 ? 0xFFFFC45B : 0xFF626B74);
            travel.active = reputation >= 100;
            addRenderableWidget(travel);
            shown++;
        }
    }

    private Button settingButton(String key, boolean value, int x, int y) {
        return stoneButton(Component.translatable("village_reputation.setting." + key,
                        Component.translatable(value ? "village_reputation.enabled" : "village_reputation.disabled")),
                button -> toggle(key, !value), x, y, 78, 20,
                value ? 0xFF70C987 : 0xFF78818A);
    }

    private Button stoneButton(Component label, Button.OnPress action,
                               int x, int y, int width, int height, int accent) {
        return new StoneButton(x, y, width, height, label, action, accent);
    }

    /**
     * Pixel-edged stone button with a smoothly animated hover highlight.
     * It keeps vanilla Button input, narration, keyboard focus and click sounds.
     */
    private static final class StoneButton extends Button {
        private final int accent;
        private float hoverAmount;

        private StoneButton(int x, int y, int width, int height, Component label,
                            Button.OnPress action, int accent) {
            super(x, y, width, height, label, action, Button.DEFAULT_NARRATION);
            this.accent = accent;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            float target = isActive() && isHoveredOrFocused() ? 1.0F : 0.0F;
            hoverAmount += (target - hoverAmount) * Math.min(0.48F, 0.10F + partialTick * 0.38F);

            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            int base = isActive() ? 0xFF303A45 : 0xFF242A31;
            int face = mixColor(base, 0xFF536273, hoverAmount * 0.72F);
            int edge = isActive() ? 0xFF10151B : 0xFF171B20;
            int text = isActive() ? mixColor(0xFFE0E5EA, 0xFFFFE2A0, hoverAmount) : 0xFF78818A;

            graphics.fill(x, y + 2, x + w, y + h + 1, 0xFF080B0F);
            graphics.fill(x, y, x + w, y + h, edge);
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
            graphics.fill(x + 3, y + 2, x + w - 3, y + 3,
                    mixColor(0xFF596572, accent, 0.45F + hoverAmount * 0.45F));
            graphics.fill(x + 2, y + 3, x + 3, y + h - 2, accent);
            graphics.fill(x + 3, y + h - 2, x + w - 2, y + h - 1,
                    mixColor(0xFF202832, accent, hoverAmount * 0.35F));
            if (hoverAmount > 0.02F) {
                graphics.fill(x + 4, y + 1, x + w - 4, y + 2,
                        mixColor(0xFF596572, accent, hoverAmount));
            }
            // Fit every label inside its button so text and glyphs never spill over the edges.
            net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
            float textWidth = Math.max(1.0F, font.width(getMessage()));
            float textScale = Math.min(1.0F, (w - 12.0F) / textWidth);
            graphics.pose().pushPose();
            graphics.pose().translate(x + w / 2.0F, y + (h - font.lineHeight) / 2.0F, 0.0F);
            graphics.pose().scale(textScale, 1.0F, 1.0F);
            graphics.drawCenteredString(font, getMessage(), 0, 0, text);
            graphics.pose().popPose();
        }

        private static int mixColor(int from, int to, float amount) {
            float t = Math.max(0.0F, Math.min(1.0F, amount));
            int red = (int) (((from >> 16) & 255) * (1.0F - t) + ((to >> 16) & 255) * t);
            int green = (int) (((from >> 8) & 255) * (1.0F - t) + ((to >> 8) & 255) * t);
            int blue = (int) ((from & 255) * (1.0F - t) + (to & 255) * t);
            return 0xFF000000 | red << 16 | green << 8 | blue;
        }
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
        // Small pixel-corner details make the frame feel closer to a vanilla inventory panel.
        graphics.fill(left + 7, top + 14, left + 9, top + 24, 0xFF8A7045);
        graphics.fill(left + PANEL_WIDTH - 9, top + 14, left + PANEL_WIDTH - 7, top + 24, 0xFF8A7045);
        graphics.fill(left + 8, top + PANEL_HEIGHT - 8, left + 34, top + PANEL_HEIGHT - 7, 0xFF586674);
        graphics.fill(left + PANEL_WIDTH - 34, top + PANEL_HEIGHT - 8, left + PANEL_WIDTH - 8, top + PANEL_HEIGHT - 7, 0xFF586674);

        graphics.drawCenteredString(font, title, this.width / 2, top + 13, 0xFFF4E4C1);
        graphics.drawString(font, "◆", left + 12, top + 14, GOLD);
        graphics.drawString(font, "◆", left + PANEL_WIDTH - 20, top + 14, GOLD);
        graphics.fill(left + 8, top + 55, left + PANEL_WIDTH - 8, top + 56, 0xFF56616D);
        graphics.fill(left + 8, top + 57, left + 8 + (selectedTab + 1) * 62, top + 58, 0xFFB98A42);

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
        graphics.drawString(font, "Сейчас: " + currentBenefit(score),
                left + 22, top + 143, GOLD);
        graphics.drawString(font, "Следующая цель: " + nextReputationGoal(score),
                left + 22, top + 158, 0xFFD6DCE2);
        graphics.drawString(font, Component.translatable("village_reputation.history"),
                left + 22, top + 188, GOLD);
        drawLines(graphics, ClientVillageData.reputationHistory, left + 22, top + 201, 1, 12);
    }

    private void renderVillagers(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, 316, 132);
        graphics.drawString(font, Component.translatable("village_reputation.population",
                ClientVillageData.population), left + 22, top + 86, TEXT);
        graphics.drawString(font, Component.translatable("village_reputation.relationships",
                ClientVillageData.relationships, ClientVillageData.familyLinks),
                left + 22, top + 103, 0xFFCAD5DF);
        graphics.drawString(font, "Стража: " + ClientVillageData.guardCount
                        + "   Мэр: " + (ClientVillageData.mayorName.isBlank() ? "не выбран" : ClientVillageData.mayorName),
                left + 22, top + 120, 0xFFB7C7D5);
        graphics.drawString(font, Component.translatable("village_reputation.residents_header"),
                left + 22, top + 137, GOLD);
        if (residentEntryCount() > 10) {
            graphics.drawString(font, (villagePage + 1) + "/" + ((residentEntryCount() + 9) / 10),
                    left + 350, top + 106, MUTED);
        }
        if (selectedResident >= 0) drawResidentProfile(graphics, left, top);
        else drawResidentsGrid(graphics, left, top);
    }

    private void addResidentButtons(int left, int top) {
        String summary = ClientVillageData.residentSummary;
        if (summary == null || summary.isBlank()) return;
        String[] residents = summary.split("\\n");
        int start = villagePage * 10;
        for (int i = start; i < Math.min(start + 10, residents.length); i++) {
            int visible = i - start;
            int column = visible % 2;
            int row = visible / 2;
            String[] fields = residents[i].split("\\|", -1);
            if (fields.length < 6) continue;
            final int selected = i;
            String label = fields[1] + " — " + fields[2];
            if (label.length() > 23) label = label.substring(0, 20) + "...";
            addRenderableWidget(stoneButton(Component.literal(label),
                    button -> Minecraft.getInstance().setScreen(new VillageMenuScreen(1, villagePage, selected)),
                    left + 22 + column * 148, top + 151 + row * 11, 140, 11, 0xFF71808D));
        }
    }

    private void drawResidentProfile(GuiGraphics graphics, int left, int top) {
        String summary = ClientVillageData.residentSummary;
        if (summary == null || summary.isBlank()) return;
        String[] residents = summary.split("\\n");
        if (selectedResident >= residents.length) return;
        String[] fields = residents[selectedResident].split("\\|", -1);
        if (fields.length < 6) return;
        drawCard(graphics, left + 22, top + 148, 370, 61);
        graphics.drawString(font, fields[4], left + 32, top + 158, GOLD);
        graphics.drawString(font, "Профессия: " + fields[2], left + 32, top + 173, TEXT);
        int age;
        try { age = Integer.parseInt(fields[3]); } catch (NumberFormatException ignored) { age = 0; }
        graphics.drawString(font, "Возраст: " + (age > 0 ? age + " лет" : "неизвестен"),
                left + 32, top + 187, TEXT);
        String links = fields[5].isBlank() ? "Связи: пока не установлены" : "Связи: " + fields[5];
        if (links.length() > 57) links = links.substring(0, 54) + "...";
        graphics.drawString(font, links, left + 32, top + 201, MUTED);
    }

    private void drawResidentsGrid(GuiGraphics graphics, int left, int top) {
        String summary = ClientVillageData.residentSummary;
        if (summary == null || summary.isBlank()) {
            graphics.drawString(font, Component.translatable("village_reputation.no_entries"),
                    left + 22, top + 145, MUTED);
            return;
        }
        String[] residents = summary.split("\\n");
        int start = villagePage * 10;
        for (int i = start; i < Math.min(start + 10, residents.length); i++) {
            int visibleIndex = i - start;
            int column = visibleIndex % 2;
            int row = visibleIndex / 2;
            // Resident rows are rendered as clickable buttons in addResidentButtons().
        }
    }

    private void renderEconomy(GuiGraphics graphics, int left, int top) {
        drawCard(graphics, left + 12, top + 76, PANEL_WIDTH - 24, 152);
        drawMetric(graphics, left + 22, top + 87, "village_reputation.food", ClientVillageData.food, 0xFF75B96B);
        drawMetric(graphics, left + 174, top + 87, "village_reputation.wealth", ClientVillageData.wealth, 0xFFFFC45B);
        drawMetric(graphics, left + 22, top + 114, "village_reputation.safety", ClientVillageData.safety, 0xFF73A9D7);
        drawMetric(graphics, left + 174, top + 114, "village_reputation.wellbeing", ClientVillageData.wellbeing, 0xFFC28ADC);
        graphics.drawString(font, "Склад деревни · реальные запасы", left + 22, top + 143, GOLD);

        String summary = ClientVillageData.warehouseSummary;
        if (summary == null || summary.isBlank()) {
            graphics.drawString(font, "Пока нет сохранённых запасов.", left + 22, top + 161, MUTED);
            return;
        }
        String[] entries = summary.split("\\n");
        int start = villagePage * 12;
        int shown = 0;
        for (int index = start; index < entries.length && shown < 12; index++) {
            String[] fields = entries[index].split("\\\\|", -1);
            if (fields.length < 2) continue;
            int amount;
            try {
                amount = Integer.parseInt(fields[1]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (amount <= 0) continue;
            ResourceLocation itemId = ResourceLocation.tryParse(fields[0]);
            if (itemId == null) continue;
            var item = BuiltInRegistries.ITEM.get(itemId);
            String name = Component.translatable(item.getDescriptionId()).getString();
            String suffix = " ×" + amount;
            while (font.width(name + suffix) > 116 && name.length() > 3) {
                name = name.substring(0, name.length() - 2) + "…";
            }
            int column = shown % 3;
            int row = shown / 3;
            graphics.drawString(font, name + suffix,
                    left + 22 + column * 126, top + 160 + row * 14, TEXT);
            shown++;
        }
        int pages = Math.max(1, (warehouseEntryCount() + 11) / 12);
        if (pages > 1) {
            graphics.drawString(font, "Страница " + (villagePage + 1) + "/" + pages,
                    left + 22, top + 216, MUTED);
        }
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

    private static int warehouseEntryCount() {
        String summary = ClientVillageData.warehouseSummary;
        return summary == null || summary.isBlank() ? 0 : summary.split("\\n").length;
    }

    private static int residentEntryCount() {
        String summary = ClientVillageData.residentSummary;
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
        drawCard(graphics, left + 12, top + 76, 316, 146);
        graphics.drawString(font, "Заказ деревни и разрешение мэра", left + 22, top + 86, GOLD);
        if (ClientVillageData.orderSummary == null || ClientVillageData.orderSummary.isBlank()) {
            graphics.drawString(font, "Сейчас активных контрактов нет.", left + 22, top + 108, TEXT);
            graphics.drawString(font, "Новый появится автоматически · 50 вариантов.", left + 22, top + 126, MUTED);
        } else {
            drawLines(graphics, ClientVillageData.orderSummary, left + 22, top + 108, 5, 12);
        }
        graphics.drawString(font, "Разрешение мэра:", left + 22, top + 166, GOLD);
        graphics.drawString(font, "1. Выполни задание деревни; 2. репутация >60.", left + 22, top + 181, TEXT);
        graphics.drawString(font, "3. 10 изумрудов и Shift + ПКМ по мэру.", left + 22, top + 196, TEXT);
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

    private static String currentBenefit(int reputation) {
        if (reputation == 0) return "Враг деревни: стража атакует";
        if (reputation < 5) return "Изгнание: стража требует уйти";
        if (reputation < 10) return "Стража не выгоняет, но торговля закрыта";
        if (reputation < 25) return "Торговля открыта, цены очень высокие";
        if (reputation < 50) return "Торговля доступна, цены постепенно снижаются";
        if (reputation < 60) return "Обычные цены у торговцев";
        if (reputation == 60) return "Первая скидка 5% на торговлю";
        if (reputation < 75) return "Скидки и разрешение мэра на дом";
        if (reputation < 90) return "Скидки и более частая помощь едой";
        if (reputation < 100) return "Большие скидки и особое доверие жителей";
        return "Подарки жителей и быстрое перемещение";
    }

    private static String nextReputationGoal(int reputation) {
        if (reputation < 5) return "5 — стража перестанет выгонять";
        if (reputation < 10) return "10 — жители снова начнут торговать";
        if (reputation < 25) return "25 — цены станут заметно ниже";
        if (reputation < 50) return "50 — обычные цены";
        if (reputation < 60) return "60 — первая скидка на торговлю";
        if (reputation == 60) return "61 — разрешение мэра на дом";
        if (reputation < 75) return "75 — ещё большие скидки";
        if (reputation < 90) return "90 — большие скидки";
        if (reputation < 100) return "100 — подарки и быстрое перемещение";
        return "Все награды репутации открыты";
    }

    private static Component status(int reputation) {
        if (reputation == 0) return Component.translatable("village_reputation.status.enemy");
        if (reputation <= 4) return Component.translatable("village_reputation.status.unwelcome");
        if (reputation <= 25) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 49) return Component.translatable("village_reputation.status.suspicious");
        if (reputation <= 74) return Component.translatable("village_reputation.status.neutral");
        if (reputation <= 89) return Component.translatable("village_reputation.status.friend");
        if (reputation <= 99) return Component.translatable("village_reputation.status.respected");
        return Component.translatable("village_reputation.status.hero");
    }

    private static int statusColor(int reputation) {
        if (reputation == 0) return 0xFFE35C55;
        if (reputation <= 4) return 0xFFD98654;
        if (reputation <= 25) return 0xFFE0B85A;
        if (reputation <= 49) return 0xFFC9B77A;
        if (reputation <= 74) return 0xFFB9C2CA;
        if (reputation <= 89) return 0xFF79C879;
        if (reputation <= 99) return 0xFF55D4A0;
        return 0xFFFFD76A;
    }
}
