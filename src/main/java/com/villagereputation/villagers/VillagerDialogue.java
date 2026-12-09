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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Data-driven Russian dialogue for each village reputation band and event.
 * The resource is validated during startup so accidental short dialogue packs
 * are caught before players encounter missing reactions.
 */
public final class VillagerDialogue {
    private static final String RESOURCE = "/assets/village_reputation/dialogues_ru.json";
    private static final int MINIMUM_LINES_PER_CONTEXT = 22;
    private static final Map<String, Map<String, List<String>>> DIALOGUES = load();
    private static final Map<String, List<String>> PROFESSION_DIALOGUES = loadProfessionDialogues();
    private static final Map<String, List<String>> BACKGROUND_DIALOGUES = loadBackgroundDialogues();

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
                    int minimum = "ambient".equals(contextEntry.getKey()) ? 10
                            : isConversationContext(contextEntry.getKey()) ? 20 : MINIMUM_LINES_PER_CONTEXT;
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
            String[] requiredContexts = {"greeting", "ambient", "building", "gift", "trade", "theft", "assault", "help", "self_defense", "rain_iron", "held_item", "mourning", "hero_gift", "disrespect", "how_are_you", "free_time", "family", "music", "village_gossip", "story", "rumor"};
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

    private static Map<String, List<String>> loadProfessionDialogues() {
        Map<String, List<String>> result = new HashMap<>();
        try (InputStream stream = VillagerDialogue.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Missing dialogue resource: " + RESOURCE);
            }
            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject professions = root.getAsJsonObject("professions");
            if (professions == null) {
                throw new IllegalStateException("Dialogue resource has no professions object");
            }

            for (Map.Entry<String, JsonElement> entry : professions.entrySet()) {
                JsonArray array = entry.getValue().getAsJsonArray();
                List<String> phrases = new ArrayList<>();
                for (JsonElement element : array) {
                    String phrase = element.getAsString().trim();
                    if (!phrase.isEmpty()) phrases.add(phrase);
                }
                int minimum = "unemployed".equals(entry.getKey()) || "nitwit".equals(entry.getKey()) ? 16 : 18;
                if (phrases.size() < minimum) {
                    throw new IllegalStateException("Profession dialogue " + entry.getKey()
                            + " has " + phrases.size() + " lines; expected at least " + minimum);
                }
                result.put(entry.getKey(), Collections.unmodifiableList(phrases));
            }

            String[] required = {"farmer", "fisherman", "shepherd", "fletcher", "armorer",
                    "weaponsmith", "toolsmith", "butcher", "leatherworker", "mason",
                    "librarian", "cartographer", "cleric", "unemployed", "nitwit"};
            for (String profession : required) {
                if (!result.containsKey(profession)) {
                    throw new IllegalStateException("Missing profession dialogue: " + profession);
                }
            }
            return Collections.unmodifiableMap(result);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load profession dialogue resource " + RESOURCE, exception);
        }
    }


    private static Map<String, List<String>> loadBackgroundDialogues() {
        Map<String, List<String>> result = new HashMap<>();
        try (InputStream stream = VillagerDialogue.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing dialogue resource: " + RESOURCE);
            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject background = root.getAsJsonObject("background");
            if (background == null) throw new IllegalStateException("Dialogue resource has no background object");
            String[] required = {"chat_start", "chat_reply", "argument_start", "argument_reply"};
            for (String key : required) {
                JsonArray array = background.getAsJsonArray(key);
                if (array == null) throw new IllegalStateException("Missing background dialogue: " + key);
                List<String> phrases = new ArrayList<>();
                for (JsonElement element : array) {
                    String phrase = element.getAsString().trim();
                    if (!phrase.isEmpty()) phrases.add(phrase);
                }
                if (phrases.size() < 20) {
                    throw new IllegalStateException("Background dialogue " + key
                            + " has " + phrases.size() + " lines; expected at least 20");
                }
                result.put(key, Collections.unmodifiableList(phrases));
            }
            return Collections.unmodifiableMap(result);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load background dialogue resource " + RESOURCE, exception);
        }
    }

    private static boolean isConversationContext(String context) {
        return switch (context) {
            case "how_are_you", "free_time", "family", "music", "village_gossip", "story", "rumor" -> true;
            default -> false;
        };
    }

    public static String pickProfession(RandomSource random, String professionKey) {
        List<String> phrases = PROFESSION_DIALOGUES.getOrDefault(normalizeProfessionKey(professionKey), List.of());
        if (phrases.isEmpty()) return null;
        return phrases.get(random.nextInt(phrases.size()));
    }

    public static int professionLineCount(String professionKey) {
        return PROFESSION_DIALOGUES.getOrDefault(normalizeProfessionKey(professionKey), List.of()).size();
    }

    private static String normalizeProfessionKey(String professionKey) {
        if (professionKey == null || professionKey.isBlank()) return "unemployed";
        String key = professionKey.toLowerCase(java.util.Locale.ROOT);
        int namespaceSeparator = key.lastIndexOf(':');
        if (namespaceSeparator >= 0) key = key.substring(namespaceSeparator + 1);
        if ("none".equals(key) || "unemployed".equals(key)) return "unemployed";
        return PROFESSION_DIALOGUES.containsKey(key) ? key : "unemployed";
    }

    /** Conversation-specific reputation bands: at village reputation 30, small talk can still be cold. */
    public static String pickConversation(RandomSource random, int reputation, String context) {
        String tier = tierForConversation(reputation, context);
        List<String> phrases = DIALOGUES.getOrDefault(tier, Map.of()).get(context);
        if (phrases == null || phrases.isEmpty()) return null;
        return phrases.get(random.nextInt(phrases.size()));
    }

    public static String tierForConversation(int reputation, String context) {
        int score = Math.max(0, Math.min(100, reputation));
        if ("how_are_you".equals(context) && score > 9 && score <= 35) return "hostile";
        return tierFor(score);
    }

    public static String pickBackground(RandomSource random, String context) {
        List<String> phrases = BACKGROUND_DIALOGUES.getOrDefault(context, List.of());
        if (phrases.isEmpty()) return null;
        return phrases.get(random.nextInt(phrases.size()));
    }

    public static int backgroundLineCount(String context) {
        return BACKGROUND_DIALOGUES.getOrDefault(context, List.of()).size();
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
            case "help", "self_defense", "hero_gift" -> "§a";
            case "building", "rain_iron", "held_item" -> "§e";
            case "theft", "assault", "disrespect" -> "§c";
            default -> "§7";
        };
    }

    public static String colorForConversation(int reputation, String context) {
        return switch (tierForConversation(reputation, context)) {
            case "enemy" -> "§4";
            case "hostile" -> "§c";
            case "friendly" -> "§a";
            case "hero" -> "§6";
            default -> "§f";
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
                .mapToInt(List::size).sum()
                + PROFESSION_DIALOGUES.values().stream().mapToInt(List::size).sum()
                + BACKGROUND_DIALOGUES.values().stream().mapToInt(List::size).sum();
    }

    /** Number of distinct phrase strings across all reputation tiers. */
    public static int uniqueLineCount() {
        Set<String> unique = new HashSet<>();
        DIALOGUES.values().forEach(contexts -> contexts.values().forEach(unique::addAll));
        PROFESSION_DIALOGUES.values().forEach(unique::addAll);
        BACKGROUND_DIALOGUES.values().forEach(unique::addAll);
        return unique.size();
    }

    public static int lineCountForReputation(int reputation) {
        return DIALOGUES.getOrDefault(tierFor(reputation), Map.of()).values().stream()
                .mapToInt(List::size).sum();
    }

    public static int lineCountForContext(int reputation, String context) {
        return DIALOGUES.getOrDefault(tierFor(reputation), Map.of())
                .getOrDefault(context, List.of()).size();
    }

    public static int lineCountForConversationContext(int reputation, String context) {
        return DIALOGUES.getOrDefault(tierForConversation(reputation, context), Map.of())
                .getOrDefault(context, List.of()).size();
    }

    private VillagerDialogue() {}
}
