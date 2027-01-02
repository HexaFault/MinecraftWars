package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.network.ArmyBulkEquipmentPayload;
import com.minecraftwars.armybattles.network.ArmySoldierManagementPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BulkEquipmentScreen extends Screen {
    private final Screen parent;
    private final List<UUID> soldierIds;
    private final Map<Integer, Integer> changes = new HashMap<>();
    private final List<Button> chooseButtons = new ArrayList<>();
    private final List<Button> clearButtons = new ArrayList<>();
    private Button applyButton;

    public BulkEquipmentScreen(Screen parent, List<UUID> soldierIds) {
        super(Component.translatable("gui.armybattles.bulk.title"));
        this.parent = parent;
        this.soldierIds = List.copyOf(soldierIds);
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 105;
        this.chooseButtons.clear();
        this.clearButtons.clear();

        for (int index = 0; index < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); index++) {
            final int slotIndex = index;
            int rowY = top + 32 + index * 27;
            this.chooseButtons.add(this.addRenderableWidget(Button.builder(
                            this.chooseLabel(index),
                            button -> this.openChestPicker(slotIndex))
                    .bounds(centerX - 18, rowY, 170, 20)
                    .build()));
            this.clearButtons.add(this.addRenderableWidget(Button.builder(
                            Component.translatable("gui.armybattles.bulk.clear"),
                            button -> {
                                this.changes.put(slotIndex, -1);
                                this.refreshControls();
                            })
                    .bounds(centerX + 158, rowY, 70, 20)
                    .build()));
        }

        this.applyButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.bulk.apply"),
                        button -> this.confirmApply())
                .bounds(centerX - 155, top + 205, 95, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.bulk.remove_all"),
                        button -> this.confirmRemoveAllGear())
                .bounds(centerX - 55, top + 205, 110, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.cancel"),
                        button -> this.onClose())
                .bounds(centerX + 60, top + 205, 95, 20)
                .build());
        this.refreshControls();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 105;
        graphics.centeredText(this.font, this.title, centerX, top, 0xFFFFFFFF);
        graphics.centeredText(
                this.font,
                Component.translatable("gui.armybattles.bulk.selected", this.soldierIds.size()),
                centerX,
                top + 15,
                0xFFFFFFFF
        );
        for (int index = 0; index < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); index++) {
            graphics.text(this.font,
                    slotName(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index)),
                    centerX - 128, top + 37 + index * 27, 0xFFFFFFFF);
        }
        graphics.centeredText(
                this.font,
                Component.translatable("gui.armybattles.bulk.note"),
                centerX,
                top + 190,
                0xFFFFFFFF
        );
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private void openChestPicker(int equipmentSlotIndex) {
        EquipmentSlot slot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(equipmentSlotIndex);
        Minecraft.getInstance().gui.setScreen(new ArmyChestScreen(this, slot, chestSlot -> {
            if (chestSlot >= 0) {
                this.changes.put(equipmentSlotIndex, chestSlot);
            } else {
                this.changes.remove(equipmentSlotIndex);
            }
            this.refreshControls();
        }));
    }

    private void confirmApply() {
        if (this.changes.isEmpty()) {
            return;
        }
        Minecraft.getInstance().gui.setScreen(new ConfirmScreen(
                accepted -> {
                    if (accepted) {
                        List<ArmyBulkEquipmentPayload.EquipmentChange> requestedChanges =
                                this.changes.entrySet().stream()
                                        .sorted(Map.Entry.comparingByKey())
                                        .map(entry -> new ArmyBulkEquipmentPayload.EquipmentChange(
                                                entry.getKey(), entry.getValue()))
                                        .toList();
                        ClientPacketDistributor.sendToServer(new ArmyBulkEquipmentPayload(
                                this.soldierIds,
                                requestedChanges
                        ));
                    }
                    Minecraft.getInstance().gui.setScreen(this.parent);
                },
                Component.translatable("gui.armybattles.bulk.confirm_title"),
                Component.translatable("gui.armybattles.bulk.confirm_message", this.soldierIds.size())
        ));
    }

    private void confirmRemoveAllGear() {
        Minecraft.getInstance().gui.setScreen(new ConfirmScreen(
                accepted -> {
                    if (accepted) {
                        List<ArmyBulkEquipmentPayload.EquipmentChange> clearAll =
                                new ArrayList<>(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size());
                        for (int slot = 0; slot < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); slot++) {
                            clearAll.add(new ArmyBulkEquipmentPayload.EquipmentChange(slot, -1));
                        }
                        ClientPacketDistributor.sendToServer(new ArmyBulkEquipmentPayload(
                                this.soldierIds,
                                clearAll
                        ));
                    }
                    Minecraft.getInstance().gui.setScreen(this.parent);
                },
                Component.translatable("gui.armybattles.bulk.remove_all_title"),
                Component.translatable("gui.armybattles.bulk.remove_all_message", this.soldierIds.size())
        ));
    }

    private void refreshControls() {
        for (int index = 0; index < this.chooseButtons.size(); index++) {
            this.chooseButtons.get(index).setMessage(this.chooseLabel(index));
            this.clearButtons.get(index).active = true;
        }
        if (this.applyButton != null) {
            this.applyButton.active = !this.changes.isEmpty();
        }
    }

    private Component chooseLabel(int index) {
        Integer chestSlot = this.changes.get(index);
        if (chestSlot == null) {
            return Component.translatable("gui.armybattles.bulk.choose");
        }
        if (chestSlot == -1) {
            return Component.translatable("gui.armybattles.bulk.clear");
        }
        ItemStack item = chestSlot < 4
                ? defaultArmor(chestSlot)
                : ItemStack.EMPTY;
        return chestSlot < 4
                ? item.getHoverName()
                : Component.translatable("gui.armybattles.bulk.chest_slot", chestSlot - 3);
    }

    private static ItemStack defaultArmor(int chestSlot) {
        return switch (chestSlot) {
            case 0 -> Items.DIAMOND_HELMET.getDefaultInstance();
            case 1 -> Items.DIAMOND_CHESTPLATE.getDefaultInstance();
            case 2 -> Items.DIAMOND_LEGGINGS.getDefaultInstance();
            case 3 -> Items.DIAMOND_BOOTS.getDefaultInstance();
            default -> ItemStack.EMPTY;
        };
    }

    private static Component slotName(EquipmentSlot slot) {
        return Component.translatable("gui.armybattles.slot." + slot.name().toLowerCase(java.util.Locale.ROOT));
    }
}
