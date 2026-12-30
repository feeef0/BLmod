package com.example.futebol;

import com.example.futebol.network.DribblerPacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * ULT da v30: Monstro dos Dribles. 30 segundos de fluxo: dribla sozinho com aura laranja, passa forte (DribblerPass),
 * vê os aliados brilhando e enxerga um monstro preto que chuta para a rede mais próxima. O monstro é só uma posição
 * aqui no servidor; quem desenha, com partículas, é o cliente dele.
 */
public final class DribblerSkill {
    private static final int MODE_TICKS = 30 * 20;
    private static final int AURA_TICKS = 12;
    private static final double MONSTER_RANGE = 30.0D;
    private static final double MONSTER_NEAR = 10.0D; // onde ele aparece: entre estas duas distâncias
    private static final double MONSTER_FAR = 24.0D;
    private static final double NET_RANGE = 64.0D;    // até onde o monstro procura uma rede
    private static final double AIM = 0.94D;          // uns 20 graus para cada lado da mira
    private static final double AIM_ALONE = 0.82D;    // sem aliado para confundir: uns 35 graus

    private static final Map<UUID, Flow> FLOWS = new HashMap<>();
    private static final Set<UUID> SHOWN = new HashSet<>(); // quem recebeu o aviso de ligado e ainda não o de desligado

    private static final class Flow {
        final long until;
        final Map<UUID, Long> touching = new HashMap<>(); // adversário -> último tick encostado nele
        long auraUntil;
        Vec3 from;                      // onde estava há alguns ticks: dá a direção do empurrãozinho
        Vec3 recent;
        @Nullable Level level;          // mundo em que o monstro está
        @Nullable Vec3 monster;
        long moveAt;

        Flow(long until, Vec3 at) {
            this.until = until;
            this.from = at;
            this.recent = at;
        }
    }

    // ---------------------------------------------------------------- estado

    static boolean active(UUID id, long now) {
        Flow flow = FLOWS.get(id);
        return flow != null && now < flow.until;
    }

    static boolean any() {
        return !FLOWS.isEmpty();
    }

    /** No fluxo: carrinho e trombada viram drible sozinhos. */
    static boolean flowing(ServerPlayer p) {
        return !FLOWS.isEmpty() && active(p.getUUID(), p.level().getGameTime());
    }

    static boolean cast(ServerPlayer p) {
        long now = p.level().getGameTime();
        Flow flow = new Flow(now + MODE_TICKS, p.position());
        FLOWS.put(p.getUUID(), flow);
        FootballManager.msg(p, "message.futebol.dribbler_on");
        aura(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.2F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7F, 1.3F);
        haunt(p, flow, now);
        show(p, flow, Float.NaN);
        return true;
    }

    /** General Divino: acaba na hora com o modo em andamento. */
    static void cancel(ServerPlayer p) {
        forget(p.getUUID());
        hide(p);
    }

    /** Saiu do servidor ou morreu. Se ele ainda estiver aqui, o próximo tick apaga tudo na tela dele. */
    static void forget(UUID id) {
        FLOWS.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        if (FLOWS.isEmpty() && SHOWN.isEmpty()) {
            return;
        }
        Flow flow = FLOWS.get(p.getUUID());
        if (flow == null || now >= flow.until || !p.isAlive()) {
            FLOWS.remove(p.getUUID());
            hide(p);
            return;
        }
        if (now % 4L == 0L) {
            flow.from = flow.recent;
            flow.recent = p.position();
        }
        if (now < flow.auraUntil && !p.isSpectator() && !p.isInvisible()) {
            SkillFx.body(p, SkillFx.ORANGE);
            SkillFx.feet(p, SkillFx.ORANGE);
        }
        boolean moved = false;
        if (now >= flow.moveAt || flow.level != p.level()
                || (flow.monster != null && flow.monster.distanceToSqr(p.position()) > MONSTER_RANGE * MONSTER_RANGE)) {
            haunt(p, flow, now);
            moved = true;
        }
        if (moved || now % 5L == 0L) {
            show(p, flow, Float.NaN);
        }
    }

    /** Manda só para ele: os aliados que brilham e onde está o monstro. O cliente apaga sozinho se parar de receber. */
    private static void show(ServerPlayer p, Flow flow, float kickYaw) {
        int[] allies = FootballManager.footballers(p.serverLevel()).stream().filter(o -> FootballManager.isAlly(p, o)).mapToInt(o -> o.getId()).toArray();
        SHOWN.add(p.getUUID());
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new DribblerPacket(true, allies, flow.monster, kickYaw));
    }

    private static void hide(ServerPlayer p) {
        if (SHOWN.remove(p.getUUID())) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new DribblerPacket(false, new int[0], null, Float.NaN));
        }
    }

    // ---------------------------------------------------------------- drible

    /** Aura laranja por um instante. */
    private static void aura(ServerPlayer p) {
        Flow flow = FLOWS.get(p.getUUID());
        if (flow == null) {
            return;
        }
        flow.auraUntil = p.level().getGameTime() + AURA_TICKS;
        if (!p.isInvisible()) {
            p.serverLevel().sendParticles(SkillFx.ORANGE, p.getX(), p.getY() + 0.9D, p.getZ(), 45, 0.45D, 0.6D, 0.45D, 0.0D);
        }
    }

    /** Driblou (sozinho ou com o Q): no fluxo, solta a aura. */
    static void dribbled(ServerPlayer p) {
        if (flowing(p)) {
            aura(p);
        }
    }

    /** Vai escapar de um adversário. No fluxo, devolve onde ele estava há pouco (para o empurrãozinho); fora dele, null. */
    @Nullable
    static Vec3 dodging(ServerPlayer p, ServerPlayer rival) {
        if (!flowing(p)) {
            return null;
        }
        Flow flow = FLOWS.get(p.getUUID());
        flow.touching.put(rival.getUUID(), p.level().getGameTime());
        aura(p);
        return flow.from;
    }

    /** Trombada contra quem está no fluxo: vira drible. Quem continua encostado não dispara outro. */
    static boolean dodgesBump(ServerPlayer owner, ServerPlayer rival) {
        if (!flowing(owner)) {
            return false;
        }
        long now = owner.level().getGameTime();
        Long last = FLOWS.get(owner.getUUID()).touching.put(rival.getUUID(), now);
        if (last == null || now - last > FutebolConfig.DRIBBLE_TICKS.get() + 5) { // durante o drible a trombada nem é conferida
            FootballManager.dodged(owner, rival);
        }
        return true;
    }

    // ----------------------------------------------------------------- passe

    /** Passe no fluxo: para o monstro, se ele estiver na mira, ou forte para o aliado. Devolve false se for um passe normal. */
    static boolean pass(ServerPlayer p, BallEntity ball) {
        if (!flowing(p)) {
            return false;
        }
        Flow flow = FLOWS.get(p.getUUID());
        LivingEntity ally = FootballManager.nearestAlly(p, 60.0D);
        DribblerPass pass;
        Vec3 goal;
        if (aimsAtMonster(p, flow, ally != null)) {
            goal = flow.monster;
            pass = DribblerPass.toMonster(p, goal);
            flow.moveAt = Math.max(flow.moveAt, p.level().getGameTime() + 40L); // espera a bola chegar
        } else if (ally != null) {
            goal = ally.position();
            pass = DribblerPass.toAlly(p, ally);
        } else {
            return false;
        }
        ball.startDribblerPass(p, pass, goal);
        FootballManager.animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.8F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.5F);
        return true;
    }

    /** O monstro está na mira, e mais alinhado que qualquer aliado? A altura da mira não conta. */
    private static boolean aimsAtMonster(ServerPlayer p, Flow flow, boolean hasAlly) {
        if (flow.monster == null || flow.level != p.level()) {
            return false;
        }
        double best = aim(p, flow.monster);
        if (best < (hasAlly ? AIM : AIM_ALONE)) {
            return false;
        }
        for (LivingEntity other : FootballManager.footballers(p.serverLevel())) {
            if (FootballManager.isAlly(p, other) && other.distanceToSqr(p) <= 3600.0D && aim(p, other.position()) >= best) {
                return false;
            }
        }
        return true;
    }

    private static double aim(ServerPlayer p, Vec3 at) {
        return at.subtract(p.position()).multiply(1.0D, 0.0D, 1.0D).normalize().dot(FootballManager.direction(p, 1, 0));
    }

    // --------------------------------------------------------------- monstro

    /** Troca o monstro de lugar. Sem lugar bom, ele some e tenta de novo daqui a 1 segundo. */
    private static void haunt(ServerPlayer p, Flow flow, long now) {
        flow.level = p.level();
        flow.monster = p.isSpectator() ? null : findSpot(p);
        flow.moveAt = now + (flow.monster == null ? 20 : 140 + p.getRandom().nextInt(60)); // 7 a 10 segundos
    }

    @Nullable
    private static Vec3 findSpot(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        RandomSource random = p.getRandom();
        Vec3 hidden = null; // chão firme, mas atrás de alguma coisa: só se não houver melhor
        for (int i = 0; i < 30; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dist = Mth.lerp(random.nextDouble(), MONSTER_NEAR, MONSTER_FAR);
            Vec3 spot = ground(level, Mth.floor(p.getX() + Math.cos(angle) * dist), Mth.floor(p.getY() + 0.01D), Mth.floor(p.getZ() + Math.sin(angle) * dist));
            if (spot == null) {
                continue;
            }
            boolean seen = level.clip(new ClipContext(p.getEyePosition(), spot.add(0.0D, 1.2D, 0.0D),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
            if (seen && level.players().stream().noneMatch(o -> o.distanceToSqr(spot) < 9.0D)) {
                return spot;
            }
            hidden = spot;
        }
        return hidden;
    }

    /** Chão firme com espaço para uma pessoa nesta coluna, o mais perto possível da altura do jogador. */
    @Nullable
    private static Vec3 ground(ServerLevel level, int x, int y, int z) {
        BlockPos column = new BlockPos(x, y, z);
        if (!level.hasChunkAt(column)) {
            return null;
        }
        for (int i = 0; i <= 10; i++) {
            BlockPos feet = column.above(i % 2 == 0 ? -i / 2 : (i + 1) / 2); // 0, 1, -1, 2, -2...
            if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    || level.getBlockState(feet).getBlock() instanceof GoalBlock) {
                continue;
            }
            AABB body = new AABB(x + 0.2D, feet.getY(), z + 0.2D, x + 0.8D, feet.getY() + 1.9D, z + 0.8D);
            if (level.noCollision(body) && !level.containsAnyLiquid(body)) {
                return new Vec3(x + 0.5D, feet.getY(), z + 0.5D);
            }
        }
        return null;
    }

    /** A bola chegou no monstro: ele chuta para a rede mais próxima dele ou, sem nenhuma por perto, devolve. */
    static void monsterKick(ServerLevel level, BallEntity ball, UUID passerId, Vec3 at) {
        ServerPlayer passer = level.getServer().getPlayerList().getPlayer(passerId);
        boolean here = passer != null && passer.isAlive() && !passer.isSpectator() && passer.level() == level;
        BlockPos net = nearestBlock(level, at, NET_RANGE, state -> state.getBlock() instanceof GoalBlock);
        if (net == null && !here) {
            ball.endDribblerPass(Vec3.ZERO);
            return;
        }
        Vec3 goal = net == null ? passer.position() : new Vec3(net.getX() + 0.5D, net.getY() + 0.2D, net.getZ() + 0.5D);
        if (net == null) {
            ball.startDribblerPass(passer, DribblerPass.back(passer), goal);
        } else {
            Vec3 way = goal.subtract(ball.position());
            double dist = way.horizontalDistance();
            int ticks = Math.max(2, (int) Math.round(dist / 1.9D));
            ticks = Math.max(ticks, Mth.ceil(4.2D * Math.sqrt(Math.abs(way.y)))); // rede bem mais alta: sobe com calma
            ball.setOnGround(false); // sem atrito do chão no primeiro tick
            ball.launch(Keeper.arc(way, ticks).scale(1.0D / FutebolConfig.BALL_SPEED_SCALE.get()), passer, false);
        }
        level.playSound(null, ball.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.sendParticles(ParticleTypes.CLOUD, ball.getX(), ball.getY() + 0.2D, ball.getZ(), 6, 0.15D, 0.1D, 0.15D, 0.03D);
        if (!here) {
            return;
        }
        FootballManager.msg(passer, net == null ? "message.futebol.dribbler_back" : "message.futebol.dribbler_kick");
        Flow flow = FLOWS.get(passerId);
        if (flow != null && flowing(passer) && at.equals(flow.monster)) {
            flow.moveAt = level.getGameTime() + 25L; // dá para ver o chute antes de ele sumir
            show(passer, flow, (float) Math.toDegrees(Math.atan2(-(goal.x - at.x), goal.z - at.z)));
        }
    }

    /** Bloco mais próximo que serve, só nos chunks já carregados e nas seções que têm algum. */
    @Nullable
    static BlockPos nearestBlock(ServerLevel level, Vec3 at, double range, Predicate<BlockState> wanted) {
        BlockPos best = null;
        double bestDist = range * range;
        int x0 = SectionPos.blockToSectionCoord(at.x - range);
        int x1 = SectionPos.blockToSectionCoord(at.x + range);
        int z0 = SectionPos.blockToSectionCoord(at.z - range);
        int z1 = SectionPos.blockToSectionCoord(at.z + range);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    if (sections[i].hasOnlyAir() || !sections[i].maybeHas(wanted)) {
                        continue;
                    }
                    int baseY = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
                    for (int k = 0; k < 4096; k++) {
                        int x = k & 15;
                        int y = k >> 8;
                        int z = k >> 4 & 15;
                        if (!wanted.test(sections[i].getBlockState(x, y, z))) {
                            continue;
                        }
                        BlockPos pos = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
                        double d = pos.distToCenterSqr(at.x, at.y + 0.5D, at.z);
                        if (d <= bestDist) {
                            bestDist = d;
                            best = pos;
                        }
                    }
                }
            }
        }
        return best;
    }

    private DribblerSkill() {}
}