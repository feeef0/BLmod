package com.example.futebol.client;

import com.example.futebol.FutebolMod;
import com.example.futebol.PlayerNpc;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/** Jogador NPC: o modelo de jogador do próprio jogo com a mesma skin do goleiro, as chuteiras e a camisa que derem para ele. */
public class PlayerNpcRenderer extends HumanoidMobRenderer<PlayerNpc, PlayerModel<PlayerNpc>> {
    private static final ResourceLocation SKIN = new ResourceLocation(FutebolMod.MOD_ID, "textures/entity/goleiro.png");

    public PlayerNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<PlayerNpc>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<PlayerNpc>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        addLayer(new Shirt(this));
    }

    @Override
    public ResourceLocation getTextureLocation(PlayerNpc npc) {
        return SKIN;
    }

    @Override
    protected void scale(PlayerNpc npc, PoseStack pose, float partialTick) {
        pose.scale(0.9375F, 0.9375F, 0.9375F); // como o jogador
    }

    /** A camisa de time, desenhada como nos jogadores. */
    private static final class Shirt extends RenderLayer<PlayerNpc, PlayerModel<PlayerNpc>> {
        Shirt(RenderLayerParent<PlayerNpc, PlayerModel<PlayerNpc>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, PlayerNpc npc,
                           float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!npc.isInvisible()) {
                SkillLayer.jersey(getParentModel(), npc.getItemBySlot(EquipmentSlot.CHEST), pose, buffer, light);
            }
        }
    }
}
