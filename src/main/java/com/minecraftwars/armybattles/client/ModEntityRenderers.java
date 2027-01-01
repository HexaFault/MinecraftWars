package com.minecraftwars.armybattles.client;

import com.minecraftwars.armybattles.ArmyBattles;
import com.minecraftwars.armybattles.client.renderer.SwordsmanRenderer;
import com.minecraftwars.armybattles.entity.ModEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

public final class ModEntityRenderers {
    private static final DependentDeferredRegister.EntityRenderers ENTITY_RENDERERS =
            DependentDeferredRegister.createEntityRenderers(ArmyBattles.MOD_ID);

    private ModEntityRenderers() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_RENDERERS.registerRenderer(ModEntities.SWORDSMAN, SwordsmanRenderer::new);
        ENTITY_RENDERERS.register(modEventBus);
    }
}
