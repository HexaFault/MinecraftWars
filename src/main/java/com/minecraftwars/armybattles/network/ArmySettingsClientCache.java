package com.minecraftwars.armybattles.network;

public final class ArmySettingsClientCache {
    private static Snapshot pending;

    private ArmySettingsClientCache() {
    }

    public static synchronized void clear() {
        pending = null;
    }

    public static synchronized void offer(String name, int colorIndex) {
        pending = new Snapshot(name, colorIndex);
    }

    public static synchronized Snapshot consume() {
        Snapshot result = pending;
        pending = null;
        return result;
    }

    public record Snapshot(String name, int colorIndex) {
    }
}
