package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

/** Modelo do jogador com as animações de chute, defesa e salto longo por cima da animação normal. */
public class FootballPlayerModel extends PlayerModel<AbstractClientPlayer> {

    public FootballPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        ClientAnimData.Active anim = ClientAnimData.get(player.getId());
        if (anim == null) {
            return;
        }
        float t = anim.progress();
        switch (anim.type()) {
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
            case ClientAnimData.DIVE -> {
                // corpo deitado (pose de nado do servidor) com os braços esticados à frente
                this.rightArm.xRot = -2.9F;
                this.leftArm.xRot = -2.9F;
                this.rightArm.zRot = 0.12F;
                this.leftArm.zRot = -0.12F;
                this.rightLeg.xRot = 0.1F;
                this.leftLeg.xRot = 0.1F;
            }
            default -> { }
        }
        // camadas externas (calça e manga) acompanham as partes
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
    }
}
