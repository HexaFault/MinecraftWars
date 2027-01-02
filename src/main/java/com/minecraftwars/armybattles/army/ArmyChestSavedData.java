package com.minecraftwars.armybattles.army;

import com.minecraftwars.armybattles.ArmyBattles;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ArmyChestSavedData extends SavedData {
    public static final int STORAGE_SIZE = 50;
    private static final Codec<Map<UUID, List<ItemStack>>> INVENTORIES_CODEC =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.OPTIONAL_CODEC.listOf());
    public static final Codec<ArmyChestSavedData> CODEC = INVENTORIES_CODEC
            .xmap(ArmyChestSavedData::new, ArmyChestSavedData::toCodecMap);
    public static final SavedDataType<ArmyChestSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_chests"),
            ArmyChestSavedData::new,
            CODEC
    );

    private final Map<UUID, List<ItemStack>> inventories = new HashMap<>();

    public ArmyChestSavedData() {
    }

    private ArmyChestSavedData(Map<UUID, List<ItemStack>> savedInventories) {
        savedInventories.forEach((ownerId, savedItems) -> {
            List<ItemStack> inventory = emptyInventory();
            for (int index = 0; index < Math.min(STORAGE_SIZE, savedItems.size()); index++) {
                inventory.set(index, savedItems.get(index).copy());
            }
            this.inventories.put(ownerId, inventory);
        });
    }

    public List<ItemStack> getContents(UUID ownerId) {
        List<ItemStack> stored = this.inventories.get(ownerId);
        List<ItemStack> result = emptyInventory();
        if (stored != null) {
            for (int index = 0; index < STORAGE_SIZE; index++) {
                result.set(index, stored.get(index).copy());
            }
        }
        return result;
    }

    public void setContents(UUID ownerId, List<ItemStack> contents) {
        if (contents.size() != STORAGE_SIZE) {
            throw new IllegalArgumentException("Army chest contents must contain exactly " + STORAGE_SIZE + " slots");
        }
        List<ItemStack> stored = emptyInventory();
        for (int index = 0; index < STORAGE_SIZE; index++) {
            stored.set(index, contents.get(index).copy());
        }
        this.inventories.put(ownerId, stored);
        this.setDirty();
    }

    public static ItemStack insert(List<ItemStack> inventory, ItemStack input) {
        ItemStack remainder = input.copy();
        for (ItemStack existing : inventory) {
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

        for (int index = 0; index < inventory.size(); index++) {
            if (inventory.get(index).isEmpty()) {
                int moved = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                inventory.set(index, remainder.copyWithCount(moved));
                remainder.shrink(moved);
                if (remainder.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }
        return remainder;
    }

    private Map<UUID, List<ItemStack>> toCodecMap() {
        Map<UUID, List<ItemStack>> result = new HashMap<>();
        this.inventories.forEach((ownerId, inventory) -> {
            List<ItemStack> copies = new ArrayList<>(STORAGE_SIZE);
            inventory.forEach(stack -> copies.add(stack.copy()));
            result.put(ownerId, copies);
        });
        return result;
    }

    private static List<ItemStack> emptyInventory() {
        List<ItemStack> inventory = new ArrayList<>(STORAGE_SIZE);
        for (int index = 0; index < STORAGE_SIZE; index++) {
            inventory.add(ItemStack.EMPTY);
        }
        return inventory;
    }
}
