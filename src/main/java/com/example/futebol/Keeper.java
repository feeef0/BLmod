package com.example.futebol;

import com.example.futebol.network.AnimationPacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** O goleiro: quem segura uma luva em cada mão, com ou sem chuteiras. A cor dele é a da luva da mão principal. */
public final class Keeper {
    private static final double MAX_SPEED = 2.2D;       // em pé: bola mais rápida (blocos/tick) passa pelas mãos
    private static final double MAX_SPEED_READY = 4.6D; // na postura defensiva ou mergulhando
    private static final double PASS_RANGE = 80.0D;

    private static final Map<UUID, Long> DIVE_CD = new HashMap<>();
    private static final Map<UUID, Long> DASH_CD = new HashMap<>();
    private static final Map<UUID, Long> PASS_CD = new HashMap<>();
    private static final Map<UUID, BallEntity> HOLDING = new HashMap<>(); // bola na mão de cada goleiro

    // ---------------------------------------------------------------- estado

    public static boolean is(Player p) {
        return p.getMainHandItem().getItem() instanceof GlovesItem && p.getOffhandItem().getItem() instanceof GlovesItem;
    }

    /** Goleiro de qualquer tipo: jogador de luvas ou o NPC. */
    static boolean isAny(Entity e) {
        return e instanceof KeeperNpc || (e instanceof Player p && is(p));
    }

    static boolean isDiving(LivingEntity e) {
        return e instanceof KeeperNpc npc ? npc.isDiving() : FootballManager.isDiving(e.getUUID());
    }

    /** Toca a animação no goleiro, jogador ou NPC. */
    static void animate(LivingEntity e, int type) {
        if (e instanceof ServerPlayer p) {
            FootballManager.animate(p, type);
        } else {
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), new AnimationPacket(e.getId(), type));
        }
    }

    @Nullable
    public static DyeColor color(Player p) {
        return is(p) ? ((GlovesItem) p.getMainHandItem().getItem()).color() : null;
    }

    /** Postura defensiva: agachado com as luvas. */
    public static boolean inStance(Player p) {
        return p.isShiftKeyDown() && !p.getAbilities().flying && !p.isPassenger() && is(p);
    }

    /** A bola que está na mão dele, ou null. */
    @Nullable
    static BallEntity heldBall(LivingEntity p) {
        BallEntity ball = HOLDING.get(p.getUUID());
        if (ball != null && (ball.isRemoved() || ball.level() != p.level() || !p.getUUID().equals(ball.getHolder()))) {
            HOLDING.remove(p.getUUID());
            return null;
        }
        return ball;
    }

    /** Chamado só pela bola, quando entra numa mão ou sai dela. */
    static void setHeld(UUID keeper, @Nullable BallEntity ball) {
        if (ball == null) {
            HOLDING.remove(keeper);
        } else {
            HOLDING.put(keeper, ball);
        }
    }

    static void forget(UUID id) {
        DIVE_CD.remove(id);
        DASH_CD.remove(id);
        PASS_CD.remove(id);
        HOLDING.remove(id);
    }

    // ---------------------------------------------------------------- defesa

    static double maxReach() {
        return Math.max(FutebolConfig.KEEPER_DIVE_REACH.get(),
                Math.max(FutebolConfig.KEEPER_STANCE_REACH.get(), FutebolConfig.KEEPER_REACH.get()));
    }

    /**
     * Distância do corpo do goleiro até a bola se ele conseguir pegá-la agora, ou -1 se não conseguir.
     * Na vertical a distância pesa mais: ele alcança mais para os lados do que para cima.
     */
    static double grab(LivingEntity p, AABB ball, double speed) {
        KeeperNpc npc = p instanceof KeeperNpc k ? k : null;
        boolean diving = isDiving(p);
        boolean ready = diving || (npc != null ? npc.isReady() : inStance((ServerPlayer) p));
        if (speed > (ready ? MAX_SPEED_READY : MAX_SPEED)) {
            return -1.0D;
        }
        double reach = (diving ? FutebolConfig.KEEPER_DIVE_REACH : ready ? FutebolConfig.KEEPER_STANCE_REACH : FutebolConfig.KEEPER_REACH).get();
        if (npc != null) {
            reach *= FutebolConfig.KEEPER_NPC_REACH.get();
        }
        AABB body = p.getBoundingBox();
        double dx = Math.max(0.0D, Math.max(body.minX - ball.maxX, ball.minX - body.maxX));
        double dy = Math.max(0.0D, Math.max(body.minY - ball.maxY, ball.minY - body.maxY)) * 1.6D;
        double dz = Math.max(0.0D, Math.max(body.minZ - ball.maxZ, ball.minZ - body.maxZ));
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return distance <= reach ? distance : -1.0D;
    }

    /** Bola fora: o goleiro daquela cor que estiver em campo, o mais perto e com as mãos livres. */
    @Nullable
    static ServerPlayer nearest(ServerLevel level, Vec3 pos, DyeColor color) {
        ServerPlayer best = null;
        double range = FutebolConfig.OUT_RANGE.get();
        double bestDist = range * range;
        for (ServerPlayer p : level.players()) {
            if (color(p) != color || !p.isAlive() || p.isSpectator() || heldBall(p) != null) {
                continue;
            }
            double d = p.distanceToSqr(pos);
            if (d <= bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    // ------------------------------------------------------------- movimentos

    private static boolean canPlay(ServerPlayer p) {
        return is(p) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !VampireSkill.frozen(p);
    }

    private static boolean canMove(ServerPlayer p) {
        return canPlay(p) && !FootballManager.isMoving(p.getUUID()); // um movimento de cada vez
    }

    /**
     * Defesa (F). No chão é o carrinho de goleiro, para onde ele estiver andando. Com o pulo (ou já no ar) vira
     * mergulho: para a frente ou, com A/D, pulo lateral.
     */
    public static void dive(ServerPlayer p, int forward, int strafe, boolean jump) {
        if (!canMove(p) || !FootballManager.ready(DIVE_CD, p, FutebolConfig.KEEPER_COOLDOWN.get())) {
            return;
        }
        boolean ground = p.onGround();
        boolean air = jump || !ground;
        forward = Mth.clamp(forward, -1, 1);
        strafe = Mth.clamp(strafe, -1, 1);
        if (air && strafe != 0) {
            forward = 0;
        } else if (forward == 0 && strafe == 0) {
            forward = 1;
        }
        Vec3 dir = FootballManager.direction(p, forward, strafe)
                .scale((air ? FutebolConfig.KEEPER_DIVE_SPEED : FutebolConfig.KEEPER_SLIDE_SPEED).get());
        double lift = FutebolConfig.KEEPER_DIVE_LIFT.get();
        double up = !air ? 0.0D : ground ? lift : Math.max(p.getDeltaMovement().y, lift * 0.6D);
        push(p, dir, up);
        FootballManager.startDive(p, FutebolConfig.KEEPER_DIVE_TICKS.get());
        FootballManager.animate(p, forward != 0 ? ClientAnimData.DIVE : strafe > 0 ? ClientAnimData.DIVE_LEFT : ClientAnimData.DIVE_RIGHT);
        p.serverLevel().playSound(null, p.blockPosition(), air ? SoundEvents.PHANTOM_SWOOP : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Reposicionamento (Shift + G + A/D): passo rápido para o lado, sem sair da postura defensiva. */
    static void sidestep(ServerPlayer p, int strafe) {
        if (!canMove(p) || !p.onGround() || !FootballManager.ready(DASH_CD, p, FutebolConfig.KEEPER_COOLDOWN.get())) {
            return;
        }
        push(p, FootballManager.direction(p, 0, strafe).scale(FutebolConfig.KEEPER_DASH_SPEED.get()), 0.1D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    private static void push(ServerPlayer p, Vec3 dir, double up) {
        p.setDeltaMovement(dir.x, up, dir.z);
        p.hurtMarked = true; // manda o impulso para o cliente do jogador
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1D, p.getZ(), 6, 0.2D, 0.05D, 0.2D, 0.02D);
    }

    // ------------------------------------------------------------------ passe

    /** Passe forte por cima (G): para o aliado que ele está olhando ou, se não houver, o mais perto. Sem aliado, chuta para a frente. */
    public static void pass(ServerPlayer p) {
        if (!canPlay(p)) {
            return;
        }
        BallEntity ball = FootballManager.playableBall(p);
        if (ball == null || !FootballManager.ready(PASS_CD, p, 8)) {
            return;
        }
        if (NewSkills.magePass(p, ball)) {
            FootballManager.sync(p);
            return;
        }
        if (DemonSkill.pass(p, ball) || SecondSkill.pass(p, ball)) {
            return;
        }
        LivingEntity ally = receiver(p);
        if (ally == null) {
            FootballManager.msg(p, "message.futebol.no_ally");
        }
        Vec3 target = ally != null ? ally.position() : p.position().add(FootballManager.direction(p, 1, 0).scale(25.0D));
        Vec3 way = target.subtract(ball.position());
        int ticks = (int) Math.round(22.0D + Math.sqrt(way.x * way.x + way.z * way.z) * 0.35D); // tempo no ar
        ball.setOnGround(false); // sem atrito do chão no primeiro tick
        ball.launch(arc(way, ticks).scale(1.0D / FutebolConfig.BALL_SPEED_SCALE.get()), p, false);
        ball.keepAwayFrom(p, ticks);
        FootballManager.animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 0.9F);
    }

    @Nullable
    private static LivingEntity receiver(ServerPlayer p) {
        Vec3 look = FootballManager.direction(p, 1, 0);
        LivingEntity aimed = null;
        double bestDot = 0.82D; // uns 35 graus para cada lado da mira
        for (LivingEntity other : FootballManager.footballers(p.serverLevel())) {
            if (!FootballManager.isAlly(p, other) || other.distanceToSqr(p) > PASS_RANGE * PASS_RANGE) {
                continue;
            }
            double dot = other.position().subtract(p.position()).multiply(1.0D, 0.0D, 1.0D).normalize().dot(look);
            if (dot > bestDot) {
                bestDot = dot;
                aimed = other;
            }
        }
        return aimed != null ? aimed : FootballManager.nearestAlly(p, PASS_RANGE);
    }

    /** Velocidade para a bola fazer um arco e cair em "way" depois de "ticks". Repete a conta de BallEntity.physics. */
    static Vec3 arc(Vec3 way, int ticks) {
        double air = FutebolConfig.BALL_AIR_DRAG.get();
        double drag = 1.0D;
        double run = 0.0D;     // quanto anda por unidade de velocidade inicial
        double up = 1.0D;
        double rise = 0.0D;    // quanto sobe por unidade de velocidade inicial
        double gravity = 0.0D;
        double fall = 0.0D;    // quanto a gravidade puxa para baixo
        for (int i = 0; i < ticks; i++) {
            drag *= air;
            run += drag;
            up *= 0.99D;
            rise += up;
            gravity = (gravity - 0.04D) * 0.99D;
            fall += gravity;
        }
        return new Vec3(way.x / run, (way.y - fall) / rise, way.z / run);
    }

    private Keeper() {}
}
