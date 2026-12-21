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

/**
 * Villager conversation laid out like a vanilla merchant screen:
 * a scrollable offer list on the left and a separate, scrollable detail pane on the right.
 * All text is wrapped and clipped to its own viewport.
 */
public final class VillagerConversationScreen extends Screen {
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
    private double choiceScroll;
    private double historyScroll;
    private double newsScroll;
    private double detailScroll;
    private boolean waiting;

    private static final int MODE_CHOICES = 0;
    private static final int MODE_NEWS = 1;
    private static final int MODE_DETAIL = 2;

    private static final int TEXT = 0xFF404040;
    private static final int MUTED = 0xFF686868;
    private static final int PANEL = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFE8E8E8;
    private static final int PANEL_DARK = 0xFF555555;
    private static final int SELECTED = 0xFFB8CFE2;

    public VillagerConversationScreen(String villagerId, String villagerName, String intro) {
        super(Component.literal("Разговор с жителем"));
        this.villagerId = safe(villagerId, 64);
        this.villagerName = safe(villagerName, 64);
        if (intro != null && !intro.isBlank()) addLine(this.villagerName, intro, 0);
    }

    public void addLine(String speaker, String message, int tone) {
        if (message == null || message.isBlank()) return;
        history.add(new DialogueLine(safe(speaker, 64), safe(message, 512),
                Math.max(0, Math.min(4, tone))));
        while (history.size() > 40) history.remove(0);
        historyScroll = 0.0D;
    }

    public void setChoices(String id, String token, String nextPrompt, List<String> newChoices) {
        if (id != null && !id.isBlank()) villagerId = safe(id, 64);
        choiceToken = safe(token, 64);
        prompt = safe(nextPrompt, 256);
        choices = newChoices == null ? List.of() : List.copyOf(newChoices);
        choiceScroll = 0.0D;
        waiting = choices.isEmpty();
        status = waiting ? "Житель обдумывает ответ..." : "Выбери, что сказать дальше.";
        mode = MODE_CHOICES;
    }

    public void setThinking(String text) {
        choices = List.of();
        choiceScroll = 0.0D;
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
        newsScroll = 0.0D;
        mode = MODE_NEWS;
    }

    public void setNewsDetail(String headline, String detail, int page) {
        newsHeadline = safe(headline, 512);
        newsDetail = safe(detail, 1800);
        newsDetailPage = Math.max(0, page);
        detailScroll = 0.0D;
        mode = MODE_DETAIL;
    }

    private Layout layout() {
        int panelWidth = Math.min(448, Math.max(240, width - 16));
        int panelHeight = Math.min(274, Math.max(160, height - 12));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        int bodyTop = top + 32;
        int bodyBottom = top + panelHeight - 18;

        int sideWidth = Math.max(104, Math.min(154, (panelWidth - 30) * 2 / 5));
        int sideX = left + 8;
        int mainX = sideX + sideWidth + 6;
        int mainWidth = left + panelWidth - 8 - mainX;

        int sideListTop = bodyTop + 19;
        int sideListBottom = bodyBottom - 4;
        int mainListTop = bodyTop + 20;
        int promptTop = bodyBottom - 33;
        int mainListBottom = promptTop - 5;
        return new Layout(left, top, panelWidth, panelHeight, bodyTop, bodyBottom,
                sideX, sideWidth, sideListTop, sideListBottom,
                mainX, mainWidth, mainListTop, mainListBottom, promptTop);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        Layout p = layout();
        drawWindow(graphics, p, mouseX, mouseY);
        drawSidebar(graphics, p, mouseX, mouseY);

        if (mode == MODE_CHOICES) {
            drawConversationPane(graphics, p);
        } else if (mode == MODE_NEWS) {
            drawNewsPane(graphics, p, mouseX, mouseY);
        } else {
            drawNewsDetailPane(graphics, p, mouseX, mouseY);
        }

        drawFooter(graphics, p);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawWindow(GuiGraphics g, Layout p, int mouseX, int mouseY) {
        // Square bevels and neutral greys follow the vanilla container GUI language.
        g.fill(p.left - 2, p.top - 2, p.left + p.panelWidth + 2,
                p.top + p.panelHeight + 2, 0xFF202020);
        g.fill(p.left - 1, p.top - 1, p.left + p.panelWidth + 1,
                p.top + p.panelHeight + 1, PANEL);
        g.fill(p.left, p.top, p.left + p.panelWidth, p.top + p.panelHeight, PANEL);
        g.fill(p.left, p.top, p.left + p.panelWidth, p.top + 2, 0xFFF4F4F4);
        g.fill(p.left, p.top, p.left + 2, p.top + p.panelHeight, 0xFFE5E5E5);
        g.fill(p.left + 2, p.top + p.panelHeight - 2,
                p.left + p.panelWidth, p.top + p.panelHeight, PANEL_DARK);
        g.fill(p.left + p.panelWidth - 2, p.top + 2,
                p.left + p.panelWidth, p.top + p.panelHeight, PANEL_DARK);

        g.fill(p.left + 4, p.top + 4, p.left + p.panelWidth - 4, p.top + 27, 0xFFB8B8B8);
        g.fill(p.left + 5, p.top + 4, p.left + p.panelWidth - 5, p.top + 5, 0xFFEDEDED);

        String heading = fit("Разговор с " + villagerName, p.panelWidth - 126);
        g.drawString(font, Component.literal(heading), p.left + 10, p.top + 11, TEXT, false);

        if (mode == MODE_CHOICES && !newsToken.isEmpty()) {
            drawButton(g, p.left + p.panelWidth - 103, p.top + 7, 76, 17,
                    "Хроника", mouseX, mouseY, false);
        } else if (mode != MODE_CHOICES) {
            drawButton(g, p.left + p.panelWidth - 103, p.top + 7, 76, 17,
                    "К темам", mouseX, mouseY, false);
        }
        drawButton(g, p.left + p.panelWidth - 23, p.top + 7, 16, 17,
                "×", mouseX, mouseY, false);
    }

    private void drawSidebar(GuiGraphics g, Layout p, int mouseX, int mouseY) {
        int x = p.sideX;
        int y = p.bodyTop;
        int w = p.sideWidth;
        drawInset(g, x, y, w, p.bodyBottom - y);
        g.drawString(font, Component.literal("Темы разговора"), x + 7, y + 6, TEXT, false);

        int viewX = x + 4;
        int viewW = w - 8;
        int viewTop = p.sideListTop;
        int viewBottom = p.sideListBottom;
        g.fill(viewX, viewTop - 1, viewX + viewW, viewBottom + 1, 0xFF9D9D9D);

        if (mode != MODE_CHOICES || waiting || choices.isEmpty()) {
            g.enableScissor(viewX, viewTop, viewX + viewW, viewBottom);
            String empty = mode == MODE_CHOICES ? status
                    : "Сначала вернись к списку тем разговора.";
            drawWrapped(g, empty, viewX + 6, viewTop + 7, viewW - 12, 0xFF5C5C5C, 5);
            g.disableScissor();
            return;
        }

        int contentHeight = choiceContentHeight(viewW - 4);
        choiceScroll = clamp(choiceScroll, 0.0D, Math.max(0, contentHeight - (viewBottom - viewTop)));
        int rowY = viewTop - (int) choiceScroll;
        g.enableScissor(viewX, viewTop, viewX + viewW, viewBottom);
        for (int i = 0; i < choices.size(); i++) {
            List<FormattedCharSequence> lines = wrapped(choices.get(i), viewW - 30);
            int rowHeight = choiceRowHeight(lines);
            int rowX = viewX + 2;
            int rowWidth = viewW - 4;
            if (rowY + rowHeight >= viewTop && rowY <= viewBottom) {
                boolean hovered = mouseX >= rowX && mouseX <= rowX + rowWidth
                        && mouseY >= rowY && mouseY <= rowY + rowHeight;
                drawButton(g, rowX, rowY, rowWidth, rowHeight, "", mouseX, mouseY, false);
                if (hovered) {
                    g.fill(rowX + 2, rowY + 2, rowX + rowWidth - 2, rowY + rowHeight - 2, SELECTED);
                }
                g.fill(rowX + 5, rowY + 5, rowX + 18, rowY + 18, 0xFF777777);
                g.drawCenteredString(font, Component.literal(Integer.toString(i + 1)),
                        rowX + 11, rowY + 8, 0xFFFFFFFF);
                int textY = rowY + Math.max(4, (rowHeight - lines.size() * 9) / 2);
                for (int line = 0; line < lines.size(); line++) {
                    g.drawString(font, lines.get(line), rowX + 23, textY + line * 9, TEXT, false);
                }
            }
            rowY += rowHeight + 3;
        }
        g.disableScissor();
        drawScrollbar(g, viewX + viewW - 3, viewTop, 2, viewBottom - viewTop,
                contentHeight, (int) choiceScroll);
    }

    private void drawConversationPane(GuiGraphics g, Layout p) {
        int x = p.mainX;
        int y = p.bodyTop;
        int w = p.mainWidth;
        int h = p.bodyBottom - y;
        drawInset(g, x, y, w, h);
        g.drawString(font, Component.literal("Беседа"), x + 7, y + 6, TEXT, false);

        int viewX = x + 5;
        int viewW = w - 10;
        int viewTop = p.mainListTop;
        int viewBottom = p.mainListBottom;
        g.fill(viewX, viewTop - 1, viewX + viewW, viewBottom + 1, 0xFFEEEEEE);

        int contentHeight = historyContentHeight(viewW - 8);
        historyScroll = clamp(historyScroll, 0.0D, Math.max(0, contentHeight - (viewBottom - viewTop)));
        int currentBottom = viewBottom - 3 - (int) historyScroll;

        g.enableScissor(viewX, viewTop, viewX + viewW, viewBottom);
        for (int i = history.size() - 1; i >= 0; i--) {
            DialogueLine line = history.get(i);
            List<FormattedCharSequence> lines = wrapped(line.message(), viewW - 18);
            int rowHeight = historyRowHeight(lines);
            int rowTop = currentBottom - rowHeight;

            if (currentBottom >= viewTop && rowTop <= viewBottom) {
                int rowX = viewX + 2;
                int rowWidth = viewW - 6;
                int shade = "Ты".equals(line.speaker()) ? 0xFFE5EBF0 : 0xFFF7F7F7;
                g.fill(rowX, rowTop, rowX + rowWidth, rowTop + rowHeight - 1, shade);
                g.fill(rowX, rowTop, rowX + 2, rowTop + rowHeight - 1,
                        "Ты".equals(line.speaker()) ? 0xFF7C9FBE : DialogueClientState.accent(line.tone()));
                g.drawString(font, Component.literal(line.speaker()),
                        rowX + 7, rowTop + 3, "Ты".equals(line.speaker()) ? 0xFF476887 : TEXT, false);
                for (int j = 0; j < lines.size(); j++) {
                    g.drawString(font, lines.get(j), rowX + 7, rowTop + 13 + j * 9, TEXT, false);
                }
            }
            currentBottom = rowTop - 3;
        }
        g.disableScissor();
        drawScrollbar(g, viewX + viewW - 3, viewTop, 2, viewBottom - viewTop,
                contentHeight, (int) historyScroll);

        int promptHeight = p.bodyBottom - p.promptTop - 5;
        g.fill(x + 5, p.promptTop, x + w - 5, p.promptTop + promptHeight, 0xFFAAAAAA);
        g.fill(x + 6, p.promptTop + 1, x + w - 6, p.promptTop + promptHeight - 1, 0xFFDCDCDC);
        String promptText = waiting ? status : prompt;
        drawWrapped(g, promptText, x + 10, p.promptTop + 4, w - 20,
                waiting ? 0xFF686868 : TEXT, Math.max(1, (promptHeight - 6) / 9));
    }

    private void drawNewsPane(GuiGraphics g, Layout p, int mouseX, int mouseY) {
        int x = p.mainX;
        int y = p.bodyTop;
        int w = p.mainWidth;
        int h = p.bodyBottom - y;
        drawInset(g, x, y, w, h);
        g.drawString(font, Component.literal("Хроника деревни"),
                x + 7, y + 6, TEXT, false);
        g.drawString(font, Component.literal((newsPage + 1) + "/" + Math.max(1, newsPageCount)),
                x + w - font.width(Component.literal((newsPage + 1) + "/" + Math.max(1, newsPageCount))) - 7,
                y + 6, MUTED, false);

        int viewX = x + 5;
        int viewW = w - 10;
        int viewTop = p.mainListTop;
        int navTop = p.bodyBottom - 25;
        int viewBottom = navTop - 4;
        int contentHeight = newsContentHeight(viewW - 10);
        newsScroll = clamp(newsScroll, 0.0D, Math.max(0, contentHeight - (viewBottom - viewTop)));
        int rowY = viewTop - (int) newsScroll;

        g.fill(viewX, viewTop - 1, viewX + viewW, viewBottom + 1, 0xFFEEEEEE);
        g.enableScissor(viewX, viewTop, viewX + viewW, viewBottom);
        for (int i = 0; i < newsEntries.size(); i++) {
            List<FormattedCharSequence> lines = wrapped(
                    (newsStartIndex + i + 1) + ". " + newsEntries.get(i), viewW - 16);
            int rowHeight = Math.max(22, lines.size() * 9 + 8);
            int rowX = viewX + 2;
            int rowWidth = viewW - 6;
            if (rowY + rowHeight >= viewTop && rowY <= viewBottom) {
                boolean hovered = mouseX >= rowX && mouseX <= rowX + rowWidth
                        && mouseY >= rowY && mouseY <= rowY + rowHeight;
                drawButton(g, rowX, rowY, rowWidth, rowHeight, "", mouseX, mouseY, false);
                if (hovered) g.fill(rowX + 2, rowY + 2, rowX + rowWidth - 2, rowY + rowHeight - 2, SELECTED);
                for (int j = 0; j < lines.size(); j++) {
                    g.drawString(font, lines.get(j), rowX + 6, rowY + 4 + j * 9, TEXT, false);
                }
            }
            rowY += rowHeight + 3;
        }
        g.disableScissor();
        drawScrollbar(g, viewX + viewW - 3, viewTop, 2, viewBottom - viewTop,
                contentHeight, (int) newsScroll);

        if (newsPage > 0) {
            drawButton(g, x + 5, navTop, 82, 19, "‹ Назад", mouseX, mouseY, false);
        }
        if (newsPage + 1 < newsPageCount) {
            drawButton(g, x + w - 87, navTop, 82, 19, "Далее ›", mouseX, mouseY, false);
        }
        if (newsEntries.isEmpty()) {
            g.drawCenteredString(font, Component.literal("Записей пока нет."),
                    x + w / 2, viewTop + 12, MUTED);
        }
    }

    private void drawNewsDetailPane(GuiGraphics g, Layout p, int mouseX, int mouseY) {
        int x = p.mainX;
        int y = p.bodyTop;
        int w = p.mainWidth;
        int h = p.bodyBottom - y;
        drawInset(g, x, y, w, h);
        g.drawString(font, Component.literal("Событие хроники"), x + 7, y + 6, TEXT, false);

        int textX = x + 7;
        int textW = w - 14;
        int viewTop = p.mainListTop;
        int backY = p.bodyBottom - 25;
        int viewBottom = backY - 4;
        List<FormattedCharSequence> lines = wrapped(newsHeadline + "\n" + newsDetail, textW - 6);
        int totalHeight = lines.size() * 9 + 8;
        detailScroll = clamp(detailScroll, 0.0D, Math.max(0, totalHeight - (viewBottom - viewTop)));

        g.fill(textX, viewTop - 1, textX + textW, viewBottom + 1, 0xFFEEEEEE);
        g.enableScissor(textX, viewTop, textX + textW, viewBottom);
        int textY = viewTop + 4 - (int) detailScroll;
        for (int i = 0; i < lines.size(); i++) {
            int color = i == 0 ? 0xFF3F5E79 : TEXT;
            g.drawString(font, lines.get(i), textX + 4, textY + i * 9, color, false);
        }
        g.disableScissor();
        drawScrollbar(g, textX + textW - 3, viewTop, 2, viewBottom - viewTop,
                totalHeight, (int) detailScroll);
        drawButton(g, x + 5, backY, 100, 19, "‹ К хронике", mouseX, mouseY, false);
    }

    private void drawFooter(GuiGraphics g, Layout p) {
        g.drawString(font, Component.literal("ESC — закрыть · Колесо мыши — прокрутка"),
                p.left + 9, p.top + p.panelHeight - 12, MUTED, false);
    }

    private void drawInset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF777777);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFEEEEEE);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFF9A9A9A);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFF9A9A9A);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h,
                            String label, int mouseX, int mouseY, boolean selected) {
        if (w <= 0 || h <= 0) return;
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        int face = selected ? SELECTED : hovered ? 0xFFD8D8D8 : PANEL;
        g.fill(x, y, x + w, y + h, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFF0F0F0);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFFE4E4E4);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF888888);
        if (label != null && !label.isEmpty()) {
            g.drawCenteredString(font, Component.literal(fit(label, w - 8)),
                    x + w / 2, y + (h - font.lineHeight) / 2, TEXT);
        }
    }

    private void drawScrollbar(GuiGraphics g, int x, int y, int w, int h,
                               int contentHeight, int scroll) {
        if (contentHeight <= h || h <= 8) return;
        g.fill(x, y, x + w, y + h, 0xFFB0B0B0);
        int knobHeight = Math.max(12, h * h / contentHeight);
        int maxScroll = contentHeight - h;
        int knobY = y + (h - knobHeight) * Math.max(0, Math.min(maxScroll, scroll)) / maxScroll;
        g.fill(x, knobY, x + w, knobY + knobHeight, 0xFF686868);
        g.fill(x, knobY, x + 1, knobY + knobHeight, 0xFFDADADA);
    }

    private List<FormattedCharSequence> wrapped(String text, int maxWidth) {
        return font.split(Component.literal(text == null ? "" : text), Math.max(12, maxWidth));
    }

    private void drawWrapped(GuiGraphics g, String text, int x, int y, int maxWidth,
                             int color, int maxLines) {
        List<FormattedCharSequence> lines = wrapped(text, maxWidth);
        int count = Math.min(Math.max(0, maxLines), lines.size());
        for (int i = 0; i < count; i++) g.drawString(font, lines.get(i), x, y + i * 9, color, false);
    }

    private int choiceRowHeight(List<FormattedCharSequence> lines) {
        return Math.max(24, 8 + lines.size() * 9);
    }

    private int choiceContentHeight(int textWidth) {
        int total = 0;
        for (String choice : choices) total += choiceRowHeight(wrapped(choice, textWidth)) + 3;
        return Math.max(0, total - 3);
    }

    private int historyRowHeight(List<FormattedCharSequence> lines) {
        return 17 + lines.size() * 9;
    }

    private int historyContentHeight(int textWidth) {
        int total = 0;
        for (DialogueLine line : history) total += historyRowHeight(wrapped(line.message(), textWidth)) + 3;
        return Math.max(0, total - 3);
    }

    private int newsContentHeight(int textWidth) {
        int total = 0;
        for (int i = 0; i < newsEntries.size(); i++) {
            total += Math.max(22, wrapped((newsStartIndex + i + 1) + ". " + newsEntries.get(i),
                    textWidth).size() * 9 + 8) + 3;
        }
        return Math.max(0, total - 3);
    }

    private String fit(String text, int maxWidth) {
        if (text == null) return "";
        if (font.width(text) <= maxWidth) return text;
        String shortened = text;
        while (!shortened.isEmpty() && font.width(shortened + "…") > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "…";
    }

    private double maxHistoryScroll(Layout p) {
        int viewH = p.mainListBottom - p.mainListTop;
        return Math.max(0, historyContentHeight(p.mainWidth - 24) - viewH);
    }

    private double maxChoiceScroll(Layout p) {
        int viewH = p.sideListBottom - p.sideListTop;
        return Math.max(0, choiceContentHeight(p.sideWidth - 38) - viewH);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        Layout p = layout();

        if (inside(mouseX, mouseY, p.left + p.panelWidth - 23, p.top + 7, 16, 17)) {
            closeConversation();
            return true;
        }
        if (mode == MODE_CHOICES && !newsToken.isEmpty()
                && inside(mouseX, mouseY, p.left + p.panelWidth - 103, p.top + 7, 76, 17)) {
            mode = MODE_NEWS;
            newsScroll = 0.0D;
            return true;
        }
        if (mode != MODE_CHOICES
                && inside(mouseX, mouseY, p.left + p.panelWidth - 103, p.top + 7, 76, 17)) {
            mode = MODE_CHOICES;
            return true;
        }

        if (mode == MODE_CHOICES && !waiting && !choices.isEmpty()
                && inside(mouseX, mouseY, p.sideX + 4, p.sideListTop,
                p.sideWidth - 8, p.sideListBottom - p.sideListTop)) {
            int viewX = p.sideX + 4;
            int viewW = p.sideWidth - 8;
            int rowY = p.sideListTop - (int) choiceScroll;
            for (int i = 0; i < choices.size(); i++) {
                int rowHeight = choiceRowHeight(wrapped(choices.get(i), viewW - 30));
                if (mouseY >= rowY && mouseY <= rowY + rowHeight
                        && mouseX >= viewX && mouseX <= viewX + viewW) {
                    NetworkHandler.sendToServer(new ConversationChoicePacket(villagerId, choiceToken, i));
                    choices = List.of();
                    waiting = true;
                    status = "Житель обдумывает ответ...";
                    return true;
                }
                rowY += rowHeight + 3;
            }
            return true;
        }

        if (mode == MODE_NEWS) {
            int x = p.mainX;
            int w = p.mainWidth;
            int viewX = x + 5;
            int viewW = w - 10;
            int viewTop = p.mainListTop;
            int navTop = p.bodyBottom - 25;
            int viewBottom = navTop - 4;
            int rowY = viewTop - (int) newsScroll;
            for (int i = 0; i < newsEntries.size(); i++) {
                int rowHeight = Math.max(22, wrapped((newsStartIndex + i + 1) + ". " + newsEntries.get(i),
                        viewW - 16).size() * 9 + 8);
                if (mouseX >= viewX && mouseX <= viewX + viewW
                        && mouseY >= rowY && mouseY <= rowY + rowHeight
                        && mouseY >= viewTop && mouseY <= viewBottom) {
                    NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                            villagerId, newsToken, 1, newsStartIndex + i, newsPage));
                    return true;
                }
                rowY += rowHeight + 3;
            }
            if (newsPage > 0 && inside(mouseX, mouseY, x + 5, navTop, 82, 19)) {
                NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                        villagerId, newsToken, 0, newsPage - 1, newsPage));
                return true;
            }
            if (newsPage + 1 < newsPageCount
                    && inside(mouseX, mouseY, x + w - 87, navTop, 82, 19)) {
                NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                        villagerId, newsToken, 0, newsPage + 1, newsPage));
                return true;
            }
        } else if (mode == MODE_DETAIL) {
            int x = p.mainX;
            int y = p.bodyBottom - 25;
            if (inside(mouseX, mouseY, x + 5, y, 100, 19)) {
                NetworkHandler.sendToServer(new ConversationNewsActionPacket(
                        villagerId, newsToken, 0, newsDetailPage, newsDetailPage));
                return true;
            }
        }
        return true;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        Layout p = layout();
        if (inside(mouseX, mouseY, p.sideX + 4, p.sideListTop,
                p.sideWidth - 8, p.sideListBottom - p.sideListTop) && mode == MODE_CHOICES) {
            choiceScroll = clamp(choiceScroll + (delta > 0 ? -30.0D : 30.0D),
                    0.0D, maxChoiceScroll(p));
            return true;
        }
        if (inside(mouseX, mouseY, p.mainX + 5, p.mainListTop,
                p.mainWidth - 10, p.mainListBottom - p.mainListTop)) {
            if (mode == MODE_CHOICES) {
                historyScroll = clamp(historyScroll + (delta > 0 ? -28.0D : 28.0D),
                        0.0D, maxHistoryScroll(p));
            } else if (mode == MODE_NEWS) {
                int viewH = p.bodyBottom - 29 - p.mainListTop;
                newsScroll = clamp(newsScroll + (delta > 0 ? -28.0D : 28.0D),
                        0.0D, Math.max(0, newsContentHeight(p.mainWidth - 30) - viewH));
            } else {
                int viewH = p.bodyBottom - 29 - p.mainListTop;
                int total = wrapped(newsHeadline + "\n" + newsDetail, p.mainWidth - 26).size() * 9 + 8;
                detailScroll = clamp(detailScroll + (delta > 0 ? -28.0D : 28.0D),
                        0.0D, Math.max(0, total - viewH));
            }
            return true;
        }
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

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record Layout(int left, int top, int panelWidth, int panelHeight,
                          int bodyTop, int bodyBottom,
                          int sideX, int sideWidth, int sideListTop, int sideListBottom,
                          int mainX, int mainWidth, int mainListTop, int mainListBottom,
                          int promptTop) {}

    private record DialogueLine(String speaker, String message, int tone) {}
}
