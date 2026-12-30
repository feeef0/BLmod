package com.example.futebol;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** ULT da v37: Deus Velocista. 30 segundos de Velocidade VII; passar por um adversário com a bola já toma a bola dele. */
public final class SpeedsterSkill {
    private static final int MODE_TICKS = 30 * 20;
    private static final int LEVEL = 6;            // 6 = Velocidade VII
    private static final int STEAL_COOLDOWN = 20;  // entre um roubo e outro, como o Leopardo

    private static final DustParticleOptions FIRE = new DustParticleOptions(new Vector3f(1.0F, 0.6F, 0.05F), 1.8F);

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Long> STEAL_CD = new HashMap<>();

    static boolean active(UUID id, long now) {
        Long until = UNTIL.get(id);
        return until != null && now < until;
    }

    static boolean cast(ServerPlayer p) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        LAST.put(p.getUUID(), p.position());
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MODE_TICKS, LEVEL, false, true));
        FootballManager.msg(p, "message.futebol.speedster_on");
        p.serverLevel().sendParticles(FIRE, p.getX(), p.getY() + 1.0D, p.getZ(), 50, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.3D, p.getZ(), 40, 0.3D, 0.2D, 0.3D, 0.08D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.7F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.5F, 0.6F);
        return true;
    }

    /** General Divino, ou saiu do servidor: acaba na hora, com a Velocidade junto. */
    static void cancel(ServerPlayer p) {
        MobEffectInstance speed = UNTIL.containsKey(p.getUUID()) ? p.getEffect(MobEffects.MOVEMENT_SPEED) : null;
        if (speed != null && speed.getAmplifier() == LEVEL) {
            p.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
        forget(p.getUUID());
    }

    static void forget(UUID id) {
        UNTIL.remove(id);
        LAST.remove(id);
        STEAL_CD.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (UNTIL.isEmpty() || !UNTIL.containsKey(id)) {
            return;
        }
        if (!active(id, now) || !p.isAlive()) {
            cancel(p);
            return;
        }
        Vec3 at = p.position();
        Vec3 last = LAST.put(id, at);
        if (p.isSpectator()) {
            return;
        }
        boolean moving = last != null && last.distanceToSqr(at) > 0.01D;
        if (!p.isInvisible() && (moving || now % 4L == 0L)) {
            SkillFx.feet(p, FIRE);
            SkillFx.back(p, FIRE);
            p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.1D, p.getZ(), moving ? 3 : 1, 0.15D, 0.05D, 0.15D, 0.01D);
        }
        if (!p.isPassenger() && FootballManager.hasBoots(p)) {
            steal(p, last == null || last.distanceToSqr(at) > 16.0D ? at : last); // foi teleportado: o caminho não conta
        }
    }

    /** Toma a bola de todo adversário por quem ele passar, contando o caminho entre dois ticks. */
    private static void steal(ServerPlayer p, Vec3 last) {
        AABB body = p.getBoundingBox();
        AABB swept = body.minmax(body.move(last.subtract(p.position()))).inflate(0.5D, 0.0D, 0.5D);
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, swept.inflate(1.5D))) {
            LivingEntity owner = FootballManager.footballer(p.serverLevel(), ball.getController());
            if (owner == null || owner == p || ball.isDead() || ball.getHolder() != null || Teams.sameTeam(p, owner) || ball.isProtectedFrom(p)
                    || !(swept.intersects(owner.getBoundingBox()) || swept.intersects(ball.getBoundingBox()))
                    || !FootballManager.ready(STEAL_CD, p, STEAL_COOLDOWN)) {
                continue;
            }
            ball.stolenBy(p);
            FootballManager.msg(p, "message.futebol.speedster_steal", owner.getDisplayName());
            FootballManager.msg(owner, "message.futebol.speedster_lost", p.getDisplayName());
            p.serverLevel().sendParticles(ParticleTypes.FLAME, ball.getX(), ball.getY() + 0.3D, ball.getZ(), 15, 0.2D, 0.2D, 0.2D, 0.06D);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 1.5F);
            return;
        }
    }

    private SpeedsterSkill() {}
}
