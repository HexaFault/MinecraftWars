package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyTeams;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmySettingsRequestPayload() implements CustomPacketPayload {
    public static final Type<ArmySettingsRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_settings_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmySettingsRequestPayload> STREAM_CODEC =
            StreamCodec.unit(new ArmySettingsRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmySettingsRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                PlayerTeam team = ArmyTeams.getOrCreate(player);
                context.reply(new ArmySettingsSyncPayload(
                        team.getDisplayName().getString(),
                        ArmyTeams.colorIndex(team)
                ));
            }
        });
    }
}
