package com.example.futebol;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Time = cor do colete. Sem colete = sem time. */
public final class Teams {
    public static int teamOf(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof VestItem vest) {
            return vest.getColor(chest) & 0xFFFFFF;
        }
        return -1;
    }

    public static boolean sameTeam(LivingEntity a, LivingEntity b) {
        int team = teamOf(a);
        return team >= 0 && team == teamOf(b);
    }

    private Teams() {}
}
