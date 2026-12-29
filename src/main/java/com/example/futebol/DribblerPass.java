package com.example.futebol;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Passe do Monstro dos Dribles em voo. Quem guarda é a bola: qualquer chute, roubo, defesa ou gol acaba com ele. */
final class DribblerPass {
    static final double SPEED = 2.15D;           // blocos por tick: o goleiro em pé ainda alcança (Keeper.MAX_SPEED)
    private static final float DAMAGE = 4.0F;    // 2 corações, como a Carta Coringa
    private static final int MAX_TICKS = 60;
    private static final int SAFE_TICKS = 3;     // para o monstro: o rival só intercepta depois de ela sair de perto do pé

    private final UUID passer;
    @Nullable private final UUID target;         // quem recebe, ou null se é o monstro
    @Nullable private final Vec3 monster;
    private final boolean returning;             // o monstro está devolvendo: não fere
    private final Set<UUID> hit = new HashSet<>();
    private int age;

    private DribblerPass(UUID passer, @Nullable UUID target, @Nullable Vec3 monster, boolean returning) {
        this.passer = passer;
        this.target = target;
        this.monster = monster;
        this.returning = returning;
    }

    static DribblerPass toAlly(ServerPlayer passer, ServerPlayer ally) {
        return new DribblerPass(passer.getUUID(), ally.getUUID(), null, false);
    }

    static DribblerPass toMonster(ServerPlayer passer, Vec3 monster) {
        return new DribblerPass(passer.getUUID(), null, monster, false);
    }

    static DribblerPass back(ServerPlayer passer) {
        return new DribblerPass(passer.getUUID(), passer.getUUID(), null, true);
    }

    /** No passe para um aliado, nenhum adversário toma a bola no caminho. */
    boolean lockedFor(ServerPlayer thief) {
        ServerPlayer owner = thief.server.getPlayerList().getPlayer(passer);
        return monster == null && !returning && owner != null && owner != thief && !Teams.sameTeam(owner, thief);
    }

    /** Um tick do voo, reto e sem cair, em passos curtos para não pular ninguém. */
    void tick(ServerLevel level, BallEntity ball) {
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(passer);
        ServerPlayer receiver = target == null ? null : level.getServer().getPlayerList().getPlayer(target);
        if (++age > MAX_TICKS || (monster == null && !canReceive(level, owner, receiver))) {
            ball.endDribblerPass(ball.getDeltaMovement().scale(0.4D));
            return;
        }
        Vec3 from = ball.position();
        Vec3 goal = receiver != null ? receiver.position() : monster;
        Vec3 to = goal.add(0.0D, 0.05D, 0.0D).subtract(from);
        double dist = to.length();
        double run = Math.min(SPEED, dist);
        int steps = Math.max(1, Mth.ceil(run / 0.4D));
        Vec3 step = dist < 1.0E-4D ? Vec3.ZERO : to.scale(run / dist / steps);
        ball.setDeltaMovement(step.scale(steps));
        for (int i = 0; i < steps; i++) {
            Vec3 before = ball.position();
            ball.move(MoverType.SELF, step);
            Vec3 moved = ball.position().subtract(before);
            if (Math.abs(moved.x - step.x) > 1.0E-5D || Math.abs(moved.z - step.z) > 1.0E-5D) {
                if (!level.noCollision(ball, ball.getBoundingBox().move(step.x, 1.05D, step.z))) { // parede: o passe acaba ali
                    ball.endDribblerPass(new Vec3(-step.x, 0.0D, -step.z));
                    return;
                }
                ball.setPos(ball.getX() + step.x, ball.getY() + 1.05D, ball.getZ() + step.z); // degrau de 1 bloco
            }
            if (ball.keeperCatch(SPEED) || ball.checkGoal(level)) {
                return;
            }
            if (touchRivals(level, ball, owner)) {
                return;
            }
            double dx = goal.x - ball.getX();
            double dz = goal.z - ball.getZ();
            if (dx * dx + dz * dz < 0.8D && Math.abs(goal.y - ball.getY()) < 2.0D) {
                trail(level, from, ball.position());
                arrive(level, ball, receiver);
                return;
            }
        }
        trail(level, from, ball.position());
    }

    private boolean canReceive(ServerLevel level, @Nullable ServerPlayer owner, @Nullable ServerPlayer receiver) {
        return receiver != null && receiver.isAlive() && !receiver.isSpectator() && receiver.level() == level
                && (returning || owner == null || Teams.sameTeam(owner, receiver));
    }

    /** Dano, uma vez em cada adversário. Devolve true se um deles ficou com a bola (só no passe para o monstro). */
    private boolean touchRivals(ServerLevel level, BallEntity ball, @Nullable ServerPlayer owner) {
        if (owner == null) {
            return false;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, ball.getBoundingBox().inflate(0.45D))) {
            if (e == owner || !e.isAlive() || e.isSpectator() || Teams.sameTeam(owner, e)) {
                continue;
            }
            if (!returning && hit.add(e.getUUID())) {
                e.hurt(level.damageSources().playerAttack(owner), DAMAGE);
                level.sendParticles(SkillFx.ORANGE, e.getX(), e.getY() + 0.9D, e.getZ(), 20, 0.35D, 0.5D, 0.35D, 0.0D);
                level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            if ((monster != null || returning) && age > SAFE_TICKS && e instanceof ServerPlayer rival && rival.isAlive()
                    && FootballManager.hasBoots(rival)) {
                ball.stolenBy(rival);
                level.playSound(null, rival.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
                return true;
            }
        }
        return false;
    }

    private void arrive(ServerLevel level, BallEntity ball, @Nullable ServerPlayer receiver) {
        if (monster != null) {
            DribblerSkill.monsterKick(level, ball, passer, monster);
        } else if (receiver != null && FootballManager.hasBoots(receiver)) {
            ball.stolenBy(receiver);
            level.playSound(null, receiver.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.8F, 1.3F);
        } else { // sem chuteiras: ela para no pé
            ball.endDribblerPass(Vec3.ZERO);
        }
    }

    private static void trail(ServerLevel level, Vec3 from, Vec3 to) {
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / 0.6D));
        for (int i = 0; i < steps; i++) {
            Vec3 q = from.lerp(to, i / (double) steps);
            level.sendParticles(SkillFx.ORANGE, q.x, q.y + 0.3D, q.z, 3, 0.1D, 0.1D, 0.1D, 0.0D);
        }
    }
}