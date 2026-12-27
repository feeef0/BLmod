package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.FutebolMod;
import com.example.futebol.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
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
    private static final ResourceLocation WHITE = new ResourceLocation(FutebolMod.MOD_ID, "textures/models/branco.png");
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
        float sink = ball.getSharkSink();
        if (sink >= 0.0F) {
            renderFin(ball, sink, pose, buffer);
        }
        pose.pushPose();
        if (sink > 0.0F) {
            pose.translate(0.0D, -0.3D * sink, 0.0D); // meio enterrada no passe do Tubarão
        }
        // o modelo vai de y=0 a 10/16 e já está centrado em x/z; o item é desenhado deslocado -0.5
        pose.translate(0.0D, 0.5D, 0.0D);
        itemRenderer.renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                pose, buffer, ball.level(), ball.getId());
        pose.popPose();
        super.render(ball, yaw, partialTick, pose, buffer, light);
    }

    /** Barbatana de tubarão rosa: fatias de baixo para cima, curvada para trás, com a base um pouco dentro do chão. */
    private void renderFin(BallEntity ball, float sink, PoseStack pose, MultiBufferSource buffer) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-ball.getFinYaw())); // +Z = direção do passe
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(WHITE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float base = 0.35F - 0.45F * sink; // enterrada no caminho, sai no final
        float height = 1.1F;
        int slices = 10;
        for (int i = 0; i < slices; i++) {
            float a = i / (float) slices;
            float b = (i + 1) / (float) slices;
            float y1 = base + height * a;
            float y2 = base + height * b;
            float front1 = 0.55F - 1.15F * a * a;
            float front2 = 0.55F - 1.15F * b * b;
            float rear1 = -0.5F - 0.2F * a + 0.25F * (float) Math.sin(a * Math.PI);
            float rear2 = -0.5F - 0.2F * b + 0.25F * (float) Math.sin(b * Math.PI);
            vertex(consumer, matrix, normal, rear1, y1);
            vertex(consumer, matrix, normal, front1, y1);
            vertex(consumer, matrix, normal, front2, y2);
            vertex(consumer, matrix, normal, rear2, y2);
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal, float z, float y) {
        consumer.vertex(matrix, 0.0F, y, z).color(255, 70, 160, 225).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(BallEntity ball) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
