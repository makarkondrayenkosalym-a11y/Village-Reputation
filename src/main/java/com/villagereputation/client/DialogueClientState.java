package com.villagereputation.client;

import com.villagereputation.network.ConversationUiPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Client-side feed and router for passive speech and active conversations. */
public final class DialogueClientState {
    private static final int MAX_PASSIVE_LINES = 80;
    private static final List<PassiveLine> PASSIVE_LINES = new ArrayList<>();

    private DialogueClientState() {}

    public record PassiveLine(String speaker, String message, int tone, long receivedAt) {}

    public static void addPassive(String speaker, String message, int tone) {
        if (message == null || message.isBlank()) return;
        PASSIVE_LINES.add(new PassiveLine(safe(speaker, 64), safe(message, 512),
                Math.max(0, Math.min(4, tone)), System.currentTimeMillis()));
        while (PASSIVE_LINES.size() > MAX_PASSIVE_LINES) PASSIVE_LINES.remove(0);
    }

    public static List<PassiveLine> passiveLines() {
        return List.copyOf(PASSIVE_LINES);
    }

    public static void acceptConversationPacket(ConversationUiPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        if (packet.action() == ConversationUiPacket.OPEN) {
            minecraft.setScreen(new VillagerConversationScreen(
                    packet.villagerId(), packet.speaker(), packet.message()));
            return;
        }

        if (packet.action() == ConversationUiPacket.CLOSE) {
            if (minecraft.screen instanceof VillagerConversationScreen
                    || minecraft.screen instanceof VillageEventPromptScreen) minecraft.setScreen(null);
            return;
        }
        if (packet.action() == ConversationUiPacket.EVENT_PROMPT) {
            minecraft.setScreen(new VillageEventPromptScreen(packet.token(), packet.message()));
            return;
        }

        VillagerConversationScreen screen = minecraft.screen instanceof VillagerConversationScreen
                ? (VillagerConversationScreen) minecraft.screen : null;
        if (screen == null) {
            if (packet.action() == ConversationUiPacket.CHOICES) {
                minecraft.setScreen(new VillagerConversationScreen(packet.villagerId(),
                        "Житель деревни", "Житель ждёт твоего ответа."));
            } else if (packet.action() == ConversationUiPacket.LINE) {
                addPassive(packet.speaker(), packet.message(), packet.tone());
            }
            if (!(minecraft.screen instanceof VillagerConversationScreen)) return;
            screen = (VillagerConversationScreen) minecraft.screen;
        }

        switch (packet.action()) {
            case ConversationUiPacket.LINE ->
                    screen.addLine(packet.speaker(), packet.message(), packet.tone());
            case ConversationUiPacket.CHOICES ->
                    screen.setChoices(packet.villagerId(), packet.token(), packet.message(), packet.entries());
            case ConversationUiPacket.THINKING ->
                    screen.setThinking(packet.message());
            case ConversationUiPacket.NEWS_PAGE ->
                    screen.setNewsPage(packet.token(), packet.page(), packet.pageCount(),
                            packet.startIndex(), packet.entries());
            case ConversationUiPacket.NEWS_DETAIL ->
                    screen.setNewsDetail(packet.speaker(), packet.message(), packet.page());
            default -> { }
        }
    }

    public static void renderFeed(GuiGraphics graphics, int screenWidth, int screenHeight) {
        if (PASSIVE_LINES.isEmpty() || Minecraft.getInstance().screen != null) return;
        PassiveLine line = PASSIVE_LINES.get(PASSIVE_LINES.size() - 1);
        long age = System.currentTimeMillis() - line.receivedAt();
        if (age > 7600L) return;

        float opacity = age > 5600L ? (7600L - age) / 2000.0F : 1.0F;
        int panelX = 12;
        int panelWidth = Math.min(310, Math.max(190, screenWidth - 24));
        int panelHeight = 48;
        int panelY = screenHeight - 78;
        int background = withAlpha(0xFF101820, 0.88F * opacity);
        int edge = withAlpha(accent(line.tone()), opacity);
        int heading = withAlpha(0xFFFFD27A, opacity);
        int textColor = withAlpha(0xFFE7ECF0, opacity);

        graphics.fill(panelX, panelY + 2, panelX + panelWidth, panelY + panelHeight + 2,
                withAlpha(0xFF05080B, 0.45F * opacity));
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, background);
        graphics.fill(panelX, panelY, panelX + 3, panelY + panelHeight, edge);
        graphics.drawString(Minecraft.getInstance().font,
                Component.literal("РЕПЛИКА ЖИТЕЛЯ · J — ЖУРНАЛ"),
                panelX + 10, panelY + 6, heading, false);

        String quote = line.speaker() + ": " + line.message();
        List<FormattedCharSequence> wrapped = Minecraft.getInstance().font.split(
                Component.literal(quote), panelWidth - 20);
        for (int i = 0; i < Math.min(2, wrapped.size()); i++) {
            graphics.drawString(Minecraft.getInstance().font, wrapped.get(i),
                    panelX + 10, panelY + 21 + i * 10, textColor, false);
        }
    }

    public static int accent(int tone) {
        return switch (tone) {
            case 1 -> 0xFF72D58A;
            case 2 -> 0xFFFFB45E;
            case 3 -> 0xFFE66B68;
            case 4 -> 0xFF8DA8C8;
            default -> 0xFF9BAAB8;
        };
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(255.0F * alpha)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
