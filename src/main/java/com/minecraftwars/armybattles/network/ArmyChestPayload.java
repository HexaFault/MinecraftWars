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
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record ArmyChestPayload(int action, UUID soldierId, int slot, int equipmentSlot)
        implements CustomPacketPayload {
    public static final int REQUEST = 0;
    public static final int DEPOSIT = 1;
    public static final int EQUIP = 2;
    public static final int CLEAR = 3;
    public static final int WITHDRAW = 4;
    private static final int DEFAULT_ARMOR_SLOTS = 4;
    private static final int PLAYER_INVENTORY_SLOTS = 36;

    public static final Type<ArmyChestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_chest"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyChestPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmyChestPayload::action,
                    net.minecraft.core.UUIDUtil.STREAM_CODEC, ArmyChestPayload::soldierId,
                    ByteBufCodecs.VAR_INT, ArmyChestPayload::slot,
                    ByteBufCodecs.VAR_INT, ArmyChestPayload::equipmentSlot,
                    ArmyChestPayload::new
            );

    private static final List<EquipmentSlot> SOLDIER_SLOTS = ArmySoldierManagementPayload.EQUIPMENT_SLOTS;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyChestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !player.isAlive()
                    || player.isSpectator()) {
                return;
            }

            if (payload.action() == REQUEST) {
                sendChest(context, player);
                return;
            }
            if (payload.action() == DEPOSIT) {
                if (deposit(player, getChest(player), payload.slot())) {
                    player.containerMenu.broadcastChanges();
                }
                sendChest(context, player);
                return;
            }
            if (payload.action() == WITHDRAW) {
                if (withdraw(player, getChest(player), payload.slot())) {
                    player.containerMenu.broadcastChanges();
                }
                sendChest(context, player);
                return;
            }

            Swordsman soldier = ArmySoldierManagementPayload.findOwnedSoldier(player, payload.soldierId());
            if (soldier == null) {
                player.sendSystemMessage(Component.translatable("message.armybattles.soldier_not_found"));
                sendChest(context, player);
                return;
            }

            ArmyChestSavedData chest = getChest(player);
            boolean changed = switch (payload.action()) {
                case EQUIP -> equip(player, chest, soldier, payload.slot(), payload.equipmentSlot());
                case CLEAR -> equip(player, chest, soldier, -1, payload.equipmentSlot());
                default -> false;
            };
            if (changed) {
                player.containerMenu.broadcastChanges();
                if (payload.action() == EQUIP || payload.action() == CLEAR) {
                    context.reply(ArmyRosterRequestPayload.createRoster(player));
                }
            }
            sendChest(context, player);
        });
    }

    private static ArmyChestSavedData getChest(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getServer().overworld().getDataStorage().computeIfAbsent(ArmyChestSavedData.TYPE);
    }

    private static void sendChest(IPayloadContext context, ServerPlayer player) {
        context.reply(new ArmyChestSyncPayload(getChest(player).getContents(player.getUUID())));
    }

    private static boolean deposit(ServerPlayer player, ArmyChestSavedData chest, int inventorySlot) {
        if (inventorySlot < 0 || inventorySlot >= PLAYER_INVENTORY_SLOTS) {
            player.sendSystemMessage(Component.translatable("message.armybattles.army_chest_invalid_inventory_slot"));
            return false;
        }

        ItemStack source = player.getInventory().getItem(inventorySlot);
        if (source.isEmpty()) {
            return false;
        }

        List<ItemStack> contents = chest.getContents(player.getUUID());
        int originalCount = source.getCount();
        ItemStack remainder = ArmyChestSavedData.insert(contents, source);
        if (remainder.getCount() == originalCount) {
            player.sendSystemMessage(Component.translatable("message.armybattles.army_chest_full"));
            return false;
        }

        chest.setContents(player.getUUID(), contents);
        player.getInventory().setItem(inventorySlot, remainder);
        return true;
    }

    private static boolean withdraw(ServerPlayer player, ArmyChestSavedData chest, int chestSlot) {
        if (chestSlot < DEFAULT_ARMOR_SLOTS
                || chestSlot >= DEFAULT_ARMOR_SLOTS + ArmyChestSavedData.STORAGE_SIZE) {
            player.sendSystemMessage(Component.translatable("message.armybattles.army_chest_invalid_slot"));
            return false;
        }

        List<ItemStack> contents = chest.getContents(player.getUUID());
        int storageSlot = chestSlot - DEFAULT_ARMOR_SLOTS;
        ItemStack stored = contents.get(storageSlot);
        if (stored.isEmpty()) {
            return false;
        }

        int originalCount = stored.getCount();
        ItemStack remainder = insertIntoPlayerInventory(player, stored);
        int moved = originalCount - remainder.getCount();
        if (moved <= 0) {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.army_chest_player_inventory_full"));
            return false;
        }

        stored.shrink(moved);
        if (stored.isEmpty()) {
            contents.set(storageSlot, ItemStack.EMPTY);
        }
        chest.setContents(player.getUUID(), contents);
        if (!remainder.isEmpty()) {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.army_chest_player_inventory_partial"));
        }
        return true;
    }

    private static ItemStack insertIntoPlayerInventory(ServerPlayer player, ItemStack input) {
        ItemStack remainder = input.copy();
        for (int slot = 0; slot < PLAYER_INVENTORY_SLOTS; slot++) {
            ItemStack existing = player.getInventory().getItem(slot);
            if (!existing.isEmpty()
                    && ItemStack.isSameItemSameComponents(existing, remainder)
                    && existing.getCount() < existing.getMaxStackSize()) {
                int moved = Math.min(remainder.getCount(), existing.getMaxStackSize() - existing.getCount());
                existing.grow(moved);
                remainder.shrink(moved);
                if (remainder.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }

        for (int slot = 0; slot < PLAYER_INVENTORY_SLOTS; slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                int moved = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                player.getInventory().setItem(slot, remainder.copyWithCount(moved));
                remainder.shrink(moved);
                if (remainder.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }
        return remainder;
    }

    private static boolean equip(
            ServerPlayer player,
            ArmyChestSavedData chest,
            Swordsman soldier,
            int chestSlot,
            int equipmentSlotIndex
    ) {
        if (equipmentSlotIndex < 0 || equipmentSlotIndex >= SOLDIER_SLOTS.size()) {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_equipment"));
            return false;
        }

        EquipmentSlot equipmentSlot = SOLDIER_SLOTS.get(equipmentSlotIndex);
        List<ItemStack> contents = chest.getContents(player.getUUID());
        ItemStack replacement;
        if (chestSlot >= 0 && chestSlot < DEFAULT_ARMOR_SLOTS) {
            replacement = defaultArmor(chestSlot);
            if (replacement == null || armorSlot(chestSlot) != equipmentSlot) {
                player.sendSystemMessage(Component.translatable("message.armybattles.invalid_equipment"));
                return false;
            }
        } else if (chestSlot >= DEFAULT_ARMOR_SLOTS
                && chestSlot < DEFAULT_ARMOR_SLOTS + ArmyChestSavedData.STORAGE_SIZE) {
            int storageSlot = chestSlot - DEFAULT_ARMOR_SLOTS;
            ItemStack stored = contents.get(storageSlot);
            if (stored.isEmpty()) {
                return false;
            }
            replacement = stored.copyWithCount(1);
            stored.shrink(1);
            if (stored.isEmpty()) {
                contents.set(storageSlot, ItemStack.EMPTY);
            }
        } else if (chestSlot == -1) {
            replacement = ItemStack.EMPTY;
        } else {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_equipment"));
            return false;
        }

        if (!replacement.isEmpty()
                && equipmentSlot != EquipmentSlot.MAINHAND
                && equipmentSlot != EquipmentSlot.OFFHAND
                && !soldier.isEquippableInSlot(replacement, equipmentSlot)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_equipment"));
            return false;
        }

        ItemStack previous = soldier.getItemBySlot(equipmentSlot).copy();
        if (!previous.isEmpty() && !isDefaultArmor(previous, equipmentSlot)) {
            ItemStack leftover = ArmyChestSavedData.insert(contents, previous);
            if (!leftover.isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.armybattles.army_chest_full"));
                return false;
            }
        }

        chest.setContents(player.getUUID(), contents);
        soldier.setItemSlot(equipmentSlot, replacement);
        return true;
    }

    static ItemStack defaultArmor(int slot) {
        return switch (slot) {
            case 0 -> Items.DIAMOND_HELMET.getDefaultInstance();
            case 1 -> Items.DIAMOND_CHESTPLATE.getDefaultInstance();
            case 2 -> Items.DIAMOND_LEGGINGS.getDefaultInstance();
            case 3 -> Items.DIAMOND_BOOTS.getDefaultInstance();
            default -> null;
        };
    }

    static EquipmentSlot armorSlot(int slot) {
        return switch (slot) {
            case 0 -> EquipmentSlot.HEAD;
            case 1 -> EquipmentSlot.CHEST;
            case 2 -> EquipmentSlot.LEGS;
            case 3 -> EquipmentSlot.FEET;
            default -> throw new IllegalArgumentException("Invalid default armor slot: " + slot);
        };
    }

    static boolean isDefaultArmor(ItemStack stack, EquipmentSlot slot) {
        ItemStack defaultStack = switch (slot) {
            case HEAD -> Items.DIAMOND_HELMET.getDefaultInstance();
            case CHEST -> Items.DIAMOND_CHESTPLATE.getDefaultInstance();
            case LEGS -> Items.DIAMOND_LEGGINGS.getDefaultInstance();
            case FEET -> Items.DIAMOND_BOOTS.getDefaultInstance();
            default -> ItemStack.EMPTY;
        };
        return !defaultStack.isEmpty() && ItemStack.isSameItemSameComponents(stack, defaultStack);
    }
}
