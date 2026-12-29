package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Gol Azul / Gol Vermelho: marca a área que o goleiro NPC daquela cor guarda (veja KeeperNpc). A rede é o GoalBlock. */
public class AreaBlock extends Block {
    private final DyeColor color;

    public AreaBlock(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
    }

    public DyeColor color() {
        return color;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            KeeperNpc.areaPlaced(server, pos);
        }
    }
}