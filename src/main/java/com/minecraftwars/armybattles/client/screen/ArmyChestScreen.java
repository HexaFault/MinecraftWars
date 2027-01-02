package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.entity.ModEntities;
import com.minecraftwars.armybattles.network.ArmyChestClientCache;
import com.minecraftwars.armybattles.network.ArmyChestPayload;
import com.minecraftwars.armybattles.network.ArmySoldierManagementPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

public final class ArmyChestScreen extends Screen {
    private static final int CHEST_WIDTH = 176;
    private static final int CHEST_HEIGHT = 222;
    private static final int SLOT_SIZE = 18;
    private static final int DEFAULT_SLOT_COUNT = 4;
    private static final UUID NO_SOLDIER = new UUID(0L, 0L);
    private static final Identifier CHEST_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final List<ItemStack> DEFAULT_ARMOR = List.of(
            Items.DIAMOND_HELMET.getDefaultInstance(),
            Items.DIAMOND_CHESTPLATE.getDefaultInstance(),
            Items.DIAMOND_LEGGINGS.getDefaultInstance(),
            Items.DIAMOND_BOOTS.getDefaultInstance()
    );
    private static final List<EquipmentSlot> EQUIPMENT_SLOTS =
            ArmySoldierManagementPayload.EQUIPMENT_SLOTS;

    private final Screen parent;
    private final UUID soldierId;
    private final int equipmentSlot;
    private final EquipmentSlot targetSlot;
    private final IntConsumer selectionHandler;
    private List<ItemStack> contents = emptyContents();

    public ArmyChestScreen(Screen parent, UUID soldierId, EquipmentSlot equipmentSlot) {
        this(parent, soldierId, equipmentSlot, null);
    }

    public ArmyChestScreen(Screen parent, EquipmentSlot equipmentSlot, IntConsumer selectionHandler) {
        this(parent, NO_SOLDIER, equipmentSlot, selectionHandler);
    }

    private ArmyChestScreen(
            Screen parent,
            UUID soldierId,
            EquipmentSlot equipmentSlot,
            IntConsumer selectionHandler
    ) {
        super(Component.translatable("gui.armybattles.army_chest.title"));
        this.parent = parent;
        this.soldierId = soldierId;
        this.targetSlot = equipmentSlot;
        this.equipmentSlot = EQUIPMENT_SLOTS.indexOf(equipmentSlot);
        this.selectionHandler = selectionHandler;
    }

    @Override
    protected void init() {
        int left = (this.width - CHEST_WIDTH) / 2;
        int top = (this.height - CHEST_HEIGHT) / 2;
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.clear_slot"),
                        button -> this.clearSlot())
                .bounds(left + 95, top + 2, 48, 17)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.literal("X"),
                        button -> this.onClose())
                .bounds(left + 147, top + 2, 24, 17)
                .build());

        ArmyChestClientCache.clear();
        this.send(ArmyChestPayload.REQUEST, -1);
    }

    @Override
    public void tick() {
        super.tick();
        List<ItemStack> updatedContents = ArmyChestClientCache.consume();
        if (updatedContents != null && updatedContents.size() == 50) {
            this.contents = updatedContents.stream().map(ItemStack::copy).toList();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int left = (this.width - CHEST_WIDTH) / 2;
        int top = (this.height - CHEST_HEIGHT) / 2;
        graphics.blit(
                GuiPipeline.TEXTURED,
                CHEST_TEXTURE,
                left,
                top,
                0.0F,
                0.0F,
                CHEST_WIDTH,
                CHEST_HEIGHT,
                CHEST_WIDTH,
                CHEST_HEIGHT,
                256,
                256
        );
        super.extractRenderState(graphics);

        graphics.text(this.font, this.title, left + 8, top + 6, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable("gui.armybattles.army_chest.inventory_label"),
                left + 8, top + 128, 0xFFFFFFFF);

        int hoveredChestSlot = this.chestSlotAt(graphics.mouseX(), graphics.mouseY(), left, top);
        for (int visualSlot = 0; visualSlot < 54; visualSlot++) {
            ItemStack stack = this.stackAt(visualSlot);
            if (!stack.isEmpty()) {
                int x = left + 8 + visualSlot % 9 * SLOT_SIZE;
                int y = top + 18 + visualSlot / 9 * SLOT_SIZE;
                graphics.item(stack, x + 1, y + 1);
                graphics.itemDecorations(this.font, stack, x + 1, y + 1);
            }
        }

        Inventory playerInventory = Minecraft.getInstance().player == null
                ? null
                : Minecraft.getInstance().player.getInventory();
        if (playerInventory != null) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 9; column++) {
                    this.renderInventorySlot(graphics, playerInventory, 9 + row * 9 + column,
                            left + 8 + column * SLOT_SIZE, top + 139 + row * SLOT_SIZE);
                    this.renderInventorySlot(graphics, playerInventory, column,
                            left + 8 + column * SLOT_SIZE, top + 197);
                }
            }
        }

        ItemStack hoveredStack = hoveredChestSlot >= 0
                ? this.stackAt(hoveredChestSlot)
                : ItemStack.EMPTY;
        if (hoveredStack.isEmpty() && playerInventory != null) {
            int hoveredInventorySlot = this.inventorySlotAt(
                    graphics.mouseX(), graphics.mouseY(), left, top);
            if (hoveredInventorySlot >= 0) {
                hoveredStack = playerInventory.getItem(hoveredInventorySlot);
            }
        }
        if (hoveredChestSlot >= 0 && hoveredChestSlot < DEFAULT_SLOT_COUNT) {
            graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(
                            hoveredStack.getHoverName(),
                            Component.translatable("gui.armybattles.army_chest.standard_kit")
                    ),
                    graphics.mouseX(),
                    graphics.mouseY()
            );
        } else if (!hoveredStack.isEmpty()) {
            if (hoveredChestSlot >= DEFAULT_SLOT_COUNT) {
                graphics.setComponentTooltipForNextFrame(
                        this.font,
                        List.of(
                                hoveredStack.getHoverName(),
                                Component.translatable("gui.armybattles.army_chest.left_click"),
                                Component.translatable("gui.armybattles.army_chest.right_click")
                        ),
                        graphics.mouseX(),
                        graphics.mouseY()
                );
            } else {
                graphics.setTooltipForNextFrame(this.font, hoveredStack,
                        graphics.mouseX(), graphics.mouseY());
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int left = (this.width - CHEST_WIDTH) / 2;
        int top = (this.height - CHEST_HEIGHT) / 2;
        int chestSlot = this.chestSlotAt(event.x(), event.y(), left, top);
        if (event.button() == 1 && chestSlot >= DEFAULT_SLOT_COUNT) {
            this.send(ArmyChestPayload.WITHDRAW, chestSlot);
            return true;
        }
        if (!event.isLeftMouse()) {
            return false;
        }
        if (chestSlot >= 0) {
            if (chestSlot < DEFAULT_SLOT_COUNT
                    && defaultArmorSlot(chestSlot) != this.targetSlot) {
                return true;
            }
            if (this.stackAt(chestSlot).isEmpty()
                    || !this.isValidForTarget(this.stackAt(chestSlot))) {
                return true;
            }
            if (this.selectionHandler != null) {
                this.selectionHandler.accept(chestSlot);
                this.onClose();
            } else {
                this.send(ArmyChestPayload.EQUIP, chestSlot);
            }
            return true;
        }

        int inventorySlot = this.inventorySlotAt(event.x(), event.y(), left, top);
        if (inventorySlot >= 0) {
            this.send(ArmyChestPayload.DEPOSIT, inventorySlot);
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private void send(int action, int slot) {
        ClientPacketDistributor.sendToServer(new ArmyChestPayload(
                action,
                this.soldierId,
                slot,
                this.equipmentSlot
        ));
    }

    private void clearSlot() {
        if (this.selectionHandler != null) {
            this.selectionHandler.accept(-1);
            this.onClose();
        } else {
            this.send(ArmyChestPayload.CLEAR, -1);
        }
    }

    private boolean isValidForTarget(ItemStack stack) {
        if (this.targetSlot == EquipmentSlot.MAINHAND || this.targetSlot == EquipmentSlot.OFFHAND) {
            return true;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null
                && equippable.slot() == this.targetSlot
                && equippable.canBeEquippedBy(ModEntities.SWORDSMAN.get().builtInRegistryHolder());
    }

    private ItemStack stackAt(int visualSlot) {
        if (visualSlot < DEFAULT_SLOT_COUNT) {
            return DEFAULT_ARMOR.get(visualSlot);
        }
        int storedIndex = visualSlot - DEFAULT_SLOT_COUNT;
        return storedIndex < this.contents.size() ? this.contents.get(storedIndex) : ItemStack.EMPTY;
    }

    private int chestSlotAt(double mouseX, double mouseY, int left, int top) {
        int column = (int) (mouseX - left - 8) / SLOT_SIZE;
        int row = (int) (mouseY - top - 18) / SLOT_SIZE;
        if (column < 0 || column >= 9 || row < 0 || row >= 6
                || mouseX < left + 8 || mouseY < top + 18) {
            return -1;
        }
        return row * 9 + column;
    }

    private int inventorySlotAt(double mouseX, double mouseY, int left, int top) {
        int column = (int) (mouseX - left - 8) / SLOT_SIZE;
        if (column < 0 || column >= 9 || mouseX < left + 8) {
            return -1;
        }

        int mainInventoryRow = (int) (mouseY - top - 139) / SLOT_SIZE;
        if (mainInventoryRow >= 0 && mainInventoryRow < 3
                && mouseY >= top + 139) {
            return 9 + mainInventoryRow * 9 + column;
        }

        if (mouseY >= top + 197 && mouseY < top + 197 + SLOT_SIZE) {
            return column;
        }
        return -1;
    }

    private void renderInventorySlot(
            GuiGraphicsExtractor graphics,
            Inventory inventory,
            int inventorySlot,
            int x,
            int y
    ) {
        ItemStack stack = inventory.getItem(inventorySlot);
        if (!stack.isEmpty()) {
            graphics.item(stack, x + 1, y + 1);
            graphics.itemDecorations(this.font, stack, x + 1, y + 1);
        }
    }

    private static List<ItemStack> emptyContents() {
        List<ItemStack> empty = new ArrayList<>(50);
        for (int slot = 0; slot < 50; slot++) {
            empty.add(ItemStack.EMPTY);
        }
        return empty;
    }

    private static EquipmentSlot defaultArmorSlot(int slot) {
        return switch (slot) {
            case 0 -> EquipmentSlot.HEAD;
            case 1 -> EquipmentSlot.CHEST;
            case 2 -> EquipmentSlot.LEGS;
            case 3 -> EquipmentSlot.FEET;
            default -> throw new IllegalArgumentException("Invalid default armor slot: " + slot);
        };
    }
}
