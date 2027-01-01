package com.example.futebol;

import com.example.futebol.network.EgoistPacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ULT da v31: O Egoista. 40 segundos de fluxo: só ele vê onde a bola vai cair, a hitbox dos jogadores e quanto falta para a ULT de cada um.
 * O chute 10% mais forte está em FootballManager.kick. Os outros só veem peças de quebra-cabeça em volta da cabeça dele (sendFx, 16).
 */
public final class EgoistSkill {
    private static final int MODE_TICKS = 40 * 20;
    private static final double RANGE = 96.0D;

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Set<UUID> SHOWN = new HashSet<>(); // quem recebeu o aviso de ligado e ainda não o de desligado

    static boolean active(UUID id, long now) {
        Long until = UNTIL.get(id);
        return until != null && now < until;
    }

    static boolean cast(ServerPlayer p) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.egoist_on");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.7F);
        show(p);
        return true;
    }

    /** General Divino: acaba na hora. */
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
        boolean best = MasterSkills.best(p.getUUID(), now); // o Melhor do Mundo vê o mesmo
        if (UNTIL.isEmpty() && SHOWN.isEmpty() && !best) {
            return;
        }
        if (!(best || active(p.getUUID(), now)) || !p.isAlive()) {
            UNTIL.remove(p.getUUID());
            hide(p);
        } else if (now % 3L == 0L) {
            show(p);
        }
    }

    /** Manda só para ele. O cliente apaga sozinho se parar de receber. */
    private static void show(ServerPlayer p) {
        int[] ids = new int[p.serverLevel().players().size()];
        int[] left = new int[ids.length];
        int n = 0;
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other != p && other.isAlive() && !other.isSpectator() && !other.isInvisible() && other.distanceToSqr(p) <= RANGE * RANGE) {
                ids[n] = other.getId(); // o Ninja invisível continua escondido
                left[n++] = FootballManager.ultLeft(other);
            }
        }
        SHOWN.add(p.getUUID());
        EgoistPacket packet = new EgoistPacket(true, landing(p), java.util.Arrays.copyOf(ids, n), java.util.Arrays.copyOf(left, n));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    private static void hide(ServerPlayer p) {
        if (SHOWN.remove(p.getUUID())) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new EgoistPacket(false, null, new int[0], new int[0]));
        }
    }

    /** Onde vai cair a bola solta no ar mais próxima dele. A invisível do Demônio continua em segredo. */
    @Nullable
    static Vec3 landing(ServerPlayer p) {
        BallEntity best = null;
        double bestDist = RANGE * RANGE;
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(RANGE))) {
            double d = ball.distanceToSqr(p);
            if (d <= bestDist && !ball.isDead() && !ball.isHidden() && ball.isFree() && !ball.onGround()) {
                bestDist = d;
                best = ball;
            }
        }
        return best == null ? null : best.landing();
    }

    private EgoistSkill() {}
}
