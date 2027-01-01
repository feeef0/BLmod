package com.example.futebol;

import com.example.futebol.network.EgoPacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v38: EGO. Passiva: vê o personagem de cada jogador em cima da cabeça dele (desenhado em client.EgoVision).
 * ULT: troca o personagem de quem ele está olhando por um sorteado, que já chega com a ULT cheia.
 */
public final class EgoSkill {
    private static final double ULT_RANGE = 30.0D;
    private static final double RANGE = 96.0D;
    private static final int CHECK = 5;   // de quantos em quantos ticks confere se algo mudou
    private static final int REPEAT = 20; // e repete mesmo igual: o cliente apaga sozinho se parar de receber

    private static final DustParticleOptions BABY_BLUE = new DustParticleOptions(new Vector3f(0.54F, 0.81F, 0.94F), 1.5F);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1.0F, 1.0F, 1.0F), 1.2F);

    private static final Map<UUID, int[]> SENT = new HashMap<>();     // último aviso de cada EGO: ids e, depois, personagens
    private static final Map<UUID, String> BENCHED = new HashMap<>(); // em quem acabou de usar: vai na fala

    static boolean cast(ServerPlayer p) {
        ServerPlayer target = FootballManager.lookTarget(p, ULT_RANGE);
        if (target == null) {
            FootballManager.msg(p, "message.futebol.no_target");
            return false;
        }
        FootballSkill before = FootballManager.skill(target);
        java.util.Set<FootballSkill> no = Ranked.forbidden(target); // no ranqueado, nem banido nem de outro jogador
        FootballSkill skill = Rarity.rollWithout(p.getRandom(), s -> s == before || no.contains(s));
        FootballManager.assign(target, skill, 100.0F);
        BENCHED.put(p.getUUID(), target.getScoreboardName());
        Component name = Component.translatable(skill.key());
        FootballManager.msg(target, "message.futebol.ego_swapped", name);
        FootballManager.msg(p, "message.futebol.ego_swap", target.getDisplayName(), name);
        burst(target);
        return true;
    }

    /** Nick de quem ele acabou de mandar para o banco. Só vale uma vez. */
    static String takeBenched(ServerPlayer p) {
        String name = BENCHED.remove(p.getUUID());
        return name == null ? "" : name;
    }

    /** Espiral azul bebê e branca subindo em volta do alvo. */
    private static void burst(ServerPlayer target) {
        ServerLevel level = target.serverLevel();
        for (int i = 0; i < 36; i++) {
            double turn = i * Math.PI / 6.0D;
            level.sendParticles(i % 2 == 0 ? BABY_BLUE : WHITE, target.getX() + Math.cos(turn) * 0.8D, target.getY() + 0.1D + i * 0.06D,
                    target.getZ() + Math.sin(turn) * 0.8D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 1.0D, target.getZ(), 12, 0.2D, 0.4D, 0.2D, 0.08D);
        level.playSound(null, target.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.2F, 1.3F);
        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.7F);
    }

    /** Saiu do servidor. */
    static void forget(UUID id) {
        SENT.remove(id);
        BENCHED.remove(id);
    }

    // --------------------------------------------------------------- passiva

    /** Chamado todo tick de cada jogador, por FootballManager.tick. Só o EGO escolhido vê: o Camaleão que copiou, não. O Chefe também vê sempre, e o Melhor do Mundo durante o fluxo. */
    static void tick(ServerPlayer p, long now) {
        if (now % CHECK != 0L) {
            return;
        }
        FootballSkill own = FootballManager.skill(p);
        boolean sees = own == FootballSkill.EGO || (own == FootballSkill.BOSS && !MasterSkills.blocked(p.getUUID())) || MasterSkills.best(p.getUUID(), now);
        if (!sees || !p.isAlive()) {
            if (SENT.remove(p.getUUID()) != null) {
                send(p, new EgoPacket(false, new int[0], new int[0]));
            }
            return;
        }
        int[] ids = new int[p.serverLevel().players().size()];
        int[] skills = new int[ids.length];
        int n = 0;
        for (ServerPlayer other : p.serverLevel().players()) {
            FootballSkill skill = FootballManager.skill(other);
            if (other != p && skill != null && other.isAlive() && !other.isSpectator() && !other.isInvisible() && other.distanceToSqr(p) <= RANGE * RANGE) {
                ids[n] = other.getId(); // o Ninja invisível continua escondido
                skills[n++] = skill.ordinal();
            }
        }
        int[] all = Arrays.copyOf(ids, n * 2);
        System.arraycopy(skills, 0, all, n, n);
        if (!Arrays.equals(all, SENT.put(p.getUUID(), all)) || now % REPEAT == 0L) {
            send(p, new EgoPacket(true, Arrays.copyOf(ids, n), Arrays.copyOf(skills, n)));
        }
    }

    private static void send(ServerPlayer p, EgoPacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    private EgoSkill() {}
}