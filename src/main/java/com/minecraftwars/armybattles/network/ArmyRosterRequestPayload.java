package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyTeamSavedData;
import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record ArmyRosterRequestPayload() implements CustomPacketPayload {
    public static final Type<ArmyRosterRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_roster_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyRosterRequestPayload> STREAM_CODEC =
            StreamCodec.unit(new ArmyRosterRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyRosterRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
                context.reply(createRoster(player));
            }
        });
    }

    public static ArmyRosterSyncPayload createRoster(ServerPlayer player) {
        List<ArmyRosterSyncPayload.SoldierSummary> soldiers = new ArrayList<>();
        ServerLevel playerLevel = (ServerLevel) player.level();
        ArmyTeamSavedData teamData = ArmyTeamSavedData.get(playerLevel);
        for (ServerLevel level : playerLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman soldier
                        && !soldier.isRemoved()
                        && player.getUUID().equals(soldier.getOwnerId())) {
                    soldiers.add(new ArmyRosterSyncPayload.SoldierSummary(
                            soldier.getUUID(),
                            soldier.getSoldierName() == null ? "Swordsman" : soldier.getSoldierName(),
                            "swordsman",
                            soldier.getArmyTeamId(),
                            teamName(teamData, player, soldier.getArmyTeamId()),
                            soldier.getHealth(),
                            soldier.getMaxHealth(),
                            soldier.getTarget() != null ? "Combat" : soldier.getOrder().name(),
                            level.dimension().identifier().toString(),
                            soldier.getBlockX(),
                            soldier.getBlockY(),
                            soldier.getBlockZ(),
                            equipmentIds(soldier)
                    ));
                }
            }
        }

        soldiers.sort(Comparator.comparing(ArmyRosterSyncPayload.SoldierSummary::name)
                .thenComparing(ArmyRosterSyncPayload.SoldierSummary::id));
        if (soldiers.size() > 256) {
            soldiers = soldiers.subList(0, 256);
        }
        return new ArmyRosterSyncPayload(soldiers);
    }

    private static String teamName(ArmyTeamSavedData teamData, ServerPlayer player, java.util.UUID teamId) {
        ArmyTeamSavedData.TeamData team = teamData.getTeam(player.getUUID(), teamId);
        return team == null ? "Default" : team.name();
    }

    private static List<String> equipmentIds(Swordsman soldier) {
        List<String> equipment = new ArrayList<>(6);
        for (EquipmentSlot slot : ArmySoldierManagementPayload.EQUIPMENT_SLOTS) {
            ItemStack item = soldier.getItemBySlot(slot);
            Identifier id = BuiltInRegistries.ITEM.getKey(item.getItem());
            equipment.add(id == null ? "minecraft:air" : id.toString());
        }
        return equipment;
    }
}
