package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record ArmyRosterSyncPayload(List<SoldierSummary> soldiers) implements CustomPacketPayload {
    public static final Type<ArmyRosterSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_roster_sync"));
    private static final StreamCodec<ByteBuf, List<String>> EQUIPMENT_CODEC =
            ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(6));
    private static final StreamCodec<RegistryFriendlyByteBuf, SoldierSummary> SOLDIER_CODEC =
            new StreamCodec<>() {
                @Override
                public SoldierSummary decode(RegistryFriendlyByteBuf input) {
                    UUID id = UUID.fromString(ByteBufCodecs.stringUtf8(36).decode(input));
                    String name = ByteBufCodecs.stringUtf8(128).decode(input);
                    String type = ByteBufCodecs.stringUtf8(32).decode(input);
                    UUID teamId = UUID.fromString(ByteBufCodecs.stringUtf8(36).decode(input));
                    String teamName = ByteBufCodecs.stringUtf8(128).decode(input);
                    float health = ByteBufCodecs.FLOAT.decode(input);
                    float maxHealth = ByteBufCodecs.FLOAT.decode(input);
                    String status = ByteBufCodecs.stringUtf8(32).decode(input);
                    String dimension = ByteBufCodecs.stringUtf8(128).decode(input);
                    int x = ByteBufCodecs.VAR_INT.decode(input);
                    int y = ByteBufCodecs.VAR_INT.decode(input);
                    int z = ByteBufCodecs.VAR_INT.decode(input);
                    List<String> equipment = EQUIPMENT_CODEC.decode(input);
                    return new SoldierSummary(
                            id, name, type, teamId, teamName, health, maxHealth, status, dimension, x, y, z, equipment);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf output, SoldierSummary soldier) {
                    ByteBufCodecs.stringUtf8(36).encode(output, soldier.id().toString());
                    ByteBufCodecs.stringUtf8(128).encode(output, soldier.name());
                    ByteBufCodecs.stringUtf8(32).encode(output, soldier.type());
                    ByteBufCodecs.stringUtf8(36).encode(output, soldier.teamId().toString());
                    ByteBufCodecs.stringUtf8(128).encode(output, soldier.teamName());
                    ByteBufCodecs.FLOAT.encode(output, soldier.health());
                    ByteBufCodecs.FLOAT.encode(output, soldier.maxHealth());
                    ByteBufCodecs.stringUtf8(32).encode(output, soldier.status());
                    ByteBufCodecs.stringUtf8(128).encode(output, soldier.dimension());
                    ByteBufCodecs.VAR_INT.encode(output, soldier.x());
                    ByteBufCodecs.VAR_INT.encode(output, soldier.y());
                    ByteBufCodecs.VAR_INT.encode(output, soldier.z());
                    EQUIPMENT_CODEC.encode(output, soldier.equipment());
                }
            };
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyRosterSyncPayload> STREAM_CODEC =
            SOLDIER_CODEC.apply(ByteBufCodecs.list(256))
                    .map(ArmyRosterSyncPayload::new, ArmyRosterSyncPayload::soldiers);

    public ArmyRosterSyncPayload {
        soldiers = List.copyOf(soldiers);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyRosterSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArmyRosterClientCache.offer(payload.soldiers()));
    }

    public record SoldierSummary(
            UUID id,
            String name,
            String type,
            UUID teamId,
            String teamName,
            float health,
            float maxHealth,
            String status,
            String dimension,
            int x,
            int y,
            int z,
            List<String> equipment
    ) {
        public SoldierSummary {
            equipment = List.copyOf(equipment);
        }
    }
}
