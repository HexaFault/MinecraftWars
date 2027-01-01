package com.minecraftwars.armybattles.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ArmyConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_SOLDIERS_PER_PLAYER = BUILDER
            .comment("Maximum number of loaded swordsmen owned by one player across all teams.")
            .defineInRange("maxSoldiersPerPlayer", 32, 1, 256);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ArmyConfig() {
    }
}
