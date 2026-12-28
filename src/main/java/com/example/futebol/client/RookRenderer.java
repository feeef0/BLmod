package com.example.futebol.client;

import com.example.futebol.FutebolMod;
import com.example.futebol.RookEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;

/** Desenha a torre com o modelo theROOOOK, ajustado para 2x2 de largura e 3 de altura. */
public class RookRenderer extends EntityRenderer<RookEntity> {
    public static final ResourceLocation MODEL = new ResourceLocation(FutebolMod.MOD_ID, "block/the_rook");
    private static final float MODEL_HEIGHT = 29.0F / 16.0F; // o modelo tem 29 pixels de altura

    private final BlockRenderDispatcher blocks;

    public RookRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 1.2F;
    }

    @Override
    public void render(RookEntity rook, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        BakedModel model = blocks.getBlockModelShaper().getModelManager().getModel(MODEL);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-rook.getFacing()));
        pose.scale(RookEntity.WIDTH, RookEntity.HEIGHT / MODEL_HEIGHT, RookEntity.WIDTH);
        pose.translate(-0.5D, 0.0D, -0.5D);
        blocks.getModelRenderer().renderModel(pose.last(), buffer.getBuffer(Sheets.solidBlockSheet()), null, model,
                1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(rook, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(RookEntity rook) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
