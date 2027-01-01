package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.config.ArmyConfig;
import com.minecraftwars.armybattles.entity.ModEntities;
import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmyActionPayload(int action, int amount) implements CustomPacketPayload {
    public static final int SPAWN = 0;
    public static final int FOLLOW = 1;
    public static final int HOLD = 2;
    public static final int ATTACK = 3;
    public static final int STOP_ATTACK = 4;
    public static final int RETREAT = 5;

    public static final Type<ArmyActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmyActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArmyActionPayload::action,
                    ByteBufCodecs.VAR_INT, ArmyActionPayload::amount,
                    ArmyActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmyActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
                return;
            }

            switch (payload.action()) {
                case SPAWN -> spawn(player, payload.amount());
                case FOLLOW -> issueOrder(player, Swordsman.Order.FOLLOW, false);
                case HOLD, STOP_ATTACK -> issueOrder(player, Swordsman.Order.HOLD, false);
                case ATTACK -> issueOrder(player, Swordsman.Order.ATTACK, true);
                case RETREAT -> issueOrder(player, Swordsman.Order.FOLLOW, true);
                default -> {
                    // Unknown action codes are rejected without changing server state.
                }
            }
        });
    }

    private static void spawn(ServerPlayer player, int requestedCount) {
        if (requestedCount < 1 || requestedCount > 64) {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_count"));
            return;
        }

        int ownedCount = 0;
        ServerLevel currentLevel = (ServerLevel) player.level();
        for (ServerLevel level : currentLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman swordsman && player.getUUID().equals(swordsman.getOwnerId())) {
                    ownedCount++;
                }
            }
        }

        int remaining = ArmyConfig.MAX_SOLDIERS_PER_PLAYER.get() - ownedCount;
        int toSpawn = Math.min(requestedCount, remaining);
        if (toSpawn <= 0) {
            player.sendSystemMessage(Component.translatable("message.armybattles.army_limit",
                    ArmyConfig.MAX_SOLDIERS_PER_PLAYER.get()));
            return;
        }

        ServerLevel level = currentLevel;
        int spawned = 0;
        for (int attempt = 0; attempt < toSpawn; attempt++) {
            Swordsman soldier = createAtSafePosition(level, player);
            if (soldier == null) {
                break;
            }

            if (!level.addFreshEntity(soldier)) {
                break;
            }
            soldier.setArmyIdentity(
                    player.getUUID(),
                    player.getUUID(),
                    player.getName().getString() + "'s Army"
            );
            soldier.setOrder(Swordsman.Order.FOLLOW);
            spawned++;
        }

        if (spawned == requestedCount) {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.spawned", spawned));
        } else {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.spawned_partial", spawned, requestedCount));
        }
    }

    private static Swordsman createAtSafePosition(ServerLevel level, ServerPlayer player) {
        EntityType<Swordsman> type = ModEntities.SWORDSMAN.get();
        BlockPos origin = player.blockPosition();
        for (int radius = 2; radius <= 8; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) {
                        continue;
                    }

                    BlockPos feet = origin.offset(x, 0, z);
                    if (!level.hasChunkAt(feet)) {
                        continue;
                    }
                    BlockState floor = level.getBlockState(feet.below());
                    if (!floor.isFaceSturdy(level, feet.below(), Direction.UP)
                            || !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                            || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
                        continue;
                    }

                    Swordsman soldier = type.create(level, EntitySpawnReason.COMMAND);
                    if (soldier == null) {
                        return null;
                    }

                    soldier.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                            player.getYRot(), 0.0F);
                    if (level.noCollision(soldier)) {
                        return soldier;
                    }
                }
            }
        }
        return null;
    }

    private static void issueOrder(
            ServerPlayer player,
            Swordsman.Order order,
            boolean explicit
    ) {
        int ordered = 0;
        double commandRangeSqr = 64.0 * 64.0;
        ServerLevel currentLevel = (ServerLevel) player.level();
        for (ServerLevel level : currentLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman swordsman
                        && player.getUUID().equals(swordsman.getOwnerId())
                        && swordsman.level() == currentLevel
                        && swordsman.distanceToSqr(player) <= commandRangeSqr) {
                    swordsman.setOrder(order);
                    ordered++;
                }
            }
        }

        if (ordered == 0) {
            player.sendSystemMessage(Component.translatable("message.armybattles.no_soldiers_nearby"));
            return;
        }

        String messageKey = switch (order) {
            case FOLLOW -> explicit
                    ? "message.armybattles.retreating"
                    : "message.armybattles.following";
            case HOLD -> "message.armybattles.holding";
            case ATTACK -> "message.armybattles.attacking";
        };
        player.sendSystemMessage(Component.translatable(messageKey, ordered));
    }
}
