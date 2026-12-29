package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.ClientFootballData;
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
    private static final float MEMORY = 8.0F; // graus de movimento do mouse que contam
    private static boolean locked;
    private static float yaw;
    private static float pitch;
    private static float bodyYaw;
    private static float mouseX; // direção recente do mouse durante a carga
    private static float mouseY; // positivo = para baixo
    private static float dot;    // posição da bolinha em graus (0 = em cima, 90 = direita)
    private static long lastTime;
    private static boolean curving;

    /** Chamado todo tick: liga ou desliga a trava. */
    static void update(LocalPlayer player, boolean charging) {
        boolean wanted = charging && ballNear(player);
        if (wanted && !locked) {
            yaw = player.getYRot();
            pitch = player.getXRot();
            bodyYaw = player.yBodyRot;
            mouseX = 0.0F;
            mouseY = 0.0F;
            dot = 0.0F;
            lastTime = System.nanoTime();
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
        return locked && curving ? dot : Float.NaN;
    }

    /** A bolinha gira pelo círculo, pelo caminho mais curto, até o lado para onde o mouse foi. */
    private static void follow(float dx, float dy) {
        mouseX += dx;
        mouseY += dy;
        float length = Mth.sqrt(mouseX * mouseX + mouseY * mouseY);
        if (length > MEMORY) { // esquece o movimento antigo, para mudar de direção rápido
            mouseX *= MEMORY / length;
            mouseY *= MEMORY / length;
        }
        curving |= length > 2.0F;

        long now = System.nanoTime();
        float seconds = Math.min((now - lastTime) / 1.0E9F, 0.1F);
        lastTime = now;
        if (curving) {
            float target = (float) Math.toDegrees(Math.atan2(mouseX, -mouseY));
            float step = 1.0F - (float) Math.exp(-seconds * 14.0F);
            dot = Mth.wrapDegrees(dot + Mth.wrapDegrees(target - dot) * step);
        }
    }

    private static boolean ballNear(LocalPlayer player) {
        if (ClientFootballData.heldBy(player) != null) {
            return true; // goleiro com a bola na mão, para onde quer que esteja olhando
        }
        double reach = FutebolConfig.KICK_REACH.get();
        return !player.level().getEntitiesOfClass(BallEntity.class, player.getBoundingBox().inflate(reach),
                ball -> !ball.isDead() && !ball.isHidden() && ball.distanceToSqr(player) <= reach * reach).isEmpty();
    }

    private static void apply(LocalPlayer player) {
        if (!locked) {
            return;
        }
        // a câmera está travada: o movimento do mouse vira a direção da bolinha
        float dy = player.getXRot() - pitch;
        if (Minecraft.getInstance().options.invertYMouse().get()) {
            dy = -dy;
        }
        follow(Mth.wrapDegrees(player.getYRot() - yaw), dy);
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
        double rad = Math.toRadians(dot);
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
