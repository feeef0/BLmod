package com.example.futebol.client;

import com.example.futebol.DemonFx;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.List;

/** Demônio Traiçoeiro no cliente: cria as partículas do rosto e do caminho do passe, e pinta a tela de quem recebeu. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DemonClient {
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1.0F, 0.35F, 0.65F), 1.1F);
    private static final DustParticleOptions YELLOW = new DustParticleOptions(new Vector3f(1.0F, 0.88F, 0.2F), 1.1F);
    private static final double SPACING = 0.45D; // distância entre um pontinho e outro do caminho
    private static final int FADE = 10;          // a tela clareia nos últimos ticks

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            DemonFx.reset();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (DemonFx.screen > 0) {
            DemonFx.screen = mc.player.isAlive() ? DemonFx.screen - 1 : 0; // morrer acaba com a tela
        }
        for (int id : DemonFx.FACES) {
            if (level.getEntity(id) instanceof LivingEntity owner) {
                DemonFaceParticle.spawn(mc, level, owner);
            }
        }
        DemonFx.FACES.clear();
        for (List<Vec3> path : DemonFx.PATHS) {
            drawPath(level, path);
        }
        DemonFx.PATHS.clear();
    }

    /** Pontinhos rosa e amarelos, um de cada, ao longo de todo o caminho. */
    private static void drawPath(ClientLevel level, List<Vec3> path) {
        RandomSource random = level.random;
        int count = 0;
        double next = 0.0D; // quanto falta andar até o próximo pontinho
        for (int i = 1; i < path.size(); i++) {
            Vec3 a = path.get(i - 1);
            Vec3 b = path.get(i);
            double length = a.distanceTo(b);
            for (; next < length; next += SPACING) {
                Vec3 q = a.lerp(b, next / length);
                level.addParticle(count++ % 2 == 0 ? PINK : YELLOW, true, q.x + (random.nextDouble() - 0.5D) * 0.12D,
                        q.y + 0.3D + (random.nextDouble() - 0.5D) * 0.12D, q.z + (random.nextDouble() - 0.5D) * 0.12D, 0.0D, 0.0D, 0.0D);
            }
            next -= length;
        }
    }

    /** Quem recebeu o passe: a tela inteira rosada, por baixo da barra de itens e dos outros avisos. */
    public static void renderScreen(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (DemonFx.screen > 0 && mc.player != null && mc.player.isAlive()) {
            int alpha = 0x5A * Math.min(DemonFx.screen, FADE) / FADE;
            g.fill(0, 0, width, height, alpha << 24 | 0xFF4F9A);
        }
    }

    private DemonClient() {}
}
