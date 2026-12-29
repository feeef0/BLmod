package com.example.futebol;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** ULTs da v28, todas um "modo" de 30 segundos: Zumbi, Gênio Preguiçoso e Ghoul. */
public final class ModeSkills {
    private static final int MODE_TICKS = 30 * 20;
    private static final double ZONE = 1.5D;             // metade do lado da zona 3x3 do Zumbi
    private static final double GHOUL_REACH = 3.0D;
    private static final int GHOUL_COOLDOWN = 20;        // entre um roubo e outro, para dar tempo de reagir

    private static final DustParticleOptions KAGUNE_BASE = new DustParticleOptions(new Vector3f(0.45F, 0.0F, 0.03F), 1.3F);
    private static final DustParticleOptions KAGUNE_TIP = new DustParticleOptions(new Vector3f(0.95F, 0.05F, 0.1F), 0.9F);

    private static final Map<UUID, Long> ZOMBIE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> GENIUS_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> GHOUL_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> GHOUL_CD = new HashMap<>();

    // ---------------------------------------------------------------- estado

    private static boolean on(Map<UUID, Long> map, UUID id, long now) {
        Long until = map.get(id);
        return until != null && now < until;
    }

    static boolean zombieActive(UUID id, long now) {
        return on(ZOMBIE_UNTIL, id, now);
    }

    static boolean geniusActive(UUID id, long now) {
        return on(GENIUS_UNTIL, id, now);
    }

    static boolean ghoulActive(UUID id, long now) {
        return on(GHOUL_UNTIL, id, now);
    }

    static void forget(UUID id) {
        ZOMBIE_UNTIL.remove(id);
        GENIUS_UNTIL.remove(id);
        GHOUL_UNTIL.remove(id);
        GHOUL_CD.remove(id);
    }

    /** General Divino: acaba na hora com o modo em andamento. */
    static void cancel(ServerPlayer p) {
        if (ghoulActive(p.getUUID(), p.level().getGameTime())) {
            p.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
        forget(p.getUUID());
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (running(ZOMBIE_UNTIL, p, id, now)) {
            tickZombie(p, now);
        }
        if (running(GENIUS_UNTIL, p, id, now) && now % 4L == 0L && !p.isInvisible()) {
            p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 2.1D, p.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.2D);
        }
        if (running(GHOUL_UNTIL, p, id, now)) {
            tickGhoul(p, now);
        }
    }

    private static boolean running(Map<UUID, Long> map, ServerPlayer p, UUID id, long now) {
        if (map.isEmpty()) {
            return false;
        }
        Long until = map.get(id);
        if (until == null) {
            return false;
        }
        if (now >= until) {
            map.remove(id);
            return false;
        }
        return p.isAlive() && !p.isSpectator();
    }

    // ----------------------------------------------------------------- zumbi

    static boolean castZombie(ServerPlayer p) {
        ZOMBIE_UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.zombie_on");
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.4D, p.getZ(), 50, 0.8D, 0.3D, 0.8D, 0.02D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.5F, 0.7F);
        return true;
    }

    /** A zona 3x3 anda com ele: fumaça preta e almas em cada bloco dela, e Lentidão II para o adversário que pisar. */
    private static void tickZombie(ServerPlayer p, long now) {
        ServerLevel level = p.serverLevel();
        if (now % 4L == 0L) {
            RandomSource random = p.getRandom();
            BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SOUL_SAND.defaultBlockState());
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    double px = p.getX() + x + random.nextDouble() - 0.5D;
                    double pz = p.getZ() + z + random.nextDouble() - 0.5D;
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, px, p.getY() + 0.1D, pz, 1, 0.1D, 0.05D, 0.1D, 0.005D);
                    if (random.nextInt(4) == 0) {
                        level.sendParticles(ParticleTypes.SOUL, px, p.getY() + 0.1D, pz, 1, 0.1D, 0.05D, 0.1D, 0.02D);
                    } else if (random.nextInt(3) == 0) {
                        level.sendParticles(sand, px, p.getY() + 0.05D, pz, 2, 0.2D, 0.0D, 0.2D, 0.0D);
                    }
                }
            }
        }
        if (now % 5L != 0L) {
            return;
        }
        for (ServerPlayer other : level.players()) {
            double reach = ZONE + other.getBbWidth() / 2.0D; // basta uma parte dele estar dentro
            if (other == p || Math.abs(other.getX() - p.getX()) > reach || Math.abs(other.getZ() - p.getZ()) > reach
                    || Math.abs(other.getY() - p.getY()) > 1.5D || !other.isAlive() || other.isSpectator() || Teams.sameTeam(p, other)) {
                continue;
            }
            other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, true)); // 1 = Lentidão II; some logo que ele sai
        }
    }

    // ----------------------------------------------------- gênio preguiçoso

    static boolean castGenius(ServerPlayer p) {
        GENIUS_UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.genius_on");
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.5D, p.getZ(), 60, 0.5D, 0.6D, 0.5D, 0.5D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
        return true;
    }

    static boolean anyGenius() {
        return !GENIUS_UNTIL.isEmpty();
    }

    /** A bola está no ar e ao alcance dele: da altura do joelho até onde ele alcançaria de cabeça. */
    static boolean geniusReaches(ServerPlayer p, BallEntity ball) {
        double dx = ball.getX() - p.getX();
        double dz = ball.getZ() - p.getZ();
        double height = ball.getY() + ball.getBbHeight() / 2.0D - p.getY();
        return dx * dx + dz * dz <= 2.25D && height >= 0.6D && height <= 3.2D
                && geniusActive(p.getUUID(), p.level().getGameTime())
                && p.isAlive() && !p.isSpectator() && !p.isPassenger() && FootballManager.hasBoots(p);
    }

    /** Dominou a bola aérea: 1 segundo de Velocidade III. */
    static void geniusTrap(ServerPlayer p, Vec3 from) {
        ServerLevel level = p.serverLevel();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20, 2, false, true));
        FootballManager.msg(p, "message.futebol.genius_trap");
        level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 0.3D, from.z, 12, 0.15D, 0.15D, 0.15D, 0.05D);
        level.playSound(null, p.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.PLAYERS, 1.2F, 0.8F);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.5F);
    }

    // ----------------------------------------------------------------- ghoul

    static boolean castGhoul(ServerPlayer p) {
        GHOUL_UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MODE_TICKS, 1, false, true)); // 1 = Velocidade II
        FootballManager.msg(p, "message.futebol.ghoul_on");
        p.serverLevel().sendParticles(SkillFx.RED, p.getX(), p.getY() + 1.1D, p.getZ(), 60, 0.6D, 0.6D, 0.6D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.5F, 0.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_TENDRIL_CLICKS, SoundSource.PLAYERS, 1.5F, 0.7F);
        return true;
    }

    /** Pontos de controle das curvas, em blocos: para o lado, altura e para trás. Os de cima e os de baixo. */
    private static final double[][] UPPER = {{0.1D, 1.25D, 0.2D}, {0.6D, 1.6D, 1.1D}, {1.6D, 2.9D, 0.8D}, {1.3D, 2.6D, -0.4D}};
    private static final double[][] LOWER = {{0.1D, 0.95D, 0.2D}, {0.8D, 0.8D, 1.0D}, {1.9D, 1.3D, 0.6D}, {1.4D, 1.0D, -0.6D}};
    private static final int POINTS = 9;

    /** As kagunes: quatro tentáculos só de partículas, que saem das costas, abrem para os lados e balançam. */
    private static void tentacles(ServerPlayer p, long now) {
        ServerLevel level = p.serverLevel();
        double yaw = Math.toRadians(p.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        for (int i = 0; i < 4; i++) {
            double[][] c = i < 2 ? UPPER : LOWER;
            double side = i % 2 == 0 ? 1.0D : -1.0D;
            double phase = now * 0.15D + i * 1.7D;
            for (int k = 0; k < POINTS; k++) {
                double t = k / (POINTS - 1.0D);
                double u = 1.0D - t;
                double[] w = {u * u * u, 3.0D * u * u * t, 3.0D * u * t * t, t * t * t};
                double x = 0.0D;
                double y = Math.cos(phase * 0.8D + t * 3.0D) * 0.2D * t;
                double back = Math.sin(phase + t * 2.5D) * 0.2D * t; // a ponta balança mais que a base
                for (int q = 0; q < 4; q++) {
                    x += c[q][0] * side * w[q];
                    y += c[q][1] * w[q];
                    back += c[q][2] * w[q];
                }
                level.sendParticles(k < POINTS / 2 ? KAGUNE_BASE : KAGUNE_TIP, p.getX() + cos * x + sin * back, p.getY() + y,
                        p.getZ() + sin * x - cos * back, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    /** Os tentáculos puxam sozinhos a bola que estiver a até 3 blocos. */
    private static void tickGhoul(ServerPlayer p, long now) {
        if (now % 3L == 0L && !p.isInvisible()) {
            tentacles(p, now);
        }
        if (p.isPassenger() || !FootballManager.hasBoots(p)) {
            return;
        }
        Long last = GHOUL_CD.get(p.getUUID());
        if (last != null && now - last < GHOUL_COOLDOWN) {
            return;
        }
        ServerLevel level = p.serverLevel();
        Vec3 center = p.position().add(0.0D, 0.9D, 0.0D);
        for (BallEntity ball : level.getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(GHOUL_REACH))) {
            if (ball.position().distanceToSqr(center) > GHOUL_REACH * GHOUL_REACH || !canGrab(p, ball)) {
                continue;
            }
            Vec3 from = ball.position();
            ball.stolenBy(p);
            GHOUL_CD.put(p.getUUID(), now);
            for (int i = 0; i < 10; i++) { // o rastro do tentáculo até a bola
                Vec3 q = center.lerp(from, i / 9.0D);
                level.sendParticles(SkillFx.RED, q.x, q.y + 0.2D, q.z, 2, 0.06D, 0.06D, 0.06D, 0.0D);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 0.6F);
            level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 0.7F);
            return;
        }
    }

    private static boolean canGrab(ServerPlayer p, BallEntity ball) {
        if (ball.isDead() || ball.isFiery() || ball.isPassenger() || ball.isMagePass() || ball.getHolder() != null // na mão do goleiro não dá
                || ball.isProtectedFrom(p) || FootballManager.isMineOrTeammate(p, ball)) {
            return false;
        }
        UUID last = ball.getLastToucher();
        if (ball.getController() != null || last == null) {
            return true;
        }
        if (last.equals(p.getUUID())) {
            return false; // ele mesmo chutou, passou ou largou
        }
        ServerPlayer kicker = p.server.getPlayerList().getPlayer(last);
        return kicker == null || !Teams.sameTeam(p, kicker) || ball.getDeltaMovement().lengthSqr() < 0.06D; // não corta passe nem chute do próprio time
    }

    private ModeSkills() {}
}
