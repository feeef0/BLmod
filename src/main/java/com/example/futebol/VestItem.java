package com.example.futebol;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableArmorItem;
import net.minecraft.world.item.ItemStack;

/** Colete tingível: jogadores com a mesma cor de colete são do mesmo time. */
public class VestItem extends DyeableArmorItem {
    public VestItem(Properties properties) {
        super(FootballArmorMaterial.FOOTBALL, ArmorItem.Type.CHESTPLATE, properties);
    }

    /** Sem tinta o colete é branco (e não marrom como o couro). */
    @Override
    public int getColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", 99) ? display.getInt("color") : 0xFFFFFF;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "overlay".equals(type)
                ? "futebol:textures/models/armor/colete_layer_1_overlay.png"
                : "futebol:textures/models/armor/colete_layer_1.png";
    }
}
