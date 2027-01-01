package com.example.futebol;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** Camisa de time. A textura (formato de skin) é desenhada no corpo pelo SkillLayer. */
public class JerseyItem extends ArmorItem {
    private final String id;
    private final int team;
    private final ResourceLocation texture;

    public JerseyItem(String id, int number, Properties properties) {
        super(FootballArmorMaterial.FOOTBALL, ArmorItem.Type.CHESTPLATE, properties);
        this.id = id;
        this.team = 0x1000000 + number; // acima das cores de colete, para não misturar os times
        this.texture = new ResourceLocation(FutebolMod.MOD_ID, "textures/models/camisa_" + id + ".png");
    }

    public int team() {
        return team;
    }

    /** Só o nome do time, para as falas (é igual em todos os idiomas). */
    public String teamName() {
        return switch (id) {
            case "bastard" -> "Bastard München";
            case "manshine" -> "Manshine City";
            case "barcha" -> "FC Barcha";
            case "pxg" -> "PXG";
            default -> Character.toUpperCase(id.charAt(0)) + id.substring(1);
        };
    }

    public ResourceLocation texture() {
        return texture;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "futebol:textures/models/armor/camisa_vazia.png"; // sem o formato de armadura por cima
    }
}
