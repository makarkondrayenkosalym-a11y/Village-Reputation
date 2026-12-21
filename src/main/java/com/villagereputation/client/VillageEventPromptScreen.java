package com.villagereputation.client;

import com.villagereputation.network.NetworkHandler;
import com.villagereputation.network.VillageEventChoicePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Focused yes/no window for a time-limited request from a village resident. */
public final class VillageEventPromptScreen extends Screen {
    private final String eventId;
    private final String message;
    private boolean submitted;

    public VillageEventPromptScreen(String eventId, String message) {
        super(Component.literal("Просьба жителя"));
        this.eventId = safe(eventId, 64);
        this.message = safe(message, 2048);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xA8070B10);
        int panelWidth = Math.min(480, width - 24);
        int panelHeight = 208;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left + 4, top + 5, left + panelWidth + 4, top + panelHeight + 5, 0xA0000000);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFF111A23);
        graphics.fill(left, top, left + panelWidth, top + 3, 0xFFFFC45B);
        graphics.fill(left + 1, top + 3, left + panelWidth - 1, top + 43, 0xFF1B2935);
        graphics.fill(left + 14, top + 54, left + panelWidth - 14, top + 151, 0xFF0A1118);

        graphics.drawString(font, Component.literal("ПРОСЬБА ЖИТЕЛЯ"), left + 18, top + 12,
                0xFFFFD27A, false);
        graphics.drawString(font, Component.literal("Деревня ждёт твоего решения"),
                left + 18, top + 27, 0xFFAFBAC5, false);

        List<FormattedCharSequence> wrapped = font.split(Component.literal(message), panelWidth - 38);
        int y = top + 68;
        int maxLines = 6;
        for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
            graphics.drawString(font, wrapped.get(i), left + 22, y + i * 12, 0xFFE9EDF1, false);
        }

        drawButton(graphics, left + 22, top + 164, 196, 27,
                "СОГЛАСИТЬСЯ", mouseX, mouseY, 0xFF70C987);
        drawButton(graphics, left + panelWidth - 218, top + 164, 196, 27,
                "ОТКАЗАТЬСЯ БЕЗ ШТРАФА", mouseX, mouseY, 0xFFE16D67);
        graphics.drawCenteredString(font, Component.literal("Предложение действительно около минуты."),
                width / 2, top + 194, 0xFF8997A5);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int w, int h,
                            String label, int mouseX, int mouseY, int accent) {
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        graphics.fill(x, y + 2, x + w, y + h + 2, 0xFF070B10);
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF435363 : 0xFF263440);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, accent);
        graphics.fill(x + 1, y + 3, x + 3, y + h - 1, accent);
        graphics.drawCenteredString(font, Component.literal(label), x + w / 2,
                y + (h - font.lineHeight) / 2, hovered ? 0xFFFFE6B5 : 0xFFE3E9EF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || submitted) return true;
        int panelWidth = Math.min(480, width - 24);
        int panelHeight = 208;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        if (inside(mouseX, mouseY, left + 22, top + 164, 196, 27)) {
            submit(true);
            return true;
        }
        if (inside(mouseX, mouseY, left + panelWidth - 218, top + 164, 196, 27)) {
            submit(false);
            return true;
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
        if (keyCode == 256) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
