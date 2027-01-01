package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyTeams;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmySettingsPayload(String name, int colorIndex) implements CustomPacketPayload {
    public static final Type<ArmySettingsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmySettingsPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(128), ArmySettingsPayload::name,
                    ByteBufCodecs.VAR_INT, ArmySettingsPayload::colorIndex,
                    ArmySettingsPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmySettingsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !player.isAlive()
                    || player.isSpectator()) {
                return;
            }

            String name = payload.name().strip();
            int nameLength = name.codePointCount(0, name.length());
            if (nameLength < 1
                    || nameLength > 32
                    || name.codePoints().anyMatch(Character::isISOControl)
                    || payload.colorIndex() < 0
                    || payload.colorIndex() >= TeamColor.VALUES.size()) {
                player.sendSystemMessage(Component.translatable("message.armybattles.invalid_settings"));
                return;
            }

            PlayerTeam team = ArmyTeams.update(player, name, payload.colorIndex());
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.settings_saved", team.getDisplayName()));
            context.reply(new ArmySettingsSyncPayload(
                    team.getDisplayName().getString(),
                    ArmyTeams.colorIndex(team)
            ));
        });
    }
}
