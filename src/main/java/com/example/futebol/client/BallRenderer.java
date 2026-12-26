package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Desenha a bola usando o modelo 3D do item (Bola.json). */
public class BallRenderer extends EntityRenderer<BallEntity> {
    private final ItemRenderer itemRenderer;
    private final ItemStack stack = new ItemStack(ModItems.BALL.get());

    public BallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.25F;
    }

    @Override
    public void render(BallEntity ball, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        if (ball.isDead()) {
            return;
        }
        pose.pushPose();
        // o modelo vai de y=0 a 10/16 e já está centrado em x/z; o item é desenhado deslocado -0.5
        pose.translate(0.0D, 0.5D, 0.0D);
        itemRenderer.renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                pose, buffer, ball.level(), ball.getId());
        pose.popPose();
        super.render(ball, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BallEntity ball) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
