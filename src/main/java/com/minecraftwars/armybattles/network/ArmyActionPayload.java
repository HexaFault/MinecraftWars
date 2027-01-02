package com.minecraftwars.armybattles.network;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.army.ArmyChestSavedData;
import com.minecraftwars.armybattles.army.ArmyTeamSavedData;
import com.minecraftwars.armybattles.config.ArmyConfig;
import com.minecraftwars.armybattles.army.ArmyLoadoutSavedData;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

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
                case FOLLOW -> issueOrder(player, Swordsman.Order.FOLLOW);
                case HOLD, STOP_ATTACK -> issueOrder(player, Swordsman.Order.HOLD);
                case ATTACK -> issueOrder(player, Swordsman.Order.ATTACK);
                case RETREAT -> issueOrder(player, Swordsman.Order.RETREAT);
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

        ArmyLoadoutSavedData loadouts = currentLevel.getServer().overworld()
                .getDataStorage().computeIfAbsent(ArmyLoadoutSavedData.TYPE);
        List<ArmyLoadoutSavedData.SlotLoadout> loadout =
                loadouts.getLoadout(player.getUUID(), ArmyLoadoutPayload.SWORDSMAN_TYPE);
        ArmyChestSavedData chest = currentLevel.getServer().overworld()
                .getDataStorage().computeIfAbsent(ArmyChestSavedData.TYPE);
        List<ItemStack> availableStock = chest.getContents(player.getUUID());
        if (!isValidLoadout(loadout)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.invalid_loadout"));
            return;
        }
        if (!preflightLoadout(loadout, availableStock, toSpawn)) {
            player.sendSystemMessage(Component.translatable("message.armybattles.loadout_stock_shortage"));
            return;
        }

        ServerLevel level = currentLevel;
        List<ItemStack> remainingStock = chest.getContents(player.getUUID());
        int spawned = 0;
        for (int attempt = 0; attempt < toSpawn; attempt++) {
            Swordsman soldier = createAtSafePosition(level, player);
            if (soldier == null) {
                break;
            }

            List<ItemStack> trialStock = copyStacks(remainingStock);
            if (!applyLoadout(soldier, loadout, trialStock)) {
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
            remainingStock = trialStock;
            spawned++;
        }

        if (spawned > 0) {
            chest.setContents(player.getUUID(), remainingStock);
        }

        if (spawned == requestedCount) {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.spawned", spawned));
        } else {
            player.sendSystemMessage(Component.translatable(
                    "message.armybattles.spawned_partial", spawned, requestedCount));
        }
    }

    private static boolean isValidLoadout(List<ArmyLoadoutSavedData.SlotLoadout> loadout) {
        if (loadout.size() != ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size()) {
            return false;
        }
        for (int index = 0; index < loadout.size(); index++) {
            ArmyLoadoutSavedData.SlotLoadout slot = loadout.get(index);
            if (slot.mode() != ArmyLoadoutSavedData.UNCHANGED
                    && slot.mode() != ArmyLoadoutSavedData.CLEAR
                    && slot.mode() != ArmyLoadoutSavedData.REPLACE
                    && slot.mode() != ArmyLoadoutSavedData.DEFAULT) {
                return false;
            }
            if (slot.mode() == ArmyLoadoutSavedData.DEFAULT
                    && defaultArmorIndex(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index)) < 0) {
                return false;
            }
            if (slot.mode() == ArmyLoadoutSavedData.REPLACE) {
                var equipmentSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index);
                ItemStack item = slot.item();
                if (item.isEmpty()) {
                    return false;
                }
                if (equipmentSlot != net.minecraft.world.entity.EquipmentSlot.MAINHAND
                        && equipmentSlot != net.minecraft.world.entity.EquipmentSlot.OFFHAND) {
                    var equippable = item.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
                    if (equippable == null
                            || equippable.slot() != equipmentSlot
                            || !equippable.canBeEquippedBy(ModEntities.SWORDSMAN.get().builtInRegistryHolder())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean preflightLoadout(
            List<ArmyLoadoutSavedData.SlotLoadout> loadout,
            List<ItemStack> stock,
            int soldierCount
    ) {
        for (int soldier = 0; soldier < soldierCount; soldier++) {
            for (int index = 0; index < loadout.size(); index++) {
                ArmyLoadoutSavedData.SlotLoadout slot = loadout.get(index);
                if (slot.mode() != ArmyLoadoutSavedData.REPLACE) {
                    continue;
                }
                if (!isUnlimitedTemplate(
                        slot.item(),
                        ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index))
                        && !withdrawMatching(stock, slot.item())) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean applyLoadout(
            Swordsman soldier,
            List<ArmyLoadoutSavedData.SlotLoadout> loadout,
            List<ItemStack> stock
    ) {
        for (int index = 0; index < loadout.size(); index++) {
            ArmyLoadoutSavedData.SlotLoadout slot = loadout.get(index);
            var equipmentSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index);
            if (slot.mode() == ArmyLoadoutSavedData.CLEAR) {
                soldier.setItemSlot(equipmentSlot, ItemStack.EMPTY);
            } else if (slot.mode() == ArmyLoadoutSavedData.DEFAULT) {
                int armorIndex = defaultArmorIndex(equipmentSlot);
                if (armorIndex < 0) {
                    return false;
                }
                soldier.setItemSlot(equipmentSlot, ArmyChestPayload.defaultArmor(armorIndex));
            } else if (slot.mode() == ArmyLoadoutSavedData.REPLACE) {
                ItemStack item = slot.item().copyWithCount(1);
                if (!isUnlimitedTemplate(item, equipmentSlot) && !withdrawMatching(stock, item)) {
                    return false;
                }
                soldier.setItemSlot(equipmentSlot, item);
            }
        }
        return true;
    }

    private static boolean isUnlimitedTemplate(ItemStack item, net.minecraft.world.entity.EquipmentSlot slot) {
        return ArmyChestPayload.isDefaultArmor(item, slot);
    }

    private static int defaultArmorIndex(net.minecraft.world.entity.EquipmentSlot slot) {
        for (int index = 0; index < 4; index++) {
            if (ArmyChestPayload.armorSlot(index) == slot) {
                return index;
            }
        }
        return -1;
    }

    private static boolean withdrawMatching(List<ItemStack> stock, ItemStack item) {
        for (ItemStack stack : stock) {
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    private static List<ItemStack> copyStacks(List<ItemStack> stacks) {
        List<ItemStack> copies = new ArrayList<>(stacks.size());
        stacks.forEach(stack -> copies.add(stack.copy()));
        return copies;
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

    private static void issueOrder(ServerPlayer player, Swordsman.Order order) {
        int ordered = 0;
        ServerLevel currentLevel = (ServerLevel) player.level();
        ArmyTeamSavedData.get(currentLevel).setOrderForAll(player.getUUID(), order);
        for (ServerLevel level : currentLevel.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof Swordsman swordsman
                        && player.getUUID().equals(swordsman.getOwnerId())) {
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
            case FOLLOW -> "message.armybattles.following";
            case HOLD -> "message.armybattles.holding";
            case ATTACK -> "message.armybattles.attacking";
            case RETREAT -> "message.armybattles.retreating";
        };
        player.sendSystemMessage(Component.translatable(messageKey, ordered));
    }
}
