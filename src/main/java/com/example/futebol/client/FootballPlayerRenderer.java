package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;

/** Renderizador de jogador com o modelo animado. Só é usado enquanto o jogador está numa animação de futebol. */
public class FootballPlayerRenderer extends PlayerRenderer {
    public static FootballPlayerRenderer DEFAULT;
    public static FootballPlayerRenderer SLIM;

    public FootballPlayerRenderer(EntityRendererProvider.Context context, boolean slim) {
        super(context, slim);
        this.model = new FootballPlayerModel(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
    }

    public static FootballPlayerRenderer forPlayer(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName()) ? SLIM : DEFAULT;
    }

    @Override
    protected void setupRotations(AbstractClientPlayer player, PoseStack pose, float age, float bodyYaw, float partialTick) {
        ClientAnimData.Active anim = ClientAnimData.get(player.getId());
        if (anim == null || !anim.isDive()) {
            super.setupRotations(player, pose, age, bodyYaw, partialTick);
        } else {
            layDown(pose, anim, bodyYaw);
        }
    }

    /** Mergulho do goleiro: deita o corpo para a frente ou para o lado, girando em volta da cintura. */
    static void layDown(PoseStack pose, ClientAnimData.Active anim, float bodyYaw) {
        float lean = anim.lean();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        // de lado ele fica apoiado no ombro; de frente, na barriga
        pose.translate(0.0F, Mth.lerp(lean, 0.9F, anim.type() == ClientAnimData.DIVE ? 0.24F : 0.45F), 0.0F);
        pose.mulPose(switch (anim.type()) {
            case ClientAnimData.DIVE_LEFT -> Axis.ZP.rotationDegrees(82.0F * lean);
            case ClientAnimData.DIVE_RIGHT -> Axis.ZP.rotationDegrees(-82.0F * lean);
            default -> Axis.XP.rotationDegrees(-86.0F * lean);
        });
        pose.translate(0.0F, -0.9F, 0.0F);
    }
}