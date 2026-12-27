package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Efeitos visuais das skills (no servidor, para todo mundo ver). */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SkillFx {
    public static final DustParticleOptions GREEN = dust(0.1F, 0.9F, 0.2F, 1.2F);
    public static final DustParticleOptions GREEN_HEAD = dust(0.0F, 0.6F, 0.1F, 2.2F);
    public static final DustParticleOptions GREEN_TAIL = dust(0.3F, 0.8F, 0.3F, 0.8F);
    public static final DustParticleOptions GREEN_DARK = dust(0.0F, 0.35F, 0.05F, 1.5F);
    public static final DustParticleOptions EYE = dust(1.0F, 0.95F, 0.0F, 0.9F);
    public static final DustParticleOptions RED_SMALL = dust(0.9F, 0.0F, 0.1F, 0.7F);
    public static final DustParticleOptions CYAN_DARK = dust(0.0F, 0.55F, 0.7F, 1.6F);
    public static final DustParticleOptions CYAN = dust(0.0F, 0.95F, 1.0F, 1.2F);
    public static final DustParticleOptions RED = dust(1.0F, 0.05F, 0.05F, 1.5F);
    public static final DustParticleOptions PINK = dust(1.0F, 0.2F, 0.55F, 1.3F);
    public static final DustParticleOptions PINK_TRAIL = dust(1.0F, 0.35F, 0.65F, 2.5F); // maior = dura mais
    public static final DustParticleOptions ORANGE = dust(1.0F, 0.55F, 0.0F, 1.2F);

    private static final int SNAKE_TICKS = 10;
    private static final List<Snake> SNAKES = new ArrayList<>();

    private record Snake(ServerLevel level, Vec3 from, Vec3 to, long start) {}


    private static DustParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions(new Vector3f(r, g, b), size);
    }

    public static void snake(ServerLevel level, Vec3 from, Vec3 to) {
        SNAKES.add(new Snake(level, from.add(0.0D, 0.15D, 0.0D), to.add(0.0D, 0.3D, 0.0D), level.getGameTime()));
        level.playSound(null, BlockPos.containing(from), SoundEvents.CAT_HISS, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    /** Ponto do corpo: t = 0 no pé do jogador, t = 1 na bola. Ondula e levanta um pouco a cabeça. */
    private static Vec3 point(Snake s, double t) {
        Vec3 line = s.to().subtract(s.from());
        Vec3 side = new Vec3(-line.z, 0.0D, line.x).normalize();
        double wave = Math.sin(t * Math.PI * 4.0D) * 0.55D * (1.0D - t * 0.4D);
        return s.from().add(line.scale(t)).add(side.scale(wave)).add(0.0D, t * t * 0.35D, 0.0D);
    }

    private static void dot(ServerLevel level, DustParticleOptions color, Vec3 p) {
        level.sendParticles(color, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    private static void drawSnake(Snake s, long age) {
        ServerLevel level = s.level();
        double head = Math.min(1.0D, (age + 1.0D) / SNAKE_TICKS);
        for (int i = 0; i <= 16; i++) { // corpo: fino na cauda, grosso perto da cabeça
            double t = head - 0.6D + i * 0.0375D;
            if (t >= 0.0D) {
                dot(level, i < 5 ? GREEN_TAIL : i % 4 == 0 ? GREEN_DARK : GREEN, point(s, t));
            }
        }
        Vec3 h = point(s, head);
        Vec3 forward = h.subtract(point(s, head - 0.05D)).normalize();
        Vec3 side = new Vec3(-forward.z, 0.0D, forward.x).normalize().scale(0.18D);
        level.sendParticles(GREEN_HEAD, h.x, h.y, h.z, 5, 0.08D, 0.05D, 0.08D, 0.0D);
        dot(level, EYE, h.add(side).add(0.0D, 0.18D, 0.0D));
        dot(level, EYE, h.subtract(side).add(0.0D, 0.18D, 0.0D));
        if (age % 2 == 0) { // língua
            dot(level, RED_SMALL, h.add(forward.scale(0.3D)));
            dot(level, RED_SMALL, h.add(forward.scale(0.45D)).add(side.scale(0.4D)));
            dot(level, RED_SMALL, h.add(forward.scale(0.45D)).subtract(side.scale(0.4D)));
        }
        if (age >= SNAKE_TICKS) { // enrola na bola
            for (int i = 0; i < 6; i++) {
                double turn = (age - SNAKE_TICKS) * 1.1D + i * 0.45D;
                dot(level, GREEN, s.to().add(Math.cos(turn) * 0.55D, -0.2D + i * 0.08D, Math.sin(turn) * 0.55D));
            }
        }
    }

    public static void body(ServerPlayer p, DustParticleOptions color) {
        p.serverLevel().sendParticles(color, p.getX(), p.getY() + 1.0D, p.getZ(), 4, 0.35D, 0.55D, 0.35D, 0.0D);
    }

    public static void back(ServerPlayer p, DustParticleOptions color) {
        double yaw = Math.toRadians(p.getYRot());
        p.serverLevel().sendParticles(color, p.getX() + Math.sin(yaw) * 0.4D, p.getY() + 1.15D,
                p.getZ() - Math.cos(yaw) * 0.4D, 4, 0.15D, 0.3D, 0.15D, 0.0D);
    }

    public static void feet(ServerPlayer p, DustParticleOptions color) {
        p.serverLevel().sendParticles(color, p.getX(), p.getY() + 0.1D, p.getZ(), 2, 0.15D, 0.03D, 0.15D, 0.0D);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        SNAKES.removeIf(s -> {
            if (s.level() != level) {
                return false;
            }
            long age = now - s.start();
            if (age >= SNAKE_TICKS + 8) {
                return true;
            }
            drawSnake(s, age);
            return false;
        });
    }

    /** Destruidor: duas espirais subindo pelo corpo, anel no chão e faíscas. */
    public static void destroyer(ServerPlayer p, long now) {
        ServerLevel level = p.serverLevel();
        double phase = now * 0.45D;
        for (int arm = 0; arm < 2; arm++) {
            for (int i = 0; i < 3; i++) {
                double turn = phase + arm * Math.PI + i * 0.5D;
                double height = ((now + i * 2 + arm * 10) % 20) / 10.0D;
                level.sendParticles(CYAN, p.getX() + Math.cos(turn) * 0.65D, p.getY() + height,
                        p.getZ() + Math.sin(turn) * 0.65D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        for (int i = 0; i < 4; i++) {
            double turn = -phase * 0.6D + i * Math.PI / 2.0D;
            level.sendParticles(CYAN_DARK, p.getX() + Math.cos(turn) * 0.9D, p.getY() + 0.08D,
                    p.getZ() + Math.sin(turn) * 0.9D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0D, p.getZ(), 2, 0.4D, 0.7D, 0.4D, 0.05D);
    }

    /** Explosão ciano na hora de ativar. */
    public static void destroyerBurst(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 40; i++) {
            double turn = i * Math.PI / 20.0D;
            for (double r = 0.8D; r <= 2.0D; r += 0.6D) {
                level.sendParticles(CYAN, p.getX() + Math.cos(turn) * r, p.getY() + 0.1D + (2.0D - r),
                        p.getZ() + Math.sin(turn) * r, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 30, 0.3D, 0.6D, 0.3D, 0.15D);
    }

    private SkillFx() {}
}
