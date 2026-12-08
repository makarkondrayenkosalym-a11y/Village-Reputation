package com.villagereputation.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ModConfig {
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec.IntValue VILLAGE_RADIUS;
    public static final ForgeConfigSpec.IntValue FORGIVENESS_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue GUARD_LIMIT;
    public static final ForgeConfigSpec.BooleanValue GUARDS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue EVENTS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue RESTORATION_ENABLED;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("general");
        VILLAGE_RADIUS = builder.comment("Influence radius of a village in blocks.")
                .defineInRange("villageRadius", 500, 64, 2000);
        FORGIVENESS_INTERVAL_TICKS = builder.comment("Ticks between +1 reputation forgiveness steps. 83 ticks is approximately five Minecraft clock minutes.")
                .defineInRange("forgivenessIntervalTicks", 83, 20, 72000);
        GUARD_LIMIT = builder.comment("Maximum number of guards in a large village.")
                .defineInRange("guardLimit", 5, 1, 20);
        GUARDS_ENABLED = builder.define("guardsEnabled", true);
        EVENTS_ENABLED = builder.define("eventsEnabled", true);
        RESTORATION_ENABLED = builder.define("restorationEnabled", true);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private ModConfig() {}
}
