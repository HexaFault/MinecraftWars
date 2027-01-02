package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record ArmySoldierManagementPayload(int action, UUID soldierId, int slot, String value)
        implements CustomPacketPayload {
    public static final int RENAME = 0;
    public static final int DISMISS = 2;
    public static final List<EquipmentSlot> EQUIPMENT_SLOTS = List.of(
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    );

    public static final Type<ArmySoldierManagementPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_soldier_management"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmySoldierManagementPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmySoldierManagementPayload::action,
                    net.minecraft.core.UUIDUtil.STREAM_CODEC, ArmySoldierManagementPayload::soldierId,
                    ByteBufCodecs.VAR_INT, ArmySoldierManagementPayload::slot,
                    ByteBufCodecs.stringUtf8(128), ArmySoldierManagementPayload::value,
                    ArmySoldierManagementPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmySoldierManagementPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !player.isAlive()
                    || player.isSpectator()) {
                return;
            }

            Swordsman soldier = findOwnedSoldier(player, payload.soldierId());
            if (soldier == null) {
                player.sendSystemMessage(Component.translatable("message.armybattles.soldier_not_found"));
                context.reply(ArmyRosterRequestPayload.createRoster(player));
                return;
            }

            boolean changed = switch (payload.action()) {
                case RENAME -> rename(player, soldier, payload.value());
                case DISMISS -> {
                    soldier.discard();
                    player.sendSystemMessage(Component.translatable(
                            "message.armybattles.soldier_dismissed",
                            soldier.getSoldierName() == null ? "Swordsman" : soldier.getSoldierName()));
                    yield true;
                }
                default -> false;
            };

            if (changed) {
                context.reply(ArmyRosterRequestPayload.createRoster(player));
            }
        });
    }

    static Swordsman findOwnedSoldier(ServerPlayer player, UUID soldierId) {
        ServerLevel playerLevel = (ServerLevel) player.level();
        for (ServerLevel level : playerLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman soldier
                        && !soldier.isRemoved()
                        && soldierId.equals(soldier.getUUID())
                        && player.getUUID().equals(soldier.getOwnerId())) {
                    return soldier;
                }
            }
        }
        return null;
    }

    private static boolean rename(ServerPlayer player, Swordsman soldier, String requestedName) {
        String name = requestedName.strip();
        int length = name.codePointCount(0, name.length());
        if (length < 1 || length > 32 || name.codePoints().anyMatch(Character::isISOControl)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_soldier_name"));
            return false;
        }
        soldier.setSoldierName(name);
        return true;
    }

}
