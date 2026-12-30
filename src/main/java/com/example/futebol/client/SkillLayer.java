package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.example.futebol.JerseyItem;
import com.example.futebol.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Desenha as camisas, pinta o Camaleão de azul e coloca os Óculos de Jogo (ou os do Umber, que têm preferência) no rosto, sem mexer no inventário. */
public class SkillLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = new ResourceLocation(FutebolMod.MOD_ID, "textures/models/branco.png");

    public SkillLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Desenha a parte do corpo um pouco maior que a pele e devolve o tamanho original. */
    private static void drawPart(ModelPart part, float wide, float deep, PoseStack pose, VertexConsumer consumer, int light) {
        float x = part.xScale;
        float y = part.yScale;
        float z = part.zScale;
        part.xScale = x * wide;
        part.yScale = y * 1.03F;
        part.zScale = z * deep;
        part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        part.xScale = x;
        part.yScale = y;
        part.zScale = z;
    }

    private static void tint(ModelPart part, float wide, float deep, PoseStack pose, VertexConsumer consumer, int light) {
        float x = part.xScale;
        float z = part.zScale;
        part.xScale = x * wide;
        part.zScale = z * deep;
        part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY, 0.2F, 0.6F, 1.0F, 0.4F);
        part.xScale = x;
        part.zScale = z;
    }

    /** A camisa por cima do corpo e dos braços, se for uma camisa de time. Também usada pelo Jogador NPC. */
    static void jersey(PlayerModel<?> model, ItemStack chest, PoseStack pose, MultiBufferSource buffer, int light) {
        if (chest.getItem() instanceof JerseyItem jersey) {
            VertexConsumer cloth = buffer.getBuffer(RenderType.entityCutoutNoCull(jersey.texture()));
            drawPart(model.body, 1.07F, 1.15F, pose, cloth, light);
            drawPart(model.rightArm, 1.15F, 1.15F, pose, cloth, light);
            drawPart(model.leftArm, 1.15F, 1.15F, pose, cloth, light);
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        int flags = ClientPlayerFx.get(player.getId());
        if (player.isInvisible()) {
            return;
        }
        // camisa do time (o Camaleão azul fica sem ela por cima)
        jersey(getParentModel(), player.getItemBySlot(EquipmentSlot.CHEST), pose, buffer, light);
        if ((flags & 1) != 0) { // véu azul transparente: a skin e a camisa continuam aparecendo
            VertexConsumer veil = buffer.getBuffer(RenderType.entityTranslucent(WHITE));
            PlayerModel<AbstractClientPlayer> model = getParentModel();
            pose.pushPose();
            pose.scale(1.03F, 1.03F, 1.03F);
            model.renderToBuffer(pose, veil, light, OverlayTexture.NO_OVERLAY, 0.2F, 0.6F, 1.0F, 0.4F);
            pose.popPose();
            if (player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof JerseyItem) {
                tint(model.body, 1.1F, 1.2F, pose, veil, light);
                tint(model.rightArm, 1.2F, 1.2F, pose, veil, light);
                tint(model.leftArm, 1.2F, 1.2F, pose, veil, light);
            }
        }
        if ((flags & (2 | ClientPlayerFx.UMBER)) != 0) {
            pose.pushPose();
            getParentModel().getHead().translateAndRotate(pose);
            CustomHeadLayer.translateToHead(pose, false);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(((flags & ClientPlayerFx.UMBER) != 0 ? ModItems.UMBER_GLASSES : ModItems.GLASSES).get()),
                    ItemDisplayContext.HEAD, light, OverlayTexture.NO_OVERLAY, pose, buffer, player.level(), player.getId());
            pose.popPose();
        }
    }
}
