package com.minecraftwars.armybattles.entity;

import com.minecraftwars.armybattles.ArmyBattles;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final DeferredRegister.Entities ENTITY_TYPES =
            DeferredRegister.createEntities(ArmyBattles.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Swordsman>> SWORDSMAN =
            ENTITY_TYPES.registerEntityType(
                    "swordsman",
                    Swordsman::new,
                    MobCategory.CREATURE,
                    builder -> builder.sized(0.6F, 1.8F).clientTrackingRange(8)
            );

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SWORDSMAN.get(), Swordsman.createAttributes().build());
    }
}
