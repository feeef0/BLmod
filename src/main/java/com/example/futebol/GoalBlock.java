package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Gol: sem colisão (a bola atravessa) e, ao atravessar, a bola fica "morta". Visual de rede. */
public class GoalBlock extends Block {
    @Nullable private final DyeColor color; // time dono da rede (null = rede normal, que não conta no placar)

    public GoalBlock(Properties properties) {
        this(null, properties);
    }

    public GoalBlock(@Nullable DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
    }

    @Nullable
    public DyeColor color() {
        return color;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        return adjacent.is(this);
    }
}
