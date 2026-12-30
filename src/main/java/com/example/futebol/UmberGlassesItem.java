package com.example.futebol;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Óculos Aurudo: item de uso único. Quem usa desbloqueia o personagem secreto Umber no menu de skills. */
public class UmberGlassesItem extends Item {

    public UmberGlassesItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            if (!FootballManager.useUmberGlasses(p)) {
                return InteractionResultHolder.fail(stack); // já desbloqueou: não gasta o item
            }
            p.awardStat(Stats.ITEM_USED.get(this));
            if (!p.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
