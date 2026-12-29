package com.example.futebol;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, FutebolMod.MOD_ID);

    public static final RegistryObject<Block> GOAL = BLOCKS.register("gol", () -> new GoalBlock(
            BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0.4F).sound(SoundType.WOOL)));

    public static final RegistryObject<Block> GOAL_RED = net("gol_vermelho", DyeColor.RED);
    public static final RegistryObject<Block> GOAL_BLUE = net("gol_azul", DyeColor.BLUE);

    public static final RegistryObject<Block> MIDFIELD = BLOCKS.register("meio_campo", () -> new MidfieldBlock(
            BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.GRASS)));

    public static final RegistryObject<Block> OUT_BLUE = out("fora_azul", DyeColor.BLUE);
    public static final RegistryObject<Block> OUT_RED = out("fora_vermelho", DyeColor.RED);

    /** "Gol Azul" e "Gol Vermelho": o lugar que o goleiro NPC guarda (gol_azul e gol_vermelho já eram as redes). */
    public static final RegistryObject<Block> AREA_BLUE = area("area_azul", DyeColor.BLUE);
    public static final RegistryObject<Block> AREA_RED = area("area_vermelha", DyeColor.RED);

    public static final RegistryObject<Block> TEAM = BLOCKS.register("bloco_time", () -> new TeamBlock(
            BlockBehaviour.Properties.of().mapColor(DyeColor.GREEN).strength(1.0F).sound(SoundType.GRASS)));
    public static final RegistryObject<Block> MATCH = BLOCKS.register("bloco_partida", () -> new MatchBlock(
            BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.WOOD)));

    private static RegistryObject<Block> out(String id, DyeColor color) {
        return BLOCKS.register(id, () -> new OutBlock(color,
                BlockBehaviour.Properties.of().mapColor(color).strength(1.0F).sound(SoundType.GRASS)));
    }

    private static RegistryObject<Block> area(String id, DyeColor color) {
        return BLOCKS.register(id, () -> new AreaBlock(color,
                BlockBehaviour.Properties.of().mapColor(DyeColor.LIME).strength(1.0F).sound(SoundType.GRASS)));
    }

    private static RegistryObject<Block> net(String id, DyeColor color) {
        return BLOCKS.register(id, () -> new GoalBlock(color,
                BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0.4F).sound(SoundType.WOOL)));
    }

    private ModBlocks() {}
}
