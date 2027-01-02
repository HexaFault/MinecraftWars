package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyTeamSavedData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record ArmyTeamSyncPayload(List<TeamSummary> teams) implements CustomPacketPayload {
    public static final Type<ArmyTeamSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_team_sync"));
    private static final StreamCodec<RegistryFriendlyByteBuf, TeamSummary> TEAM_CODEC =
            new StreamCodec<>() {
                @Override
                public TeamSummary decode(RegistryFriendlyByteBuf input) {
                    UUID id = UUID.fromString(ByteBufCodecs.stringUtf8(36).decode(input));
                    String name = ByteBufCodecs.stringUtf8(128).decode(input);
                    int order = ByteBufCodecs.VAR_INT.decode(input);
                    int loadedSoldiers = ByteBufCodecs.VAR_INT.decode(input);
                    boolean isDefault = ByteBufCodecs.BOOL.decode(input);
                    return new TeamSummary(id, name, order, loadedSoldiers, isDefault);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf output, TeamSummary team) {
                    ByteBufCodecs.stringUtf8(36).encode(output, team.id().toString());
                    ByteBufCodecs.stringUtf8(128).encode(output, team.name());
                    ByteBufCodecs.VAR_INT.encode(output, team.order());
                    ByteBufCodecs.VAR_INT.encode(output, team.loadedSoldiers());
                    ByteBufCodecs.BOOL.encode(output, team.isDefault());
                }
            };
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyTeamSyncPayload> STREAM_CODEC =
            TEAM_CODEC.apply(ByteBufCodecs.list(ArmyTeamSavedData.MAX_TEAMS))
                    .map(ArmyTeamSyncPayload::new, ArmyTeamSyncPayload::teams);

    public ArmyTeamSyncPayload {
        teams = List.copyOf(teams);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyTeamSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArmyTeamClientCache.offer(payload.teams()));
    }

    public record TeamSummary(UUID id, String name, int order, int loadedSoldiers, boolean isDefault) {
    }
}
