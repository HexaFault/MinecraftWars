package com.minecraftwars.armybattles.network;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ArmyNetwork {
    private ArmyNetwork() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ArmyNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(
                        ArmyActionPayload.TYPE,
                        ArmyActionPayload.STREAM_CODEC,
                        ArmyActionPayload::handle
                )
                .playToServer(
                        ArmySettingsPayload.TYPE,
                        ArmySettingsPayload.STREAM_CODEC,
                        ArmySettingsPayload::handle
                )
                .playToServer(
                        ArmySettingsRequestPayload.TYPE,
                        ArmySettingsRequestPayload.STREAM_CODEC,
                        ArmySettingsRequestPayload::handle
                )
                .playToClient(
                        ArmySettingsSyncPayload.TYPE,
                        ArmySettingsSyncPayload.STREAM_CODEC,
                        ArmySettingsSyncPayload::handle
                );
    }
}
