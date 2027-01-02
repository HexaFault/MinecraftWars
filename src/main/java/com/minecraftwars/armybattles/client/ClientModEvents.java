package com.minecraftwars.armybattles.client;

import com.minecraftwars.armybattles.client.screen.ArmyCommandScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientModEvents {
    private static final KeyMapping OPEN_ARMY_GUI = new KeyMapping(
            "key.armybattles.open_gui",
            InputConstants.KEY_G,
            KeyMapping.Category.MISC
    );

    private ClientModEvents() {
    }

    public static void register(IEventBus modEventBus) {
        ClientDisplayPreferences.load();
        modEventBus.addListener(ClientModEvents::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(ClientModEvents::onClientTick);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_ARMY_GUI);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (OPEN_ARMY_GUI.consumeClick()
                && minecraft.player != null
                && minecraft.gui.screen() == null) {
            minecraft.gui.setScreen(new ArmyCommandScreen());
        }
    }
}
