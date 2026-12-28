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

    public static final RegistryObject<Block> MIDFIELD = BLOCKS.register("meio_campo", () -> new MidfieldBlock(
            BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.GRASS)));

    public static final RegistryObject<Block> OUT_BLUE = out("fora_azul", DyeColor.BLUE);
    public static final RegistryObject<Block> OUT_RED = out("fora_vermelho", DyeColor.RED);

    private static RegistryObject<Block> out(String id, DyeColor color) {
        return BLOCKS.register(id, () -> new OutBlock(color,
                BlockBehaviour.Properties.of().mapColor(color).strength(1.0F).sound(SoundType.GRASS)));
    }

    private ModBlocks() {}
}
