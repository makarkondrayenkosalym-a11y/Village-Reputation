package com.villagereputation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Vanilla-container styled, fully wrapped journal of passive villager lines. */
public final class VillagerDialogueJournalScreen extends Screen {
    private double scroll;

    public VillagerDialogueJournalScreen() {
        super(Component.literal("Журнал диалогов"));
    }

    private int panelWidth() { return Math.min(440, Math.max(180, width - 16)); }
    private int panelHeight() { return Math.min(290, Math.max(140, height - 12)); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return (height - panelHeight()) / 2; }
    private int listTop() { return top() + 39; }
    private int listBottom() { return top() + panelHeight() - 18; }
    private int listWidth() { return panelWidth() - 18; }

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
        g.fill(x + 4, y + 4, x + w - 4, y + 31, 0xFFB8B8B8);
        g.drawString(font, Component.literal("Журнал диалогов"), x + 10, y + 10, 0xFF404040, false);
        g.drawString(font, Component.literal("Пассивные реплики жителей · последние 80"),
                x + 10, y + 22, 0xFF626262, false);

        int viewX = x + 8;
        int viewY = listTop();
        int viewW = w - 16;
        int viewBottom = listBottom();
        g.fill(viewX, viewY, viewX + viewW, viewBottom, 0xFF777777);
        g.fill(viewX + 1, viewY + 1, viewX + viewW - 1, viewBottom - 1, 0xFFEEEEEE);

        List<DialogueClientState.PassiveLine> lines = DialogueClientState.passiveLines();
        int contentHeight = contentHeight(lines, viewW - 42);
        int viewHeight = viewBottom - viewY - 6;
        scroll = clamp(scroll, 0.0D, Math.max(0, contentHeight - viewHeight));
        int currentBottom = viewBottom - 4 - (int) scroll;

        if (lines.isEmpty()) {
            g.drawCenteredString(font, Component.literal("Пока никто ничего не сказал."),
                    x + w / 2, viewY + 14, 0xFF686868);
        } else {
            g.enableScissor(viewX + 3, viewY + 2, viewX + viewW - 3, viewBottom - 2);
            for (int i = lines.size() - 1; i >= 0; i--) {
                DialogueClientState.PassiveLine line = lines.get(i);
                List<FormattedCharSequence> wrapped = font.split(
                        Component.literal(line.message()), Math.max(12, viewW - 42));
                int rowHeight = 17 + wrapped.size() * 9;
                int rowTop = currentBottom - rowHeight;
                if (currentBottom >= viewY && rowTop <= viewBottom) {
                    g.fill(viewX + 3, rowTop, viewX + viewW - 5, currentBottom - 2,
                            i % 2 == 0 ? 0xFFF7F7F7 : 0xFFE5E5E5);
                    g.fill(viewX + 3, rowTop, viewX + 5, currentBottom - 2,
                            DialogueClientState.accent(line.tone()));
                    g.drawString(font, Component.literal(line.speaker()),
                            viewX + 10, rowTop + 3, 0xFF4A4A4A, false);
                    for (int j = 0; j < wrapped.size(); j++) {
                        g.drawString(font, wrapped.get(j), viewX + 10,
                                rowTop + 13 + j * 9, 0xFF404040, false);
                    }
                }
                currentBottom = rowTop - 3;
            }
            g.disableScissor();
        }
        drawScrollbar(g, viewX + viewW - 3, viewY + 2, 2, viewBottom - viewY - 4,
                contentHeight, (int) scroll);
        g.drawString(font, Component.literal("Колесо мыши — прокрутка"),
                x + 10, y + h - 12, 0xFF686868, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private int contentHeight(List<DialogueClientState.PassiveLine> lines, int textWidth) {
        int total = 0;
        for (DialogueClientState.PassiveLine line : lines) {
            total += 17 + font.split(Component.literal(line.message()), Math.max(12, textWidth)).size() * 9 + 3;
        }
        return Math.max(0, total - 3);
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
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= left() + 8 && mouseX <= left() + panelWidth() - 8
                && mouseY >= listTop() && mouseY <= listBottom()) {
            int total = contentHeight(DialogueClientState.passiveLines(), listWidth() - 40);
            int view = listBottom() - listTop() - 6;
            scroll = clamp(scroll + (delta > 0 ? -26 : 26), 0.0D, Math.max(0, total - view));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
