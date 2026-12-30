package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.SecondPacket;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ULT da v37: Segundo Lugar. 20 segundos vendo, em vermelho, onde a bola vai cair. O passe durante o modo vai para o aliado
 * mais LONGE com a bola invisível o caminho inteiro (BallEntity.startGhost), e acaba com o modo na hora.
 */
public final class SecondSkill {
    private static final int MODE_TICKS = 20 * 20;
    private static final double PASS_RANGE = 100.0D;
    private static final double SLOWER = 1.5D; // quantas vezes o tempo de um passe normal

    private static final DustParticleOptions ROSE = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.32F), 1.5F);

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Set<UUID> SHOWN = new HashSet<>(); // quem recebeu o aviso de ligado e ainda não o de desligado

    static boolean active(UUID id, long now) {
        Long until = UNTIL.get(id);
        return until != null && now < until;
    }

    static boolean cast(ServerPlayer p) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.second_on");
        p.serverLevel().sendParticles(SkillFx.BLACK, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().sendParticles(ROSE, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.6D, 0.8D, 0.6D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.7F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.0F);
        show(p);
        return true;
    }

    /** General Divino, ou usou o passe: acaba na hora. */
    static void cancel(ServerPlayer p) {
        forget(p.getUUID());
        hide(p);
    }

    /** Saiu do servidor ou morreu. Se ele ainda estiver aqui, o próximo tick apaga tudo na tela dele. */
    static void forget(UUID id) {
        UNTIL.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        if (UNTIL.isEmpty() && SHOWN.isEmpty()) {
            return;
        }
        if (!active(p.getUUID(), now) || !p.isAlive()) {
            UNTIL.remove(p.getUUID());
            hide(p);
            return;
        }
        if (now % 3L == 0L) {
            show(p);
        }
        if (now % 2L == 0L && !p.isSpectator() && !p.isInvisible()) {
            SkillFx.back(p, SkillFx.BLACK);
            SkillFx.body(p, ROSE);
            SkillFx.feet(p, ROSE);
        }
    }

    private static void show(ServerPlayer p) {
        SHOWN.add(p.getUUID());
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new SecondPacket(true, EgoistSkill.landing(p)));
    }

    private static void hide(ServerPlayer p) {
        if (SHOWN.remove(p.getUUID())) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new SecondPacket(false, null));
        }
    }

    /** Devolve false se for um passe normal (modo desligado ou nenhum aliado que consiga receber). */
    static boolean pass(ServerPlayer p, BallEntity ball) {
        if (!active(p.getUUID(), p.level().getGameTime())) {
            return false;
        }
        LivingEntity ally = farthest(p);
        if (ally == null) {
            return false;
        }
        cancel(p);
        Vec3 way = ally.position().subtract(ball.position());
        int ticks = (int) Math.ceil(FootballManager.passTicks(way) * SLOWER);
        ball.startGhost(p, ally, Math.max(0.6D, way.horizontalDistance() / ticks), ticks * 2 + 60);
        FootballManager.msg(p, "message.futebol.second_pass", ally.getDisplayName());
        FootballManager.animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8F, 0.7F);
        return true;
    }

    @Nullable
    private static LivingEntity farthest(ServerPlayer p) {
        LivingEntity best = null;
        double bestDist = 0.0D;
        for (LivingEntity other : FootballManager.footballers(p.serverLevel())) {
            double d = other.distanceToSqr(p);
            if (d > bestDist && d <= PASS_RANGE * PASS_RANGE && FootballManager.isAlly(p, other)
                    && (FootballManager.hasBoots(other) || Keeper.isAny(other))) {
                bestDist = d;
                best = other;
            }
        }
        return best;
    }

    private SecondSkill() {}
}
