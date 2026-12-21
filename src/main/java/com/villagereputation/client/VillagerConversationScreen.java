package com.villagereputation.client;

import com.villagereputation.network.ConversationChoicePacket;
import com.villagereputation.network.ConversationClosePacket;
import com.villagereputation.network.ConversationNewsActionPacket;
import com.villagereputation.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Centered, clickable conversation window. Choices are validated by the server. */
public final class VillagerConversationScreen extends Screen {
    private final String initialVillagerId;
    private String villagerId;
    private String villagerName;
    private String choiceToken = "";
    private String newsToken = "";
    private String prompt = "Житель внимательно смотрит на тебя.";
    private String status = "Выбери тему разговора.";
    private final List<DialogueLine> history = new ArrayList<>();
    private List<String> choices = List.of();
    private List<String> newsEntries = List.of();
    private int newsPage;
    private int newsPageCount;
    private int newsStartIndex;
    private String newsHeadline = "";
    private String newsDetail = "";
    private int newsDetailPage;
    private int mode;
    private int historyScroll;
    private boolean waiting;

    private static final int MODE_CHOICES = 0;
    private static final int MODE_NEWS = 1;
    private static final int MODE_DETAIL = 2;

    public VillagerConversationScreen(String villagerId, String villagerName, String intro) {
        super(Component.literal("Разговор с жителем"));
        this.initialVillagerId = safe(villagerId, 64);
        this.villagerId = this.initialVillagerId;
        this.villagerName = safe(villagerName, 64);
        if (intro != null && !intro.isBlank()) addLine(this.villagerName, intro, 0);
    }

    public void addLine(String speaker, String message, int tone) {
        if (message == null || message.isBlank()) return;
        history.add(new DialogueLine(safe(speaker, 64), safe(message, 512), Math.max(0, Math.min(4, tone))));
        while (history.size() > 40) history.remove(0);
        historyScroll = 0;
    }

    public void setChoices(String id, String token, String nextPrompt, List<String> newChoices) {
        if (id != null && !id.isBlank()) villagerId = safe(id, 64);
        choiceToken = safe(token, 64);
        prompt = safe(nextPrompt, 256);
        choices = newChoices == null ? List.of() : List.copyOf(newChoices);
        waiting = choices.isEmpty();
        status = waiting ? "Житель обдумывает ответ..." : "Выбери, что сказать дальше.";
    }

    public void setThinking(String text) {
        choices = List.of();
        waiting = true;
        status = safe(text, 256);
        mode = MODE_CHOICES;
    }

    public void setNewsPage(String token, int page, int pageCount, int startIndex, List<String> entries) {
        newsToken = safe(token, 64);
        newsPage = Math.max(0, page);
        newsPageCount = Math.max(0, pageCount);
        newsStartIndex = Math.max(0, startIndex);
        newsEntries = entries == null ? List.of() : List.copyOf(entries);
        mode = MODE_NEWS;
    }

    public void setNewsDetail(String headline, String detail, int page) {
        newsHeadline = safe(headline, 512);
        newsDetail = safe(detail, 1800);
        newsDetailPage = Math.max(0, page);
        mode = MODE_DETAIL;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xA8070B10);
        int panelWidth = Math.min(560, Math.max(300, width - 20));
        int panelHeight = Math.min(438, Math.max(320, height - 16));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left + 4, top + 5, left + panelWidth + 4, top + panelHeight + 5, 0xA0000000);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFF111A23);
        graphics.fill(left, top, left + panelWidth, top + 3, 0xFFFFC45B);
        graphics.fill(left + 1, top + 3, left + panelWidth - 1, top + 45, 0xFF1B2935);
        graphics.fill(left + 15, top + 55, left + panelWidth - 15, top + panelHeight - 204, 0xFF0A1118);

        graphics.drawString(font, Component.literal("РАЗГОВОР"), left + 18, top + 11, 0xFFFFD27A, false);
        graphics.drawString(font, Component.literal(villagerName), left + 18, top + 25, 0xFFF0F3F6, false);
        graphics.drawString(font, Component.literal("Реплики жителей сохраняются отдельно от игрового чата."),
                left + 18, top + 40, 0xFF9BAAB8, false);

        drawClose(graphics, left, top, panelWidth, mouseX, mouseY);
        if (mode == MODE_CHOICES && !newsEntries.isEmpty()) {
            drawButton(graphics, left + panelWidth - 104, top + 57, 88, 20,
                    "ХРОНИКА", mouseX, mouseY, 0xFFB88C54);
        } else if (mode != MODE_CHOICES) {
            drawButton(graphics, left + panelWidth - 104, top + 57, 88, 20,
                    "ТЕМЫ", mouseX, mouseY, 0xFFFFC45B);
        }

        drawHistory(graphics, left, top, panelWidth, panelHeight);
        if (mode == MODE_CHOICES) {
            drawChoices(graphics, left, top, panelWidth, panelHeight, mouseX, mouseY);
        } else if (mode == MODE_NEWS) {
            drawNews(graphics, left, top, panelWidth, panelHeight, mouseX, mouseY);
        } else {
            drawNewsDetail(graphics, left, top, panelWidth, panelHeight, mouseX, mouseY);
        }
        graphics.drawCenteredString(font, Component.literal("ESC — завершить разговор"),
                width / 2, top + panelHeight - 17, 0xFF8493A2);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawClose(GuiGraphics graphics, int left, int top, int panelWidth, int mouseX, int mouseY) {
        drawButton(graphics, left + panelWidth - 34, top + 10, 22, 20, "×",
                mouseX, mouseY, 0xFFE16D67);
    }

    private void drawHistory(GuiGraphics graphics, int left, int top, int panelWidth, int panelHeight) {
        int boxTop = top + 55;
        int boxBottom = top + panelHeight - 204;
        int available = Math.max(54, boxBottom - boxTop - 8);
        int visibleLines = Math.max(2, available / 23);
        int end = Math.max(0, history.size() - historyScroll);
        int start = Math.max(0, end - visibleLines);
        int y = boxTop + 8;
        for (int i = start; i < end; i++) {
            DialogueLine line = history.get(i);
            graphics.drawString(font, Component.literal(line.speaker()),
                    left + 24, y, DialogueClientState.accent(line.tone()), false);
            List<FormattedCharSequence> wrapped = font.split(
                    Component.literal(line.message()), panelWidth - 56);
            if (!wrapped.isEmpty()) {
                graphics.drawString(font, wrapped.get(0), left + 24, y + 10, 0xFFE5EAF0, false);
            }
            y += 23;
        }
        if (history.isEmpty()) {
            graphics.drawString(font, Component.literal("Пока нет реплик."),
                    left + 24, boxTop + 15, 0xFF8997A5, false);
        }
    }

    private void drawChoices(GuiGraphics graphics, int left, int top, int panelWidth,
                             int panelHeight, int mouseX, int mouseY) {
        int choiceTop = top + panelHeight - 184;
        graphics.drawString(font, Component.literal(waiting ? status : prompt),
                left + 18, choiceTop - 16, waiting ? 0xFFFFD27A : 0xFFB9C5CF, false);
        if (choices.isEmpty()) {
            graphics.fill(left + 18, choiceTop + 8, left + panelWidth - 18, choiceTop + 48, 0xFF17232E);
            graphics.drawCenteredString(font, Component.literal(status),
                    left + panelWidth / 2, choiceTop + 22, 0xFFFFD27A);
            return;
        }

        int gap = 6;
        int columnWidth = (panelWidth - 42) / 2;
        for (int i = 0; i < choices.size(); i++) {
            int column = i % 2;
            int row = i / 2;
            int x = left + 14 + column * (columnWidth + gap);
            int y = choiceTop + row * 22;
            String label = (i + 1) + ". " + choices.get(i);
            drawButton(graphics, x, y, columnWidth, 20, fit(label, columnWidth - 12),
                    mouseX, mouseY, i == 5 ? 0xFF8997A5 : 0xFFFFC45B);
        }
    }

    private void drawNews(GuiGraphics graphics, int left, int top, int panelWidth,
                          int panelHeight, int mouseX, int mouseY) {
        int listTop = top + 91;
        graphics.drawString(font, Component.literal("ХРОНИКА ДЕРЕВНИ · " + (newsPage + 1) + "/" + Math.max(1, newsPageCount)),
                left + 18, top + 82, 0xFFFFD27A, false);
        if (newsEntries.isEmpty()) {
            graphics.drawCenteredString(font, Component.literal("В хронике пока нет записей."),
                    left + panelWidth / 2, listTop + 20, 0xFF9BAAB8);
        } else {
            for (int i = 0; i < newsEntries.size(); i++) {
                int y = listTop + i * 29;
                drawButton(graphics, left + 18, y, panelWidth - 36, 25,
                        fit((newsStartIndex + i + 1) + ". " + newsEntries.get(i), panelWidth - 56),
                        mouseX, mouseY, 0xFFB88C54);
            }
        }
        int navY = top + panelHeight - 58;
        if (newsPage > 0) drawButton(graphics, left + 18, navY, 110, 22,
                "‹ Предыдущая", mouseX, mouseY, 0xFFB88C54);
        if (newsPage + 1 < newsPageCount) drawButton(graphics,
                left + panelWidth - 128, navY, 110, 22, "Следующая ›",
                mouseX, mouseY, 0xFFB88C54);
    }

    private void drawNewsDetail(GuiGraphics graphics, int left, int top, int panelWidth,
                                int panelHeight, int mouseX, int mouseY) {
        graphics.drawString(font, Component.literal("ПОДРОБНОСТИ СОБЫТИЯ"),
                left + 18, top + 82, 0xFFFFD27A, false);
        graphics.drawString(font, Component.literal(newsHeadline),
                left + 18, top + 103, 0xFFF0F3F6, false);
        int y = top + 126;
        List<FormattedCharSequence> wrapped = font.split(
                Component.literal(newsDetail), panelWidth - 38);
        int maxLines = Math.max(3, (panelHeight - 205) / 10);
        for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
            graphics.drawString(font, wrapped.get(i), left + 19, y + i * 11, 0xFFD8E0E7, false);
        }
        drawButton(graphics, left + 18, top + panelHeight - 58, 160, 22,
                "‹ Назад к хронике", mouseX, mouseY, 0xFFFFC45B);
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

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        String shortened = text;
        while (!shortened.isEmpty() && font.width(shortened + "…") > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "…";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int panelWidth = Math.min(560, Math.max(300, width - 20));
        int panelHeight = Math.min(438, Math.max(320, height - 16));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        if (inside(mouseX, mouseY, left + panelWidth - 34, top + 10, 22, 20)) {
            closeConversation();
            return true;
        }
        if (mode == MODE_CHOICES && !newsToken.isEmpty()
                && inside(mouseX, mouseY, left + panelWidth - 104, top + 57, 88, 20)) {
            mode = MODE_NEWS;
            return true;
        }
        if (mode != MODE_CHOICES
                && inside(mouseX, mouseY, left + panelWidth - 104, top + 57, 88, 20)) {
            mode = MODE_CHOICES;
            return true;
        }

        if (mode == MODE_CHOICES && !waiting && !choices.isEmpty()) {
            int choiceTop = top + panelHeight - 184;
            int columnWidth = (panelWidth - 42) / 2;
            for (int i = 0; i < choices.size(); i++) {
                int column = i % 2;
                int row = i / 2;
                int x = left + 14 + column * (columnWidth + 6);
                int y = choiceTop + row * 22;
                if (inside(mouseX, mouseY, x, y, columnWidth, 20)) {
                    NetworkHandler.sendToServer(new ConversationChoicePacket(villagerId, choiceToken, i));
                    choices = List.of();
                    waiting = true;
                    status = "Житель обдумывает ответ...";
                    return true;
                }
            }
        } else if (mode == MODE_NEWS) {
            int listTop = top + 91;
            for (int i = 0; i < newsEntries.size(); i++) {
                int y = listTop + i * 29;
                if (inside(mouseX, mouseY, left + 18, y, panelWidth - 36, 25)) {
                    NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                            villagerId, newsToken, 1, newsStartIndex + i, newsPage));
                    return true;
                }
            }
            int navY = top + panelHeight - 58;
            if (newsPage > 0 && inside(mouseX, mouseY, left + 18, navY, 110, 22)) {
                NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                        villagerId, newsToken, 0, newsPage - 1, newsPage));
                return true;
            }
            if (newsPage + 1 < newsPageCount
                    && inside(mouseX, mouseY, left + panelWidth - 128, navY, 110, 22)) {
                NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                        villagerId, newsToken, 0, newsPage + 1, newsPage));
                return true;
            }
        } else if (mode == MODE_DETAIL
                && inside(mouseX, mouseY, left + 18, top + panelHeight - 58, 160, 22)) {
            NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                    villagerId, newsToken, 0, newsDetailPage, newsDetailPage));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int max = Math.max(0, history.size() - 2);
        historyScroll = Math.max(0, Math.min(max, historyScroll + (delta > 0 ? 2 : -2)));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            closeConversation();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void closeConversation() {
        NetworkHandler.sendToServer(new ConversationClosePacket());
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record DialogueLine(String speaker, String message, int tone) {}
}
