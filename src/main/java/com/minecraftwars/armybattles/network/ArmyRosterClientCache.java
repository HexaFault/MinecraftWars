package com.minecraftwars.armybattles.network;

import java.util.List;

public final class ArmyRosterClientCache {
    private static List<ArmyRosterSyncPayload.SoldierSummary> pending;

    private ArmyRosterClientCache() {
    }

    public static synchronized void clear() {
        pending = null;
    }

    public static synchronized void offer(List<ArmyRosterSyncPayload.SoldierSummary> soldiers) {
        pending = List.copyOf(soldiers);
    }

    public static synchronized List<ArmyRosterSyncPayload.SoldierSummary> consume() {
        List<ArmyRosterSyncPayload.SoldierSummary> result = pending;
        pending = null;
        return result;
    }
}
