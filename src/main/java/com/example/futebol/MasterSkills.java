package com.example.futebol;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Os "Mestres" da v41 que têm um fluxo com duração: Melhor do Mundo, Perfect Body e O Dançarino. O Chefe está em BossSkill.
 * Aqui também fica o bloqueio de todos eles no ranqueado.
 */
public final class MasterSkills {
    private static final int FLOW_TICKS = 30 * 20;
    private static final int DANCE_TICKS = 35 * 20;   // a música tem exatamente isto
    private static final int STUN_TICKS = 30;         // 1,5 segundo dançando sem querer
    private static final int STUN_AGAIN = 20;         // e mais um para conseguir sair de perto dele
    private static final int CHARGE_TICKS = 10;       // o cliente repete o aviso a cada 4 ticks enquanto carrega
    private static final int EXTRA_HEALTH = 8;        // 4 corações: Vida Extra II
    private static final double BODY_KICK = 1.35D;

    private static final DustParticleOptions ICE = new DustParticleOptions(new Vector3f(0.91F, 0.97F, 1.0F), 1.1F);
    static final DustParticleOptions LIGHT_BLUE = new DustParticleOptions(new Vector3f(0.36F, 0.88F, 1.0F), 1.1F);
    private static final DustParticleOptions MAGENTA = new DustParticleOptions(new Vector3f(1.0F, 0.31F, 0.88F), 1.1F);

    private static final Map<UUID, Long> BEST = new HashMap<>();
    private static final Map<UUID, Long> CHARGING = new HashMap<>();
    private static final Map<UUID, Long> BODY = new HashMap<>();
    private static final Map<UUID, Long> DANCER = new HashMap<>();
    private static final Map<UUID, Long> STUNNED = new HashMap<>();
    private static final Set<UUID> BLOCKED = new HashSet<>(); // no campo de um ranqueado: Mestre não vale

    private static boolean on(Map<UUID, Long> map, UUID id, long now) {
        Long until = map.get(id);
        return until != null && now < until;
    }

    static boolean best(UUID id, long now) {
        return on(BEST, id, now);
    }

    static boolean body(UUID id, long now) {
        return on(BODY, id, now);
    }

    static boolean dancer(UUID id, long now) {
        return on(DANCER, id, now);
    }

    static boolean anyDancer() {
        return !DANCER.isEmpty();
    }

    /** Tentou roubar do Dançarino e está dançando, sem poder fazer nada. */
    static boolean stunned(UUID id, long now) {
        return on(STUNNED, id, now);
    }

    /** Não pode agir: parado no tempo pelo Deus Vampiro ou dançando por causa do Dançarino. */
    static boolean held(Entity e) {
        return VampireSkill.frozen(e) || (!STUNNED.isEmpty() && !e.level().isClientSide && stunned(e.getUUID(), e.level().getGameTime()));
    }

    /** Ninguém tira a bola do pé dele: o Dançarino o fluxo inteiro, o Melhor do Mundo só enquanto carrega o chute. */
    static boolean unstealable(UUID owner, long now) {
        return dancer(owner, now) || (best(owner, now) && on(CHARGING, owner, now));
    }

    // ------------------------------------------------------------------ ULTs

    static boolean castBest(ServerPlayer p) {
        BEST.put(p.getUUID(), p.level().getGameTime() + FLOW_TICKS);
        p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, FLOW_TICKS, EXTRA_HEALTH / 4 - 1, false, false, true));
        p.heal(EXTRA_HEALTH);
        start(p, FLOW_TICKS, "message.futebol.best_on", ICE, SoundEvents.BEACON_ACTIVATE, 1.5F);
        return true;
    }

    static boolean castBody(ServerPlayer p) {
        BODY.put(p.getUUID(), p.level().getGameTime() + FLOW_TICKS);
        start(p, FLOW_TICKS, "message.futebol.body_on", LIGHT_BLUE, SoundEvents.BEACON_POWER_SELECT, 1.3F);
        return true;
    }

    private static void start(ServerPlayer p, int ticks, String message, DustParticleOptions color, SoundEvent sound, float pitch) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, false, true)); // 1 = Velocidade II
        FootballManager.msg(p, message);
        burst(p, color);
        p.serverLevel().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }

    /** A música e a dança são do cliente (client.DanceClient), pelo aviso de aparência. */
    static boolean castDancer(ServerPlayer p) {
        DANCER.put(p.getUUID(), p.level().getGameTime() + DANCE_TICKS);
        FootballManager.msg(p, "message.futebol.dancer_on");
        burst(p, MAGENTA);
        FootballManager.refreshFx(p);
        return true;
    }

    private static void burst(ServerPlayer p, DustParticleOptions color) {
        p.serverLevel().sendParticles(color, p.getX(), p.getY() + 1.0D, p.getZ(), 60, 0.6D, 0.7D, 0.6D, 0.0D);
    }

    /** Gol, General Divino ou troca de personagem. */
    static void cancel(ServerPlayer p) {
        UUID id = p.getUUID();
        boolean best = BEST.remove(id) != null;
        if (BODY.remove(id) != null | best) {
            p.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
        if (best) {
            p.removeEffect(MobEffects.HEALTH_BOOST);
        }
        CHARGING.remove(id);
        if (DANCER.remove(id) != null) {
            FootballManager.refreshFx(p); // a música para na hora
        }
    }

    /** Morreu ou saiu do servidor. */
    static void forget(UUID id) {
        BEST.remove(id);
        BODY.remove(id);
        DANCER.remove(id);
        CHARGING.remove(id);
        STUNNED.remove(id);
        BLOCKED.remove(id);
    }

    // ------------------------------------------------------------- no campo

    /** O cliente está segurando o chute. */
    public static void charging(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (best(p.getUUID(), now) && FootballManager.hasBoots(p) && !held(p)) {
            CHARGING.put(p.getUUID(), now + CHARGE_TICKS);
        }
    }

    /** Chutou: acabou a preparação. */
    static void kicked(ServerPlayer p) {
        CHARGING.remove(p.getUUID());
    }

    static double kick(ServerPlayer p, long now) {
        return body(p.getUUID(), now) ? BODY_KICK : 1.0D;
    }

    /** O ladrão encostou ou deu carrinho no Dançarino: dança 1,5 segundo. Devolve true se o dono da bola é mesmo o Dançarino. */
    static boolean trip(ServerPlayer owner, ServerPlayer thief) {
        long now = owner.level().getGameTime();
        if (!dancer(owner.getUUID(), now)) {
            return false;
        }
        Long last = STUNNED.get(thief.getUUID());
        if (last != null && now < last + STUN_AGAIN) {
            return true;
        }
        STUNNED.put(thief.getUUID(), now + STUN_TICKS);
        thief.setDeltaMovement(0.0D, Math.min(0.0D, thief.getDeltaMovement().y), 0.0D);
        thief.hurtMarked = true;
        FootballManager.refreshFx(thief);
        FootballManager.msg(thief, "message.futebol.danced", owner.getDisplayName());
        burst(thief, MAGENTA);
        owner.serverLevel().playSound(null, thief.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
        return true;
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (now % 20L == 0L) {
            block(p, now);
        }
        Long stun = STUNNED.get(id);
        if (stun != null && now >= stun) {
            if (now == stun) {
                FootballManager.refreshFx(p); // solta na hora, sem esperar o próximo aviso
            }
            if (now >= stun + STUN_AGAIN) {
                STUNNED.remove(id);
            }
        }
        if (!p.isAlive()) {
            return;
        }
        boolean best = flowing(BEST, id, now);
        boolean body = flowing(BODY, id, now);
        boolean dancer = flowing(DANCER, id, now);
        if (now % 3L != 0L || p.isInvisible() || p.isSpectator() || !(best || body || dancer || stunned(id, now))) {
            return;
        }
        if (best || body) {
            p.serverLevel().sendParticles(best ? ICE : LIGHT_BLUE, p.getX(), p.getY() + 0.9D, p.getZ(), 3, 0.35D, 0.5D, 0.35D, 0.0D);
        }
        if (dancer || stunned(id, now)) { // com quantidade 0, o primeiro número é a cor da nota
            p.serverLevel().sendParticles(ParticleTypes.NOTE, p.getX() + p.getRandom().nextDouble() - 0.5D, p.getY() + 2.1D,
                    p.getZ() + p.getRandom().nextDouble() - 0.5D, 0, p.getRandom().nextDouble(), 0.0D, 0.0D, 1.0D);
            p.serverLevel().sendParticles(MAGENTA, p.getX(), p.getY() + 0.2D, p.getZ(), 2, 0.4D, 0.1D, 0.4D, 0.0D);
        }
    }

    private static boolean flowing(Map<UUID, Long> map, UUID id, long now) {
        if (!map.containsKey(id)) {
            return false;
        }
        if (on(map, id, now)) {
            return true;
        }
        map.remove(id);
        return false;
    }

    // ------------------------------------------------------------- ranqueado

    /** Entrou no campo de um ranqueado com um Mestre escolhido antes: a ULT e a passiva não funcionam lá. */
    private static void block(ServerPlayer p, long now) {
        if (!Ranked.noMasters(p)) {
            BLOCKED.remove(p.getUUID());
            return;
        }
        BLOCKED.add(p.getUUID());
        UUID id = p.getUUID();
        if (best(id, now) || body(id, now) || dancer(id, now) || BossSkill.copied(id, now)) {
            FootballManager.cancelUlt(p);
        }
    }

    static boolean blocked(UUID id) {
        return BLOCKED.contains(id);
    }

    static boolean is(FootballSkill skill) {
        return Rarity.MASTER.skills.contains(skill);
    }

    private MasterSkills() {}
}