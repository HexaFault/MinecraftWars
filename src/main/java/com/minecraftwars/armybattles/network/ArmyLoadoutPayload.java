package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyChestSavedData;
import com.minecraftwars.armybattles.army.ArmyLoadoutSavedData;
import com.minecraftwars.armybattles.entity.ModEntities;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmyLoadoutPayload(int action, int slot, int mode, int chestSlot)
        implements CustomPacketPayload {
    public static final int REQUEST = 0;
    public static final int SET_SLOT = 1;
    public static final String SWORDSMAN_TYPE = ArmyBattles.MOD_ID + ":swordsman";

    public static final Type<ArmyLoadoutPayload> TYPE =
            new Type<>(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                    ArmyBattles.MOD_ID, "army_loadout"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyLoadoutPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmyLoadoutPayload::action,
                    ByteBufCodecs.VAR_INT, ArmyLoadoutPayload::slot,
                    ByteBufCodecs.VAR_INT, ArmyLoadoutPayload::mode,
                    ByteBufCodecs.VAR_INT, ArmyLoadoutPayload::chestSlot,
                    ArmyLoadoutPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyLoadoutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !player.isAlive()
                    || player.isSpectator()) {
                return;
            }

            if (payload.action() == REQUEST) {
                sendLoadout(context, player);
                return;
            }
            if (payload.action() != SET_SLOT || payload.slot() < 0 || payload.slot() >= 6) {
                player.sendSystemMessage(Component.translatable("message.armybattles.invalid_loadout"));
                return;
            }

            ArmyLoadoutSavedData.SlotLoadout loadout;
            if (payload.mode() == ArmyLoadoutSavedData.UNCHANGED) {
                loadout = ArmyLoadoutSavedData.SlotLoadout.unchanged();
            } else if (payload.mode() == ArmyLoadoutSavedData.CLEAR) {
                loadout = ArmyLoadoutSavedData.SlotLoadout.cleared();
            } else if (payload.mode() == ArmyLoadoutSavedData.DEFAULT) {
                EquipmentSlot slot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(payload.slot());
                if (defaultArmorIndex(slot) < 0) {
                    player.sendSystemMessage(Component.translatable("message.armybattles.invalid_loadout"));
                    sendLoadout(context, player);
                    return;
                }
                loadout = ArmyLoadoutSavedData.SlotLoadout.standard();
            } else if (payload.mode() == ArmyLoadoutSavedData.REPLACE) {
                ItemStack selected = getChestItem(player, payload.slot(), payload.chestSlot());
                EquipmentSlot slot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(payload.slot());
                if (selected.isEmpty() || !isValidForSlot(selected, slot)) {
                    player.sendSystemMessage(Component.translatable("message.armybattles.invalid_loadout"));
                    sendLoadout(context, player);
                    return;
                }
                loadout = ArmyLoadoutSavedData.SlotLoadout.replace(selected);
            } else {
                player.sendSystemMessage(Component.translatable("message.armybattles.invalid_loadout"));
                return;
            }

            ArmyLoadoutSavedData savedData = getLoadouts(player);
            savedData.setSlot(player.getUUID(), SWORDSMAN_TYPE, payload.slot(), loadout);
            sendLoadout(context, player);
        });
    }

    private static ItemStack getChestItem(ServerPlayer player, int equipmentSlotIndex, int chestSlot) {
        if (chestSlot >= 0 && chestSlot < 4) {
            EquipmentSlot expectedSlot = ArmyChestPayload.armorSlot(chestSlot);
            EquipmentSlot requestedSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(equipmentSlotIndex);
            if (expectedSlot != requestedSlot) {
                return ItemStack.EMPTY;
            }
            return ArmyChestPayload.defaultArmor(chestSlot);
        }

        if (chestSlot < 4 || chestSlot >= 4 + ArmyChestSavedData.STORAGE_SIZE) {
            return ItemStack.EMPTY;
        }
        return getChest(player).getContents(player.getUUID()).get(chestSlot - 4);
    }

    private static boolean isValidForSlot(ItemStack stack, EquipmentSlot slot) {
        if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
            return true;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null
                && equippable.slot() == slot
                && equippable.canBeEquippedBy(ModEntities.SWORDSMAN.get().builtInRegistryHolder());
    }

    private static int defaultArmorIndex(EquipmentSlot slot) {
        for (int index = 0; index < 4; index++) {
            if (ArmyChestPayload.armorSlot(index) == slot) {
                return index;
            }
        }
        return -1;
    }

    private static ArmyChestSavedData getChest(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getServer().overworld().getDataStorage().computeIfAbsent(ArmyChestSavedData.TYPE);
    }

    private static ArmyLoadoutSavedData getLoadouts(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getServer().overworld().getDataStorage().computeIfAbsent(ArmyLoadoutSavedData.TYPE);
    }

    private static void sendLoadout(IPayloadContext context, ServerPlayer player) {
        ArmyLoadoutSavedData loadouts = getLoadouts(player);
        context.reply(new ArmyLoadoutSyncPayload(
                loadouts.getLoadout(player.getUUID(), SWORDSMAN_TYPE)));
    }
}
