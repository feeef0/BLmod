package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.example.futebol.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Pinta o Camaleão de azul e coloca os Óculos de Jogo no rosto, sem mexer no inventário. */
public class SkillLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = new ResourceLocation(FutebolMod.MOD_ID, "textures/models/branco.png");

    public SkillLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        int flags = ClientPlayerFx.get(player.getId());
        if (flags == 0 || player.isInvisible()) {
            return;
        }
        if ((flags & 1) != 0) {
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            pose.pushPose();
            pose.scale(1.03F, 1.03F, 1.03F); // um pouco maior que a pele, para cobrir
            getParentModel().renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY, 0.1F, 0.35F, 1.0F, 1.0F);
            pose.popPose();
        }
        if ((flags & 2) != 0) {
            pose.pushPose();
            getParentModel().getHead().translateAndRotate(pose);
            CustomHeadLayer.translateToHead(pose, false);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(ModItems.GLASSES.get()),
                    ItemDisplayContext.HEAD, light, OverlayTexture.NO_OVERLAY, pose, buffer, player.level(), player.getId());
            pose.popPose();
        }
    }
}
