package com.minecraftwars.armybattles.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ArmyConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_SOLDIERS_PER_PLAYER = BUILDER
            .comment("Maximum number of loaded swordsmen owned by one player across all teams.")
            .defineInRange("maxSoldiersPerPlayer", 50, 1, 256);

    public static final ModConfigSpec.IntValue HEALTH_REGENERATION_DELAY_SECONDS = BUILDER
            .comment("Seconds after taking damage before a swordsman can regenerate health.")
            .defineInRange("healthRegenerationDelaySeconds", 10, 0, 3600);

    public static final ModConfigSpec.IntValue HEALTH_REGENERATION_INTERVAL_SECONDS = BUILDER
            .comment("Seconds between each 1 HP regeneration tick.")
            .defineInRange("healthRegenerationIntervalSeconds", 5, 1, 3600);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ArmyConfig() {
    }
}
