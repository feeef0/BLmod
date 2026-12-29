package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import com.example.futebol.ClientFootballData;
import com.example.futebol.FutebolMod;
import com.example.futebol.KeeperNpc;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Goleiro NPC: o modelo de jogador do próprio jogo, com as mesmas poses e mergulhos do goleiro jogador. */
public class KeeperNpcRenderer extends HumanoidMobRenderer<KeeperNpc, KeeperNpcRenderer.Model> {
    private static final ResourceLocation SKIN = new ResourceLocation(FutebolMod.MOD_ID, "textures/entity/goleiro.png");

    public KeeperNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(KeeperNpc npc) {
        return SKIN;
    }

    @Override
    protected void scale(KeeperNpc npc, PoseStack pose, float partialTick) {
        pose.scale(0.9375F, 0.9375F, 0.9375F); // como o jogador
    }

    @Override
    protected void setupRotations(KeeperNpc npc, PoseStack pose, float age, float bodyYaw, float partialTick) {
        ClientAnimData.Active anim = ClientAnimData.get(npc.getId());
        if (anim != null && anim.isDive() && npc.deathTime == 0) {
            FootballPlayerRenderer.layDown(pose, anim, bodyYaw);
        } else {
            super.setupRotations(npc, pose, age, bodyYaw, partialTick);
        }
    }

    public static class Model extends PlayerModel<KeeperNpc> {
        public Model(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(KeeperNpc npc, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            this.rightArmPose = HumanoidModel.ArmPose.ITEM;
            this.leftArmPose = HumanoidModel.ArmPose.ITEM;
            super.setupAnim(npc, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            ClientAnimData.Active anim = ClientAnimData.get(npc.getId());
            boolean holding = ClientFootballData.heldBy(npc) != null;
            for (HumanoidArm arm : HumanoidArm.values()) {
                if (holding) {
                    GlovesClient.hold(this, arm);
                } else if (npc.isReady()) {
                    GlovesClient.ready(this, arm);
                }
            }
            if (anim != null && anim.isDive()) {
                FootballPlayerModel.dive(this, anim);
            } else if (anim != null && anim.type() == ClientAnimData.KICK) { // reposição
                float swing = Mth.sin(anim.progress() * (float) Math.PI);
                this.rightLeg.xRot = -1.5F * swing;
                this.leftArm.xRot = -0.9F * swing;
            }
            this.hat.copyFrom(this.head);
            this.leftPants.copyFrom(this.leftLeg);
            this.rightPants.copyFrom(this.rightLeg);
            this.leftSleeve.copyFrom(this.leftArm);
            this.rightSleeve.copyFrom(this.rightArm);
        }
    }
}