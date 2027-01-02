package com.minecraftwars.armybattles.army;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.entity.Swordsman;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ArmyTeamSavedData extends SavedData {
    public static final int MAX_TEAMS = 16;
    private static final Codec<Swordsman.Order> ORDER_CODEC = Codec.STRING.xmap(
            ArmyTeamSavedData::parseOrder,
            Swordsman.Order::name
    );
    private static final Codec<TeamData> TEAM_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(TeamData::id),
            Codec.STRING.fieldOf("name").forGetter(TeamData::name),
            ORDER_CODEC.fieldOf("order").forGetter(TeamData::order)
    ).apply(instance, TeamData::new));
    private static final Codec<Map<UUID, List<TeamData>>> TEAMS_CODEC =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, TEAM_CODEC.listOf());

    public static final Codec<ArmyTeamSavedData> CODEC = TEAMS_CODEC
            .xmap(ArmyTeamSavedData::new, ArmyTeamSavedData::toCodecMap);
    public static final SavedDataType<ArmyTeamSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_teams"),
            ArmyTeamSavedData::new,
            CODEC
    );

    private final Map<UUID, List<TeamData>> teams = new HashMap<>();

    public ArmyTeamSavedData() {
    }

    private ArmyTeamSavedData(Map<UUID, List<TeamData>> savedTeams) {
        savedTeams.forEach((ownerId, ownerTeams) -> {
            List<TeamData> copied = new ArrayList<>();
            ownerTeams.forEach(team -> copied.add(team.copy()));
            this.teams.put(ownerId, copied);
        });
    }

    public static ArmyTeamSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<TeamData> getTeams(UUID ownerId) {
        return List.copyOf(this.ensureDefault(ownerId));
    }

    public TeamData getTeam(UUID ownerId, UUID teamId) {
        return this.ensureDefault(ownerId).stream()
                .filter(team -> team.id().equals(teamId))
                .findFirst()
                .orElse(null);
    }

    public TeamData createTeam(UUID ownerId, String name) {
        List<TeamData> ownerTeams = this.ensureDefault(ownerId);
        if (ownerTeams.size() >= MAX_TEAMS || hasName(ownerTeams, name)) {
            return null;
        }

        UUID teamId;
        do {
            teamId = UUID.randomUUID();
        } while (teamId.equals(ownerId) || this.getTeam(ownerId, teamId) != null);

        TeamData created = new TeamData(teamId, name, Swordsman.Order.FOLLOW);
        ownerTeams.add(created);
        this.setDirty();
        return created;
    }

    public boolean renameTeam(UUID ownerId, UUID teamId, String name) {
        List<TeamData> ownerTeams = this.ensureDefault(ownerId);
        if (teamId.equals(ownerId) || hasName(ownerTeams, name, teamId)) {
            return false;
        }
        for (int index = 0; index < ownerTeams.size(); index++) {
            TeamData team = ownerTeams.get(index);
            if (team.id().equals(teamId)) {
                ownerTeams.set(index, new TeamData(team.id(), name, team.order()));
                this.setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean deleteTeam(UUID ownerId, UUID teamId) {
        if (teamId.equals(ownerId)) {
            return false;
        }
        List<TeamData> ownerTeams = this.ensureDefault(ownerId);
        boolean removed = ownerTeams.removeIf(team -> team.id().equals(teamId));
        if (removed) {
            this.setDirty();
        }
        return removed;
    }

    public boolean setOrder(UUID ownerId, UUID teamId, Swordsman.Order order) {
        List<TeamData> ownerTeams = this.ensureDefault(ownerId);
        for (int index = 0; index < ownerTeams.size(); index++) {
            TeamData team = ownerTeams.get(index);
            if (team.id().equals(teamId)) {
                ownerTeams.set(index, new TeamData(team.id(), team.name(), order));
                this.setDirty();
                return true;
            }
        }
        return false;
    }

    public void setOrderForAll(UUID ownerId, Swordsman.Order order) {
        List<TeamData> ownerTeams = this.ensureDefault(ownerId);
        for (int index = 0; index < ownerTeams.size(); index++) {
            TeamData team = ownerTeams.get(index);
            ownerTeams.set(index, new TeamData(team.id(), team.name(), order));
        }
        this.setDirty();
    }

    public static boolean hasName(List<TeamData> teams, String name) {
        return hasName(teams, name, null);
    }

    public static boolean hasName(List<TeamData> teams, String name, UUID exceptTeam) {
        return teams.stream().anyMatch(team ->
                !team.id().equals(exceptTeam) && team.name().equalsIgnoreCase(name));
    }

    private List<TeamData> ensureDefault(UUID ownerId) {
        List<TeamData> ownerTeams = this.teams.computeIfAbsent(ownerId, ignored -> new ArrayList<>());
        boolean hasDefault = ownerTeams.stream().anyMatch(team -> team.id().equals(ownerId));
        if (!hasDefault) {
            ownerTeams.add(0, new TeamData(ownerId, "Default", Swordsman.Order.FOLLOW));
            this.setDirty();
        }
        return ownerTeams;
    }

    private Map<UUID, List<TeamData>> toCodecMap() {
        Map<UUID, List<TeamData>> copied = new HashMap<>();
        this.teams.forEach((ownerId, ownerTeams) ->
                copied.put(ownerId, ownerTeams.stream().map(TeamData::copy).toList()));
        return copied;
    }

    private static Swordsman.Order parseOrder(String value) {
        return switch (value) {
            case "HOLD" -> Swordsman.Order.HOLD;
            case "ATTACK" -> Swordsman.Order.ATTACK;
            case "RETREAT" -> Swordsman.Order.RETREAT;
            default -> Swordsman.Order.FOLLOW;
        };
    }

    public record TeamData(UUID id, String name, Swordsman.Order order) {
        public TeamData copy() {
            return new TeamData(this.id, this.name, this.order);
        }
    }
}
