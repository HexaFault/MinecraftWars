package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.army.ArmyLoadoutSavedData;

import java.util.List;

public final class ArmyLoadoutClientCache {
    private static List<ArmyLoadoutSavedData.SlotLoadout> pending;

    private ArmyLoadoutClientCache() {
    }

    public static synchronized void clear() {
        pending = null;
    }

    public static synchronized void offer(List<ArmyLoadoutSavedData.SlotLoadout> slots) {
        pending = slots.stream().map(ArmyLoadoutSavedData.SlotLoadout::copy).toList();
    }

    public static synchronized List<ArmyLoadoutSavedData.SlotLoadout> consume() {
        List<ArmyLoadoutSavedData.SlotLoadout> result = pending;
        pending = null;
        return result == null ? null : result.stream()
                .map(ArmyLoadoutSavedData.SlotLoadout::copy)
                .toList();
    }
}
