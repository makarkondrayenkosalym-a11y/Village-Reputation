package com.villagereputation.villagers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.VillagerProfession;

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
    private static final Map<String, List<String>> PROFESSION_DIALOGUES = loadProfessionDialogues();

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
                int minimum = "unemployed".equals(entry.getKey()) || "nitwit".equals(entry.getKey()) ? 8 : 10;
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

    public static String pickProfession(RandomSource random, VillagerProfession profession) {
        String key = professionKey(profession);
        List<String> phrases = PROFESSION_DIALOGUES.getOrDefault(key, List.of());
        if (phrases.isEmpty()) return null;
        return phrases.get(random.nextInt(phrases.size()));
    }

    public static int professionLineCount(VillagerProfession profession) {
        return PROFESSION_DIALOGUES.getOrDefault(professionKey(profession), List.of()).size();
    }

    private static String professionKey(VillagerProfession profession) {
        if (profession == VillagerProfession.FARMER) return "farmer";
        if (profession == VillagerProfession.FISHERMAN) return "fisherman";
        if (profession == VillagerProfession.SHEPHERD) return "shepherd";
        if (profession == VillagerProfession.FLETCHER) return "fletcher";
        if (profession == VillagerProfession.ARMORER) return "armorer";
        if (profession == VillagerProfession.WEAPONSMITH) return "weaponsmith";
        if (profession == VillagerProfession.TOOLSMITH) return "toolsmith";
        if (profession == VillagerProfession.BUTCHER) return "butcher";
        if (profession == VillagerProfession.LEATHERWORKER) return "leatherworker";
        if (profession == VillagerProfession.MASON) return "mason";
        if (profession == VillagerProfession.LIBRARIAN) return "librarian";
        if (profession == VillagerProfession.CARTOGRAPHER) return "cartographer";
        if (profession == VillagerProfession.CLERIC) return "cleric";
        if (profession == VillagerProfession.NITWIT) return "nitwit";
        return "unemployed";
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
