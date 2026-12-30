package com.example.futebol;

import com.example.futebol.network.DemonPacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** ULT da v30: Demônio Traiçoeiro. Em até 15 s, UMA de duas: chute com a bola invisível ou passe alto e curvo que protege o aliado. */
public final class DemonSkill {
    private static final int MODE_TICKS = 15 * 20;
    private static final int HIDDEN_TICKS = 4 * 20;
    private static final int SAFE_TICKS = 3 * 20;   // tela rosada e imunidade a carrinho de quem recebeu
    private static final double PASS_RANGE = 60.0D;

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Map<UUID, Long> SAFE_UNTIL = new HashMap<>(); // aliado que recebeu o passe

    // ---------------------------------------------------------------- estado

    static boolean active(UUID id, long now) {
        Long until = UNTIL.get(id);
        return until != null && now < until;
    }

    /** Recebeu o passe do Demônio há menos de 3 s: carrinho não tira a bola dele. */
    static boolean safe(UUID id, long now) {
        Long until = SAFE_UNTIL.get(id);
        return until != null && now < until;
    }

    static boolean cast(ServerPlayer p) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.demon_on");
        p.serverLevel().sendParticles(SkillFx.PINK_DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 1.0F, 0.6F);
        return true;
    }

    /** General Divino: acaba na hora com o modo em andamento, e também com a proteção que ele recebeu. */
    static void cancel(ServerPlayer p) {
        if (safe(p.getUUID(), p.level().getGameTime())) {
            screen(p, 0);
        }
        forget(p.getUUID());
    }

    /** Saiu do servidor ou morreu. */
    static void forget(UUID id) {
        UNTIL.remove(id);
        SAFE_UNTIL.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        if (!UNTIL.isEmpty() && !active(p.getUUID(), now)) {
            UNTIL.remove(p.getUUID());
        }
        if (!SAFE_UNTIL.isEmpty() && !safe(p.getUUID(), now)) {
            SAFE_UNTIL.remove(p.getUUID());
        }
    }

    // ----------------------------------------------------------------- chute

    /** Chamado logo depois do launch de qualquer chute, antes dos efeitos dele: gasta o modo e some com a bola. */
    static void kicked(ServerPlayer p, BallEntity ball) {
        if (!active(p.getUUID(), p.level().getGameTime())) {
            return;
        }
        UNTIL.remove(p.getUUID());
        ball.hide(HIDDEN_TICKS);
        face(p);
        FootballManager.msg(p, "message.futebol.demon_kick");
    }

    // ----------------------------------------------------------------- passe

    /** Devolve false se for um passe normal (modo desligado ou nenhum aliado que consiga receber). */
    static boolean pass(ServerPlayer p, BallEntity ball) {
        if (!active(p.getUUID(), p.level().getGameTime())) {
            return false;
        }
        LivingEntity ally = null;
        double best = PASS_RANGE * PASS_RANGE;
        for (LivingEntity other : FootballManager.footballers(p.serverLevel())) {
            double d = other.distanceToSqr(p);
            if (d <= best && FootballManager.isAlly(p, other) && (FootballManager.hasBoots(other) || Keeper.isAny(other))) {
                best = d;
                ally = other;
            }
        }
        if (ally == null) {
            return false;
        }
        UNTIL.remove(p.getUUID());
        throwCurved(p, ball, ally);
        face(p);
        FootballManager.msg(p, "message.futebol.demon_pass", ally.getDisplayName());
        FootballManager.animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.8F, 1.0F);
        return true;
    }

    /** Escolhe o lado e a altura da curva: a primeira que não bate em nada no caminho. Sem nenhuma livre, vale a mais bonita. */
    private static void throwCurved(ServerPlayer p, BallEntity ball, LivingEntity ally) {
        Vec3 way = ally.position().subtract(ball.position());
        double dist = way.horizontalDistance();
        double yaw = Math.toRadians(p.getYRot());
        Vec3 side = dist < 0.1D ? new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)) : new Vec3(-way.z / dist, 0.0D, way.x / dist);
        if (p.getRandom().nextBoolean()) {
            side = side.scale(-1.0D);
        }
        double bulge = Mth.clamp(dist * 0.22D, 1.0D, 7.0D); // quanto ela abre para o lado no meio do caminho
        int high = (int) Math.round(Math.max(26.0D + dist * 0.3D, 10.0D * Math.sqrt(Math.max(way.y, 0.0D))));
        ball.startDemon(p, ally);
        for (int ticks : new int[]{high, high * 3 / 4, high / 2}) {
            for (int s = 1; s >= -1; s -= 2) {
                ball.aimDemon(ally, side.scale(-s * 8.0D * bulge / (ticks * ticks)), ticks);
                List<Vec3> path = ball.path(ticks);
                if (path.get(path.size() - 1).distanceToSqr(ally.position()) < 1.0D) {
                    return;
                }
            }
        }
        ball.aimDemon(ally, side.scale(-8.0D * bulge / (high * high)), high);
    }

    /** Velocidade para cair em "way" depois de "ticks" com a bola sendo puxada por "pull" o tempo todo. Repete a conta de BallEntity.physics. */
    static Vec3 aim(Vec3 way, Vec3 pull, int ticks) {
        double air = FutebolConfig.BALL_AIR_DRAG.get();
        double speed = 0.0D;
        double drift = 0.0D; // quanto a curva desloca a bola até lá
        for (int i = 0; i < ticks; i++) {
            speed = (speed + 1.0D) * air;
            drift += speed;
        }
        return Keeper.arc(way.subtract(pull.scale(drift)), ticks);
    }

    /** O caminho que falta até o aliado, num pacote só: quem vê a bola desenha em rosa e amarelo. */
    static void trail(BallEntity ball, List<Vec3> path) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> ball), DemonPacket.path(path));
    }

    /** O aliado dominou (ou agarrou) o passe: 3 s de tela rosada, sem poder tomar carrinho. */
    static void received(LivingEntity ally) {
        SAFE_UNTIL.put(ally.getUUID(), ally.level().getGameTime() + SAFE_TICKS);
        if (ally instanceof ServerPlayer player) {
            screen(player, SAFE_TICKS);
        }
        FootballManager.msg(ally, "message.futebol.demon_received");
        ally.level().playSound(null, ally.blockPosition(), SoundEvents.VEX_AMBIENT, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    // --------------------------------------------------------------- efeitos

    private static void screen(ServerPlayer p, int ticks) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), DemonPacket.screen(ticks));
    }

    /** O rosto do demônio na cabeça dele. Invisível (Ninja) ele não aparece, como os outros efeitos. */
    private static void face(ServerPlayer p) {
        if (!p.isInvisible()) {
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), DemonPacket.face(p.getId()));
        }
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    private DemonSkill() {}
}
