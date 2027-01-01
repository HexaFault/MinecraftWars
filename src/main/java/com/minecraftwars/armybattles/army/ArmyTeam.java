package com.minecraftwars.armybattles.army;

import net.minecraft.network.chat.Component;

public enum ArmyTeam {
    RED(0, 1),
    BLUE(1, 0);

    private final int id;
    private final int enemyId;

    ArmyTeam(int id, int enemyId) {
        this.id = id;
        this.enemyId = enemyId;
    }

    public int id() {
        return id;
    }

    public int enemyId() {
        return enemyId;
    }

    public Component nameComponent() {
        return Component.translatable("team.armybattles." + name().toLowerCase());
    }

    public static ArmyTeam fromId(int id) {
        return switch (id) {
            case 0 -> RED;
            case 1 -> BLUE;
            default -> null;
        };
    }
}
