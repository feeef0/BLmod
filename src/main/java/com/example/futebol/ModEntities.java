package com.example.futebol;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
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

    public static final RegistryObject<EntityType<KeeperNpc>> KEEPER_BLUE = keeper("goleiro_azul", DyeColor.BLUE);
    public static final RegistryObject<EntityType<KeeperNpc>> KEEPER_RED = keeper("goleiro_vermelho", DyeColor.RED);

    /** NPC de treino, parado, que conta como jogador do time da camisa dele. */
    public static final RegistryObject<EntityType<PlayerNpc>> PLAYER_NPC = ENTITIES.register("jogador",
            () -> EntityType.Builder.<PlayerNpc>of(PlayerNpc::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(new ResourceLocation(FutebolMod.MOD_ID, "jogador").toString()));

    private static RegistryObject<EntityType<KeeperNpc>> keeper(String id, DyeColor color) {
        return ENTITIES.register(id, () -> EntityType.Builder.<KeeperNpc>of((type, level) -> new KeeperNpc(type, level, color), MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .clientTrackingRange(10)
                .updateInterval(2)
                .build(new ResourceLocation(FutebolMod.MOD_ID, id).toString()));
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(KEEPER_BLUE.get(), KeeperNpc.attributes().build());
        event.put(KEEPER_RED.get(), KeeperNpc.attributes().build());
        event.put(PLAYER_NPC.get(), PlayerNpc.attributes().build());
    }

    private ModEntities() {}
}
