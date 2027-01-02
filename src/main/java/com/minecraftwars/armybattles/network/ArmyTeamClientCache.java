package com.minecraftwars.armybattles.network;

import java.util.List;

public final class ArmyTeamClientCache {
    private static List<ArmyTeamSyncPayload.TeamSummary> pending;

    private ArmyTeamClientCache() {
    }

    public static synchronized void clear() {
        pending = null;
    }

    public static synchronized void offer(List<ArmyTeamSyncPayload.TeamSummary> teams) {
        pending = List.copyOf(teams);
    }

    public static synchronized List<ArmyTeamSyncPayload.TeamSummary> consume() {
        List<ArmyTeamSyncPayload.TeamSummary> result = pending;
        pending = null;
        return result;
    }
}
