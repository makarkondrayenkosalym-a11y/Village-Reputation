package com.villagereputation.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Scrollable history of non-interactive villager speech heard during this client session. */
public final class VillagerDialogueJournalScreen extends Screen {
    private int scrollOffset;

    public VillagerDialogueJournalScreen() {
        super(Component.literal("Журнал диалогов"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xB8070B10);
        int panelWidth = Math.min(560, width - 24);
        int panelHeight = Math.min(430, height - 24);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left + 3, top + 4, left + panelWidth + 3, top + panelHeight + 4, 0x90000000);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFF111A23);
        graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFC45B);
        graphics.fill(left + 10, top + 44, left + panelWidth - 10, top + panelHeight - 42, 0xFF0A1118);

        graphics.drawString(font, Component.literal("ЖУРНАЛ ДИАЛОГОВ"), left + 18, top + 14, 0xFFFFD27A, false);
        graphics.drawString(font, Component.literal("Пассивные реплики жителей · за эту игровую сессию"),
                left + 18, top + 29, 0xFF9BAAB8, false);

        List<DialogueClientState.PassiveLine> lines = DialogueClientState.passiveLines();
        int lineHeight = 29;
        int visible = Math.max(1, (panelHeight - 104) / lineHeight);
        int end = Math.max(0, lines.size() - scrollOffset);
        int start = Math.max(0, end - visible);
        if (lines.isEmpty()) {
            graphics.drawCenteredString(font, Component.literal("Пока никто ничего не сказал."),
                    width / 2, top + 100, 0xFF9BAAB8);
        } else {
            int y = top + 54;
            for (int i = start; i < end; i++) {
                DialogueClientState.PassiveLine line = lines.get(i);
                graphics.fill(left + 16, y - 3, left + panelWidth - 16, y + 23, 0xFF17232E);
                graphics.fill(left + 16, y - 3, left + 18, y + 23,
                        DialogueClientState.accent(line.tone()));
                graphics.drawString(font, Component.literal(line.speaker()),
                        left + 26, y, DialogueClientState.accent(line.tone()), false);
                List<FormattedCharSequence> wrapped = font.split(
                        Component.literal(line.message()), panelWidth - 54);
                if (!wrapped.isEmpty()) {
                    graphics.drawString(font, wrapped.get(0), left + 26, y + 11, 0xFFE0E6EC, false);
                }
                y += lineHeight;
            }
        }

        graphics.drawString(font, Component.literal("Колесо мыши — прокрутка"),
                left + 18, top + panelHeight - 25, 0xFF8795A3, false);
        graphics.drawCenteredString(font, Component.literal("ESC — закрыть"),
                left + panelWidth - 74, top + panelHeight - 25, 0xFFFFC45B);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int max = Math.max(0, DialogueClientState.passiveLines().size() - 1);
        scrollOffset = Math.max(0, Math.min(max, scrollOffset + (delta > 0 ? 3 : -3)));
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
    public boolean isPauseScreen() {
        return false;
    }
}
