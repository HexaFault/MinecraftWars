package com.minecraftwars.armybattles.client;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ClientDisplayPreferences {
    private static boolean showSoldierNames = true;
    private static boolean showHealthBars = true;

    private ClientDisplayPreferences() {
    }

    public static void load() {
        Path file = preferencesFile();
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
            showSoldierNames = Boolean.parseBoolean(
                    properties.getProperty("showSoldierNames", "true"));
            showHealthBars = Boolean.parseBoolean(
                    properties.getProperty("showHealthBars", "true"));
        } catch (IOException ignored) {
        }
    }

    public static boolean showSoldierNames() {
        return showSoldierNames;
    }

    public static boolean showHealthBars() {
        return showHealthBars;
    }

    public static void toggleSoldierNames() {
        showSoldierNames = !showSoldierNames;
        save();
    }

    public static void toggleHealthBars() {
        showHealthBars = !showHealthBars;
        save();
    }

    private static void save() {
        Path file = preferencesFile();
        Properties properties = new Properties();
        properties.setProperty("showSoldierNames", Boolean.toString(showSoldierNames));
        properties.setProperty("showHealthBars", Boolean.toString(showHealthBars));
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                properties.store(writer, "Minecraft Army Battles display preferences");
            }
        } catch (IOException ignored) {
        }
    }

    private static Path preferencesFile() {
        return FMLPaths.CONFIGDIR.get()
                .resolve("armybattles-client.properties");
    }
}
