package com.minecraftwars.armybattles.client.screen;

import com.minecraftwars.armybattles.network.ArmyActionPayload;
import com.minecraftwars.armybattles.network.ArmySettingsClientCache;
import com.minecraftwars.armybattles.network.ArmySettingsPayload;
import com.minecraftwars.armybattles.network.ArmySettingsRequestPayload;
import com.minecraftwars.armybattles.client.ClientDisplayPreferences;
import com.minecraftwars.armybattles.network.ArmyRosterClientCache;
import com.minecraftwars.armybattles.network.ArmyRosterRequestPayload;
import com.minecraftwars.armybattles.network.ArmyRosterSyncPayload;
import com.minecraftwars.armybattles.network.ArmySoldierManagementPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.scores.TeamColor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ArmyCommandScreen extends Screen {
    private static final int MAX_REQUEST_COUNT = 64;
    private static final int SETTINGS_SAVE_DELAY_TICKS = 20;

    private int soldierCount = 5;
    private int colorIndex = TeamColor.VALUES.indexOf(TeamColor.WHITE);
    private EditBox armyNameField;
    private Button colorButton;
    private Button soldierCountButton;
    private boolean settingsEdited;
    private boolean applyingServerSettings;
    private boolean settingsLoaded;
    private int settingsSaveCountdown = -1;
    private boolean showRoster;
    private UUID selectedSoldierId;
    private final Set<UUID> bulkSelectedSoldiers = new HashSet<>();
    private int typeFilter;
    private int equipmentFilter = -1;
    private ArmyRosterSyncPayload.SoldierSummary selectedSoldier;
    private List<ArmyRosterSyncPayload.SoldierSummary> soldiers = List.of();
    private List<ArmyRosterSyncPayload.SoldierSummary> filteredSoldiers = List.of();
    private SoldierList soldierList;
    private EditBox renameField;
    private Button renameButton;
    private Button typeFilterButton;
    private Button equipmentFilterButton;
    private Button selectAllButton;
    private Button deselectAllButton;
    private Button bulkEditButton;
    private final List<Button> equipmentButtons = new ArrayList<>();

    public ArmyCommandScreen() {
        this(false, null, Set.of());
    }

    private ArmyCommandScreen(boolean showRoster, UUID selectedSoldierId, Set<UUID> bulkSelectedSoldiers) {
        super(Component.translatable("gui.armybattles.title"));
        this.showRoster = showRoster;
        this.selectedSoldierId = selectedSoldierId;
        this.bulkSelectedSoldiers.addAll(bulkSelectedSoldiers);
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = this.height / 2 - 95;

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.commands_tab"),
                        button -> this.showPage(false))
                .bounds(centerX - 168, top - 30, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.soldiers_tab"),
                        button -> this.showPage(true))
                .bounds(centerX - 68, top - 30, 86, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.teams_tab"),
                        button -> this.openTeams())
                .bounds(centerX + 22, top - 30, 66, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.loadouts_tab"),
                        button -> this.openLoadouts())
                .bounds(centerX + 92, top - 30, 76, 20)
                .build());

        if (this.showRoster) {
            this.initRoster(centerX, top);
            this.refreshRoster();
            return;
        }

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
            this.markSettingsEdited();
        });
        this.armyNameField.active = this.settingsLoaded;

        this.colorButton = this.addRenderableWidget(Button.builder(
                        this.colorLabel(),
                        button -> {
                            this.colorIndex = (this.colorIndex + 1) % TeamColor.VALUES.size();
                            this.markSettingsEdited();
                            button.setMessage(this.colorLabel());
                        })
                .bounds(centerX - 100, top + 25, 200, 20)
                .build());
        this.colorButton.active = this.settingsLoaded;

        this.soldierCountButton = this.addRenderableWidget(Button.builder(
                        this.soldierCountLabel(),
                        button -> { })
                .bounds(centerX - 55, top + 52, 110, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("-"), button -> {
                    this.soldierCount = Math.max(1, this.soldierCount - 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX - 100, top + 52, 35, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), button -> {
                    this.soldierCount = Math.min(MAX_REQUEST_COUNT, this.soldierCount + 1);
                    this.updateSoldierCountButton();
                })
                .bounds(centerX + 65, top + 52, 35, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.spawn"),
                        button -> this.send(ArmyActionPayload.SPAWN))
                .bounds(centerX - 100, top + 78, 200, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.follow"),
                        button -> this.send(ArmyActionPayload.FOLLOW))
                .bounds(centerX - 100, top + 106, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.hold"),
                        button -> this.send(ArmyActionPayload.HOLD))
                .bounds(centerX + 4, top + 106, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.attack"),
                        button -> this.send(ArmyActionPayload.ATTACK))
                .bounds(centerX - 100, top + 133, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.stop_attack"),
                        button -> this.send(ArmyActionPayload.STOP_ATTACK))
                .bounds(centerX + 4, top + 133, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.retreat"),
                        button -> this.send(ArmyActionPayload.RETREAT))
                .bounds(centerX - 100, top + 160, 96, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.close"),
                        button -> this.onClose())
                .bounds(centerX + 4, top + 160, 96, 20)
                .build());

        this.addRenderableWidget(Button.builder(
                        this.soldierNamesLabel(),
                        button -> {
                            ClientDisplayPreferences.toggleSoldierNames();
                            button.setMessage(this.soldierNamesLabel());
                        })
                .bounds(centerX - 100, top + 189, 200, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        this.healthBarsLabel(),
                        button -> {
                            ClientDisplayPreferences.toggleHealthBars();
                            button.setMessage(this.healthBarsLabel());
                        })
                .bounds(centerX - 100, top + 214, 200, 20)
                .build());

        ArmySettingsClientCache.clear();
        ClientPacketDistributor.sendToServer(new ArmySettingsRequestPayload());
    }

    @Override
    public void tick() {
        super.tick();
        ArmySettingsClientCache.Snapshot settings = ArmySettingsClientCache.consume();
        if (settings != null) {
            if (!this.settingsEdited
                    && settings.colorIndex() >= 0
                    && settings.colorIndex() < TeamColor.VALUES.size()) {
                this.applyingServerSettings = true;
                this.armyNameField.setValue(settings.name());
                this.colorIndex = settings.colorIndex();
                this.colorButton.setMessage(this.colorLabel());
                this.applyingServerSettings = false;
            }
            this.settingsLoaded = true;
            this.armyNameField.active = true;
            this.colorButton.active = true;
        }

        List<ArmyRosterSyncPayload.SoldierSummary> roster = ArmyRosterClientCache.consume();
        if (roster != null && this.showRoster) {
            this.updateRoster(roster);
        }

        if (this.settingsEdited && this.settingsSaveCountdown > 0
                && --this.settingsSaveCountdown == 0) {
            this.saveArmySettings();
        }
    }

    @Override
    public void removed() {
        this.saveArmySettings();
        super.removed();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int centerX = this.width / 2;
        int top = this.height / 2 - 95;
        graphics.centeredText(this.font, this.title, centerX, top - 48, 0xFFFFFFFF);
        if (this.showRoster) {
            this.extractSelectedSoldier(graphics, top);
            graphics.text(this.font,
                    Component.translatable("gui.armybattles.roster_loaded_count", this.soldiers.size()),
                    this.soldierList == null ? 10 : this.soldierList.getX(),
                    top + 5,
                    0xFFFFFFFF);
        } else {
            graphics.centeredText(this.font,
                    Component.translatable("gui.armybattles.target_armies"),
                    centerX, top + 239, 0xFFFFFFFF);
        }
    }

    private void initRoster(int centerX, int top) {
        int panelWidth = Math.max(220, Math.min(480, this.width - 24));
        int left = centerX - panelWidth / 2;
        int listWidth = panelWidth * 42 / 100;
        int detailX = left + listWidth + 12;
        int detailWidth = panelWidth - listWidth - 12;
        int listTop = top + 125;
        int listHeight = Math.max(80, this.height - listTop - 45);

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.refresh"),
                        button -> this.refreshRoster())
                .bounds(left, top + 27, 72, 20)
                .build());
        this.typeFilterButton = this.addRenderableWidget(Button.builder(
                        this.typeFilterLabel(),
                        button -> {
                            this.typeFilter = (this.typeFilter + 1) % 2;
                            button.setMessage(this.typeFilterLabel());
                            this.applyRosterFilters();
                        })
                .bounds(left + 78, top + 27, listWidth - 78, 20)
                .build());
        this.equipmentFilterButton = this.addRenderableWidget(Button.builder(
                        this.equipmentFilterLabel(),
                        button -> {
                            this.equipmentFilter++;
                            if (this.equipmentFilter >= ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size()) {
                                this.equipmentFilter = -1;
                            }
                            button.setMessage(this.equipmentFilterLabel());
                            this.applyRosterFilters();
                        })
                .bounds(left, top + 51, listWidth, 20)
                .build());
        this.selectAllButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.select_all"),
                        button -> this.selectAllFiltered())
                .bounds(left, top + 75, listWidth / 2 - 2, 20)
                .build());
        this.deselectAllButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.deselect_all"),
                        button -> {
                            this.bulkSelectedSoldiers.clear();
                            this.refreshBulkControls();
                        })
                .bounds(left + listWidth / 2 + 2, top + 75, listWidth / 2 - 2, 20)
                .build());
        this.bulkEditButton = this.addRenderableWidget(Button.builder(
                        this.bulkEditLabel(),
                        button -> this.openBulkEditor())
                .bounds(left, top + 99, listWidth, 20)
                .build());
        this.soldierList = this.addRenderableWidget(
                new SoldierList(Minecraft.getInstance(), listWidth, listHeight, listTop));
        this.soldierList.setPosition(left, listTop);

        this.renameField = this.addRenderableWidget(new EditBox(
                this.font, detailX, top + 108, Math.max(80, detailWidth - 60), 20,
                Component.translatable("gui.armybattles.rename_soldier")));
        this.renameField.setMaxLength(32);
        this.renameButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.rename"),
                        button -> this.renameSelectedSoldier())
                .bounds(detailX + detailWidth - 56, top + 108, 56, 20)
                .build());

        this.equipmentButtons.clear();
        for (int index = 0; index < ArmySoldierManagementPayload.EQUIPMENT_SLOTS.size(); index++) {
            final int slotIndex = index;
            Button equipmentButton = this.addRenderableWidget(Button.builder(
                            this.equipmentLabel(index),
                            button -> this.openEquipmentPicker(slotIndex))
                    .bounds(detailX, top + 134 + index * 22, detailWidth, 20)
                    .build());
            this.equipmentButtons.add(equipmentButton);
        }

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.dismiss_soldier"),
                        button -> this.confirmDismissSelectedSoldier())
                .bounds(detailX, top + 284, detailWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.armybattles.close"),
                        button -> this.onClose())
                .bounds(detailX, top + 310, detailWidth, 20)
                .build());

        this.renameField.active = false;
        this.renameButton.active = false;
        this.equipmentButtons.forEach(button -> button.active = false);
        this.bulkEditButton.active = false;
    }

    private void updateRoster(List<ArmyRosterSyncPayload.SoldierSummary> roster) {
        this.soldiers = List.copyOf(roster);
        Set<UUID> loadedSoldiers = this.soldiers.stream()
                .map(ArmyRosterSyncPayload.SoldierSummary::id)
                .collect(java.util.stream.Collectors.toSet());
        this.bulkSelectedSoldiers.retainAll(loadedSoldiers);
        this.applyRosterFilters();
    }

    private void applyRosterFilters() {
        this.filteredSoldiers = this.soldiers.stream()
                .filter(soldier -> this.typeFilter == 0 || soldier.type().equals("swordsman"))
                .filter(soldier -> this.equipmentFilter < 0
                        || !soldier.equipment().get(this.equipmentFilter).equals("minecraft:air"))
                .toList();
        this.soldierList.replaceEntries(this.filteredSoldiers.stream()
                .map(SoldierEntry::new)
                .toList());

        SoldierEntry selectedEntry = this.soldierList.children().stream()
                .filter(entry -> entry.soldier.id().equals(this.selectedSoldierId))
                .findFirst()
                .orElse(this.soldierList.children().isEmpty()
                        ? null
                        : this.soldierList.children().getFirst());
        this.soldierList.setSelected(selectedEntry);
        this.refreshBulkControls();
    }

    private void setSelectedSoldier(ArmyRosterSyncPayload.SoldierSummary soldier) {
        this.selectedSoldier = soldier;
        this.selectedSoldierId = soldier == null ? null : soldier.id();
        boolean hasSelection = soldier != null;
        this.renameField.active = hasSelection;
        this.renameButton.active = hasSelection;
        this.equipmentButtons.forEach(button -> button.active = hasSelection);
        if (hasSelection) {
            this.renameField.setValue(soldier.name());
            for (int index = 0; index < this.equipmentButtons.size(); index++) {
                this.equipmentButtons.get(index).setMessage(this.equipmentLabel(index));
            }
        } else {
            this.renameField.setValue("");
        }
    }

    private void extractSelectedSoldier(GuiGraphicsExtractor graphics, int top) {
        int panelWidth = Math.max(220, Math.min(480, this.width - 24));
        int left = this.width / 2 - panelWidth / 2;
        int listWidth = panelWidth * 42 / 100;
        int detailX = left + listWidth + 12;
        if (this.selectedSoldier == null) {
            graphics.text(this.font, Component.translatable(
                            this.soldiers.isEmpty()
                                    ? "gui.armybattles.roster_empty"
                                    : "gui.armybattles.select_soldier"),
                    detailX, top + 34, 0xFFFFFFFF);
            return;
        }

        ArmyRosterSyncPayload.SoldierSummary soldier = this.selectedSoldier;
        graphics.text(this.font, Component.translatable(
                        "gui.armybattles.soldier_type",
                        Component.translatable("entity.armybattles.swordsman")),
                detailX, top + 30, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable(
                        "gui.armybattles.health_value",
                        String.format(java.util.Locale.ROOT, "%.1f", soldier.health()),
                        String.format(java.util.Locale.ROOT, "%.1f", soldier.maxHealth())),
                detailX, top + 42, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable(
                        "gui.armybattles.soldier_status",
                        statusName(soldier.status())),
                detailX, top + 54, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable(
                        "gui.armybattles.soldier_location",
                        soldier.dimension(), soldier.x(), soldier.y(), soldier.z()),
                detailX, top + 66, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable("gui.armybattles.soldier_uuid", soldier.id()),
                detailX, top + 78, 0xFFFFFFFF);
        graphics.text(this.font,
                Component.translatable("gui.armybattles.soldier_team", soldier.teamName()),
                detailX, top + 90, 0xFFFFFFFF);
    }

    private Component equipmentLabel(int index) {
        if (this.selectedSoldier == null || index >= this.selectedSoldier.equipment().size()) {
            return Component.translatable("gui.armybattles.equipment_empty");
        }
        String itemId = this.selectedSoldier.equipment().get(index);
        Identifier identifier = Identifier.tryParse(itemId);
        var item = identifier == null ? null : BuiltInRegistries.ITEM.getOptional(identifier).orElse(null);
        Component itemName = item == null
                ? Component.literal(itemId)
                : item.getDefaultInstance().getHoverName();
        return Component.translatable(
                "gui.armybattles.equipment_line",
                slotName(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(index)),
                itemName
        );
    }

    private void renameSelectedSoldier() {
        if (this.selectedSoldierId != null) {
            ClientPacketDistributor.sendToServer(new ArmySoldierManagementPayload(
                    ArmySoldierManagementPayload.RENAME,
                    this.selectedSoldierId,
                    -1,
                    this.renameField.getValue()
            ));
        }
    }

    private void openEquipmentPicker(int slotIndex) {
        if (this.selectedSoldierId != null) {
            EquipmentSlot slot = ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(slotIndex);
            Minecraft.getInstance().gui.setScreen(new ArmyChestScreen(
                    this, this.selectedSoldierId, slot));
        }
    }

    private void confirmDismissSelectedSoldier() {
        if (this.selectedSoldierId == null) {
            return;
        }
        UUID soldierId = this.selectedSoldierId;
        Component soldierName = Component.literal(this.selectedSoldier == null
                ? "Swordsman"
                : this.selectedSoldier.name());
        Minecraft.getInstance().gui.setScreen(new ConfirmScreen(
                accepted -> {
                    if (accepted) {
                        ClientPacketDistributor.sendToServer(new ArmySoldierManagementPayload(
                                ArmySoldierManagementPayload.DISMISS, soldierId, -1, ""));
                    }
                    Minecraft.getInstance().gui.setScreen(this);
                },
                Component.translatable("gui.armybattles.confirm_dismiss_title"),
                Component.translatable("gui.armybattles.confirm_dismiss_message", soldierName)
        ));
    }

    private void refreshRoster() {
        ArmyRosterClientCache.clear();
        ClientPacketDistributor.sendToServer(new ArmyRosterRequestPayload());
    }

    private void showPage(boolean roster) {
        if (this.showRoster != roster) {
            this.saveArmySettings();
            Minecraft.getInstance().gui.setScreen(new ArmyCommandScreen(
                    roster, this.selectedSoldierId, this.bulkSelectedSoldiers));
        }
    }

    private void openLoadouts() {
        this.saveArmySettings();
        Minecraft.getInstance().gui.setScreen(new ArmyLoadoutScreen(this));
    }

    private void openTeams() {
        this.saveArmySettings();
        Minecraft.getInstance().gui.setScreen(new ArmyTeamScreen(this, this.bulkSelectedSoldiers));
    }

    private void selectAllFiltered() {
        this.filteredSoldiers.stream()
                .map(ArmyRosterSyncPayload.SoldierSummary::id)
                .forEach(this.bulkSelectedSoldiers::add);
        this.refreshBulkControls();
    }

    private void refreshBulkControls() {
        if (this.bulkEditButton != null) {
            this.bulkEditButton.active = !this.bulkSelectedSoldiers.isEmpty();
            this.bulkEditButton.setMessage(this.bulkEditLabel());
        }
    }

    private Component bulkEditLabel() {
        return Component.translatable("gui.armybattles.bulk_edit", this.bulkSelectedSoldiers.size());
    }

    private void openBulkEditor() {
        if (!this.bulkSelectedSoldiers.isEmpty()) {
            Minecraft.getInstance().gui.setScreen(new BulkEquipmentScreen(
                    this,
                    List.copyOf(this.bulkSelectedSoldiers)
            ));
        }
    }

    private Component typeFilterLabel() {
        return Component.translatable(this.typeFilter == 0
                ? "gui.armybattles.filter_type_all"
                : "gui.armybattles.filter_type_swordsman");
    }

    private Component equipmentFilterLabel() {
        return Component.translatable(this.equipmentFilter < 0
                        ? "gui.armybattles.filter_equipment_all"
                        : "gui.armybattles.filter_equipment_slot",
                this.equipmentFilter < 0
                        ? Component.empty()
                        : slotName(ArmySoldierManagementPayload.EQUIPMENT_SLOTS.get(this.equipmentFilter)));
    }

    private void toggleBulkSelection(UUID soldierId) {
        if (!this.bulkSelectedSoldiers.add(soldierId)) {
            this.bulkSelectedSoldiers.remove(soldierId);
        }
        this.refreshBulkControls();
    }

    private static Component statusName(String status) {
        return Component.translatable("gui.armybattles.status." + status.toLowerCase(java.util.Locale.ROOT));
    }

    private static Component slotName(EquipmentSlot slot) {
        return Component.translatable("gui.armybattles.slot." + slot.name().toLowerCase(java.util.Locale.ROOT));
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

    private Component soldierNamesLabel() {
        return Component.translatable(
                "gui.armybattles.show_soldier_names",
                ClientDisplayPreferences.showSoldierNames()
                        ? Component.translatable("gui.armybattles.on")
                        : Component.translatable("gui.armybattles.off"));
    }

    private Component healthBarsLabel() {
        return Component.translatable(
                "gui.armybattles.show_health_bars",
                ClientDisplayPreferences.showHealthBars()
                        ? Component.translatable("gui.armybattles.on")
                        : Component.translatable("gui.armybattles.off"));
    }

    private void saveArmySettings() {
        if (!this.settingsLoaded || !this.settingsEdited) {
            return;
        }
        ClientPacketDistributor.sendToServer(new ArmySettingsPayload(
                this.armyNameField.getValue(),
                this.colorIndex
        ));
        this.settingsEdited = false;
        this.settingsSaveCountdown = -1;
    }

    private void markSettingsEdited() {
        if (!this.applyingServerSettings && this.settingsLoaded) {
            this.settingsEdited = true;
            this.settingsSaveCountdown = SETTINGS_SAVE_DELAY_TICKS;
        }
    }

    private void send(int action) {
        this.saveArmySettings();
        ClientPacketDistributor.sendToServer(new ArmyActionPayload(action, this.soldierCount));
    }

    private final class SoldierList extends ObjectSelectionList<SoldierEntry> {
        private SoldierList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, 34);
        }

        @Override
        public int getRowWidth() {
            return Math.max(90, this.width - 10);
        }

        @Override
        public void setSelected(SoldierEntry entry) {
            super.setSelected(entry);
            ArmyCommandScreen.this.setSelectedSoldier(entry == null ? null : entry.soldier);
        }
    }

    private final class SoldierEntry extends ObjectSelectionList.Entry<SoldierEntry> {
        private final ArmyRosterSyncPayload.SoldierSummary soldier;

        private SoldierEntry(ArmyRosterSyncPayload.SoldierSummary soldier) {
            this.soldier = soldier;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            Component status = statusName(this.soldier.status());
            int checkboxX = this.getContentX();
            int checkboxY = this.getContentY() + 2;
            boolean checked = ArmyCommandScreen.this.bulkSelectedSoldiers.contains(this.soldier.id());
            graphics.fill(checkboxX, checkboxY, checkboxX + 9, checkboxY + 9, 0xFFFFFFFF);
            graphics.fill(checkboxX + 1, checkboxY + 1, checkboxX + 8, checkboxY + 8,
                    checked ? 0xFF55AA55 : 0xFF303030);
            graphics.text(ArmyCommandScreen.this.font,
                    Component.literal(this.soldier.name()),
                    checkboxX + 13, this.getContentY(), 0xFFFFFFFF);
            graphics.text(ArmyCommandScreen.this.font,
                    Component.translatable("gui.armybattles.roster_row",
                            String.format(java.util.Locale.ROOT, "%.0f", this.soldier.health()),
                            status),
                    checkboxX + 13, this.getContentY() + 12, 0xFFB0B0B0);
        }

        @Override
        public boolean mouseClicked(
                net.minecraft.client.input.MouseButtonEvent event,
                boolean doubleClick
        ) {
            if (event.isLeftMouse()) {
                ArmyCommandScreen.this.soldierList.setSelected(this);
                ArmyCommandScreen.this.toggleBulkSelection(this.soldier.id());
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public Component getNarration() {
            return Component.translatable(
                    "gui.armybattles.soldier_narration",
                    this.soldier.name(),
                    this.soldier.health(),
                    statusName(this.soldier.status())
            );
        }
    }
}
