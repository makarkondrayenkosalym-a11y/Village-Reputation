package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.VillageEventChoicePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Vanilla-container styled yes/no request window with a scroll-safe text viewport. */
public final class VillageEventPromptScreen extends Screen {
    private final String eventId;
    private final String message;
    private boolean submitted;
    private double messageScroll;

    public VillageEventPromptScreen(String eventId, String message) {
        super(Component.literal("Просьба жителя"));
        this.eventId = safe(eventId, 64);
        this.message = safe(message, 2048);
    }

    private int panelWidth() { return Math.min(344, Math.max(230, width - 16)); }
    private int panelHeight() { return Math.min(220, Math.max(158, height - 12)); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return (height - panelHeight()) / 2; }
    private int textTop() { return top() + 49; }
    private int textBottom() { return top() + panelHeight() - 51; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int x = left();
        int y = top();
        int w = panelWidth();
        int h = panelHeight();

        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF202020);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFFC6C6C6);
        g.fill(x, y, x + w, y + h, 0xFFC6C6C6);
        g.fill(x, y, x + w, y + 2, 0xFFF3F3F3);
        g.fill(x, y, x + 2, y + h, 0xFFE4E4E4);
        g.fill(x, y + 4, x + w, y + 27, 0xFFB8B8B8);
        g.drawString(font, Component.literal("Просьба жителя"), x + 10, y + 11, 0xFF404040, false);
        g.drawString(font, Component.literal("Деревня ждёт твоего решения"),
                x + 10, y + 29, 0xFF606060, false);

        int tx = x + 8;
        int tw = w - 16;
        int tTop = textTop();
        int tBottom = textBottom();
        g.fill(tx, tTop, tx + tw, tBottom, 0xFF777777);
        g.fill(tx + 1, tTop + 1, tx + tw - 1, tBottom - 1, 0xFFEEEEEE);

        List<FormattedCharSequence> lines = font.split(Component.literal(message), Math.max(12, tw - 14));
        int totalHeight = lines.size() * 9 + 8;
        int viewHeight = tBottom - tTop - 8;
        messageScroll = clamp(messageScroll, 0.0D, Math.max(0, totalHeight - viewHeight));
        g.enableScissor(tx + 3, tTop + 3, tx + tw - 3, tBottom - 3);
        int lineY = tTop + 6 - (int) messageScroll;
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), tx + 7, lineY + i * 9, 0xFF404040, false);
        }
        g.disableScissor();
        drawScrollbar(g, tx + tw - 4, tTop + 3, 2, tBottom - tTop - 6, totalHeight, (int) messageScroll);

        int buttonY = y + h - 42;
        int gap = 6;
        int buttonW = (w - 24 - gap) / 2;
        drawButton(g, x + 8, buttonY, buttonW, 24, "Согласиться", mouseX, mouseY);
        drawButton(g, x + 8 + buttonW + gap, buttonY, buttonW, 24, "Отказаться", mouseX, mouseY);
        g.drawCenteredString(font, Component.literal("Отказ не снижает репутацию"),
                width / 2, y + h - 14, 0xFF686868);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h,
                            String label, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        g.fill(x, y, x + w, y + h, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hovered ? 0xFFE0E0E0 : 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFF2F2F2);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF888888);
        g.drawCenteredString(font, Component.literal(label), x + w / 2,
                y + (h - font.lineHeight) / 2, 0xFF404040);
    }

    private void drawScrollbar(GuiGraphics g, int x, int y, int w, int h,
                               int contentHeight, int scroll) {
        if (contentHeight <= h || h <= 8) return;
        g.fill(x, y, x + w, y + h, 0xFFB0B0B0);
        int knobHeight = Math.max(12, h * h / contentHeight);
        int maxScroll = contentHeight - h;
        int knobY = y + (h - knobHeight) * Math.max(0, Math.min(maxScroll, scroll)) / maxScroll;
        g.fill(x, knobY, x + w, knobY + knobHeight, 0xFF686868);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || submitted) return true;
        int w = panelWidth();
        int x = left();
        int y = top();
        int buttonY = y + panelHeight() - 42;
        int gap = 6;
        int buttonW = (w - 24 - gap) / 2;
        if (inside(mouseX, mouseY, x + 8, buttonY, buttonW, 24)) {
            submit(true);
            return true;
        }
        if (inside(mouseX, mouseY, x + 8 + buttonW + gap, buttonY, buttonW, 24)) {
            submit(false);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= left() + 8 && mouseX <= left() + panelWidth() - 8
                && mouseY >= textTop() && mouseY <= textBottom()) {
            int textWidth = panelWidth() - 30;
            int total = font.split(Component.literal(message), Math.max(12, textWidth)).size() * 9 + 8;
            int view = textBottom() - textTop() - 8;
            messageScroll = clamp(messageScroll + (delta > 0 ? -24 : 24),
                    0.0D, Math.max(0, total - view));
        }
        return true;
    }

    private void submit(boolean accept) {
        submitted = true;
        NetworkHandler.sendToServer(new VillageEventChoicePacket(eventId, accept));
        Minecraft.getInstance().setScreen(null);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            submit(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
