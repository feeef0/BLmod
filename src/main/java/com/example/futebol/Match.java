package com.example.futebol;

import com.example.futebol.network.MatchStatePacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Partida: relógio, placar e a volta dos jogadores para o Bloco de Times. Um "campo" é um bloco de Meio Campo
 * com o que estiver mais perto dele do que de outro, até RADIUS blocos: dois campos no mesmo mundo não se misturam.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Match {
    public static final int RADIUS = 160;
    private static final String SPAWN = "FutebolTime";

    // ações do menu
    public static final int ADJUST = 0;
    public static final int START = 1;
    public static final int STOP = 2;
    public static final int START_RANDOM = 3; // Partida Aleatória: antes de começar, a roleta (em Roulette)
    public static final int START_RANKED = 4; // Ranqueado: antes de começar, times, bans e escolhas (em Ranked)

    // ---------------------------------------------------------------- campo

    /** Meio de campo do campo a que este ponto pertence, ou null. */
    @Nullable
    private static BlockPos midfieldOf(ServerLevel level, BlockPos pos) {
        BlockPos mid = FootballSavedData.get(level).nearest(pos);
        return mid != null && mid.distSqr(pos) <= (double) RADIUS * RADIUS ? mid : null;
    }

    /** Vários blocos de Meio Campo juntos (até 16 blocos um do outro) são o mesmo campo. */
    private static boolean sameField(@Nullable BlockPos a, @Nullable BlockPos b) {
        return a != null && b != null && a.distSqr(b) <= 256.0D;
    }

    private static List<ServerPlayer> playersNear(ServerLevel level, BlockPos mid) {
        return level.getPlayers(p -> p.distanceToSqr(Vec3.atCenterOf(mid)) <= (double) RADIUS * RADIUS);
    }

    /** Só quem está neste campo: com outro campo por perto, cada um vê a barra e os avisos do seu. */
    static List<ServerPlayer> playersOn(ServerLevel level, BlockPos mid) {
        return level.getPlayers(p -> sameField(mid, midfieldOf(level, p.blockPosition())));
    }

    /** Quem está no campo deste ponto; longe de qualquer meio de campo, quem estiver por perto. */
    static List<ServerPlayer> playersAround(ServerLevel level, BlockPos pos) {
        BlockPos mid = midfieldOf(level, pos);
        return mid == null ? playersNear(level, pos) : playersOn(level, mid);
    }

    /** Partida Aleatória e Ranqueado: quem está neles fica com o personagem até o fim. */
    static boolean skillLocked(ServerPlayer p) {
        return Roulette.locked(p) || Ranked.locked(p);
    }

    private static void whistle(ServerLevel level, BlockPos mid) {
        level.playSound(null, mid, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 6.0F, 1.9F);
    }

    // ------------------------------------------------------- bloco de times

    static void setSpawn(ServerPlayer p, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Dim", p.level().dimension().location().toString());
        tag.putLong("Pos", pos.asLong());
        p.getPersistentData().put(SPAWN, tag);
        FootballManager.msg(p, "message.futebol.team_spawn");
        p.serverLevel().playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.7F, 1.2F);
    }

    /** Bloco de Times deste jogador neste campo, ou null. Se ele foi quebrado, esquece. */
    @Nullable
    static BlockPos spawnOf(ServerPlayer p, BlockPos mid) {
        CompoundTag tag = p.getPersistentData().getCompound(SPAWN);
        ServerLevel level = p.serverLevel();
        if (!tag.contains("Pos") || !tag.getString("Dim").equals(level.dimension().location().toString())) {
            return null;
        }
        BlockPos pos = BlockPos.of(tag.getLong("Pos"));
        if (!sameField(mid, midfieldOf(level, pos))) {
            return null; // é de outro campo
        }
        if (!(level.getBlockState(pos).getBlock() instanceof TeamBlock)) {
            p.getPersistentData().remove(SPAWN);
            p.displayClientMessage(Component.translatable("message.futebol.team_block_broken"), false);
            return null;
        }
        return pos;
    }

    /** O Bloco de Times dele fica do mesmo lado do meio de campo que este gol? (goleiro NPC, com time de uniforme) */
    static boolean defends(ServerPlayer p, BlockPos goal) {
        CompoundTag tag = p.getPersistentData().getCompound(SPAWN);
        ServerLevel level = p.serverLevel();
        BlockPos mid = tag.contains("Pos") && tag.getString("Dim").equals(level.dimension().location().toString()) ? midfieldOf(level, goal) : null;
        if (mid == null) {
            return false;
        }
        BlockPos spawn = BlockPos.of(tag.getLong("Pos"));
        return sameField(mid, midfieldOf(level, spawn))
                && Vec3.atLowerCornerOf(spawn.subtract(mid)).dot(Vec3.atLowerCornerOf(goal.subtract(mid))) > 0.0D;
    }

    static boolean canMove(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator();
    }

    /** Leva cada um para o seu Bloco de Times. */
    private static void toTeamBlocks(ServerLevel level, BlockPos mid, boolean warn) {
        List<AABB> used = new ArrayList<>();
        for (ServerPlayer p : playersNear(level, mid)) {
            if (!canMove(p)) {
                continue;
            }
            BlockPos spawn = spawnOf(p, mid);
            if (spawn != null) {
                place(p, level, spawn, 0, mid, used);
            } else if (warn && sameField(mid, midfieldOf(level, p.blockPosition()))) {
                p.displayClientMessage(Component.translatable("message.futebol.match_no_spawn"), false);
            }
        }
    }

    /** Põe o jogador em cima do bloco ou ao lado, num lugar livre e com chão. Sem lugar, ele fica onde está. */
    private static void place(ServerPlayer p, ServerLevel level, BlockPos block, int firstRing, BlockPos lookAt, List<AABB> used) {
        Vec3 spot = findSpot(p, level, block, firstRing, used);
        if (spot == null) {
            FootballManager.msg(p, "message.futebol.no_space");
            return;
        }
        used.add(boxAt(p, spot));
        if (p.getVehicle() instanceof RookEntity rook) {
            rook.crash(); // a torre não deixa sair de outro jeito
        }
        if (p.isSleeping()) {
            p.stopSleepInBed(true, true);
        }
        double dx = lookAt.getX() + 0.5D - spot.x;
        double dz = lookAt.getZ() + 0.5D - spot.z;
        float yaw = dx * dx + dz * dz < 0.5D ? p.getYRot() : (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        p.stopRiding();
        p.teleportTo(level, spot.x, spot.y, spot.z, yaw, 0.0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.hurtMarked = true;
    }

    private static AABB boxAt(ServerPlayer p, Vec3 spot) {
        return p.getDimensions(Pose.STANDING).makeBoundingBox(spot);
    }

    @Nullable
    private static Vec3 findSpot(ServerPlayer p, ServerLevel level, BlockPos block, int firstRing, List<AABB> used) {
        Vec3 shared = null; // só se não sobrar lugar vazio: junto com outro jogador
        for (int ring = firstRing; ring <= firstRing + 3; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) {
                        continue;
                    }
                    for (int y : new int[]{1, 2, 0, 3}) {
                        Vec3 spot = new Vec3(block.getX() + 0.5D + x, block.getY() + y, block.getZ() + 0.5D + z);
                        AABB box = boxAt(p, spot);
                        if (!level.noCollision(p, box.deflate(0.001D)) || level.noCollision(p, box.move(0.0D, -0.6D, 0.0D))) {
                            continue;
                        }
                        if (used.stream().noneMatch(box::intersects)) {
                            return spot;
                        }
                        if (shared == null) {
                            shared = spot;
                        }
                        break;
                    }
                }
            }
        }
        return shared;
    }

    // ----------------------------------------------------------------- bola

    /** Traz a bola do campo para o meio (de qualquer estado: mão, pé, torre ou morta), ou cria uma. */
    private static void ballToMidfield(ServerLevel level, BlockPos mid) {
        BallEntity best = null;
        double bestDist = Double.MAX_VALUE;
        AABB field = new AABB(mid).inflate(RADIUS);
        for (BallEntity ball : level.getEntitiesOfClass(BallEntity.class, field)) {
            if (!sameField(mid, midfieldOf(level, ball.blockPosition()))) {
                continue;
            }
            ball.cancelReturn(); // gol de antes da partida: não leva mais ninguém de volta
            double d = ball.distanceToSqr(Vec3.atCenterOf(mid)) + (ball.isDead() ? 1.0E9D : 0.0D); // prefere a que está em jogo
            if (d < bestDist) {
                bestDist = d;
                best = ball;
            }
        }
        if (best == null) {
            BallEntity.spawnAt(level, mid);
        } else {
            best.reset(level, mid);
        }
    }

    /** A bola voltou ao meio de campo depois de um gol: os jogadores voltam junto. */
    static void afterGoal(ServerLevel level, BlockPos mid) {
        toTeamBlocks(level, mid, false);
    }

    /** Gol numa rede colorida: o ponto é do outro time. A cor é a do dono da rede (null = rede normal, sem placar). */
    static void goal(ServerLevel level, BlockPos ballPos, @Nullable DyeColor net) {
        if (net == null) {
            return;
        }
        BlockPos mid = midfieldOf(level, ballPos);
        MatchData data = MatchData.get(level);
        for (MatchData.Entry m : data.entries.values()) {
            if (m.running && sameField(m.mid, mid)) {
                if (net == DyeColor.RED) {
                    m.blue++;
                } else {
                    m.red++;
                }
                data.setDirty();
                Component score = Component.translatable("message.futebol.score", m.red, m.blue);
                playersOn(level, mid).forEach(p -> p.displayClientMessage(score, false));
                refresh(level, m);
                return;
            }
        }
    }

    // -------------------------------------------------------------- partida

    private static void start(ServerPlayer p, ServerLevel level, MatchData data, MatchData.Entry m, int mode) {
        if (m.running || m.drafting()) {
            return;
        }
        BlockPos mid = midfieldOf(level, m.pos);
        if (mid == null) {
            FootballManager.msg(p, "message.futebol.match_no_midfield");
            return;
        }
        for (MatchData.Entry other : data.entries.values()) {
            if ((other.running || other.drafting()) && sameField(other.mid, mid)) {
                FootballManager.msg(p, "message.futebol.match_busy");
                return;
            }
        }
        if (mode == START_RANDOM) {
            Roulette.start(p, level, m, mid);
        } else if (mode == START_RANKED) {
            Ranked.start(p, level, m, mid);
        } else {
            begin(level, data, m, mid);
        }
    }

    /** Começa de fato: a comum na hora, a aleatória depois da roleta. */
    static void begin(ServerLevel level, MatchData data, MatchData.Entry m, BlockPos mid) {
        m.running = true;
        m.left = m.seconds * 20;
        m.red = 0;
        m.blue = 0;
        m.mid = mid;
        data.setDirty();
        ballToMidfield(level, mid); // antes dos jogadores: solta a bola de quem estiver com ela
        toTeamBlocks(level, mid, true);
        whistle(level, mid);
        Component text = Component.translatable("message.futebol.match_start", clock(m.seconds));
        playersOn(level, mid).forEach(o -> o.displayClientMessage(text, false));
        refresh(level, m);
    }

    /** Fim de jogo: placar no chat e, se o campo ainda existir, todos no meio de campo. */
    private static void finish(ServerLevel level, MatchData data, MatchData.Entry m, boolean teleport) {
        m.running = false;
        m.left = 0;
        Component best = RankedScore.best(m);
        if (m.ranked != null) {
            RankedScore.clearTable(level, m);
        }
        Roulette.release(level, m); // acabou: destrava os personagens da Partida Aleatória
        Ranked.release(level, m);
        data.setDirty();
        if (m.bar != null) {
            m.bar.removeAllPlayers();
            m.bar = null;
        }
        String winner = m.red > m.blue ? "red" : m.blue > m.red ? "blue" : "draw";
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.futebol.match_end",
                m.red, m.blue, Component.translatable("message.futebol.match_end." + winner)), false);
        if (best != null) {
            level.getServer().getPlayerList().broadcastSystemMessage(best, false);
        }
        if (teleport) {
            ballToMidfield(level, m.mid);
            List<AABB> used = new ArrayList<>();
            for (ServerPlayer p : playersNear(level, m.mid)) {
                if (canMove(p) && spawnOf(p, m.mid) != null) { // só quem está jogando
                    place(p, level, m.mid, 2, m.mid, used);
                }
            }
            whistle(level, m.mid);
        }
        refresh(level, m);
    }

    static void blockRemoved(ServerLevel level, BlockPos pos) {
        MatchData data = MatchData.get(level);
        MatchData.Entry m = data.entries.get(pos);
        if (m == null) {
            return;
        }
        if (m.running) {
            finish(level, data, m, false);
        } else if (m.drawing) {
            Roulette.cancel(level, m);
        } else if (m.ranked != null) {
            Ranked.cancel(level, m);
        }
        data.entries.remove(pos);
        data.setDirty();
    }

    /** Meio de campo desta partida agora (podem ter quebrado um dos blocos dele), ou null se não sobrou nenhum. */
    @Nullable
    static BlockPos currentMid(ServerLevel level, MatchData.Entry m) {
        BlockPos mid = FootballSavedData.get(level).nearest(m.mid);
        return sameField(m.mid, mid) ? mid : null;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        MatchData data = MatchData.get(level);
        for (MatchData.Entry m : data.entries.values()) {
            if (!m.draws.isEmpty()) {
                Roulette.tick(level, data, m);
            }
            if (m.ranked != null) {
                Ranked.tick(level, data, m);
            }
        }
        if (VampireSkill.stopped(level)) {
            return; // tempo parado: o relógio da partida também espera
        }
        for (MatchData.Entry m : data.entries.values()) {
            if (!m.running) {
                continue;
            }
            m.left--;
            if (m.left <= 0) {
                finish(level, data, m, true);
            } else if (m.left % 20 == 0 || m.bar == null) {
                BlockPos mid = currentMid(level, m);
                if (mid == null) { // quebraram o meio de campo
                    finish(level, data, m, false);
                    continue;
                }
                m.mid = mid; // quebraram só um dos blocos: vale o que sobrou
                data.setDirty();
                if (!updateBar(level, m)) {
                    m.left += 20; // ninguém no campo (mundo reaberto, por exemplo): o relógio espera
                }
            }
        }
    }

    /** Devolve false se não há ninguém no campo. */
    private static boolean updateBar(ServerLevel level, MatchData.Entry m) {
        if (m.bar == null) {
            m.bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
        }
        int seconds = m.left / 20;
        m.bar.setName(Component.translatable("bossbar.futebol.match", m.red, m.blue, clock(seconds)));
        m.bar.setProgress(Mth.clamp(m.left / (m.seconds * 20.0F), 0.0F, 1.0F));
        List<ServerPlayer> near = playersOn(level, m.mid);
        near.forEach(m.bar::addPlayer);
        for (ServerPlayer p : Set.copyOf(m.bar.getPlayers())) {
            if (!near.contains(p)) {
                m.bar.removePlayer(p);
            }
        }
        return !near.isEmpty();
    }

    public static String clock(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    // ----------------------------------------------------------------- menu

    static void openMenu(ServerPlayer p, BlockPos pos) {
        send(p, p.serverLevel(), MatchData.get(p.serverLevel()).at(pos), true);
    }

    private static void send(ServerPlayer p, ServerLevel level, MatchData.Entry m, boolean open) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new MatchStatePacket(m.pos, m.seconds, m.running, m.left / 20, m.red, m.blue, open,
                        m.drafting(), m.ranked != null ? Ranked.ready(level, m.ranked) : Roulette.ready(level, m),
                        m.ranked != null ? Ranked.total(level, m.ranked) : Roulette.total(level, m)));
    }

    /** Atualiza a barra e o menu de quem estiver com ele aberto. */
    static void refresh(ServerLevel level, MatchData.Entry m) {
        if (m.running) {
            updateBar(level, m);
        }
        for (ServerPlayer p : level.players()) {
            if (inReach(p, m.pos)) {
                send(p, level, m, false);
            }
        }
    }

    private static boolean inReach(ServerPlayer p, BlockPos pos) {
        return p.distanceToSqr(Vec3.atCenterOf(pos)) <= 100.0D;
    }

    /** Botão do menu. Tudo é conferido aqui: distância, bloco, limites e estado. */
    public static void action(ServerPlayer p, BlockPos pos, int action, int delta) {
        ServerLevel level = p.serverLevel();
        if (p.isSpectator() || !p.isAlive() || !inReach(p, pos) || !(level.getBlockState(pos).getBlock() instanceof MatchBlock)) {
            return;
        }
        MatchData data = MatchData.get(level);
        MatchData.Entry m = data.at(pos);
        if (action == START || action == START_RANDOM || action == START_RANKED) {
            start(p, level, data, m, action);
        } else if (action == STOP && m.running) {
            finish(level, data, m, true);
        } else if (action == STOP && m.drawing) {
            Roulette.cancel(level, m);
        } else if (action == STOP && m.ranked != null) {
            Ranked.cancel(level, m);
        } else if (action == ADJUST && !m.running && !m.drafting()) {
            m.seconds = Mth.clamp(m.seconds + Mth.clamp(delta, -300, 300), MatchData.MIN_SECONDS, MatchData.MAX_SECONDS);
            data.setDirty();
            refresh(level, m);
        }
    }

    /** Voltou no meio da Partida Aleatória: a trava continua e, se ainda não tinha escolhido, a roleta também. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Roulette.joined(p);
            Ranked.joined(p);
        }
    }

    /** Morrer não faz perder o Bloco de Times. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData();
        if (old.contains(SPAWN)) {
            event.getEntity().getPersistentData().put(SPAWN, old.getCompound(SPAWN).copy());
        }
    }

    private Match() {}
}
