package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyTeamSavedData;
import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record ArmyTeamPayload(
        int action,
        UUID teamId,
        String name,
        int order,
        List<UUID> soldierIds
) implements CustomPacketPayload {
    public static final int REQUEST = 0;
    public static final int CREATE = 1;
    public static final int RENAME = 2;
    public static final int DELETE = 3;
    public static final int ASSIGN = 4;
    public static final int SET_ORDER = 5;
    private static final int MAX_NAME_CODE_POINTS = 32;

    public static final Type<ArmyTeamPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_team"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<UUID>> UUID_LIST_CODEC =
            new StreamCodec<>() {
                @Override
                public List<UUID> decode(RegistryFriendlyByteBuf input) {
                    int count = ByteBufCodecs.VAR_INT.decode(input);
                    if (count < 0 || count > 256) {
                        throw new IllegalArgumentException("Invalid team assignment count: " + count);
                    }
                    List<UUID> ids = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        ids.add(net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(input));
                    }
                    return ids;
                }

                @Override
                public void encode(RegistryFriendlyByteBuf output, List<UUID> ids) {
                    ByteBufCodecs.VAR_INT.encode(output, ids.size());
                    ids.forEach(id -> net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(output, id));
                }
            };
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyTeamPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmyTeamPayload::action,
                    net.minecraft.core.UUIDUtil.STREAM_CODEC, ArmyTeamPayload::teamId,
                    ByteBufCodecs.stringUtf8(128), ArmyTeamPayload::name,
                    ByteBufCodecs.VAR_INT, ArmyTeamPayload::order,
                    UUID_LIST_CODEC, ArmyTeamPayload::soldierIds,
                    ArmyTeamPayload::new
            );

    public ArmyTeamPayload {
        soldierIds = List.copyOf(soldierIds);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyTeamPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServer(payload, context));
    }

    private static void handleOnServer(ArmyTeamPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !player.isAlive()
                || player.isSpectator()) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        ArmyTeamSavedData savedData = ArmyTeamSavedData.get(level);

        switch (payload.action()) {
            case REQUEST -> sendSync(context, player, savedData);
            case CREATE -> createTeam(payload, context, player, savedData);
            case RENAME -> renameTeam(payload, context, player, savedData);
            case DELETE -> deleteTeam(payload, context, player, savedData);
            case ASSIGN -> assignTeam(payload, context, player, savedData);
            case SET_ORDER -> setOrder(payload, context, player, savedData);
            default -> {
                player.sendSystemMessage(Component.translatable("message.armybattles.team_invalid_request"));
                sendSync(context, player, savedData);
            }
        }
    }

    private static void createTeam(
            ArmyTeamPayload payload,
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        String name = validName(payload.name());
        List<ArmyTeamSavedData.TeamData> teams = savedData.getTeams(player.getUUID());
        if (name == null) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_invalid_name"));
        } else if (teams.size() >= ArmyTeamSavedData.MAX_TEAMS) {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.team_limit", ArmyTeamSavedData.MAX_TEAMS));
        } else if (ArmyTeamSavedData.hasName(teams, name, payload.teamId())) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_name_taken"));
        } else {
            savedData.createTeam(player.getUUID(), name);
            player.sendSystemMessage(Component.translatable("message.armybattles.team_created", name));
        }
        sendSync(context, player, savedData);
    }

    private static void renameTeam(
            ArmyTeamPayload payload,
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        String name = validName(payload.name());
        List<ArmyTeamSavedData.TeamData> teams = savedData.getTeams(player.getUUID());
        if (name == null) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_invalid_name"));
        } else if (payload.teamId().equals(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.armybattles.default_team_locked"));
        } else if (ArmyTeamSavedData.hasName(teams, name)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_name_taken"));
        } else if (savedData.renameTeam(player.getUUID(), payload.teamId(), name)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_renamed", name));
        } else {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_not_found"));
        }
        sendSync(context, player, savedData);
    }

    private static void deleteTeam(
            ArmyTeamPayload payload,
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        if (payload.teamId().equals(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.armybattles.default_team_locked"));
            sendSync(context, player, savedData);
            return;
        }
        ArmyTeamSavedData.TeamData defaultTeam =
                savedData.getTeam(player.getUUID(), player.getUUID());
        if (!savedData.deleteTeam(player.getUUID(), payload.teamId())) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_not_found"));
            sendSync(context, player, savedData);
            return;
        }

        for (Swordsman soldier : ownedSoldiers(player)) {
            if (payload.teamId().equals(soldier.getArmyTeamId())) {
                soldier.assignToTeam(defaultTeam.id(), defaultTeam.order());
            }
        }
        player.sendSystemMessage(Component.translatable("message.armybattles.team_deleted"));
        sendSync(context, player, savedData);
        context.reply(ArmyRosterRequestPayload.createRoster(player));
    }

    private static void assignTeam(
            ArmyTeamPayload payload,
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        ArmyTeamSavedData.TeamData team = savedData.getTeam(player.getUUID(), payload.teamId());
        Set<UUID> uniqueIds = new HashSet<>(payload.soldierIds());
        if (team == null || payload.soldierIds().isEmpty()
                || payload.soldierIds().size() > 256
                || uniqueIds.size() != payload.soldierIds().size()) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_invalid_assignment"));
            sendSync(context, player, savedData);
            return;
        }

        List<Swordsman> soldiers = new ArrayList<>(payload.soldierIds().size());
        for (UUID soldierId : payload.soldierIds()) {
            Swordsman soldier = ArmySoldierManagementPayload.findOwnedSoldier(player, soldierId);
            if (soldier == null) {
                player.sendSystemMessage(Component.translatable("message.armybattles.soldier_not_found"));
                sendSync(context, player, savedData);
                return;
            }
            soldiers.add(soldier);
        }

        soldiers.forEach(soldier -> soldier.assignToTeam(team.id(), team.order()));
        player.sendSystemMessage(Component.translatable(
                "message.armybattles.team_assigned", soldiers.size(), team.name()));
        sendSync(context, player, savedData);
        context.reply(ArmyRosterRequestPayload.createRoster(player));
    }

    private static void setOrder(
            ArmyTeamPayload payload,
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        Swordsman.Order[] orders = Swordsman.Order.values();
        ArmyTeamSavedData.TeamData team = savedData.getTeam(player.getUUID(), payload.teamId());
        if (team == null || payload.order() < 0 || payload.order() >= orders.length) {
            player.sendSystemMessage(Component.translatable("message.armybattles.team_invalid_request"));
            sendSync(context, player, savedData);
            return;
        }
        Swordsman.Order order = orders[payload.order()];
        savedData.setOrder(player.getUUID(), team.id(), order);
        for (Swordsman soldier : ownedSoldiers(player)) {
            if (team.id().equals(soldier.getArmyTeamId())) {
                soldier.setOrder(order);
            }
        }
        player.sendSystemMessage(Component.translatable(
                "message.armybattles.team_order_set", team.name(), orderName(order)));
        sendSync(context, player, savedData);
        context.reply(ArmyRosterRequestPayload.createRoster(player));
    }

    private static void sendSync(
            IPayloadContext context,
            ServerPlayer player,
            ArmyTeamSavedData savedData
    ) {
        Map<UUID, Integer> loadedCounts = new HashMap<>();
        for (Swordsman soldier : ownedSoldiers(player)) {
            loadedCounts.merge(soldier.getArmyTeamId(), 1, Integer::sum);
        }
        List<ArmyTeamSyncPayload.TeamSummary> summaries = savedData.getTeams(player.getUUID()).stream()
                .map(team -> new ArmyTeamSyncPayload.TeamSummary(
                        team.id(),
                        team.name(),
                        team.order().ordinal(),
                        loadedCounts.getOrDefault(team.id(), 0),
                        team.id().equals(player.getUUID())
                ))
                .toList();
        context.reply(new ArmyTeamSyncPayload(summaries));
    }

    private static List<Swordsman> ownedSoldiers(ServerPlayer player) {
        ServerLevel playerLevel = (ServerLevel) player.level();
        List<Swordsman> result = new ArrayList<>();
        for (ServerLevel level : playerLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman soldier
                        && !soldier.isRemoved()
                        && player.getUUID().equals(soldier.getOwnerId())) {
                    result.add(soldier);
                }
            }
        }
        return result;
    }

    private static String validName(String requestedName) {
        String name = requestedName.strip();
        int length = name.codePointCount(0, name.length());
        return length >= 1
                && length <= MAX_NAME_CODE_POINTS
                && name.codePoints().noneMatch(Character::isISOControl)
                ? name
                : null;
    }

    private static Component orderName(Swordsman.Order order) {
        return Component.translatable("gui.armybattles.status."
                + order.name().toLowerCase(java.util.Locale.ROOT));
    }
}
