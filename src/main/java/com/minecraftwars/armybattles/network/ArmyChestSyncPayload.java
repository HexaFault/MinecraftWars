package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record ArmyChestSyncPayload(List<ItemStack> contents) implements CustomPacketPayload {
    public static final Type<ArmyChestSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_chest_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> CONTENTS_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(50));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyChestSyncPayload> STREAM_CODEC =
            CONTENTS_CODEC.map(ArmyChestSyncPayload::new, ArmyChestSyncPayload::contents);

    public ArmyChestSyncPayload {
        contents = contents.stream().map(ItemStack::copy).toList();
        if (contents.size() != 50) {
            throw new IllegalArgumentException("Army chest sync must contain 50 slots");
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyChestSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArmyChestClientCache.offer(payload.contents()));
    }
}
