package com.villagereputation.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ModConfig {
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec.IntValue VILLAGE_RADIUS;
    public static final int FORGIVENESS_INTERVAL_TICKS = 20 * 60 * 6;
    public static final ForgeConfigSpec.IntValue GUARD_LIMIT;
    public static final ForgeConfigSpec.BooleanValue GUARDS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue EVENTS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue RESTORATION_ENABLED;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("general");
        VILLAGE_RADIUS = builder.comment("Influence radius of a village in blocks.")
                .defineInRange("villageRadius", 500, 64, 2000);
        builder.comment("Reputation forgiveness is fixed at one point per six real-time minutes of server tick time.");
        GUARD_LIMIT = builder.comment("Maximum number of guards in a village; the default supports roughly one guard per four residents.")
                .defineInRange("maxGuardsPerVillage", 8, 1, 16);
        GUARDS_ENABLED = builder.define("guardsEnabled", true);
        EVENTS_ENABLED = builder.define("eventsEnabled", true);
        RESTORATION_ENABLED = builder.define("restorationEnabled", true);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private ModConfig() {}
}
