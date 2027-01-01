package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.army.ArmyTeam;
import com.minecraftwars.armybattles.network.ArmyActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class ArmyCommandScreen extends Screen {
    private static final int MAX_REQUEST_COUNT = 64;

    private ArmyTeam selectedTeam = ArmyTeam.RED;
    private int soldierCount = 5;
    private Button soldierCountButton;

    public ArmyCommandScreen() {
        super(Component.translatable("gui.armybattles.title"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 112;

        this.addRenderableWidget(Button.builder(
                        this.teamLabel(),
                        button -> {
                            this.selectedTeam = this.selectedTeam == ArmyTeam.RED
                                    ? ArmyTeam.BLUE : ArmyTeam.RED;
                            button.setMessage(this.teamLabel());
                        })
                .bounds(centerX - 100, top, 200, 20)
                .build());

        this.soldierCountButton = this.addRenderableWidget(Button.builder(
                        Component.literal(Integer.toString(this.soldierCount)),
                        button -> { })
                .bounds(centerX - 45, top + 27, 90, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("-"), button -> {
                    this.soldierCount = Math.max(1, this.soldierCount - 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX - 90, top + 27, 35, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), button -> {
                    this.soldierCount = Math.min(MAX_REQUEST_COUNT, this.soldierCount + 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX + 55, top + 27, 35, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.spawn"),
                        button -> this.send(ArmyActionPayload.SPAWN))
                .bounds(centerX - 100, top + 53, 200, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.follow"),
                        button -> this.send(ArmyActionPayload.FOLLOW))
                .bounds(centerX - 100, top + 81, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.hold"),
                        button -> this.send(ArmyActionPayload.HOLD))
                .bounds(centerX + 4, top + 81, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.attack"),
                        button -> this.send(ArmyActionPayload.ATTACK))
                .bounds(centerX - 100, top + 108, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.stop_attack"),
                        button -> this.send(ArmyActionPayload.STOP_ATTACK))
                .bounds(centerX + 4, top + 108, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.retreat"),
                        button -> this.send(ArmyActionPayload.RETREAT))
                .bounds(centerX - 100, top + 135, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.close"),
                        button -> this.onClose())
                .bounds(centerX + 4, top + 135, 96, 20)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 112;
        graphics.centeredText(this.font, this.title, centerX, top - 18, 0xFFFFFF);
        graphics.centeredText(this.font,
                Component.translatable("gui.armybattles.target_team",
                        this.selectedTeam == ArmyTeam.RED
                                ? ArmyTeam.BLUE.nameComponent() : ArmyTeam.RED.nameComponent()),
                centerX, top + 160, 0xFFFFFF);
    }

    private Component teamLabel() {
        return Component.translatable("gui.armybattles.selected_team",
                this.selectedTeam.nameComponent());
    }

    private void updateSoldierCountButton() {
        this.soldierCountButton.setMessage(Component.literal(Integer.toString(this.soldierCount)));
    }

    private void send(int action) {
        ClientPacketDistributor.sendToServer(
                new ArmyActionPayload(action, this.selectedTeam.id(), this.soldierCount));
    }
}
