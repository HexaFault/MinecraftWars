package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.entity.Swordsman;
import com.minecraftwars.armybattles.network.ArmyTeamClientCache;
import com.minecraftwars.armybattles.network.ArmyTeamPayload;
import com.minecraftwars.armybattles.network.ArmyTeamSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ArmyTeamScreen extends Screen {
    private final Screen parent;
    private final List<UUID> selectedSoldiers;
    private List<ArmyTeamSyncPayload.TeamSummary> teams = List.of();
    private ArmyTeamSyncPayload.TeamSummary selectedTeam;
    private TeamList teamList;
    private EditBox teamNameField;
    private Button createButton;
    private Button renameButton;
    private Button deleteButton;
    private Button assignButton;
    private List<Button> orderButtons = List.of();
    private String pendingCreateName;
    private boolean loaded;

    public ArmyTeamScreen(Screen parent, Set<UUID> selectedSoldiers) {
        super(Component.translatable("gui.armybattles.teams.title"));
        this.parent = parent;
        this.selectedSoldiers = List.copyOf(selectedSoldiers);
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 115;
        int panelWidth = Math.max(300, Math.min(460, this.width - 24));
        int left = centerX - panelWidth / 2;
        int detailX = left + 166;
        int detailWidth = panelWidth - 166;
        int listTop = top + 32;
        int listHeight = Math.max(100, this.height - listTop - 48);

        this.teamList = this.addRenderableWidget(
                new TeamList(Minecraft.getInstance(), 154, listHeight, listTop));
        this.teamList.setPosition(left, listTop);

        this.teamNameField = this.addRenderableWidget(new EditBox(
                this.font, detailX, top + 36, detailWidth, 20,
                Component.translatable("gui.armybattles.teams.name")));
        this.teamNameField.setMaxLength(32);
        this.createButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.teams.create"),
                        button -> this.send(ArmyTeamPayload.CREATE, null, this.teamNameField.getValue(), 0))
                .bounds(detailX, top + 62, detailWidth / 3 - 3, 20)
                .build());
        this.renameButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.teams.rename"),
                        button -> this.renameSelectedTeam())
                .bounds(detailX + detailWidth / 3, top + 62, detailWidth / 3 - 3, 20)
                .build());
        this.deleteButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.teams.delete"),
                        button -> this.confirmDeleteSelectedTeam())
                .bounds(detailX + detailWidth * 2 / 3, top + 62, detailWidth / 3, 20)
                .build());

        this.orderButtons = List.of(
                this.addRenderableWidget(this.orderButton(
                        "gui.armybattles.follow", Swordsman.Order.FOLLOW, detailX, top + 126,
                        detailWidth / 2 - 2)),
                this.addRenderableWidget(this.orderButton(
                        "gui.armybattles.hold", Swordsman.Order.HOLD, detailX + detailWidth / 2 + 2,
                        top + 126, detailWidth / 2 - 2)),
                this.addRenderableWidget(this.orderButton(
                        "gui.armybattles.attack", Swordsman.Order.ATTACK, detailX, top + 150,
                        detailWidth / 2 - 2)),
                this.addRenderableWidget(this.orderButton(
                        "gui.armybattles.retreat", Swordsman.Order.RETREAT,
                        detailX + detailWidth / 2 + 2, top + 150, detailWidth / 2 - 2))
        );
        this.assignButton = this.addRenderableWidget(Button.builder(
                        this.assignLabel(),
                        button -> this.assignSelectedSoldiers())
                .bounds(detailX, top + 182, detailWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.back"),
                        button -> this.onClose())
                .bounds(detailX, top + 230, detailWidth, 20)
                .build());

        this.refreshControls();
        ArmyTeamClientCache.clear();
        ClientPacketDistributor.sendToServer(new ArmyTeamPayload(
                ArmyTeamPayload.REQUEST,
                new UUID(0L, 0L),
                "",
                0,
                List.of()
        ));
    }

    @Override
    public void tick() {
        super.tick();
        List<ArmyTeamSyncPayload.TeamSummary> updated = ArmyTeamClientCache.consume();
        if (updated != null) {
            this.updateTeams(updated);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 115;
        int left = centerX - Math.max(300, Math.min(460, this.width - 24)) / 2;
        int detailX = left + 166;
        graphics.centeredText(this.font, this.title, centerX, top, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable("gui.armybattles.teams.list"),
                left, top + 17, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable("gui.armybattles.teams.name"),
                detailX, top + 23, 0xFFFFFFFF);
        if (this.selectedTeam == null) {
            graphics.text(this.font,
                    Component.translatable("gui.armybattles.teams.select"),
                    detailX, top + 92, 0xFFFFFFFF);
            return;
        }
        graphics.text(this.font,
                Component.translatable("gui.armybattles.teams.order",
                        this.orderName(this.selectedTeam.order())),
                detailX, top + 92, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable(
                        "gui.armybattles.teams.loaded_count", this.selectedTeam.loadedSoldiers()),
                detailX, top + 108, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable("gui.armybattles.teams.assignment_hint"),
                detailX, top + 208, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private Button orderButton(String key, Swordsman.Order order, int x, int y, int width) {
        return Button.builder(
                        Component.translatable(key),
                        button -> {
                            if (this.selectedTeam != null) {
                                this.send(ArmyTeamPayload.SET_ORDER, this.selectedTeam.id(), "", order.ordinal());
                            }
                        })
                .bounds(x, y, width, 20)
                .build();
    }

    private void updateTeams(List<ArmyTeamSyncPayload.TeamSummary> updated) {
        this.teams = List.copyOf(updated);
        this.loaded = true;
        UUID selectedId = this.selectedTeam == null ? null : this.selectedTeam.id();
        if (this.pendingCreateName != null) {
            selectedId = this.teams.stream()
                    .filter(team -> team.name().equalsIgnoreCase(this.pendingCreateName))
                    .map(ArmyTeamSyncPayload.TeamSummary::id)
                    .findFirst()
                    .orElse(selectedId);
            this.pendingCreateName = null;
        }
        UUID teamIdToSelect = selectedId;
        this.teamList.replaceEntries(this.teams.stream().map(TeamEntry::new).toList());
        TeamEntry selectedEntry = this.teamList.children().stream()
                .filter(entry -> entry.team.id().equals(teamIdToSelect))
                .findFirst()
                .orElseGet(() -> this.teamList.children().stream()
                        .filter(entry -> entry.team.isDefault())
                        .findFirst()
                        .orElse(this.teamList.children().isEmpty()
                                ? null
                                : this.teamList.children().getFirst()));
        this.teamList.setSelected(selectedEntry);
        this.refreshControls();
    }

    private void setSelectedTeam(ArmyTeamSyncPayload.TeamSummary team) {
        this.selectedTeam = team;
        if (team != null) {
            this.teamNameField.setValue(team.name());
        }
        this.refreshControls();
    }

    private void refreshControls() {
        boolean hasTeam = this.selectedTeam != null;
        this.createButton.active = this.loaded && this.teams.size() < 16;
        this.renameButton.active = this.loaded && hasTeam && !this.selectedTeam.isDefault();
        this.deleteButton.active = this.loaded && hasTeam && !this.selectedTeam.isDefault();
        this.assignButton.active = this.loaded && hasTeam && !this.selectedSoldiers.isEmpty();
        this.assignButton.setMessage(this.assignLabel());
        this.orderButtons.forEach(button -> button.active = this.loaded && hasTeam);
    }

    private Component assignLabel() {
        return Component.translatable(
                "gui.armybattles.teams.assign_selected", this.selectedSoldiers.size());
    }

    private void renameSelectedTeam() {
        if (this.selectedTeam != null && !this.selectedTeam.isDefault()) {
            this.send(ArmyTeamPayload.RENAME, this.selectedTeam.id(), this.teamNameField.getValue(), 0);
        }
    }

    private void confirmDeleteSelectedTeam() {
        if (this.selectedTeam == null || this.selectedTeam.isDefault()) {
            return;
        }
        ArmyTeamSyncPayload.TeamSummary team = this.selectedTeam;
        Minecraft.getInstance().gui.setScreen(new ConfirmScreen(
                accepted -> {
                    if (accepted) {
                        this.send(ArmyTeamPayload.DELETE, team.id(), "", 0);
                    }
                    Minecraft.getInstance().gui.setScreen(this);
                },
                Component.translatable("gui.armybattles.teams.delete_title"),
                Component.translatable("gui.armybattles.teams.delete_message", team.name())
        ));
    }

    private void assignSelectedSoldiers() {
        if (this.selectedTeam != null && !this.selectedSoldiers.isEmpty()) {
            this.send(ArmyTeamPayload.ASSIGN, this.selectedTeam.id(), "", 0);
        }
    }

    private void send(int action, UUID teamId, String name, int order) {
        if (action == ArmyTeamPayload.CREATE) {
            this.pendingCreateName = this.teamNameField.getValue().strip();
        }
        ClientPacketDistributor.sendToServer(new ArmyTeamPayload(
                action,
                teamId == null ? new UUID(0L, 0L) : teamId,
                name,
                order,
                action == ArmyTeamPayload.ASSIGN ? this.selectedSoldiers : List.of()
        ));
    }

    private Component orderName(int ordinal) {
        Swordsman.Order[] orders = Swordsman.Order.values();
        if (ordinal < 0 || ordinal >= orders.length) {
            return Component.translatable("gui.armybattles.status.hold");
        }
        return Component.translatable("gui.armybattles.status."
                + orders[ordinal].name().toLowerCase(java.util.Locale.ROOT));
    }

    private final class TeamList extends ObjectSelectionList<TeamEntry> {
        private TeamList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, 24);
        }

        private void replaceEntries(List<TeamEntry> entries) {
            this.clearEntries();
            entries.forEach(this::addEntry);
        }

        @Override
        public int getRowWidth() {
            return Math.max(120, this.width - 4);
        }

        @Override
        public void setSelected(TeamEntry entry) {
            super.setSelected(entry);
            ArmyTeamScreen.this.setSelectedTeam(entry == null ? null : entry.team);
        }
    }

    private final class TeamEntry extends ObjectSelectionList.Entry<TeamEntry> {
        private final ArmyTeamSyncPayload.TeamSummary team;

        private TeamEntry(ArmyTeamSyncPayload.TeamSummary team) {
            this.team = team;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            graphics.text(ArmyTeamScreen.this.font,
                    Component.translatable(
                            "gui.armybattles.teams.row", this.team.name(), this.team.loadedSoldiers()),
                    this.getContentX(), this.getContentY(), 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(
                net.minecraft.client.input.MouseButtonEvent event,
                boolean doubleClick
        ) {
            if (event.isLeftMouse()) {
                ArmyTeamScreen.this.teamList.setSelected(this);
                return true;
            }
            return false;
        }

        @Override
        public Component getNarration() {
            return Component.translatable(
                    "gui.armybattles.teams.row", this.team.name(), this.team.loadedSoldiers());
        }
    }
}
