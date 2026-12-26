package com.example.futebol;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FutebolMod.MOD_ID);

    public static final RegistryObject<EntityType<BallEntity>> BALL = ENTITIES.register("bola",
            () -> EntityType.Builder.<BallEntity>of(BallEntity::new, MobCategory.MISC)
                    .sized(0.625F, 0.625F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .fireImmune()
                    .build(new ResourceLocation(FutebolMod.MOD_ID, "bola").toString()));

    private ModEntities() {}
}
