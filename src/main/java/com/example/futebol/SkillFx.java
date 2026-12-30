package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

    public static final DustParticleOptions BLUE = dust(0.05F, 0.3F, 1.0F, 1.8F);
    public static final DustParticleOptions BLACK = dust(0.02F, 0.02F, 0.04F, 1.6F);
    public static final DustParticleOptions PURPLE_DARK = dust(0.15F, 0.02F, 0.22F, 1.2F);
    /** Corvo: asas roxas com a borda mais clara. */
    public static final DustParticleOptions CROW = dust(0.45F, 0.05F, 0.85F, 1.6F);
    public static final DustParticleOptions CROW_EDGE = dust(0.75F, 0.35F, 1.0F, 1.2F);
    public static final DustParticleOptions GOLD = dust(1.0F, 0.9F, 0.0F, 1.2F);
    public static final DustParticleOptions PINK_DARK = dust(0.75F, 0.0F, 0.4F, 1.8F);

    public static final DustParticleOptions BROWN = dust(0.4F, 0.22F, 0.05F, 1.8F);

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

    // ------------------------------------------------------------- imperador

    public static void blast(ServerLevel level, Vec3 p) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.FLASH, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 40, 0.2D, 0.2D, 0.2D, 0.25D);
        level.sendParticles(BLUE, p.x, p.y, p.z, 40, 0.9D, 0.6D, 0.9D, 0.0D);
        level.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0F, 0.8F);
    }

    public static void emperorTrail(ServerLevel level, Vec3 p) {
        level.sendParticles(BLUE, p.x, p.y, p.z, 8, 0.2D, 0.2D, 0.2D, 0.0D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 4, 0.1D, 0.1D, 0.1D, 0.02D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 2, 0.1D, 0.1D, 0.1D, 0.01D);
    }

    // --------------------------------------------------------------- tubarão

    public static void wake(ServerLevel level, Vec3 p) {
        level.sendParticles(PINK, p.x, p.y + 0.08D, p.z, 2, 0.2D, 0.02D, 0.2D, 0.0D);
    }

    public static void splash(ServerLevel level, Vec3 p) {
        level.sendParticles(PINK, p.x, p.y + 0.2D, p.z, 25, 0.45D, 0.25D, 0.45D, 0.0D);
    }

    // ----------------------------------------------------------------- corvo

    /** Duas asas roxas abertas nas costas do jogador, mais penas no lugar de onde ele saiu. */
    public static void crow(ServerPlayer p, Vec3 from) {
        ServerLevel level = p.serverLevel();
        double yaw = Math.toRadians(p.getYRot());
        Vec3 side = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
        Vec3 back = new Vec3(Math.sin(yaw), 0.0D, -Math.cos(yaw));
        Vec3 root = p.position().add(back.scale(0.35D)).add(0.0D, 1.25D, 0.0D);
        for (int wing = -1; wing <= 1; wing += 2) {
            for (int i = 0; i <= 12; i++) {
                double t = i / 12.0D;
                double out = 0.15D + t * 1.6D;
                double top = Math.sin(t * Math.PI * 0.75D) * 0.8D;      // borda de cima, curvada
                double length = 0.25D + 0.85D * Math.sin(t * Math.PI) + (i % 2) * 0.2D; // penas
                for (double d = 0.0D; d <= length; d += 0.18D) {
                    Vec3 q = root.add(side.scale(wing * out)).add(back.scale(t * 0.35D)).add(0.0D, top - d, 0.0D);
                    dot(level, d == 0.0D ? CROW_EDGE : CROW, q);
                }
            }
        }
        level.sendParticles(CROW, from.x, from.y + 1.0D, from.z, 40, 0.35D, 0.6D, 0.35D, 0.0D);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, from.x, from.y + 1.0D, from.z, 15, 0.2D, 0.4D, 0.2D, 0.05D);
        level.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    // ---------------------------------------------------------------- dragão

    private static final List<Dragon> DRAGONS = new ArrayList<>();

    private record Dragon(ServerLevel level, Vec3 from, Vec3 to, long start) {}

    /** Dragão rosa que sai de onde o jogador estava e sobe serpenteando até a bola. */
    public static void dragon(ServerPlayer p, Vec3 from, Vec3 to) {
        ServerLevel level = p.serverLevel();
        DRAGONS.add(new Dragon(level, from.add(0.0D, 0.3D, 0.0D), to.add(0.0D, 0.3D, 0.0D), level.getGameTime()));
        level.sendParticles(PINK, to.x, to.y, to.z, 30, 0.5D, 0.5D, 0.5D, 0.0D);
        level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.5F, 1.5F);
    }

    private static Vec3 dragonPoint(Dragon d, double t) {
        Vec3 line = d.to().subtract(d.from());
        Vec3 side = new Vec3(-line.z, 0.0D, line.x).normalize();
        double wave = Math.sin(t * Math.PI * 3.0D) * 0.7D;
        return d.from().add(line.scale(t)).add(side.scale(wave)).add(0.0D, Math.sin(t * Math.PI) * 0.9D, 0.0D);
    }

    private static void drawDragon(Dragon d) {
        ServerLevel level = d.level();
        for (int i = 0; i <= 22; i++) { // corpo com espinhos
            double t = i / 26.0D;
            Vec3 q = dragonPoint(d, t);
            dot(level, i < 8 ? PINK : PINK_DARK, q);
            if (i % 4 == 0) {
                dot(level, PINK, q.add(0.0D, 0.3D, 0.0D));
            }
        }
        Vec3 h = dragonPoint(d, 1.0D);
        Vec3 forward = h.subtract(dragonPoint(d, 0.92D)).normalize();
        Vec3 side = new Vec3(-forward.z, 0.0D, forward.x).normalize();
        level.sendParticles(PINK_DARK, h.x, h.y, h.z, 6, 0.15D, 0.12D, 0.15D, 0.0D);
        for (int wing = -1; wing <= 1; wing += 2) {
            for (int i = 1; i <= 4; i++) { // chifres e mandíbula aberta
                dot(level, PINK, h.add(side.scale(wing * (0.15D + i * 0.1D))).subtract(forward.scale(i * 0.14D)).add(0.0D, i * 0.17D, 0.0D));
                dot(level, PINK_DARK, h.add(forward.scale(i * 0.15D)).add(0.0D, wing * i * 0.09D, 0.0D));
            }
            dot(level, EYE, h.add(side.scale(wing * 0.2D)).add(0.0D, 0.15D, 0.0D));
        }
    }

    // ------------------------------------------------------ ninja, belo, monge

    public static void smoke(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        level.sendParticles(GREEN_HEAD, p.getX(), p.getY() + 1.0D, p.getZ(), 90, 0.7D, 0.8D, 0.7D, 0.0D);
        level.sendParticles(GREEN_DARK, p.getX(), p.getY() + 0.8D, p.getZ(), 60, 0.9D, 0.6D, 0.9D, 0.0D);
        level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    private static final DustParticleOptions WALL = dust(0.02F, 0.02F, 0.04F, 3.2F); // grande: some aos poucos, em 1 a 6 s
    private static final double WALL_HALF = 2.5D;

    /** Belo: um pedaço da muralha preta de 5 blocos de largura, entre duas alturas. É só visual. */
    public static void beloWall(ServerLevel level, Vec3 base, float yaw, double from, double to) {
        double sin = Math.sin(Math.toRadians(yaw));
        double cos = Math.cos(Math.toRadians(yaw));
        int rows = Math.max(1, (int) Math.ceil((to - from) / 0.4D));
        for (int row = 1; row <= rows; row++) {
            double y = from + (to - from) * row / rows;
            for (double x = -WALL_HALF + 0.2D; x < WALL_HALF; x += 0.42D) {
                level.sendParticles(WALL, base.x + cos * x, y, base.z + sin * x, 1, 0.05D, 0.08D, 0.05D, 0.0D);
            }
        }
    }

    /** Nuvem verde e marrom atrás do jogador. */
    public static void monk(ServerPlayer p) {
        double yaw = Math.toRadians(p.getYRot());
        double x = p.getX() + Math.sin(yaw) * 0.5D;
        double z = p.getZ() - Math.cos(yaw) * 0.5D;
        p.serverLevel().sendParticles(GREEN_TAIL, x, p.getY() + 0.7D, z, 6, 0.2D, 0.2D, 0.2D, 0.0D);
        p.serverLevel().sendParticles(BROWN, x, p.getY() + 0.6D, z, 6, 0.2D, 0.2D, 0.2D, 0.0D);
    }

    // ---------------------------------------------------------------- gotham

    /** "O Rei" entrou no peito do jogador. */
    public static void kingEnter(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double y = p.getY() + p.getBbHeight() * 0.68D;
        level.sendParticles(ParticleTypes.FLASH, p.getX(), y, p.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), y, p.getZ(), 60, 0.15D, 0.2D, 0.15D, 0.12D);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.defaultBlockState()),
                p.getX(), y, p.getZ(), 30, 0.2D, 0.25D, 0.2D, 0.1D);
        level.playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.2F);
        level.playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    /** Usou a Auréola Divina: círculo de luz amarela descendo sobre a cabeça. */
    public static void haloEnter(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double y = p.getY() + p.getBbHeight();
        for (int i = 0; i < 24; i++) {
            double turn = i * Math.PI / 12.0D;
            for (int ring = 0; ring < 3; ring++) {
                double r = 0.45D + ring * 0.35D;
                level.sendParticles(GOLD, p.getX() + Math.cos(turn) * r, y + 0.2D + ring * 0.45D, p.getZ() + Math.sin(turn) * r,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), y + 0.3D, p.getZ(), 40, 0.3D, 0.3D, 0.3D, 0.08D);
        level.playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.5F);
        level.playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Usou a Máscara de Pedra: os espinhos dela saem em volta da cabeça, com sangue e pedaços de pedra. */
    public static void maskEnter(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double y = p.getEyeY();
        for (int i = 0; i < 8; i++) {
            double turn = i * Math.PI / 4.0D;
            for (int k = 0; k < 6; k++) {
                double r = 0.4D + k * 0.16D;
                level.sendParticles(k > 3 ? RED : PURPLE_DARK, p.getX() + Math.cos(turn) * r, y + Math.sin(k * 0.6D) * 0.3D, p.getZ() + Math.sin(turn) * r,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), p.getX(), y, p.getZ(), 40, 0.25D, 0.25D, 0.25D, 0.1D);
        level.sendParticles(RED, p.getX(), y - 0.4D, p.getZ(), 40, 0.35D, 0.5D, 0.35D, 0.0D);
        level.playSound(null, p, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6F, 1.5F);
        level.playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.5F);
    }

    /** Pedaços do chão e poeira saindo da base da torre. */
    public static void rookDust(ServerLevel level, RookEntity rook) {
        Vec3 p = rook.position().add(rook.direction().scale(0.9D));
        BlockState ground = level.getBlockState(rook.getOnPos());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), p.x, p.y + 0.1D, p.z, 10, 0.7D, 0.1D, 0.7D, 0.15D);
        }
        level.sendParticles(ParticleTypes.POOF, p.x, p.y + 0.15D, p.z, 3, 0.8D, 0.1D, 0.8D, 0.03D);
    }

    /** A torre bateu: explosão só visual e sonora, com pedaços de quartzo voando. */
    public static void rookCrash(ServerLevel level, Vec3 p) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1.2D, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.defaultBlockState()),
                p.x, p.y + 1.5D, p.z, 200, 0.9D, 1.2D, 0.9D, 0.3D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.0D, p.z, 40, 0.9D, 0.9D, 0.9D, 0.08D);
        level.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.8F);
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
        DRAGONS.removeIf(d -> {
            if (d.level() != level) {
                return false;
            }
            long age = now - d.start();
            if (age >= 12) {
                return true;
            }
            if (age % 3 == 0) {
                drawDragon(d);
            }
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
