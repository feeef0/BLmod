package com.example.futebol;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Chuteiras: ativam todas as mecânicas de futebol. */
public class FootballBootsItem extends ArmorItem {
    private static final UUID SPEED_ID = UUID.fromString("6f1d2b7a-9c3e-4a55-8d21-5b0f4c9e7a12");
    private static final double SPEED_BONUS = 0.2D; // 0.2 = 20% mais rápido

    public FootballBootsItem(Properties properties) {
        super(FootballArmorMaterial.FOOTBALL, ArmorItem.Type.BOOTS, properties);
    }

    /** Corrida natural: bônus de atributo (não é efeito de poção) só enquanto está calçada. */
    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> base = super.getDefaultAttributeModifiers(slot);
        if (slot != EquipmentSlot.FEET) {
            return base;
        }
        return ImmutableMultimap.<Attribute, AttributeModifier>builder()
                .putAll(base)
                .put(Attributes.MOVEMENT_SPEED, new AttributeModifier(SPEED_ID, "Velocidade da chuteira",
                        SPEED_BONUS, AttributeModifier.Operation.MULTIPLY_TOTAL))
                .build();
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "futebol:textures/models/armor/chuteira_layer_1.png";
    }
}
