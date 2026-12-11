package com.villagereputation.system;

/**
 * Deterministic daily routine overlay for registered village residents.
 *
 * The vanilla Villager Brain remains responsible for actual sleeping, job-site
 * work, meetings and pathfinding. This policy schedules the mod's extra social
 * and family behaviours and exposes a profession-aware activity description.
 */
public final class VillagerSchedulePolicy {
    public enum Activity {
        SLEEP, MORNING, WORK, MEETING, LEISURE, HOME, CHILD_PLAY
    }

    public record Schedule(Activity activity, String task) {}

    public static Schedule at(long dayTime, boolean baby, String profession,
                              int sociability, boolean hasFamily) {
        long time = Math.floorMod(dayTime, 24000L);
        if (baby) {
            if (time < 1000L || time >= 22000L) return new Schedule(Activity.SLEEP, "sleep");
            if (time >= 9000L && time < 18000L) return new Schedule(Activity.CHILD_PLAY, "play");
            return new Schedule(Activity.MORNING, "family");
        }
        if (time < 1000L || time >= 22000L) return new Schedule(Activity.SLEEP, "sleep");
        if (time < 2000L) return new Schedule(Activity.MORNING, hasFamily ? "family" : "prepare");
        if (profession != null && profession.startsWith("village_reputation:")
                && time >= 2000L && time < 16000L) {
            return new Schedule(Activity.WORK, workTask(profession));
        }
        if (time < 9000L || time >= 11000L && time < 14000L) {
            String task = workTask(profession);
            return task.equals("wander")
                    ? new Schedule(Activity.LEISURE, task)
                    : new Schedule(Activity.WORK, task);
        }
        if (time < 11000L) return new Schedule(Activity.MEETING, "meet");
        if (time < 18000L) {
            return new Schedule(Activity.LEISURE, sociability >= 65 ? "social" : "relax");
        }
        return new Schedule(Activity.HOME, hasFamily ? "family" : "home");
    }

    public static boolean allowsSocializing(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        return (time >= 9000L && time < 11000L)
                || (time >= 14000L && time < 18000L);
    }

    public static boolean allowsFamilyInteraction(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        return (time >= 9000L && time < 11000L)
                || (time >= 14000L && time < 22000L);
    }

    private static String workTask(String profession) {
        if (profession == null) return "wander";
        String id = profession.toLowerCase(java.util.Locale.ROOT);
        if (id.endsWith(":none") || id.endsWith(":nitwit")) return "wander";
        if (id.contains("miner")) return "mine";
        if (id.contains("forester")) return "forestry";
        if (id.contains("builder")) return "build";
        if (id.contains("farmer")) return "farm";
        if (id.contains("fisherman")) return "fish";
        if (id.contains("librarian")) return "study";
        if (id.contains("cleric")) return "pray";
        if (id.contains("butcher")) return "butcher";
        if (id.contains("mason")) return "masonry";
        if (id.contains("shepherd")) return "shepherd";
        if (id.contains("fletcher")) return "fletching";
        if (id.contains("armorer")) return "armor";
        if (id.contains("weaponsmith")) return "weapons";
        if (id.contains("toolsmith")) return "tools";
        if (id.contains("cartographer")) return "maps";
        if (id.contains("leatherworker")) return "leather";
        return "work";
    }

    private VillagerSchedulePolicy() {}
}
