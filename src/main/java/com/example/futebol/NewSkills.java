package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** ULTs da v27: Carta Coringa, Guardião, Mago e General Divino. Os ganchos ficam em FootballManager e BallEntity. */
public final class NewSkills {
    private static final int MODE_TICKS = 30 * 20;       // Coringa e Guardião
    private static final int JOKER_COOLDOWN = 20;
    private static final int JOKER_DASH_TICKS = 8;
    private static final int JOKER_DASHES = 2;           // investidas por uso da ULT
    private static final double JOKER_SPEED = 1.1D;
    private static final float JOKER_DAMAGE = 4.0F;      // 2 corações
    private static final double JOKER_KNOCKBACK = 1.1D;
    private static final double JOKER_GOAL_RANGE = 20.0D;
    private static final int MAGE_PASS_TICKS = 10 * 20;
    private static final int MAGE_SHOT_TICKS = 5 * 20;
    private static final double MAGE_RANGE = 60.0D;
    private static final double GENERAL_RANGE = 30.0D;
    private static final double GUARD_REACH = 4.0D;      // em X e em Z, cada eixo por si
    private static final double GUARD_HEIGHT = 30.0D;    // acima dos pés
    private static final double GUARD_MAX_SPEED = 4.6D;  // a mesma do goleiro na postura defensiva (Keeper)
    private static final int GUARD_FALL_TICKS = 10 * 20; // limite da descida sem dano

    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.6F, 0.1F, 0.95F), 1.5F);
    private static final DustParticleOptions PURPLE_LIGHT = new DustParticleOptions(new Vector3f(0.8F, 0.45F, 1.0F), 1.2F);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(0.95F, 0.95F, 0.95F), 1.2F);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.1F), 1.5F);

    private static final Map<UUID, Long> JOKER_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> JOKER_USED = new HashMap<>(); // investidas já dadas neste modo
    private static final Map<UUID, Long> JOKER_CD = new HashMap<>();
    private static final Map<UUID, Dash> JOKER_DASH = new HashMap<>();
    private static final Map<UUID, Long> GUARDIAN_UNTIL = new HashMap<>();
    private static final Set<UUID> GUARDIAN_JUMP = new HashSet<>();      // o Super Salto dele veio da ULT
    private static final Map<UUID, Long> GUARDIAN_FALL = new HashMap<>(); // descendo depois de pegar a bola no alto
    private static final Map<UUID, Mark> MAGE_MARK = new HashMap<>();    // mago -> aliado marcado
    private static final Map<UUID, Long> SUPER_SHOT = new HashMap<>();   // aliado que recebeu o passe do mago

    /** Investida do Coringa em andamento. */
    private static final class Dash {
        final long end;
        final Vec3 dir;
        final Set<UUID> hit = new HashSet<>();
        AABB last;

        Dash(long end, Vec3 dir, AABB last) {
            this.end = end;
            this.dir = dir;
            this.last = last;
        }
    }


    private record Mark(UUID ally, long until) {}

    // ---------------------------------------------------------------- estado

    private static boolean on(Map<UUID, Long> map, UUID id, long now) {
        Long until = map.get(id);
        return until != null && now < until;
    }

    static boolean jokerActive(UUID id, long now) {
        return on(JOKER_UNTIL, id, now);
    }

    static boolean guardianActive(UUID id, long now) {
        return on(GUARDIAN_UNTIL, id, now);
    }


    /** Descendo depois de pegar a bola no alto: sem dano de queda até pousar, mesmo que o modo acabe no caminho. */
    static boolean guardianFalling(UUID id) {
        return GUARDIAN_FALL.containsKey(id);
    }

    static boolean mageActive(UUID id, long now) {
        Mark mark = MAGE_MARK.get(id);
        return mark != null && now < mark.until();
    }

    /** Quem este Mago marcou, ou null. */
    static UUID mageAlly(UUID mage) {
        Mark mark = MAGE_MARK.get(mage);
        return mark == null ? null : mark.ally();
    }

    /** Um Mago está usando a ULT nele: marcado para receber o passe, ou já com o super chute dele. */
    static boolean mageTarget(UUID id, long now) {
        return on(SUPER_SHOT, id, now) || MAGE_MARK.values().stream().anyMatch(m -> m.ally().equals(id) && now < m.until());
    }

    /** Recebeu o passe do Mago e a skill dele é o Imperador: ninguém tira a bola do pé dele. */
    static boolean mageLocked(ServerPlayer owner, long now) {
        return on(SUPER_SHOT, owner.getUUID(), now) && FootballManager.skill(owner) == FootballSkill.EMPEROR;
    }

    static void forget(UUID id) {
        JOKER_UNTIL.remove(id);
        JOKER_CD.remove(id);
        JOKER_USED.remove(id);
        JOKER_DASH.remove(id);
        GUARDIAN_UNTIL.remove(id);
        GUARDIAN_JUMP.remove(id);
        GUARDIAN_FALL.remove(id);
        MAGE_MARK.remove(id);
        SUPER_SHOT.remove(id);
    }

    /** Acaba na hora com tudo o que estas ULTs estão fazendo no jogador. */
    static void cancel(ServerPlayer p) {
        endGuardianJump(p);
        Long fall = GUARDIAN_FALL.get(p.getUUID());
        forget(p.getUUID());
        if (fall != null) {
            GUARDIAN_FALL.put(p.getUUID(), fall); // o General corta a ULT, mas não derruba ninguém lá de cima
        }
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (!JOKER_UNTIL.isEmpty() || !JOKER_DASH.isEmpty()) {
            tickJoker(p, id, now);
        }
        if (!GUARDIAN_UNTIL.isEmpty()) {
            tickGuardian(p, id, now);
        }
        if (!GUARDIAN_FALL.isEmpty()) {
            tickGuardianFall(p, id, now);
        }
        if (!MAGE_MARK.isEmpty()) {
            tickMage(p, id, now);
        }
        Long shot = SUPER_SHOT.isEmpty() ? null : SUPER_SHOT.get(id);
        if (shot != null) {
            if (now >= shot) {
                SUPER_SHOT.remove(id);
            } else if (now % 2L == 0L && !p.isSpectator()) {
                SkillFx.back(p, PURPLE);
                SkillFx.feet(p, PURPLE_LIGHT);
            }
        }
    }

    // --------------------------------------------------------------- coringa

    static boolean castJoker(ServerPlayer p) {
        JOKER_USED.remove(p.getUUID());
        JOKER_UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.joker_on");
        p.serverLevel().sendParticles(WHITE, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().sendParticles(SkillFx.RED, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    /** A até 20 blocos de um Gol Azul ou Vermelho (o bloco do goleiro) ou de uma Rede dessas cores: o chute dele sai mais forte. */
    static boolean nearGoal(ServerPlayer p) {
        return DribblerSkill.nearestBlock(p.serverLevel(), p.position(), JOKER_GOAL_RANGE, state -> state.getBlock() instanceof AreaBlock
                || (state.getBlock() instanceof GoalBlock net && net.color() != null)) != null;
    }

    /** R durante o modo: investida curta para onde ele olha. Depois da segunda o modo acaba e a barra volta a carregar. */
    static void jokerDash(ServerPlayer p) {
        UUID id = p.getUUID();
        int used = JOKER_USED.getOrDefault(id, 0);
        if (used >= JOKER_DASHES || FootballManager.isMoving(id) || p.isPassenger() || !FootballManager.ready(JOKER_CD, p, JOKER_COOLDOWN)) {
            return;
        }
        Vec3 dir = FootballManager.direction(p, 1, 0);
        JOKER_USED.put(id, ++used);
        if (used >= JOKER_DASHES) {
            JOKER_UNTIL.put(id, p.level().getGameTime() + JOKER_DASH_TICKS);
        } else {
            FootballManager.msg(p, "message.futebol.joker_left", JOKER_DASHES - used);
        }
        JOKER_DASH.put(id, new Dash(p.level().getGameTime() + JOKER_DASH_TICKS, dir, p.getBoundingBox()));
        p.setDeltaMovement(dir.x * JOKER_SPEED, Math.max(p.getDeltaMovement().y, 0.1D), dir.z * JOKER_SPEED);
        p.hurtMarked = true;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    private static void tickJoker(ServerPlayer p, UUID id, long now) {
        Long until = JOKER_UNTIL.get(id);
        if (until != null) {
            if (now >= until) {
                JOKER_UNTIL.remove(id);
            } else if (now % 3L == 0L && !p.isSpectator() && !p.isInvisible()) {
                SkillFx.body(p, now % 2L == 0L ? SkillFx.RED : WHITE);
            }
        }
        Dash dash = JOKER_DASH.get(id);
        if (dash == null) {
            return;
        }
        if (now > dash.end || !p.isAlive() || p.isSpectator()) {
            JOKER_DASH.remove(id);
            return;
        }
        AABB body = p.getBoundingBox();
        if (body.getCenter().distanceToSqr(dash.last.getCenter()) > 16.0D) { // foi teleportado (gol, partida): acabou
            JOKER_DASH.remove(id);
            return;
        }
        AABB swept = body.minmax(dash.last).inflate(0.4D, 0.2D, 0.4D); // inclui o caminho entre dois ticks
        dash.last = body;
        ServerLevel level = p.serverLevel();
        SkillFx.feet(p, SkillFx.RED);
        SkillFx.feet(p, WHITE);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, swept)) {
            if (e == p || !e.isAlive() || e.isSpectator() || Teams.sameTeam(p, e) || !dash.hit.add(e.getUUID())) {
                continue;
            }
            e.hurt(level.damageSources().playerAttack(p), JOKER_DAMAGE);
            if (!e.isPassenger()) {
                e.setDeltaMovement(dash.dir.x * JOKER_KNOCKBACK, 0.4D, dash.dir.z * JOKER_KNOCKBACK);
                e.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + 1.0D, e.getZ(), 15, 0.3D, 0.4D, 0.3D, 0.2D);
            level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.9F);
        }
    }

    // -------------------------------------------------------------- guardião

    static boolean castGuardian(ServerPlayer p) {
        GUARDIAN_UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, Keeper.is(p) ? "message.futebol.guardian_gloves" : "message.futebol.guardian_jump");
        p.serverLevel().sendParticles(GOLD, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.7D, 0.5D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.7F);
        return true;
    }

    private static void endGuardianJump(ServerPlayer p) {
        if (GUARDIAN_JUMP.remove(p.getUUID())) {
            p.removeEffect(MobEffects.JUMP);
        }
    }

    private static void tickGuardian(ServerPlayer p, UUID id, long now) {
        Long until = GUARDIAN_UNTIL.get(id);
        if (until == null) {
            return;
        }
        if (now >= until) {
            endGuardianJump(p);
            GUARDIAN_UNTIL.remove(id);
            return;
        }
        if (!p.isAlive() || p.isSpectator()) {
            return;
        }
        if (now % 4L == 0L && !p.isInvisible()) {
            SkillFx.back(p, GOLD);
        }
        if (Keeper.is(p)) {
            endGuardianJump(p);
            guard(p, now);
        } else if (!p.hasEffect(MobEffects.JUMP)) {
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, (int) (until - now), 1, false, false, true)); // 1 = Super Salto II
            GUARDIAN_JUMP.add(id);
        }
    }

    private static void tickGuardianFall(ServerPlayer p, UUID id, long now) {
        Long until = GUARDIAN_FALL.get(id);
        if (until == null) {
            return;
        }
        if (now >= until || p.onGround() || p.isInWater() || !p.isAlive()) { // guard() marcou que ele saiu do chão
            GUARDIAN_FALL.remove(id);
        } else if (now % 2L == 0L && !p.isInvisible()) {
            SkillFx.feet(p, GOLD);
        }
    }

    /** De luvas: a bola que vem por cima dele (até 4 blocos em X e em Z, até 30 de altura) é agarrada lá no alto. */
    private static void guard(ServerPlayer p, long now) {
        if (p.isPassenger() || Keeper.heldBall(p) != null) {
            return;
        }
        ServerLevel level = p.serverLevel();
        double side = GUARD_REACH + GUARD_MAX_SPEED + 1.0D; // a bola rápida ainda está fora da zona e a atravessa no próximo tick
        AABB area = new AABB(p.getX() - side, p.getY() - 5.0D, p.getZ() - side,
                p.getX() + side, p.getY() + GUARD_HEIGHT + 6.0D, p.getZ() + side);
        for (BallEntity ball : level.getEntitiesOfClass(BallEntity.class, area)) {
            if (ball.onGround() || ball.getDeltaMovement().length() > GUARD_MAX_SPEED || !ball.canBeCaughtBy(p)
                    || isFromMyTeam(p, ball) || !comesAt(level, p, ball)) {
                continue;
            }
            List<Vec3> next = ball.path(1); // onde ela está e onde vai estar no próximo tick
            Vec3 a = next.get(0);
            Vec3 b = next.get(next.size() - 1);
            int steps = (int) Math.ceil(a.distanceTo(b) / 0.4D) + 1;
            for (int k = 0; k <= steps; k++) {
                Vec3 q = a.lerp(b, k / (double) steps);
                if (touchesNet(level, q, 0.3D, 0.0D, 0.6D)) {
                    break; // daqui para a frente já é gol
                }
                Vec3 spot = overhead(p, q) ? catchSpot(level, p, q) : null;
                if (spot != null) {
                    catchAbove(p, ball, spot, now);
                    return;
                }
            }
        }
    }

    /** Acima da cabeça dele (em pé) e dentro da zona. */
    private static boolean overhead(ServerPlayer p, Vec3 q) {
        double height = q.y - p.getY();
        return height >= p.getDimensions(Pose.STANDING).height && height <= GUARD_HEIGHT
                && Math.abs(q.x - p.getX()) <= GUARD_REACH && Math.abs(q.z - p.getZ()) <= GUARD_REACH;
    }

    /** Vem na direção dele: chegando mais perto, caindo quase reta (dentro da zona cai em cima dele) ou a caminho de uma rede. */
    private static boolean comesAt(ServerLevel level, ServerPlayer p, BallEntity ball) {
        Vec3 v = ball.getDeltaMovement();
        double run = v.horizontalDistance();
        if (v.y < 0.0D && run <= Math.max(0.15D, -v.y * 0.35D)) {
            return true;
        }
        if (run < 0.05D) {
            return false; // subindo reta: espera ela cair
        }
        return v.x * (p.getX() - ball.getX()) + v.z * (p.getZ() - ball.getZ()) > 0.0D || entersNet(level, ball.path(40), 1);
    }

    /** Onde ficam os pés dele para a bola em "q" cair nas mãos, ou null se não couber ou se houver teto ou parede no caminho. */
    private static Vec3 catchSpot(ServerLevel level, ServerPlayer p, Vec3 q) {
        Vec3 feet = q.subtract(BallEntity.handsOf(p, p.getEyePosition(), p.getLookAngle()).subtract(p.position()));
        Vec3 under = new Vec3(q.x, feet.y, q.z);
        for (Vec3 spot : new Vec3[]{feet, under, feet.add(0.0D, -0.9D, 0.0D), under.add(0.0D, -0.9D, 0.0D)}) { // embaixo de um teto: mais baixo
            if (level.noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(spot)) && openWay(level, p, spot)) {
                return spot;
            }
        }
        return null;
    }

    /** Caminho livre da cabeça dele até lá: reto, subindo e indo para o lado, ou o contrário (contorna o travessão). */
    private static boolean openWay(ServerLevel level, ServerPlayer p, Vec3 spot) {
        Vec3 from = p.getEyePosition();
        Vec3 to = spot.add(0.0D, p.getEyeHeight(), 0.0D);
        Vec3 up = new Vec3(from.x, to.y, from.z);
        Vec3 across = new Vec3(to.x, from.y, to.z);
        return clear(level, p, from, to) || (clear(level, p, from, up) && clear(level, p, up, to))
                || (clear(level, p, from, across) && clear(level, p, across, to));
    }

    private static boolean clear(ServerLevel level, ServerPlayer p, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    private static void catchAbove(ServerPlayer p, BallEntity ball, Vec3 spot, long now) {
        ServerLevel level = p.serverLevel();
        Vec3 from = p.position().add(0.0D, 1.0D, 0.0D);
        Vec3 to = spot.add(0.0D, 1.0D, 0.0D);
        p.teleportTo(spot.x, spot.y, spot.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.setOnGround(false); // o cliente só avisa daqui a pouco; até lá a proteção da queda acharia que ele já pousou
        p.hurtMarked = true;
        GUARDIAN_FALL.put(p.getUUID(), now + GUARD_FALL_TICKS);
        ball.caughtInAir(p); // depois do teleporte: a bola vai para as mãos no lugar novo
        FootballManager.msg(p, "message.futebol.guardian_save");
        int dots = Mth.clamp((int) (from.distanceTo(to) * 1.5D), 1, 24); // rastro dourado do chão até lá
        for (int i = 0; i <= dots; i++) {
            Vec3 q = from.lerp(to, i / (double) dots);
            level.sendParticles(GOLD, q.x, q.y, q.z, 2, 0.12D, 0.2D, 0.12D, 0.0D);
        }
        level.sendParticles(ParticleTypes.POOF, from.x, from.y, from.z, 12, 0.3D, 0.5D, 0.3D, 0.02D);
        level.sendParticles(ParticleTypes.CRIT, ball.getX(), ball.getY() + 0.3D, ball.getZ(), 15, 0.25D, 0.25D, 0.25D, 0.25D);
        level.sendParticles(GOLD, to.x, to.y, to.z, 30, 0.5D, 0.6D, 0.5D, 0.0D);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.4F);
        level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.1F);
    }
    private static boolean isFromMyTeam(ServerPlayer p, BallEntity ball) {
        UUID last = ball.getLastToucher();
        if (last == null) {
            return false;
        }
        if (last.equals(p.getUUID())) {
            return true;
        }
        return p.serverLevel().getEntity(last) instanceof LivingEntity kicker && Teams.sameTeam(p, kicker); // jogador ou goleiro NPC
    }

    /** O caminho dela, daqui para a frente, passa por uma rede (ou raspando nela)? */
    private static boolean entersNet(ServerLevel level, List<Vec3> path, int from) {
        for (int i = from; i < path.size(); i++) {
            Vec3 a = path.get(i - 1);
            Vec3 b = path.get(i);
            int steps = (int) Math.ceil(a.distanceTo(b) / 0.6D);
            for (int k = 0; k <= steps; k++) {
                if (touchesNet(level, a.lerp(b, steps == 0 ? 0.0D : k / (double) steps), 0.7D, 0.5D, 0.9D)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean touchesNet(ServerLevel level, Vec3 q, double side, double below, double above) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(q.x - side); x <= Mth.floor(q.x + side); x++) {
            for (int y = Mth.floor(q.y - below); y <= Mth.floor(q.y + above); y++) {
                for (int z = Mth.floor(q.z - side); z <= Mth.floor(q.z + side); z++) {
                    pos.set(x, y, z);
                    if (level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof GoalBlock) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
    // ------------------------------------------------------------------ mago

    static boolean castMage(ServerPlayer p) {
        ServerPlayer ally = null;
        double best = MAGE_RANGE * MAGE_RANGE;
        for (ServerPlayer other : p.serverLevel().players()) { // só quem está de chuteiras consegue receber
            double d = other.distanceToSqr(p);
            if (d <= best && FootballManager.isAlly(p, other) && FootballManager.hasBoots(other)) {
                best = d;
                ally = other;
            }
        }
        if (ally == null) {
            FootballManager.msg(p, "message.futebol.no_ally");
            return false;
        }
        MAGE_MARK.put(p.getUUID(), new Mark(ally.getUUID(), p.level().getGameTime() + MAGE_PASS_TICKS));
        FootballManager.msg(p, "message.futebol.mage_ready", ally.getDisplayName());
        FootballManager.msg(ally, "message.futebol.mage_marked", p.getDisplayName());
        circle(p, 0.0D);
        circle(ally, 0.0D);
        for (ServerPlayer who : new ServerPlayer[]{p, ally}) {
            p.serverLevel().playSound(null, who.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 0.8F, 1.3F);
        }
        return true;
    }

    private static void tickMage(ServerPlayer p, UUID id, long now) {
        Mark mark = MAGE_MARK.get(id);
        if (mark == null) {
            return;
        }
        ServerPlayer ally = p.server.getPlayerList().getPlayer(mark.ally());
        if (now >= mark.until() || !p.isAlive() || ally == null || !FootballManager.isAlly(p, ally) || ally.level() != p.level()) {
            MAGE_MARK.remove(id);
            return;
        }
        if (now % 6L == 0L) {
            circle(p, now * 0.05D);
            circle(ally, now * 0.05D);
        }
    }

    /** Círculo ritualístico no chão: um anel com uma estrela de cinco pontas girando dentro. */
    private static void circle(ServerPlayer p, double turn) {
        ServerLevel level = p.serverLevel();
        double y = p.getY() + 0.06D;
        double radius = 1.3D;
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI / 9.0D;
            level.sendParticles(PURPLE, p.getX() + Math.cos(a) * radius, y, p.getZ() + Math.sin(a) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (int i = 0; i < 5; i++) {
            double a = turn + i * Math.PI * 0.4D;
            double b = turn + (i + 2) * Math.PI * 0.4D;
            for (int k = 0; k < 5; k++) {
                double t = k / 5.0D;
                level.sendParticles(PURPLE_LIGHT, p.getX() + Mth.lerp(t, Math.cos(a), Math.cos(b)) * radius, y,
                        p.getZ() + Mth.lerp(t, Math.sin(a), Math.sin(b)) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    /** Passe com o ritual ativo: a bola vai reta até o aliado marcado. Devolve false se for um passe normal. */
    static boolean magePass(ServerPlayer p, BallEntity ball) {
        Mark mark = MAGE_MARK.get(p.getUUID());
        if (mark == null || p.level().getGameTime() >= mark.until()) {
            return false;
        }
        ServerPlayer ally = p.server.getPlayerList().getPlayer(mark.ally());
        if (ally == null || !FootballManager.isAlly(p, ally) || ally.level() != p.level() || !FootballManager.hasBoots(ally)) {
            return false;
        }
        MAGE_MARK.remove(p.getUUID());
        ball.startMage(p, ally);
        FootballManager.animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.4F);
        return true;
    }

    /** A bola do Mago chegou no pé do aliado. */
    static void mageArrived(ServerPlayer ally) {
        SUPER_SHOT.put(ally.getUUID(), ally.level().getGameTime() + MAGE_SHOT_TICKS);
        FootballManager.msg(ally, "message.futebol.mage_shot");
        ally.serverLevel().sendParticles(PURPLE, ally.getX(), ally.getY() + 0.3D, ally.getZ(), 30, 0.5D, 0.3D, 0.5D, 0.0D);
        ally.serverLevel().playSound(null, ally.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.0F);
    }

    /** Gasta o super chute dado pelo Mago, se ele tiver um. */
    static boolean takeSuperShot(ServerPlayer p) {
        Long until = SUPER_SHOT.remove(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    static void mageTrail(ServerLevel level, Vec3 from, Vec3 to) {
        int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.5D));
        for (int i = 0; i < steps; i++) {
            Vec3 q = from.lerp(to, i / (double) steps);
            level.sendParticles(PURPLE, q.x, q.y + 0.3D, q.z, 2, 0.08D, 0.08D, 0.08D, 0.0D);
        }
    }

    /** Explosão do super chute do Mago: como a do Imperador, só visual, em roxo. */
    static void mageBlast(ServerLevel level, Vec3 p) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 40, 0.5D, 0.4D, 0.5D, 0.2D);
        level.sendParticles(PURPLE, p.x, p.y, p.z, 40, 0.9D, 0.6D, 0.9D, 0.0D);
        level.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.8F, 1.2F);
    }

    // --------------------------------------------------------------- general

    /**
     * General Divino: zera a ULT de quem ele está olhando. Se o alvo estava com a barra cheia ou com a ULT ativa,
     * devolve false: a barra do General continua cheia, como se não tivesse gastado.
     */
    static boolean castGeneral(ServerPlayer p) {
        ServerPlayer target = FootballManager.lookTarget(p, GENERAL_RANGE);
        if (target == null) {
            FootballManager.msg(p, "message.futebol.no_target");
            return false;
        }
        boolean full = FootballManager.hasFullUlt(target);
        FootballManager.cancelUlt(target);
        FootballManager.spinHalo(p);
        FootballManager.msg(target, "message.futebol.general_hit", p.getDisplayName());
        FootballManager.msg(p, full ? "message.futebol.general_refund" : "message.futebol.general_done", target.getDisplayName());
        ServerLevel level = p.serverLevel();
        level.sendParticles(GOLD, target.getX(), target.getY() + 1.0D, target.getZ(), 50, 0.5D, 0.9D, 0.5D, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 2.2D, target.getZ(), 20, 0.4D, 0.1D, 0.4D, 0.02D);
        level.playSound(null, target.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2F, 1.3F);
        level.playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2F, 1.5F);
        return !full;
    }

    private NewSkills() {}
}
