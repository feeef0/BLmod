package com.example.futebol;

import com.example.futebol.network.MagicHandPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ULT da v36: Umber, personagem secreto dos Óculos Aurudo. 30 segundos de óculos no rosto e Velocidade I.
 * De goleiro, cada R durante o modo é uma Mão Mágica: agarra a bola que está perto de um gol e traz até ele (BallEntity.tickGrab).
 */
public final class UmberSkill {
    static final int MODE_TICKS = 30 * 20;
    static final int HANDS = 3;                  // Mãos Mágicas por uso da ULT
    static final int GRAB_TICKS = 12;            // da mão agarrar até a bola chegar nele
    static final int GRAB_HOLD = 4;              // destes, quantos ela fica parada sendo agarrada
    private static final int GOAL_REACH = 4;     // blocos em X e em Z até um bloco de gol; em Y tanto faz

    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.6F, 0.1F, 0.95F), 1.5F);

    private static final Map<UUID, Mode> MODES = new HashMap<>();
    private static final Map<UUID, Pull> PULLS = new HashMap<>(); // uma bola de cada vez

    private static final class Mode {
        final long until;
        final MobEffectInstance speed;
        int used;

        Mode(long until, MobEffectInstance speed) {
            this.until = until;
            this.speed = speed;
        }
    }

    private record Pull(BallEntity ball, long until) {}

    // ---------------------------------------------------------------- estado

    static boolean active(UUID id, long now) {
        Mode mode = MODES.get(id);
        return mode != null && now < mode.until;
    }

    static void forget(UUID id) {
        MODES.remove(id);
        letGo(id);
    }

    /** General Divino, ou saiu do servidor: acaba na hora, com a Velocidade junto. */
    static void cancel(ServerPlayer p) {
        endSpeed(p, MODES.get(p.getUUID()));
        forget(p.getUUID());
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        if (!PULLS.isEmpty()) {
            Pull pull = PULLS.get(p.getUUID());
            if (pull != null && (!pull.ball().isGrabbedBy(p.getUUID()) || now > pull.until())) {
                letGo(p.getUUID()); // chegou, ou parou num pedaço do mundo que não anda mais
            }
        }
        Mode mode = MODES.isEmpty() ? null : MODES.get(p.getUUID());
        if (mode != null && (now >= mode.until || !p.isAlive())) {
            endSpeed(p, mode);
            MODES.remove(p.getUUID());
        }
    }

    private static void letGo(UUID id) {
        Pull pull = PULLS.remove(id);
        if (pull != null && pull.ball().isGrabbedBy(id)) {
            pull.ball().dropGrab();
        }
    }

    /** Só tira a Velocidade que veio daqui: a de poção ou de outra skill fica. */
    private static void endSpeed(ServerPlayer p, Mode mode) {
        MobEffectInstance now = mode == null ? null : p.getEffect(MobEffects.MOVEMENT_SPEED);
        if (now != null && now == mode.speed && now.getAmplifier() == 0 && now.getDuration() <= MODE_TICKS) {
            p.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
    }

    // ------------------------------------------------------------------- uso

    static boolean cast(ServerPlayer p) {
        MobEffectInstance speed = new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MODE_TICKS, 0, false, true); // 0 = Velocidade I
        p.addEffect(speed);
        MODES.put(p.getUUID(), new Mode(p.level().getGameTime() + MODE_TICKS, speed));
        FootballManager.msg(p, Keeper.is(p) ? "message.futebol.umber_gloves" : "message.futebol.umber_on");
        burst(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    /** Usou os Óculos Aurudo. */
    static void unlocked(ServerPlayer p) {
        burst(p);
        p.serverLevel().playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    private static void burst(ServerPlayer p) {
        p.serverLevel().sendParticles(PURPLE, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
    }

    /** R de goleiro durante o modo. Sem bola para agarrar não gasta. */
    static void magicHand(ServerPlayer p) {
        UUID id = p.getUUID();
        Mode mode = MODES.get(id);
        if (mode == null || PULLS.containsKey(id)) {
            return;
        }
        if (mode.used >= HANDS) {
            FootballManager.msg(p, "message.futebol.umber_none");
            return;
        }
        if (Keeper.heldBall(p) != null) {
            FootballManager.msg(p, "message.futebol.umber_full");
            return;
        }
        BallEntity ball = target(p);
        if (ball == null) {
            FootballManager.msg(p, "message.futebol.umber_no_ball");
            return;
        }
        mode.used++;
        ball.startGrab(p);
        PULLS.put(id, new Pull(ball, p.level().getGameTime() + GRAB_TICKS + 20));
        MagicHandPacket.send(p, ball, GRAB_TICKS);
        FootballManager.msg(p, "message.futebol.umber_left", HANDS - mode.used);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.8F);
        p.serverLevel().playSound(null, ball.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** A bola mais perto dele entre as que estão perto de um gol, em qualquer lugar do mesmo mundo. */
    private static BallEntity target(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BallEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (BallEntity ball : level.getEntities(ModEntities.BALL.get(), b -> canGrab(p, b))) {
            double d = ball.distanceToSqr(p);
            if (d < bestDist && nearGoal(level, ball.blockPosition())) {
                bestDist = d;
                best = ball;
            }
        }
        return best;
    }

    /** As mesmas proibições das outras skills que roubam a bola (ModeSkills.canGrab), mais o tempo parado. */
    private static boolean canGrab(ServerPlayer p, BallEntity ball) {
        return !ball.isDead() && !ball.isFiery() && !ball.isMagePass() && ball.getHolder() == null && !ball.isProtectedFrom(p)
                && !FootballManager.isMineOrTeammate(p, ball) && !VampireSkill.frozen(ball)
                && p.serverLevel().isPositionEntityTicking(ball.blockPosition());
    }

    private static boolean isGoal(BlockState state) {
        return state.getBlock() instanceof GoalBlock || state.getBlock() instanceof AreaBlock; // redes, Gol Azul e Gol Vermelho
    }

    /** Há um bloco de gol a até 4 blocos em X e em Z? Olha a coluna inteira, pulando os pedaços sem nenhum e os chunks não carregados. */
    private static boolean nearGoal(ServerLevel level, BlockPos at) {
        int x0 = at.getX() - GOAL_REACH;
        int x1 = at.getX() + GOAL_REACH;
        int z0 = at.getZ() - GOAL_REACH;
        int z1 = at.getZ() + GOAL_REACH;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (LevelChunkSection section : chunk.getSections()) {
                    if (section.hasOnlyAir() || !section.maybeHas(UmberSkill::isGoal)) {
                        continue;
                    }
                    for (int x = Math.max(x0, cx << 4); x <= Math.min(x1, (cx << 4) + 15); x++) {
                        for (int z = Math.max(z0, cz << 4); z <= Math.min(z1, (cz << 4) + 15); z++) {
                            for (int y = 0; y < 16; y++) {
                                if (isGoal(section.getBlockState(x & 15, y, z & 15))) {
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private UmberSkill() {}
}