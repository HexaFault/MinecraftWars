package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyChestSavedData;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record ArmyBulkEquipmentPayload(
        List<java.util.UUID> soldierIds,
        List<EquipmentChange> changes
) implements CustomPacketPayload {
    public static final Type<ArmyBulkEquipmentPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_bulk_equipment"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<java.util.UUID>> SOLDIER_IDS_CODEC =
            new StreamCodec<>() {
                @Override
                public List<java.util.UUID> decode(RegistryFriendlyByteBuf input) {
                    int count = ByteBufCodecs.VAR_INT.decode(input);
                    if (count < 0 || count > 256) {
                        throw new IllegalArgumentException("Invalid bulk soldier count: " + count);
                    }
                    List<java.util.UUID> ids = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        ids.add(net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(input));
                    }
                    return ids;
                }

                @Override
                public void encode(RegistryFriendlyByteBuf output, List<java.util.UUID> ids) {
                    ByteBufCodecs.VAR_INT.encode(output, ids.size());
                    ids.forEach(id -> net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(output, id));
                }
            };
    private static final StreamCodec<RegistryFriendlyByteBuf, EquipmentChange> CHANGE_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, EquipmentChange::equipmentSlot,
                    ByteBufCodecs.VAR_INT, EquipmentChange::chestSlot,
                    EquipmentChange::new
            );
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyBulkEquipmentPayload> STREAM_CODEC =
            StreamCodec.composite(
                    SOLDIER_IDS_CODEC, ArmyBulkEquipmentPayload::soldierIds,
                    CHANGE_CODEC.apply(ByteBufCodecs.list(6)), ArmyBulkEquipmentPayload::changes,
                    ArmyBulkEquipmentPayload::new
            );

    public ArmyBulkEquipmentPayload {
        soldierIds = List.copyOf(soldierIds);
        changes = List.copyOf(changes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyBulkEquipmentPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> apply(payload, context));
    }

    private static void apply(ArmyBulkEquipmentPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !player.isAlive()
                || player.isSpectator()) {
            return;
        }
        if (payload.soldierIds().isEmpty()
                || payload.soldierIds().size() > 256
                || payload.changes().isEmpty()
                || payload.changes().size() > 6) {
            player.sendSystemMessage(Component.translatable("message.armybattles.bulk_invalid"));
            return;
        }

        Set<java.util.UUID> uniqueIds = new HashSet<>(payload.soldierIds());
        Set<Integer> uniqueSlots = new HashSet<>();
        if (uniqueIds.size() != payload.soldierIds().size()
                || payload.changes().stream().anyMatch(change ->
                change.equipmentSlot() < 0
                        || change.equipmentSlot() >= ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size()
                        || change.chestSlot() < -1
                        || change.chestSlot() >= 4 + ArmyChestSavedData.STORAGE_SIZE
                        || !uniqueSlots.add(change.equipmentSlot()))) {
            player.sendSystemMessage(Component.translatable("message.armybattles.bulk_invalid"));
            return;
        }

        List<Swordsman> soldiers = new ArrayList<>();
        for (java.util.UUID soldierId : payload.soldierIds()) {
            var soldier = ArmySoldierManagementPayload.findOwnedSoldier(player, soldierId);
            if (soldier == null) {
                player.sendSystemMessage(Component.translatable("message.armybattles.soldier_not_found"));
                return;
            }
            soldiers.add(soldier);
        }

        ArmyChestSavedData chest = getChest(player);
        List<ItemStack> contents = chest.getContents(player.getUUID());
        List<EquipmentAssignment> assignments = new ArrayList<>();
        for (var soldier : soldiers) {
            for (EquipmentChange change : payload.changes()) {
                EquipmentSlot targetSlot =
                        ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(change.equipmentSlot());
                ItemStack replacement = ItemStack.EMPTY;
                if (change.chestSlot() >= 0) {
                    replacement = withdraw(contents, change.chestSlot(), targetSlot);
                    if (replacement.isEmpty()) {
                        player.sendSystemMessage(Component.translatable("message.armybattles.bulk_stock_shortage"));
                        return;
                    }
                    if (targetSlot != EquipmentSlot.MAINHAND
                            && targetSlot != EquipmentSlot.OFFHAND
                            && !soldier.isEquippableInSlot(replacement, targetSlot)) {
                        player.sendSystemMessage(Component.translatable("message.armybattles.invalid_equipment"));
                        return;
                    }
                }

                ItemStack previous = soldier.getItemBySlot(targetSlot).copy();
                if (!previous.isEmpty()
                        && !ArmyChestPayload.isDefaultArmor(previous, targetSlot)
                        && !ArmyChestSavedData.insert(contents, previous).isEmpty()) {
                    player.sendSystemMessage(Component.translatable("message.armybattles.bulk_chest_full"));
                    return;
                }
                assignments.add(new EquipmentAssignment(soldier, targetSlot, replacement));
            }
        }

        chest.setContents(player.getUUID(), contents);
        assignments.forEach(assignment ->
                assignment.soldier().setItemSlot(assignment.slot(), assignment.replacement()));
        player.containerMenu.broadcastChanges();
        context.reply(new ArmyChestSyncPayload(chest.getContents(player.getUUID())));
        context.reply(ArmyRosterRequestPayload.createRoster(player));
        player.sendSystemMessage(Component.translatable(
                "message.armybattles.bulk_applied", soldiers.size()));
    }

    private static ItemStack withdraw(List<ItemStack> contents, int chestSlot, EquipmentSlot targetSlot) {
        if (chestSlot < 4) {
            if (ArmyChestPayload.armorSlot(chestSlot) != targetSlot) {
                return ItemStack.EMPTY;
            }
            return ArmyChestPayload.defaultArmor(chestSlot);
        }
        int storageIndex = chestSlot - 4;
        if (storageIndex < 0 || storageIndex >= contents.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack stored = contents.get(storageIndex);
        if (stored.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = stored.copyWithCount(1);
        stored.shrink(1);
        if (stored.isEmpty()) {
            contents.set(storageIndex, ItemStack.EMPTY);
        }
        return result;
    }

    private static ArmyChestSavedData getChest(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getServer().overworld().getDataStorage().computeIfAbsent(ArmyChestSavedData.TYPE);
    }

    public record EquipmentChange(int equipmentSlot, int chestSlot) {
    }

    private record EquipmentAssignment(
            Swordsman soldier,
            EquipmentSlot slot,
            ItemStack replacement
    ) {
    }
}
