package com.example.futebol;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;

/** Fora (lateral): a bola que cai em cima vai para a mão do goleiro da mesma cor. Quem confere é a bola (BallEntity). */
public class OutBlock extends Block {
    private final DyeColor color;

    public OutBlock(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
    }

    public DyeColor color() {
        return color;
    }
}
