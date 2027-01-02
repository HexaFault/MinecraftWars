package com.minecraftwars.armybattles.network;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class ArmyChestClientCache {
    private static List<ItemStack> pending;

    private ArmyChestClientCache() {
    }

    public static synchronized void clear() {
        pending = null;
    }

    public static synchronized void offer(List<ItemStack> contents) {
        pending = contents.stream().map(ItemStack::copy).toList();
    }

    public static synchronized List<ItemStack> consume() {
        List<ItemStack> result = pending;
        pending = null;
        return result == null ? null : new ArrayList<>(result);
    }
}
