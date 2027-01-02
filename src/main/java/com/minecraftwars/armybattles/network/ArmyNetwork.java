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
                )
                .playToServer(
                        ArmyRosterRequestPayload.TYPE,
                        ArmyRosterRequestPayload.STREAM_CODEC,
                        ArmyRosterRequestPayload::handle
                )
                .playToClient(
                        ArmyRosterSyncPayload.TYPE,
                        ArmyRosterSyncPayload.STREAM_CODEC,
                        ArmyRosterSyncPayload::handle
                )
                .playToServer(
                        ArmyTeamPayload.TYPE,
                        ArmyTeamPayload.STREAM_CODEC,
                        ArmyTeamPayload::handle
                )
                .playToClient(
                        ArmyTeamSyncPayload.TYPE,
                        ArmyTeamSyncPayload.STREAM_CODEC,
                        ArmyTeamSyncPayload::handle
                )
                .playToServer(
                        ArmyChestPayload.TYPE,
                        ArmyChestPayload.STREAM_CODEC,
                        ArmyChestPayload::handle
                )
                .playToClient(
                        ArmyChestSyncPayload.TYPE,
                        ArmyChestSyncPayload.STREAM_CODEC,
                        ArmyChestSyncPayload::handle
                )
                .playToServer(
                        ArmyLoadoutPayload.TYPE,
                        ArmyLoadoutPayload.STREAM_CODEC,
                        ArmyLoadoutPayload::handle
                )
                .playToClient(
                        ArmyLoadoutSyncPayload.TYPE,
                        ArmyLoadoutSyncPayload.STREAM_CODEC,
                        ArmyLoadoutSyncPayload::handle
                )
                .playToServer(
                        ArmyBulkEquipmentPayload.TYPE,
                        ArmyBulkEquipmentPayload.STREAM_CODEC,
                        ArmyBulkEquipmentPayload::handle
                )
                .playToServer(
                        ArmySoldierManagementPayload.TYPE,
                        ArmySoldierManagementPayload.STREAM_CODEC,
                        ArmySoldierManagementPayload::handle
                );
    }
}
