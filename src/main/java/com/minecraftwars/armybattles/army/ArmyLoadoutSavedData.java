package com.minecraftwars.armybattles.army;

import com.minecraftwars.armybattles.ArmyBattles;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ArmyLoadoutSavedData extends SavedData {
    public static final int UNCHANGED = 0;
    public static final int CLEAR = 1;
    public static final int REPLACE = 2;
    public static final int DEFAULT = 3;
    private static final int EQUIPMENT_SLOT_COUNT = 6;

    private static final Codec<SlotLoadout> SLOT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("mode").forGetter(SlotLoadout::mode),
            ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(SlotLoadout::item)
    ).apply(instance, SlotLoadout::new));
    private static final Codec<Map<String, List<SlotLoadout>>> TYPES_CODEC =
            Codec.unboundedMap(Codec.STRING, SLOT_CODEC.listOf());
    private static final Codec<Map<UUID, Map<String, List<SlotLoadout>>>> LOADOUTS_CODEC =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, TYPES_CODEC);

    public static final Codec<ArmyLoadoutSavedData> CODEC = LOADOUTS_CODEC
            .xmap(ArmyLoadoutSavedData::new, ArmyLoadoutSavedData::toCodecMap);
    public static final SavedDataType<ArmyLoadoutSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArmyBattles.MOD_ID, "army_loadouts"),
            ArmyLoadoutSavedData::new,
            CODEC
    );

    private final Map<UUID, Map<String, List<SlotLoadout>>> loadouts = new HashMap<>();

    public ArmyLoadoutSavedData() {
    }

    private ArmyLoadoutSavedData(Map<UUID, Map<String, List<SlotLoadout>>> savedLoadouts) {
        savedLoadouts.forEach((ownerId, typeLoadouts) -> {
            Map<String, List<SlotLoadout>> copied = new HashMap<>();
            typeLoadouts.forEach((type, slots) -> copied.put(type, normalized(slots)));
            this.loadouts.put(ownerId, copied);
        });
    }

    public List<SlotLoadout> getLoadout(UUID ownerId, String soldierType) {
        List<SlotLoadout> slots = this.loadouts.getOrDefault(ownerId, Map.of()).get(soldierType);
        return slots == null ? defaults() : normalized(slots);
    }

    public void setSlot(UUID ownerId, String soldierType, int slot, SlotLoadout loadout) {
        if (slot < 0 || slot >= EQUIPMENT_SLOT_COUNT) {
            throw new IllegalArgumentException("Invalid equipment slot: " + slot);
        }
        Map<String, List<SlotLoadout>> typeLoadouts =
                this.loadouts.computeIfAbsent(ownerId, ignored -> new HashMap<>());
        List<SlotLoadout> slots = normalized(typeLoadouts.getOrDefault(soldierType, defaults()));
        slots.set(slot, loadout.copy());
        typeLoadouts.put(soldierType, slots);
        this.setDirty();
    }

    private Map<UUID, Map<String, List<SlotLoadout>>> toCodecMap() {
        Map<UUID, Map<String, List<SlotLoadout>>> result = new HashMap<>();
        this.loadouts.forEach((ownerId, typeLoadouts) -> {
            Map<String, List<SlotLoadout>> copied = new HashMap<>();
            typeLoadouts.forEach((type, slots) -> copied.put(type, normalized(slots)));
            result.put(ownerId, copied);
        });
        return result;
    }

    private static List<SlotLoadout> normalized(List<SlotLoadout> input) {
        List<SlotLoadout> result = defaults();
        for (int slot = 0; slot < Math.min(EQUIPMENT_SLOT_COUNT, input.size()); slot++) {
            result.set(slot, input.get(slot).copy());
        }
        return result;
    }

    private static List<SlotLoadout> defaults() {
        List<SlotLoadout> result = new ArrayList<>(EQUIPMENT_SLOT_COUNT);
        for (int slot = 0; slot < EQUIPMENT_SLOT_COUNT; slot++) {
            result.add(SlotLoadout.unchanged());
        }
        return result;
    }

    public record SlotLoadout(int mode, ItemStack item) {
        public SlotLoadout {
            item = item.copy();
        }

        public static SlotLoadout unchanged() {
            return new SlotLoadout(UNCHANGED, ItemStack.EMPTY);
        }

        public static SlotLoadout cleared() {
            return new SlotLoadout(CLEAR, ItemStack.EMPTY);
        }

        public static SlotLoadout standard() {
            return new SlotLoadout(DEFAULT, ItemStack.EMPTY);
        }

        public static SlotLoadout replace(ItemStack item) {
            return new SlotLoadout(REPLACE, item.copyWithCount(1));
        }

        public SlotLoadout copy() {
            return new SlotLoadout(this.mode, this.item);
        }
    }
}
