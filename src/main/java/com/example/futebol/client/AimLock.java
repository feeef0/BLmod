package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.FutebolConfig;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Enquanto o chute carrega (com a bola por perto), trava a câmera, o corpo e o andar. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AimLock {
    private static boolean locked;
    private static float yaw;
    private static float pitch;
    private static float bodyYaw;

    /** Chamado todo tick: liga ou desliga a trava. */
    static void update(LocalPlayer player, boolean charging) {
        boolean wanted = charging && ballNear(player);
        if (wanted && !locked) {
            yaw = player.getYRot();
            pitch = player.getXRot();
            bodyYaw = player.yBodyRot;
        }
        locked = wanted;
        apply(player);
    }

    static void release() {
        locked = false;
    }

    static boolean isLocked() {
        return locked;
    }

    private static boolean ballNear(LocalPlayer player) {
        double reach = FutebolConfig.KICK_REACH.get();
        return !player.level().getEntitiesOfClass(BallEntity.class, player.getBoundingBox().inflate(reach),
                ball -> !ball.isDead() && ball.distanceToSqr(player) <= reach * reach).isEmpty();
    }

    private static void apply(LocalPlayer player) {
        if (!locked) {
            return;
        }
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
        player.yBodyRot = bodyYaw;
        player.yBodyRotO = bodyYaw;
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase == TickEvent.Phase.START && player != null) {
            apply(player); // desfaz o movimento do mouse antes de desenhar
        }
    }

    @SubscribeEvent
    public static void onMovement(MovementInputUpdateEvent event) {
        if (!locked) {
            return;
        }
        Input input = event.getInput();
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }

    private AimLock() {}
}
