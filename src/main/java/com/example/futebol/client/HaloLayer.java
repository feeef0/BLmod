package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Auréola do General Divino: roda amarela de 8 raios deitada em cima da cabeça. Gira quando ele usa a ULT. */
public class HaloLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = new ResourceLocation(FutebolMod.MOD_ID, "textures/models/branco.png");
    private static final int RIM_PARTS = 16;
    private static final float RIM = 6.0F; // raio do aro, em pixels do modelo (a cabeça tem 8 de largura)

    private final ModelPart wheel = build();

    public HaloLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static ModelPart build() {
        MeshDefinition mesh = new MeshDefinition();
        float side = 2.0F * RIM * (float) Math.tan(Math.PI / RIM_PARTS) + 0.1F; // pedaços do aro se encostando
        for (int i = 0; i < RIM_PARTS; i++) {
            mesh.getRoot().addOrReplaceChild("aro" + i,
                    CubeListBuilder.create().addBox(-side / 2.0F, -0.4F, RIM - 0.4F, side, 0.8F, 0.8F),
                    PartPose.rotation(0.0F, (float) (i * 2.0D * Math.PI / RIM_PARTS), 0.0F));
        }
        for (int i = 0; i < 8; i++) { // raios que passam do aro, com uma bolinha na ponta
            mesh.getRoot().addOrReplaceChild("raio" + i,
                    CubeListBuilder.create().addBox(-0.35F, -0.35F, 0.0F, 0.7F, 0.7F, 7.6F)
                            .texOffs(0, 0).addBox(-0.9F, -0.9F, 7.4F, 1.8F, 1.8F, 1.8F),
                    PartPose.rotation(0.0F, (float) (i * Math.PI / 4.0D), 0.0F));
        }
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        int flags = ClientPlayerFx.get(player.getId());
        if ((flags & 4) == 0 || player.isInvisible()) {
            return;
        }
        draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE)), wheel, getParentModel().getHead(), (flags & 8) != 0 ? age : 0.0F);
    }

    static void draw(PoseStack pose, VertexConsumer consumer, ModelPart wheel, ModelPart head, float spin) {
        pose.pushPose();
        head.translateAndRotate(pose);
        pose.translate(0.0F, -11.0F / 16.0F, 0.0F); // um pouco acima do topo da cabeça
        pose.mulPose(Axis.YP.rotationDegrees(spin * 22.5F % 360.0F));
        // sempre acesa, mesmo de noite
        wheel.render(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 0.95F, 0.0F, 1.0F);
        pose.popPose();
    }
}
