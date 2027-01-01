package com.minecraftwars.armybattles.army;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

import java.util.Optional;
import java.util.UUID;

public final class ArmyTeams {
    private ArmyTeams() {
    }

    public static PlayerTeam getOrCreate(ServerPlayer player) {
        return getOrCreate(
                (ServerLevel) player.level(),
                player.getUUID(),
                player.getName().getString() + "'s Army"
        );
    }

    public static PlayerTeam getOrCreate(ServerLevel level, UUID armyId, String defaultName) {
        Scoreboard scoreboard = level.getScoreboard();
        String scoreboardName = "armybattles_" + armyId.toString().replace("-", "");
        PlayerTeam team = scoreboard.getPlayerTeam(scoreboardName);
        if (team == null) {
            team = scoreboard.addPlayerTeam(scoreboardName);
            team.setDisplayName(Component.literal(defaultName));
            team.setColor(Optional.of(TeamColor.WHITE));
            team.setAllowFriendlyFire(false);
        }
        return team;
    }

    public static PlayerTeam update(ServerPlayer player, String name, int colorIndex) {
        PlayerTeam team = getOrCreate(player);
        team.setDisplayName(Component.literal(name));
        team.setColor(Optional.of(TeamColor.VALUES.get(colorIndex)));
        team.setAllowFriendlyFire(false);
        return team;
    }

    public static int colorIndex(PlayerTeam team) {
        return TeamColor.VALUES.indexOf(team.getColor().orElse(TeamColor.WHITE));
    }
}
