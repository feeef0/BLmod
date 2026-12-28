package com.example.futebol;

import com.example.futebol.client.GlovesClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** Luva de goleiro. Com uma em cada mão, o jogador vira goleiro (veja Keeper). */
public class GlovesItem extends Item {
    private final DyeColor color;

    public GlovesItem(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
    }

    /** Cor do goleiro: é nela que o bloco de Fora procura quem recebe a bola. */
    public DyeColor color() {
        return color;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        Object[] keys = {Component.keybind("key.sneak"), Component.keybind("key.futebol.lob"), Component.keybind("key.futebol.tackle"),
                Component.keybind("key.jump"), Component.keybind("key.left"), Component.keybind("key.right")};
        for (int i = 1; i <= 5; i++) {
            lines.add(Component.translatable("tooltip.futebol.luvas" + i, keys).withStyle(i == 1 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new GlovesClient());
    }
}