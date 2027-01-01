package com.example.futebol.client;

import com.example.futebol.ClientEgoistData;
import com.example.futebol.ClientPlayerFx;
import com.example.futebol.ClientSecondData;
import com.example.futebol.CobraFx;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Efeitos da v31 no cliente: a visão do Egoista (só na tela dele), as peças em volta da cabeça dele e a cobra gigante. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EgoistVision {
    private static final int PUZZLE = 16; // veja FootballManager.sendFx
    private static final DustParticleOptions NEON = dust(0.0F, 0.85F, 1.0F, 1.0F);
    private static final DustParticleOptions NEON_WHITE = dust(0.75F, 0.97F, 1.0F, 0.9F);
    private static final DustParticleOptions[] SNAKE = { // na ordem das cores de CobraFx
            dust(0.13F, 0.72F, 0.18F, 1.7F), dust(0.02F, 0.33F, 0.07F, 1.5F), dust(0.42F, 0.25F, 0.08F, 1.6F),
            dust(1.0F, 0.9F, 0.05F, 1.1F), dust(1.0F, 1.0F, 0.95F, 0.8F), dust(0.75F, 0.08F, 0.18F, 1.1F)};
    private static final int SNAKE_LIFE = 16;
    private static final DustParticleOptions SECOND = dust(1.0F, 0.06F, 0.16F, 1.0F); // o alvo do Segundo Lugar
    private static final DustParticleOptions SECOND_LIGHT = dust(1.0F, 0.6F, 0.68F, 0.9F);

    private static final List<CobraFx.Strike> STRIKES = new ArrayList<>();
    private static final List<Integer> AGES = new ArrayList<>();
    private static ClientLevel world;
    private static int ticks;

    private static DustParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions(new Vector3f(r, g, b), size);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            STRIKES.clear();
            AGES.clear();
            CobraFx.take();
            ClientEgoistData.clear();
            ClientSecondData.clear();
        }
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ticks++;
        ClientEgoistData.tick();
        if (ClientEgoistData.on && ClientEgoistData.landing != null) {
            landing(mc, ClientEgoistData.landing, NEON, NEON_WHITE);
        }
        ClientSecondData.tick();
        if (ClientSecondData.on && ClientSecondData.landing != null) {
            landing(mc, ClientSecondData.landing, SECOND, SECOND_LIGHT);
        }
        if (ticks % 4 == 0) {
            for (AbstractClientPlayer p : mc.level.players()) { // ele mesmo não vê as peças
                if (p != mc.player && !p.isInvisible() && (ClientPlayerFx.get(p.getId()) & PUZZLE) != 0) {
                    PuzzleParticle.spawn(mc, mc.level, p);
                }
            }
        }
        for (CobraFx.Strike strike : CobraFx.take()) {
            STRIKES.add(strike);
            AGES.add(0);
        }
        for (int i = STRIKES.size() - 1; i >= 0; i--) {
            int age = AGES.get(i);
            for (CobraFx.Dot dot : CobraFx.dots(STRIKES.get(i), age)) {
                spot(mc, SNAKE[dot.color()], dot.at(), SNAKE_LIFE - age);
            }
            if (age + 1 >= CobraFx.TICKS) {
                STRIKES.remove(i);
                AGES.remove(i);
            } else {
                AGES.set(i, age + 1);
            }
        }
    }

    /** Direto no motor de partículas: aparece de longe e mesmo com as partículas no mínimo. */
    private static void spot(Minecraft mc, DustParticleOptions color, Vec3 at, int life) {
        Particle particle = mc.particleEngine.createParticle(color, at.x, at.y, at.z, 0.0D, 0.0D, 0.0D);
        if (particle != null) {
            particle.setParticleSpeed(0.0D, 0.0D, 0.0D);
            particle.setLifetime(life);
        }
    }

    /** Alvo no chão, com uma coluna de luz para achar de longe. */
    private static void landing(Minecraft mc, Vec3 at, DustParticleOptions color, DustParticleOptions middle) {
        double pulse = 0.55D + 0.25D * Math.sin(ticks * 0.35D);
        for (int i = 0; i < 12; i++) {
            double turn = i * Math.PI / 6.0D + ticks * 0.08D;
            spot(mc, color, at.add(Math.cos(turn) * pulse, 0.08D, Math.sin(turn) * pulse), 3);
        }
        spot(mc, middle, at.add(0.0D, 0.08D, 0.0D), 3);
        for (int i = 0; i < 6; i++) {
            spot(mc, color, at.add(0.0D, 0.4D + i * 0.45D + (ticks % 5) * 0.09D, 0.0D), 3);
        }
    }

    /** O mundo um pouco mais azul neon, só para ele, por baixo da barra de itens e dos outros avisos. */
    public static void renderScreen(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientSecondData.on && mc.player != null && mc.player.isAlive()) { // Segundo Lugar: as bordas avermelhadas
            g.fillGradient(0, 0, width, height / 4, 0x50FF1840, 0x00FF1840);
            g.fillGradient(0, height - height / 4, width, height, 0x00FF1840, 0x50FF1840);
        }
        if (!ClientEgoistData.on || mc.player == null || !mc.player.isAlive()) {
            return;
        }
        if ((ClientPlayerFx.get(mc.player.getId()) & ClientPlayerFx.BEST) != 0) { // Melhor do Mundo: branco gelo
            g.fillGradient(0, 0, width, height / 4, 0x48E8F6FF, 0x00E8F6FF);
            g.fillGradient(0, height - height / 4, width, height, 0x00E8F6FF, 0x48E8F6FF);
            return;
        }
        g.fill(0, 0, width, height, 0x2400A8FF);
        g.fillGradient(0, 0, width, height / 4, 0x5000D8FF, 0x0000D8FF);
        g.fillGradient(0, height - height / 4, width, height, 0x0000D8FF, 0x5000D8FF);
    }

    /** Hitbox e tempo da ULT de cada jogador que o servidor mandou. */
    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (!ClientEgoistData.on || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        float partial = event.getPartialTick();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (int i = 0; i < ClientEgoistData.players.length; i++) {
            Entity e = mc.level.getEntity(ClientEgoistData.players[i]);
            if (e == null || e == mc.player || !e.isAlive()) {
                continue;
            }
            draw(event.getPoseStack(), buffers, mc.font, e, partial, event.getCamera().getPosition(), event.getCamera().rotation(), ClientEgoistData.left[i]);
        }
        buffers.endBatch();
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, Font font, Entity e, float partial, Vec3 camera, org.joml.Quaternionf facing, int left) {
        Vec3 at = e.getPosition(partial).subtract(camera);
        AABB box = e.getBoundingBox().move(-e.getX(), -e.getY(), -e.getZ());
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, 0.0F, 0.9F, 1.0F, 1.0F);
        pose.translate(0.0D, e.getBbHeight() + 0.85D, 0.0D); // acima do nome
        pose.mulPose(facing);
        float size = 0.025F * (float) Math.max(1.0D, at.length() / 14.0D); // de longe a letra cresce, para dar para ler
        pose.scale(-size, -size, size);
        Component text = text(left);
        font.drawInBatch(text, -font.width(text) / 2.0F, 0.0F, color(left), false, pose.last().pose(), buffers,
                Font.DisplayMode.SEE_THROUGH, 0x60001830, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** -1 = sem skill, -2 = em uso, 0 = pronta, ou os segundos que faltam. */
    static Component text(int left) {
        return left == -1 ? Component.translatable("hud.futebol.egoist_none") : left == -2 ? Component.translatable("hud.futebol.egoist_active")
                : left == 0 ? Component.translatable("hud.futebol.egoist_ready") : Component.translatable("hud.futebol.egoist_left", left);
    }

    private static int color(int left) {
        return left == 0 ? 0xFFFF5A5A : left == -2 ? 0xFFFFC83D : left == -1 ? 0xFFB0C4D0 : 0xFF7DF3FF;
    }

    private EgoistVision() {}
}
