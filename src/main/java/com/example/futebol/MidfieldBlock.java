package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** Meio campo: a bola volta para cá depois de um gol. Clicar com a mão (sem chuteiras) solta uma bola. */
public class MidfieldBlock extends Block {
    public MidfieldBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            FootballSavedData.get(server).addMidfield(pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            FootballSavedData.get(server).removeMidfield(pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            boolean hasBall = !server.getEntitiesOfClass(BallEntity.class, new AABB(pos).inflate(8.0D)).isEmpty();
            if (!hasBall) {
                BallEntity.spawnAt(server, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
