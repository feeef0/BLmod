package com.example.futebol.client;

import com.example.futebol.KingSpiritEntity;
import com.example.futebol.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Desenha "O Rei" girando em volta do jogador e entrando no peito dele. */
public class KingSpiritRenderer extends EntityRenderer<KingSpiritEntity> {
    private static final double MODEL_CENTER = 4.75D / 16.0D; // o modelo vai de 0 a 9.5 pixels de altura

    private final ItemRenderer itemRenderer;
    private final ItemStack stack = new ItemStack(ModItems.KING.get());

    public KingSpiritRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(KingSpiritEntity king, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        Entity owner = king.getOwner();
        float age = king.tickCount - 1 + partialTick;
        if (owner == null || age >= KingSpiritEntity.TOTAL_TICKS) {
            return;
        }
        // parte da posição exata do dono neste quadro, para não ficar para trás quando ele anda
        Vec3 spot = owner.getPosition(partialTick)
                .add(KingSpiritEntity.path(age, owner.getViewYRot(partialTick), owner.getBbHeight()))
                .subtract(Mth.lerp(partialTick, king.xOld, king.getX()), Mth.lerp(partialTick, king.yOld, king.getY()),
                        Mth.lerp(partialTick, king.zOld, king.getZ()));
        float size = KingSpiritEntity.size(age);
        pose.pushPose();
        pose.translate(spot.x, spot.y, spot.z);
        pose.mulPose(Axis.YP.rotationDegrees(age * 18.0F));
        pose.scale(size, size, size);
        pose.translate(0.0D, 0.5D - MODEL_CENTER, 0.0D); // o item é desenhado deslocado -0.5
        itemRenderer.renderStatic(stack, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffer, king.level(), king.getId());
        pose.popPose();
        super.render(king, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(KingSpiritEntity king) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
