package com.minecraftwars.armybattles.army;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.server.level.ServerLevel;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class ArmyNames {
    private static final List<String> NAMES = loadNames();

    private ArmyNames() {
    }

    public static void assign(Swordsman soldier, ServerLevel level) {
        if (soldier.getSoldierName() != null) {
            return;
        }

        HashSet<String> usedNames = new HashSet<>();
        level.getAllEntities().forEach(entity -> {
            if (entity instanceof Swordsman existing
                    && existing.getArmyId() != null
                    && existing.getArmyId().equals(soldier.getArmyId())
                    && existing.getSoldierName() != null) {
                usedNames.add(existing.getSoldierName());
            }
        });

        for (int attempt = 0; attempt < NAMES.size(); attempt++) {
            String candidate = NAMES.get(Math.floorMod(
                    soldier.getUUID().hashCode() + attempt,
                    NAMES.size()
            ));
            if (usedNames.add(candidate)) {
                soldier.setSoldierName(candidate);
                return;
            }
        }

        soldier.setSoldierName("Swordsman-" + soldier.getUUID().toString().substring(0, 8));
    }

    private static List<String> loadNames() {
        try (InputStream input = ArmyNames.class.getResourceAsStream(
                "/data/armybattles/soldier_names.json")) {
            if (input == null) {
                return List.of();
            }
            JsonArray array = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .getAsJsonArray("names");
            List<String> names = new ArrayList<>(array.size());
            for (int index = 0; index < array.size(); index++) {
                String name = array.get(index).getAsString().strip();
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
            return List.copyOf(names);
        } catch (IOException | RuntimeException exception) {
            return List.of();
        }
    }
}
