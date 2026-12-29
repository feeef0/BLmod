package com.example.futebol;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Time = camisa do time ou cor do colete. Sem nenhum = sem time. */
public final class Teams {
    public static int teamOf(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof VestItem vest) {
            return vest.getColor(chest) & 0xFFFFFF;
        }
        if (chest.getItem() instanceof JerseyItem jersey) {
            return jersey.team();
        }
        return -1;
    }

    /** Vermelho ou azul, pela cor do colete. Null = sem colete ou de outra cor. */
    @Nullable
    static DyeColor redOrBlue(LivingEntity entity) {
        if (!(entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof VestItem)) {
            return null;
        }
        int rgb = teamOf(entity);
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        if (r > b * 1.4D && g < r * 0.45D) {
            return DyeColor.RED;
        }
        return b > r * 1.4D && g < b * 0.7D ? DyeColor.BLUE : null;
    }

    public static boolean sameTeam(LivingEntity a, LivingEntity b) {
        if (a instanceof KeeperNpc npc) {
            return npc.isMate(b);
        }
        if (b instanceof KeeperNpc npc) {
            return npc.isMate(a);
        }
        int team = teamOf(a);
        return team >= 0 && team == teamOf(b);
    }

    private Teams() {}
}
