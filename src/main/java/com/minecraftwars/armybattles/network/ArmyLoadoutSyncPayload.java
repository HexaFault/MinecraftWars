package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyLoadoutSavedData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record ArmyLoadoutSyncPayload(List<ArmyLoadoutSavedData.SlotLoadout> slots)
        implements CustomPacketPayload {
    public static final Type<ArmyLoadoutSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_loadout_sync"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ArmyLoadoutSavedData.SlotLoadout> SLOT_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmyLoadoutSavedData.SlotLoadout::mode,
                    ItemStack.OPTIONAL_STREAM_CODEC, ArmyLoadoutSavedData.SlotLoadout::item,
                    ArmyLoadoutSavedData.SlotLoadout::new
            );
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyLoadoutSyncPayload> STREAM_CODEC =
            SLOT_CODEC.apply(ByteBufCodecs.list(6))
                    .map(ArmyLoadoutSyncPayload::new, ArmyLoadoutSyncPayload::slots);

    public ArmyLoadoutSyncPayload {
        slots = slots.stream().map(ArmyLoadoutSavedData.SlotLoadout::copy).toList();
        if (slots.size() != 6) {
            throw new IllegalArgumentException("Swordsman loadouts must include six equipment slots");
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyLoadoutSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArmyLoadoutClientCache.offer(payload.slots()));
    }
}
