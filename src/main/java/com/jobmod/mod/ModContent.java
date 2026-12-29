package com.jobmod.mod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;

public final class ModContent {
    public static final EntityType<CompanionEntity> JOB = companion("job");
    public static final EntityType<CompanionEntity> TASKA = companion("taska");
    public static final ScreenHandlerType<BackpackScreenHandler> BACKPACK =
            new ExtendedScreenHandlerType<>((syncId, inventory, buf) -> new BackpackScreenHandler(syncId, inventory));

    private ModContent() {}

    private static EntityType<CompanionEntity> companion(String name) {
        EntityType<CompanionEntity> type = FabricEntityTypeBuilder
                .<CompanionEntity>create(SpawnGroup.MISC, CompanionEntity::new)
                .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
                .trackRangeChunks(10)
                .build();
        return Registry.register(Registries.ENTITY_TYPE, JobMod.id(name), type);
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(JOB, CompanionEntity.attributes());
        FabricDefaultAttributeRegistry.register(TASKA, CompanionEntity.attributes());
        Registry.register(Registries.SCREEN_HANDLER, JobMod.id("backpack"), BACKPACK);
    }
}