package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

/** Modelo do jogador com as animações de chute, defesa e mergulho por cima da animação normal. */
public class FootballPlayerModel extends PlayerModel<AbstractClientPlayer> {

    public FootballPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        ClientAnimData.Active anim = ClientAnimData.get(player.getId());
        if (anim != null && anim.isDive()) { // o corpo é deitado pelo renderizador: aqui ele parte da posição em pé
            this.crouching = false;
            this.swimAmount = 0.0F;
        }
        super.setupAnim(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        GlovesClient.pose(this, player);
        if (WallClient.guarding(player)) {
            openArms(this);
        }
        if (DanceClient.dances(player)) {
            DanceClient.pose(this);
        }
        float t = anim == null ? 0.0F : anim.progress();
        switch (anim == null ? 0 : anim.type()) {
            case ClientAnimData.KICK -> {
                // perna direita: puxa para trás, chuta para a frente e volta; braços balançam ao contrário
                float leg;
                if (t < 0.3F) {
                    leg = Mth.lerp(t / 0.3F, 0.0F, 0.8F);
                } else if (t < 0.6F) {
                    leg = Mth.lerp((t - 0.3F) / 0.3F, 0.8F, -1.7F);
                } else {
                    leg = Mth.lerp((t - 0.6F) / 0.4F, -1.7F, 0.0F);
                }
                float swing = Mth.sin(t * (float) Math.PI);
                this.rightLeg.xRot = leg;
                this.leftLeg.xRot = 0.25F * swing;
                this.rightArm.xRot = 0.9F * swing;
                this.leftArm.xRot = -0.9F * swing;
            }
            case ClientAnimData.CATCH -> {
                // abraça a bola: braços à frente
                float reach = -1.35F + 0.15F * Mth.sin(t * (float) Math.PI);
                this.rightArm.xRot = reach;
                this.leftArm.xRot = reach;
                this.rightArm.yRot = -0.3F;
                this.leftArm.yRot = 0.3F;
            }
            case ClientAnimData.DIVE, ClientAnimData.DIVE_LEFT, ClientAnimData.DIVE_RIGHT -> {
                dive(this, anim);
                this.hat.copyFrom(this.head);
            }
            default -> { }
        }
        // camadas externas (calça e manga) acompanham as partes
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
    }

    /** Modo Sex: braços abertos para os lados e pernas afastadas, fechando a passagem. */
    static void openArms(PlayerModel<?> model) {
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? model.rightArm : model.leftArm;
            arm.xRot = 0.0F;
            arm.yRot = 0.0F;
            arm.zRot = 1.5F * side;
            (side > 0 ? model.rightLeg : model.leftLeg).zRot = 0.18F * side;
        }
    }

    /** Mergulho: braços esticados acima da cabeça, na direção da bola. */
    static void dive(PlayerModel<?> model, ClientAnimData.Active anim) {
        boolean front = anim.type() == ClientAnimData.DIVE;
        float lean = anim.lean();
        stretch(model.rightArm, lean, 0.1F);
        stretch(model.leftArm, lean, -0.1F);
        model.rightLeg.xRot = Mth.lerp(lean, model.rightLeg.xRot, front ? 0.1F : 0.35F);
        model.leftLeg.xRot = Mth.lerp(lean, model.leftLeg.xRot, front ? 0.05F : -0.15F);
        model.head.xRot = Mth.lerp(lean, model.head.xRot, front ? -1.0F : 0.0F);
        model.head.yRot = Mth.lerp(lean, model.head.yRot, 0.0F);
    }

    private static void stretch(ModelPart arm, float lean, float side) {
        arm.xRot = Mth.lerp(lean, arm.xRot, -3.1F);
        arm.yRot = Mth.lerp(lean, arm.yRot, 0.0F);
        arm.zRot = Mth.lerp(lean, arm.zRot, side);
    }
}
