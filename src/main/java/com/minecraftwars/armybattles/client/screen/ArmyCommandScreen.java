package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.network.ArmyActionPayload;
import com.minecraftwars.armybattles.network.ArmySettingsClientCache;
import com.minecraftwars.armybattles.network.ArmySettingsPayload;
import com.minecraftwars.armybattles.network.ArmySettingsRequestPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.TeamColor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class ArmyCommandScreen extends Screen {
    private static final int MAX_REQUEST_COUNT = 64;

    private int soldierCount = 5;
    private int colorIndex = TeamColor.VALUES.indexOf(TeamColor.WHITE);
    private EditBox armyNameField;
    private Button colorButton;
    private Button soldierCountButton;
    private boolean settingsEdited;
    private boolean applyingServerSettings;

    public ArmyCommandScreen() {
        super(Component.translatable("gui.armybattles.title"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 100;

        String defaultName = Minecraft.getInstance().player == null
                ? "Army"
                : Minecraft.getInstance().player.getName().getString() + "'s Army";
        this.armyNameField = this.addRenderableWidget(new EditBox(
                this.font,
                centerX - 100,
                top,
                200,
                20,
                Component.translatable("gui.armybattles.name")
        ));
        this.armyNameField.setMaxLength(32);
        this.armyNameField.setValue(defaultName);
        this.armyNameField.setResponder(value -> {
            if (!this.applyingServerSettings) {
                this.settingsEdited = true;
            }
        });

        this.colorButton = this.addRenderableWidget(Button.builder(
                        this.colorLabel(),
                        button -> {
                            this.colorIndex = (this.colorIndex + 1) % TeamColor.VALUES.size();
                            this.settingsEdited = true;
                            button.setMessage(this.colorLabel());
                        })
                .bounds(centerX - 100, top + 25, 200, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.save_army"),
                        button -> this.saveArmySettings())
                .bounds(centerX - 100, top + 49, 200, 20)
                .build());

        this.soldierCountButton = this.addRenderableWidget(Button.builder(
                        this.soldierCountLabel(),
                        button -> { })
                .bounds(centerX - 55, top + 76, 110, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("-"), button -> {
                    this.soldierCount = Math.max(1, this.soldierCount - 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX - 100, top + 76, 35, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), button -> {
                    this.soldierCount = Math.min(MAX_REQUEST_COUNT, this.soldierCount + 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX + 65, top + 76, 35, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.spawn"),
                        button -> this.send(ArmyActionPayload.SPAWN))
                .bounds(centerX - 100, top + 102, 200, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.follow"),
                        button -> this.send(ArmyActionPayload.FOLLOW))
                .bounds(centerX - 100, top + 130, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.hold"),
                        button -> this.send(ArmyActionPayload.HOLD))
                .bounds(centerX + 4, top + 130, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.attack"),
                        button -> this.send(ArmyActionPayload.ATTACK))
                .bounds(centerX - 100, top + 157, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.stop_attack"),
                        button -> this.send(ArmyActionPayload.STOP_ATTACK))
                .bounds(centerX + 4, top + 157, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.retreat"),
                        button -> this.send(ArmyActionPayload.RETREAT))
                .bounds(centerX - 100, top + 184, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.close"),
                        button -> this.onClose())
                .bounds(centerX + 4, top + 184, 96, 20)
                .build());

        ArmySettingsClientCache.clear();
        ClientPacketDistributor.sendToServer(new ArmySettingsRequestPayload());
    }

    @Override
    public void tick() {
        super.tick();
        ArmySettingsClientCache.Snapshot settings = ArmySettingsClientCache.consume();
        if (settings != null
                && !this.settingsEdited
                && settings.colorIndex() >= 0
                && settings.colorIndex() < TeamColor.VALUES.size()) {
            this.applyingServerSettings = true;
            this.armyNameField.setValue(settings.name());
            this.colorIndex = settings.colorIndex();
            this.colorButton.setMessage(this.colorLabel());
            this.applyingServerSettings = false;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 100;
        graphics.centeredText(this.font, this.title, centerX, top - 18, 0xFFFFFF);
        graphics.centeredText(this.font,
                Component.translatable("gui.armybattles.target_armies"),
                centerX, top + 209, 0xFFFFFF);
    }

    private Component colorLabel() {
        TeamColor color = TeamColor.VALUES.get(this.colorIndex);
        Component colorName = Component.literal(color.getSerializedName().replace('_', ' '))
                .withStyle(style -> style.withColor(color.textColor()));
        return Component.translatable("gui.armybattles.color", colorName);
    }

    private void updateSoldierCountButton() {
        this.soldierCountButton.setMessage(this.soldierCountLabel());
    }

    private Component soldierCountLabel() {
        return Component.translatable("gui.armybattles.count_value", this.soldierCount);
    }

    private void saveArmySettings() {
        ClientPacketDistributor.sendToServer(new ArmySettingsPayload(
                this.armyNameField.getValue(),
                this.colorIndex
        ));
    }

    private void send(int action) {
        ClientPacketDistributor.sendToServer(new ArmyActionPayload(action, this.soldierCount));
    }
}
