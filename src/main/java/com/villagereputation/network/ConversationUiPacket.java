package com.villagereputation.network;

import com.villagereputation.client.DialogueClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server-authoritative updates for the centered conversation window. */
public final class ConversationUiPacket {
    public static final int OPEN = 0;
    public static final int LINE = 1;
    public static final int CHOICES = 2;
    public static final int THINKING = 3;
    public static final int CLOSE = 4;
    public static final int NEWS_PAGE = 5;
    public static final int NEWS_DETAIL = 6;
    public static final int EVENT_PROMPT = 7;

    private final int action;
    private final String villagerId;
    private final String token;
    private final String speaker;
    private final String message;
    private final int tone;
    private final int page;
    private final int pageCount;
    private final int startIndex;
    private final List<String> entries;

    private ConversationUiPacket(int action, String villagerId, String token, String speaker,
                                  String message, int tone, int page, int pageCount,
                                  int startIndex, List<String> entries) {
        this.action = Math.max(OPEN, Math.min(EVENT_PROMPT, action));
        this.villagerId = safe(villagerId, 64);
        this.token = safe(token, 64);
        this.speaker = safe(speaker, 64);
        this.message = safe(message, 2048);
        this.tone = Math.max(0, Math.min(4, tone));
        this.page = Math.max(0, page);
        this.pageCount = Math.max(0, pageCount);
        this.startIndex = Math.max(0, startIndex);
        List<String> copy = new ArrayList<>();
        if (entries != null) {
            for (String entry : entries) {
                if (copy.size() >= 16) break;
                copy.add(safe(entry, 512));
            }
        }
        this.entries = List.copyOf(copy);
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    public static ConversationUiPacket open(String villagerId, String speaker, String intro) {
        return new ConversationUiPacket(OPEN, villagerId, "", speaker, intro, 0, 0, 0, 0, List.of());
    }

    public static ConversationUiPacket line(String speaker, String message, int tone) {
        return new ConversationUiPacket(LINE, "", "", speaker, message, tone, 0, 0, 0, List.of());
    }

    public static ConversationUiPacket choices(String villagerId, String token, String prompt, List<String> options) {
        return new ConversationUiPacket(CHOICES, villagerId, token, "", prompt, 0, 0, 0, 0, options);
    }

    public static ConversationUiPacket thinking(String message) {
        return new ConversationUiPacket(THINKING, "", "", "", message, 0, 0, 0, 0, List.of());
    }

    public static ConversationUiPacket close() {
        return new ConversationUiPacket(CLOSE, "", "", "", "", 0, 0, 0, 0, List.of());
    }

    public static ConversationUiPacket newsPage(String villagerId, String token, int page,
                                                int pageCount, int startIndex, List<String> entries) {
        return new ConversationUiPacket(NEWS_PAGE, villagerId, token, "", "", 0,
                page, pageCount, startIndex, entries);
    }

    public static ConversationUiPacket newsDetail(String headline, String detail, int page) {
        return new ConversationUiPacket(NEWS_DETAIL, "", "", headline, detail, 0,
                page, 0, 0, List.of());
    }

    public static ConversationUiPacket eventPrompt(String eventId, String message) {
        return new ConversationUiPacket(EVENT_PROMPT, "", eventId, "Просьба жителя",
                message, 2, 0, 0, 0, List.of());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeByte(action);
        buffer.writeUtf(villagerId, 64);
        buffer.writeUtf(token, 64);
        buffer.writeUtf(speaker, 64);
        buffer.writeUtf(message, 2048);
        buffer.writeByte(tone);
        buffer.writeVarInt(page);
        buffer.writeVarInt(pageCount);
        buffer.writeVarInt(startIndex);
        buffer.writeVarInt(entries.size());
        for (String entry : entries) buffer.writeUtf(entry, 512);
    }

    public static ConversationUiPacket decode(FriendlyByteBuf buffer) {
        int action = buffer.readUnsignedByte();
        String villagerId = buffer.readUtf(64);
        String token = buffer.readUtf(64);
        String speaker = buffer.readUtf(64);
        String message = buffer.readUtf(2048);
        int tone = buffer.readUnsignedByte();
        int page = buffer.readVarInt();
        int pageCount = buffer.readVarInt();
        int startIndex = buffer.readVarInt();
        int count = Math.max(0, Math.min(16, buffer.readVarInt()));
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < count; i++) entries.add(buffer.readUtf(512));
        return new ConversationUiPacket(action, villagerId, token, speaker, message,
                tone, page, pageCount, startIndex, entries);
    }

    public static void handle(ConversationUiPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DialogueClientState.acceptConversationPacket(packet)));
        context.setPacketHandled(true);
    }

    public int action() { return action; }
    public String villagerId() { return villagerId; }
    public String token() { return token; }
    public String speaker() { return speaker; }
    public String message() { return message; }
    public int tone() { return tone; }
    public int page() { return page; }
    public int pageCount() { return pageCount; }
    public int startIndex() { return startIndex; }
    public List<String> entries() { return entries; }
}
