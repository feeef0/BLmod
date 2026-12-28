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

    /** Torre da ULT do Gotham. Não é salva no mundo nem criada por comando. */
    public static final RegistryObject<EntityType<RookEntity>> ROOK = ENTITIES.register("torre",
            () -> EntityType.Builder.<RookEntity>of(RookEntity::new, MobCategory.MISC)
                    .sized(RookEntity.WIDTH, RookEntity.HEIGHT)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .noSummon()
                    .build(new ResourceLocation(FutebolMod.MOD_ID, "torre").toString()));

    /** Animação de "O Rei" entrando no peito do jogador. */
    public static final RegistryObject<EntityType<KingSpiritEntity>> KING_SPIRIT = ENTITIES.register("o_rei",
            () -> EntityType.Builder.<KingSpiritEntity>of(KingSpiritEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.0F)
                    .clientTrackingRange(6)
                    .updateInterval(10)
                    .fireImmune()
                    .noSave()
                    .noSummon()
                    .build(new ResourceLocation(FutebolMod.MOD_ID, "o_rei").toString()));

    private ModEntities() {}
}
