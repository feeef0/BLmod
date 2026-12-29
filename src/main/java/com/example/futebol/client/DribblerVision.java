package com.example.futebol.client;

import com.example.futebol.ClientDribblerData;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Monstro dos Dribles: só na tela de quem usou, os aliados brilham e um vulto preto de partículas aparece no campo. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DribblerVision {
    private static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.0F, 0.0F, 0.0F), 1.0F);
    private static final int LIFE = 6; // some logo: o vulto não deixa rastro quando muda de lugar

    private static final Set<Integer> LIT = new HashSet<>(); // só os que nós acendemos
    private static ClientLevel world;
    private static Vec3 drawn;

    /** Antes de cada quadro: o servidor reescreve esse dado quando o aliado agacha ou corre, e o brilho piscaria. */
    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            glow();
        }
    }

    private static void glow() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { // trocou de mundo ou saiu: as entidades de antes não existem mais
            world = level;
            LIT.clear();
            ClientDribblerData.clear();
        }
        int[] allies = ClientDribblerData.allies;
        if (level == null || (LIT.isEmpty() && allies.length == 0)) {
            return;
        }
        LIT.removeIf(id -> {
            if (Arrays.stream(allies).anyMatch(a -> a == id)) {
                return false;
            }
            Entity entity = level.getEntity(id);
            if (entity != null) {
                StreetVision.setGlow(entity, false);
            }
            return true;
        });
        for (int id : allies) {
            Entity entity = level.getEntity(id);
            if (entity != null && !entity.isCurrentlyGlowing()) {
                LIT.add(id);
                StreetVision.setGlow(entity, true);
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ClientDribblerData.tick();
        Vec3 at = ClientDribblerData.monster;
        if (drawn != null && !drawn.equals(at)) { // sumiu daqui: um pouco de fumaça
            for (int i = 0; i < 8; i++) {
                mc.level.addParticle(ParticleTypes.LARGE_SMOKE, drawn.x, drawn.y + 0.2D + i * 0.2D, drawn.z, 0.0D, 0.02D, 0.0D);
            }
        }
        drawn = at;
        if (at != null) {
            draw(mc, at);
        }
    }

    private static void draw(Minecraft mc, Vec3 at) {
        double fx = mc.player.getX() - at.x; // encara o jogador; no chute, vira para a rede
        double fz = mc.player.getZ() - at.z;
        double swing = 0.0D;
        if (ClientDribblerData.kick > 0) {
            double yaw = Math.toRadians(ClientDribblerData.kickYaw);
            fx = -Math.sin(yaw);
            fz = Math.cos(yaw);
            swing = Math.sin(Math.PI * ClientDribblerData.kick / ClientDribblerData.KICK_TICKS);
        }
        double len = Math.sqrt(fx * fx + fz * fz);
        fx = len < 1.0E-3D ? 0.0D : fx / len;
        fz = len < 1.0E-3D ? 1.0D : fz / len;
        RandomSource random = mc.level.random;
        for (int part = 0; part < ClientDribblerData.parts(); part++) {
            for (int i = 0; i < ClientDribblerData.points(part); i++) {
                Vec3 q = ClientDribblerData.point(part, random, swing);
                // direto no motor de partículas: aparece de longe e mesmo com as partículas no mínimo
                Particle particle = mc.particleEngine.createParticle(BLACK, at.x - fz * q.x + fx * q.z, at.y + q.y,
                        at.z + fx * q.x + fz * q.z, 0.0D, 0.0D, 0.0D);
                if (particle != null) {
                    particle.setParticleSpeed(0.0D, 0.0D, 0.0D);
                    particle.setLifetime(LIFE);
                }
            }
        }
    }

    private DribblerVision() {}
}