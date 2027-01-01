package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmySettingsSyncPayload(String name, int colorIndex) implements CustomPacketPayload {
    public static final Type<ArmySettingsSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_settings_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmySettingsSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(128), ArmySettingsSyncPayload::name,
                    ByteBufCodecs.VAR_INT, ArmySettingsSyncPayload::colorIndex,
                    ArmySettingsSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmySettingsSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() ->
                ArmySettingsClientCache.offer(payload.name(), payload.colorIndex()));
    }
}
