package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.FutebolConfig;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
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
    private static float turned; // quanto o mouse andou para os lados durante a carga
    private static boolean curving;

    /** Chamado todo tick: liga ou desliga a trava. */
    static void update(LocalPlayer player, boolean charging) {
        boolean wanted = charging && ballNear(player);
        if (wanted && !locked) {
            yaw = player.getYRot();
            pitch = player.getXRot();
            bodyYaw = player.yBodyRot;
            turned = 0.0F;
            curving = false;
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

    /** Posição da bolinha em graus (0 = em cima da mira), ou NaN se não há efeito. */
    static float spin() {
        return locked && curving ? angle() : Float.NaN;
    }

    private static float angle() {
        return (turned * 4.0F) % 360.0F;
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
        // a câmera está travada: o movimento lateral do mouse gira a bolinha
        turned += Mth.wrapDegrees(player.getYRot() - yaw);
        curving |= Math.abs(turned) > 2.0F;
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
    public static void onCrosshair(RenderGuiOverlayEvent.Post event) {
        if (!locked || !event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            return;
        }
        double rad = Math.toRadians(angle());
        int x = event.getWindow().getGuiScaledWidth() / 2 + (int) Math.round(Math.sin(rad) * 12.0D);
        int y = event.getWindow().getGuiScaledHeight() / 2 - (int) Math.round(Math.cos(rad) * 12.0D);
        event.getGuiGraphics().fill(x - 2, y - 2, x + 2, y + 2, curving ? 0xFFE53030 : 0xFFFFFFFF);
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
