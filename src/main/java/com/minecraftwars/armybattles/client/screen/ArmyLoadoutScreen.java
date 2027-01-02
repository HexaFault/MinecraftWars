package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.army.ArmyLoadoutSavedData;
import com.minecraftwars.armybattles.network.ArmyLoadoutClientCache;
import com.minecraftwars.armybattles.network.ArmyLoadoutPayload;
import com.minecraftwars.armybattles.network.ArmySoldierManagementPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class ArmyLoadoutScreen extends Screen {
    private final Screen parent;
    private List<ArmyLoadoutSavedData.SlotLoadout> slots = defaults();
    private final List<Button> modeButtons = new ArrayList<>();
    private final List<Button> itemButtons = new ArrayList<>();
    private Button standardArmorButton;
    private boolean loaded;

    public ArmyLoadoutScreen(Screen parent) {
        super(Component.translatable("gui.armybattles.loadout.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 100;
        this.modeButtons.clear();
        this.itemButtons.clear();

        for (int index = 0; index < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); index++) {
            final int slot = index;
            int rowY = top + 30 + index * 27;
            Button modeButton = Button.builder(
                            this.modeLabel(index),
                            button -> this.cycleMode(slot))
                    .bounds(centerX - 40, rowY, 92, 20)
                    .build();
            this.modeButtons.add(this.addRenderableWidget(modeButton));

            Button itemButton = Button.builder(
                            this.itemLabel(index),
                            button -> this.openChestPicker(slot))
                    .bounds(centerX + 58, rowY, 150, 20)
                    .build();
            this.itemButtons.add(this.addRenderableWidget(itemButton));
        }

        this.standardArmorButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.loadout.equip_standard"),
                        button -> this.equipStandardArmor())
                .bounds(centerX - 130, top + 211, 155, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.back"),
                        button -> this.onClose())
                .bounds(centerX + 30, top + 211, 100, 20)
                .build());
        this.updateControls();
        ArmyLoadoutClientCache.clear();
        ClientPacketDistributor.sendToServer(new ArmyLoadoutPayload(
                ArmyLoadoutPayload.REQUEST, -1, -1, -1));
    }

    @Override
    public void tick() {
        super.tick();
        List<ArmyLoadoutSavedData.SlotLoadout> updated = ArmyLoadoutClientCache.consume();
        if (updated != null && updated.size() == ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size()) {
            this.slots = updated.stream().map(ArmyLoadoutSavedData.SlotLoadout::copy).toList();
            this.loaded = true;
            this.updateControls();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 100;
        graphics.centeredText(this.font, this.title, centerX, top, 0xFFFFFFFF);
        graphics.centeredText(
                this.font,
                Component.translatable("gui.armybattles.loadout.note"),
                centerX,
                top + 190,
                0xFFFFFFFF
        );
        for (int index = 0; index < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); index++) {
            graphics.text(this.font,
                    slotName(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index)),
                    centerX - 145, top + 35 + index * 27, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private void cycleMode(int slot) {
        ArmyLoadoutSavedData.SlotLoadout current = this.slots.get(slot);
        EquipmentSlot equipmentSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(slot);
        boolean hasStandardArmor = equipmentSlot == EquipmentSlot.HEAD
                || equipmentSlot == EquipmentSlot.CHEST
                || equipmentSlot == EquipmentSlot.LEGS
                || equipmentSlot == EquipmentSlot.FEET;
        int nextMode = switch (current.mode()) {
            case ArmyLoadoutSavedData.UNCHANGED ->
                    hasStandardArmor ? ArmyLoadoutSavedData.DEFAULT : ArmyLoadoutSavedData.CLEAR;
            case ArmyLoadoutSavedData.DEFAULT, ArmyLoadoutSavedData.REPLACE ->
                    ArmyLoadoutSavedData.CLEAR;
            default -> ArmyLoadoutSavedData.UNCHANGED;
        };
        this.sendSlot(slot, nextMode, -1);
    }

    private void equipStandardArmor() {
        for (int slot = 0; slot < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); slot++) {
            EquipmentSlot equipmentSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(slot);
            if (equipmentSlot == EquipmentSlot.HEAD
                    || equipmentSlot == EquipmentSlot.CHEST
                    || equipmentSlot == EquipmentSlot.LEGS
                    || equipmentSlot == EquipmentSlot.FEET) {
                this.sendSlot(slot, ArmyLoadoutSavedData.DEFAULT, -1);
            }
        }
    }

    private void openChestPicker(int slot) {
        EquipmentSlot equipmentSlot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(slot);
        Minecraft.getInstance().gui.setScreen(new ArmyChestScreen(this, equipmentSlot, chestSlot -> {
            int mode = chestSlot < 0
                    ? ArmyLoadoutSavedData.CLEAR
                    : ArmyLoadoutSavedData.REPLACE;
            this.sendSlot(slot, mode, chestSlot);
        }));
    }

    private void sendSlot(int slot, int mode, int chestSlot) {
        if (!this.loaded) {
            return;
        }
        ClientPacketDistributor.sendToServer(new ArmyLoadoutPayload(
                ArmyLoadoutPayload.SET_SLOT, slot, mode, chestSlot));
    }

    private void updateControls() {
        for (int index = 0; index < this.modeButtons.size(); index++) {
            this.modeButtons.get(index).setMessage(this.modeLabel(index));
            this.modeButtons.get(index).active = this.loaded;
            this.itemButtons.get(index).setMessage(this.itemLabel(index));
            this.itemButtons.get(index).active = this.loaded;
        }
        if (this.standardArmorButton != null) {
            this.standardArmorButton.active = this.loaded;
        }
    }

    private Component modeLabel(int slot) {
        int mode = this.slots.get(slot).mode();
        return Component.translatable(switch (mode) {
            case ArmyLoadoutSavedData.CLEAR -> "gui.armybattles.loadout.clear";
            case ArmyLoadoutSavedData.REPLACE -> "gui.armybattles.loadout.replace";
            case ArmyLoadoutSavedData.DEFAULT -> "gui.armybattles.loadout.standard";
            default -> "gui.armybattles.loadout.default";
        });
    }

    private Component itemLabel(int slot) {
        ArmyLoadoutSavedData.SlotLoadout loadout = this.slots.get(slot);
        if (loadout.mode() == ArmyLoadoutSavedData.REPLACE && !loadout.item().isEmpty()) {
            return loadout.item().getHoverName();
        }
        return Component.translatable("gui.armybattles.loadout.choose_item");
    }

    private static Component slotName(EquipmentSlot slot) {
        return Component.translatable("gui.armybattles.slot." + slot.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static List<ArmyLoadoutSavedData.SlotLoadout> defaults() {
        List<ArmyLoadoutSavedData.SlotLoadout> result = new ArrayList<>(6);
        for (int slot = 0; slot < 6; slot++) {
            result.add(ArmyLoadoutSavedData.SlotLoadout.unchanged());
        }
        return result;
    }
}
