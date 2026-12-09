package com.villagereputation.villagers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.RandomSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven Russian dialogue for each village reputation band and event.
 * The resource is validated during startup so accidental short dialogue packs
 * are caught before players encounter missing reactions.
 */
public final class VillagerDialogue {
    private static final String RESOURCE = "/assets/village_reputation/dialogues_ru.json";
    private static final int MINIMUM_LINES_PER_CONTEXT = 22;
    private static final Map<String, Map<String, List<String>>> DIALOGUES = load();

    private static Map<String, Map<String, List<String>>> load() {
        Map<String, Map<String, List<String>>> result = new HashMap<>();
        try (InputStream stream = VillagerDialogue.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Missing dialogue resource: " + RESOURCE);
            }

            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject tiers = root.getAsJsonObject("tiers");
            if (tiers == null) throw new IllegalStateException("Dialogue resource has no tiers object");

            for (Map.Entry<String, JsonElement> tierEntry : tiers.entrySet()) {
                JsonObject contexts = tierEntry.getValue().getAsJsonObject();
                Map<String, List<String>> contextLines = new HashMap<>();
                for (Map.Entry<String, JsonElement> contextEntry : contexts.entrySet()) {
                    JsonArray array = contextEntry.getValue().getAsJsonArray();
                    List<String> phrases = new ArrayList<>();
                    for (JsonElement element : array) {
                        String phrase = element.getAsString().trim();
                        if (!phrase.isEmpty()) phrases.add(phrase);
                    }
                    int minimum = "ambient".equals(contextEntry.getKey()) ? 10 : MINIMUM_LINES_PER_CONTEXT;
                    if (phrases.size() < minimum) {
                        throw new IllegalStateException("Dialogue pack " + tierEntry.getKey() + "."
                                + contextEntry.getKey() + " has " + phrases.size()
                                + " lines; expected at least " + minimum);
                    }
                    contextLines.put(contextEntry.getKey(), Collections.unmodifiableList(phrases));
                }
                result.put(tierEntry.getKey(), Collections.unmodifiableMap(contextLines));
            }

            String[] requiredTiers = {"enemy", "hostile", "neutral", "friendly", "hero"};
            String[] requiredContexts = {"greeting", "ambient", "building", "gift", "trade", "theft", "assault", "help"};
            for (String tier : requiredTiers) {
                Map<String, List<String>> contexts = result.get(tier);
                if (contexts == null) throw new IllegalStateException("Missing dialogue tier: " + tier);
                for (String context : requiredContexts) {
                    if (!contexts.containsKey(context)) {
                        throw new IllegalStateException("Missing dialogue context: " + tier + "." + context);
                    }
                }
            }

            return Collections.unmodifiableMap(result);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load villager dialogue resource " + RESOURCE, exception);
        }
    }

    public static String pick(RandomSource random, int reputation, String context) {
        String tier = tierFor(reputation);
        List<String> phrases = DIALOGUES.getOrDefault(tier, Map.of()).get(context);
        if (phrases == null || phrases.isEmpty()) return null;
        return phrases.get(random.nextInt(phrases.size()));
    }

    public static String tierFor(int reputation) {
        int score = Math.max(0, Math.min(100, reputation));
        if (score <= 9) return "enemy";
        if (score <= 29) return "hostile";
        if (score <= 70) return "neutral";
        if (score <= 90) return "friendly";
        return "hero";
    }

    /** Muted everyday speech; urgent reactions stay easy to notice. */
    public static String colorForContext(String context) {
        return switch (context) {
            case "help" -> "§a";
            case "building" -> "§e";
            case "theft", "assault" -> "§c";
            default -> "§7";
        };
    }

    public static String colorFor(int reputation) {
        return switch (tierFor(reputation)) {
            case "enemy" -> "§4";
            case "hostile" -> "§c";
            case "friendly" -> "§a";
            case "hero" -> "§6";
            default -> "§f";
        };
    }

    public static int totalLineCount() {
        return DIALOGUES.values().stream()
                .flatMap(map -> map.values().stream())
                .mapToInt(List::size).sum();
    }

    public static int lineCountForReputation(int reputation) {
        return DIALOGUES.getOrDefault(tierFor(reputation), Map.of()).values().stream()
                .mapToInt(List::size).sum();
    }

    public static int lineCountForContext(int reputation, String context) {
        return DIALOGUES.getOrDefault(tierFor(reputation), Map.of())
                .getOrDefault(context, List.of()).size();
    }

    private VillagerDialogue() {}
}
