package com.example.futebol;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** Chuteiras: ativam todas as mecânicas de futebol. */
public class FootballBootsItem extends ArmorItem {
    public FootballBootsItem(Properties properties) {
        super(FootballArmorMaterial.FOOTBALL, ArmorItem.Type.BOOTS, properties);
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "futebol:textures/models/armor/chuteira_layer_1.png";
    }
}
