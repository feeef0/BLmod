package com.example.futebol.client;

import com.example.futebol.ClientTimeStop;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Set;

/** O tempo parado pelo Deus Vampiro, no cliente: congela quem o servidor mandou e inverte as cores da tela de quem parou. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TimeStopClient {
    private static final int SIDES = 72; // lados do círculo

    private static final Set<Integer> STILL = new HashSet<>(); // só as que nós congelamos
    private static ClientLevel world;
    private static boolean locked;
    private static float yaw;
    private static float pitch;

    /** O jogador deste cliente está parado? */
    static boolean frozen() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && (ClientTimeStop.isHeld(player.getId()) || DanceClient.stunned(player)); // ou dançando por causa do Dançarino
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { // trocou de mundo ou saiu: as entidades de antes não existem mais
            world = mc.level;
            STILL.clear();
            ClientTimeStop.reset();
        }
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ClientTimeStop.tick(mc.player.getId());
        STILL.removeIf(id -> {
            if (ClientTimeStop.isHeld(id)) {
                return false;
            }
            Entity entity = mc.level.getEntity(id);
            if (entity != null) {
                entity.canUpdate(true);
            }
            return true;
        });
        for (int id : ClientTimeStop.held()) {
            Entity entity = mc.level.getEntity(id);
            if (entity == null) {
                continue;
            }
            if (entity != mc.player) { // o jogador local continua rodando: é ele quem fala com o servidor
                entity.canUpdate(false);
                STILL.add(id);
            }
            entity.setDeltaMovement(Vec3.ZERO);
            if (entity instanceof LivingEntity living) { // senão a passada treme entre um quadro e outro
                living.walkAnimation.setSpeed(0.0F);
                living.oAttackAnim = living.attackAnim;
                living.yBodyRotO = living.yBodyRot;
                living.yHeadRotO = living.yHeadRot;
            }
        }
        if (frozen()) {
            calm(mc, mc.player);
        }
    }

    /** O jogador local parado: nenhuma tecla vale (menos chat, tela e menu) e a câmera não balança. */
    private static void calm(Minecraft mc, LocalPlayer player) {
        Options o = mc.options;
        for (KeyMapping key : o.keyMappings) {
            if (key == o.keyChat || key == o.keyCommand || key == o.keyPlayerList || key == o.keyTogglePerspective
                    || key == o.keyScreenshot || key == o.keyFullscreen || key == o.keySocialInteractions) {
                continue;
            }
            while (key.consumeClick()) { }
        }
        o.keyAttack.setDown(false);
        o.keyUse.setDown(false);
        player.hurtTime = 0;
        player.walkDistO = player.walkDist;
        player.oBob = player.bob;
        player.xBobO = player.xBob;
        player.yBobO = player.yBob;
    }

    /** Parado, ele não anda, não cai e não pula. O resto do tick (rede) continua. */
    @SubscribeEvent
    public static void onLiving(LivingEvent.LivingTickEvent event) {
        if (ClientTimeStop.on && event.getEntity().level().isClientSide && event.getEntity() == Minecraft.getInstance().player && ClientTimeStop.isHeld(event.getEntity().getId())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (frozen()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Desfaz o movimento do mouse antes de desenhar. */
    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase != TickEvent.Phase.START || player == null) {
            return;
        }
        if (!frozen()) {
            locked = false;
            return;
        }
        if (!locked) {
            locked = true;
            yaw = player.getYRot();
            pitch = player.getXRot();
        }
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
    }

    // ------------------------------------------------------------------ tela

    /** Quem parou vê as cores invertidas, dentro de um anel branco que cresce até cobrir a tela. O dono só vê a contagem. */
    public static void renderScreen(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (ClientTimeStop.on && ClientTimeStop.owner == mc.player.getId()) {
            g.drawCenteredString(mc.font, Component.translatable("hud.futebol.time_stop", (ClientTimeStop.left + 19) / 20), width / 2, 28, 0xFFFFD83D);
        }
        float open = ClientTimeStop.open(partialTick);
        if (open <= 0.0F || !mc.player.isAlive()) {
            return;
        }
        g.flush(); // o que já estava na fila sai antes, com as cores certas
        Matrix4f pose = g.pose().last().pose();
        float x = width / 2.0F;
        float y = height / 2.0F;
        float radius = Mth.sqrt(x * x + y * y) * 1.15F * open;
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            // a mesma conta da mira do jogo: branco por cima vira o contrário da cor que está embaixo
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            ring(pose, x, y, 0.0F, radius, 0xFFFFFFFF, 0xFFFFFFFF);
            RenderSystem.defaultBlendFunc();
            ring(pose, x, y, 0.0F, radius, 0x30200050, 0x78300078);                  // roxo escuro, mais forte na borda
            ring(pose, x, y, radius * 0.52F, radius * 0.6F, 0x00B070FF, 0x40B070FF); // ondas por dentro
            ring(pose, x, y, radius * 0.76F, radius * 0.86F, 0x006A8CFF, 0x506A8CFF);
            if (open < 1.0F) { // a borda branca, com um brilho em volta
                ring(pose, x, y, radius * 0.93F, radius, 0x00FFFFFF, 0xFFFFFFFF);
                ring(pose, x, y, radius, radius * 1.03F, 0xFFFFFFFF, 0xFFFFFFFF);
                ring(pose, x, y, radius * 1.03F, radius * 1.16F, 0xC0B58CFF, 0x00B58CFF);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    /** Faixa redonda entre dois raios (0 = círculo cheio), com uma cor (ARGB) em cada beirada. */
    private static void ring(Matrix4f pose, float x, float y, float inner, float outer, int innerColor, int outerColor) {
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= SIDES; i++) {
            float turn = Mth.TWO_PI * i / SIDES;
            float cos = Mth.cos(turn);
            float sin = Mth.sin(turn);
            buffer.vertex(pose, x + cos * outer, y + sin * outer, 0.0F).color(outerColor).endVertex();
            buffer.vertex(pose, x + cos * inner, y + sin * inner, 0.0F).color(innerColor).endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
    }

    private TimeStopClient() {}
}
