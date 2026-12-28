package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import com.example.futebol.ClientFootballData;
import com.example.futebol.Keeper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Braços do goleiro: abertos na postura defensiva e em volta da bola quando ela está na mão (1ª e 3ª pessoa). */
public final class GlovesClient implements IClientItemExtensions {
    private static float ready; // primeira pessoa, de 0 a 1: mãos levantadas na postura defensiva
    private static float hold;  // primeira pessoa, de 0 a 1: mãos juntas, segurando a bola ou mergulhando
    private static long lastFrame;

    /** Goleiro na postura defensiva ou com a bola na mão: os braços dele têm pose própria. */
    static boolean hasPose(Player player) {
        return Keeper.is(player) && (Keeper.inStance(player) || ClientFootballData.heldBy(player) != null);
    }

    /**
     * Aplica a pose por cima da animação normal, já pronta (chamado por FootballPlayerModel).
     * Não usar HumanoidModel.ArmPose.create: o jogo monta a tabela de poses uma vez só, e uma pose criada depois derruba o cliente.
     */
    public static void pose(HumanoidModel<?> model, Player player) {
        if (!hasPose(player)) {
            return;
        }
        boolean holding = ClientFootballData.heldBy(player) != null;
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (holding) {
                hold(model, arm);
            } else {
                ready(model, arm);
            }
        }
    }

    /** Braços abertos à frente e pernas afastadas, pronto para pular. */
    static void ready(HumanoidModel<?> model, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1.0F : -1.0F;
        ModelPart part = right ? model.rightArm : model.leftArm;
        part.xRot = -1.05F;
        part.yRot = 0.25F * side;
        part.zRot = 0.45F * side;
        (right ? model.rightLeg : model.leftLeg).zRot = 0.16F * side;
    }

    /** Uma mão de cada lado da bola, seguindo para onde ele olha. */
    static void hold(HumanoidModel<?> model, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart part = right ? model.rightArm : model.leftArm;
        part.xRot = Mth.clamp(-1.25F + model.head.xRot * 0.8F, -2.6F, -0.35F);
        part.yRot = model.head.yRot + (right ? -0.12F : 0.12F);
        part.zRot = 0.0F;
    }

    /** Primeira pessoa: só desloca as mãos; o resto continua sendo a animação normal do jogo. */
    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equip, float swing) {
        long now = System.nanoTime();
        float step = 1.0F - (float) Math.exp(-Math.min((now - lastFrame) / 1.0E9F, 0.1F) * 14.0F);
        lastFrame = now;
        boolean keeper = Keeper.is(player);
        ClientAnimData.Active anim = keeper ? ClientAnimData.get(player.getId()) : null;
        boolean holding = keeper && (ClientFootballData.heldBy(player) != null || (anim != null && anim.isDive()));
        ready = Mth.lerp(step, ready, keeper && !holding && Keeper.inStance(player) ? 1.0F : 0.0F);
        hold = Mth.lerp(step, hold, holding ? 1.0F : 0.0F);
        place(pose, arm, ready, hold);
        return false;
    }

    /** Deslocamento da mão na tela: um pouco para dentro na postura, em volta da bola quando está com ela. */
    static void place(PoseStack pose, HumanoidArm arm, float ready, float hold) {
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        pose.translate(-side * (0.08F * ready + 0.04F * hold), 0.14F * ready + 0.07F * hold, -0.05F * ready);
    }
}
