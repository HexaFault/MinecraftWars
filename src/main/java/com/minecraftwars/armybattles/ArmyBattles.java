package com.minecraftwars.armybattles;

import com.mojang.logging.LogUtils;
import com.minecraftwars.armybattles.config.ArmyConfig;
import com.minecraftwars.armybattles.entity.ModEntities;
import com.minecraftwars.armybattles.network.ArmyNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

@Mod(ArmyBattles.MOD_ID)
public final class ArmyBattles {
    public static final String MOD_ID = "armybattles";

    private static final Logger LOGGER = LogUtils.getLogger();

    public ArmyBattles(IEventBus modEventBus, ModContainer modContainer) {
        ModEntities.register(modEventBus);
        modEventBus.addListener(ModEntities::registerAttributes);
        ArmyNetwork.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SYNCED, ArmyConfig.SPEC, "armybattles-server.toml");

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            com.minecraftwars.armybattles.client.ModEntityRenderers.register(modEventBus);
            com.minecraftwars.armybattles.client.ClientModEvents.register(modEventBus);
        }

        NeoForge.EVENT_BUS.register(this);
        LOGGER.info("Minecraft Army Battles {} foundation initialized",
                modContainer.getModInfo().getVersion());
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Minecraft Army Battles server initialized");
    }
}
