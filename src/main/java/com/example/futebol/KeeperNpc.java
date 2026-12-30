package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Goleiro Vermelho e Goleiro Azul: o NPC que guarda o bloco Gol da cor dele (AreaBlock). Usa as mesmas regras de
 * alcance e de velocidade do goleiro jogador (Keeper), mas demora para reagir ao chute. Nunca passa por cima de quartzo.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class KeeperNpc extends PathfinderMob {
    /** Os que estão carregados em algum mundo do servidor: a bola consulta aqui, sem varrer nada. */
    static final Set<KeeperNpc> LOADED = new HashSet<>();

    private static final EntityDataAccessor<Boolean> READY = SynchedEntityData.defineId(KeeperNpc.class, EntityDataSerializers.BOOLEAN);

    private static final int SEARCH = 16;          // até onde ele procura o bloco da cor dele
    private static final int NET_SEARCH = 7;       // até onde do bloco a rede ainda é o gol dele
    private static final double WALK = 0.09D;      // blocos por tick, rondando
    private static final double RUN = 0.21D;       // defendendo (jogador andando: 0,216)
    private static final int HOLD_TICKS = 30;      // quanto segura a bola antes de repor
    private static final double PASS_RANGE = 60.0D;

    private final DyeColor color;
    @Nullable private BlockPos post;      // onde nasceu: guarda este lugar se não tiver bloco
    @Nullable private BlockPos home;      // bloco Gol da cor dele
    @Nullable private AABB net;           // as redes perto do bloco
    private Vec3 front = new Vec3(0.0D, 0.0D, 1.0D); // do gol para o campo
    private int searchIn;
    private int netIn;
    private int strayTicks;               // longe da área, sem conseguir voltar

    private boolean cut;                  // o quartzo separa ele do bloco

    @Nullable private BallEntity ball;    // a bola que ele está vigiando
    private int shotTicks;                // há quantos ticks vê um chute vindo (0 = nenhum)
    private int reaction;
    private int diveTicks;
    private int diveCooldown;
    private int holdTicks;
    @Nullable private Vec3 patrol;
    private int patrolTicks;

    public KeeperNpc(EntityType<? extends KeeperNpc> type, Level level, DyeColor color) {
        super(type, level);
        this.color = color;
        this.setMaxUpStep(1.0F);
        this.setPersistenceRequired();
        equip();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, 0.1D);
    }

    /** Uma luva da cor dele em cada mão, que não caem quando ele morre. */
    private void equip() {
        ItemStack gloves = new ItemStack((color == DyeColor.RED ? ModItems.GLOVES_RED : ModItems.GLOVES_BLUE).get());
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            this.setItemSlot(slot, gloves.copy());
            this.setDropChance(slot, 0.0F);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(READY, false);
    }

    // ---------------------------------------------------------------- estado

    public DyeColor color() {
        return color;
    }

    /** Postura defensiva: braços abertos, virado para a bola. */
    public boolean isReady() {
        return this.entityData.get(READY);
    }

    boolean isDiving() {
        return diveTicks > 0;
    }

    /** Joga no time dele? Vale a luva, a cor do colete e, com uniforme de outra cor, o lado do Bloco de Times na partida. */
    boolean isMate(Entity e) {
        if (e instanceof KeeperNpc other) {
            return other.color == color;
        }
        if (e instanceof PlayerNpc npc) {
            return Teams.redOrBlue(npc) == color;
        }
        if (!(e instanceof ServerPlayer p) || p.isSpectator()) {
            return false;
        }
        DyeColor team = Keeper.color(p);
        if (team == null) {
            team = Teams.redOrBlue(p);
        }
        return team != null ? team == color : home != null && Match.defends(p, home);
    }

    /** A bola pergunta se ele pode pegá-la agora (alcance e velocidade quem confere é o Keeper.grab). */
    boolean canCatch(BallEntity b) {
        if (!isAlive() || isNoAi() || Keeper.heldBall(this) != null) {
            return false;
        }
        ServerLevel level = (ServerLevel) level();
        if (b.getController() != null) {
            return !isMate(FootballManager.footballer(level, b.getController()));
        }
        // chute de um colega para longe do gol: deixa passar
        Vec3 v = b.getDeltaMovement();
        return v.horizontalDistanceSqr() < 0.09D || v.dot(b.position().subtract(goalCenter())) <= 0.0D
                || b.getLastToucher() == null || !isMate(level.getEntity(b.getLastToucher()));
    }

    /** Bola fora sem goleiro jogador em campo: o NPC daquela cor mais perto e com as mãos livres. */
    @Nullable
    static KeeperNpc nearest(ServerLevel level, Vec3 pos, DyeColor color) {
        KeeperNpc best = null;
        double range = FutebolConfig.OUT_RANGE.get();
        double bestDist = range * range;
        for (KeeperNpc npc : LOADED) {
            double d = npc.distanceToSqr(pos);
            if (npc.color == color && npc.level() == level && d <= bestDist && npc.isAlive() && !npc.isNoAi()
                    && Keeper.heldBall(npc) == null && level.isPositionEntityTicking(npc.blockPosition())) {
                bestDist = d;
                best = npc;
            }
        }
        return best;
    }

    // ----------------------------------------------------------------- gol

    /** Puseram um bloco Gol por perto: quem estava sem bloco procura já. */
    static void areaPlaced(ServerLevel level, BlockPos pos) {
        for (KeeperNpc npc : LOADED) {
            if (npc.level() == level && npc.home == null && npc.distanceToSqr(Vec3.atCenterOf(pos)) < 900.0D) {
                npc.searchIn = 0;
            }
        }
    }

    private boolean isMyArea(BlockState state) {
        return state.getBlock() instanceof AreaBlock area && area.color() == color;
    }

    private BlockPos base() {
        return home != null ? home : post != null ? post : blockPosition().below();
    }

    private Vec3 center() {
        return Vec3.upFromBottomCenterOf(base(), 1.0D);
    }

    /** Meio do gol, no chão. Sem rede por perto, o próprio bloco é o gol. */
    private Vec3 goalCenter() {
        Vec3 c = center();
        return net == null ? c : new Vec3((net.minX + net.maxX) / 2.0D, c.y, (net.minZ + net.maxZ) / 2.0D);
    }

    private void findHome(ServerLevel level) {
        if (post == null) {
            post = blockPosition().below();
        }
        if (home != null && tickCount % 20 == 0 && level.hasChunkAt(home) && !isMyArea(level.getBlockState(home))) {
            home = null; // quebraram
            searchIn = 0;
        }
        if (home == null && --searchIn <= 0) {
            searchIn = 200;
            home = BlockPos.findClosestMatch(blockPosition(), SEARCH, 5, p -> level.hasChunkAt(p) && isMyArea(level.getBlockState(p)))
                    .map(BlockPos::immutable).orElse(null);
            netIn = 0;
        }
        if (--netIn <= 0) {
            netIn = 200;
            findNet(level);
        }
    }

    /** Onde está a rede (a da cor dele ou a normal) e para que lado fica o campo. */
    private void findNet(ServerLevel level) {
        BlockPos base = base();
        AABB found = null;
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-NET_SEARCH, 0, -NET_SEARCH), base.offset(NET_SEARCH, 5, NET_SEARCH))) {
            if (level.hasChunkAt(p) && level.getBlockState(p).getBlock() instanceof GoalBlock g && (g.color() == null || g.color() == color)) {
                AABB box = new AABB(p);
                found = found == null ? box : found.minmax(box);
            }
        }
        net = found;
        BlockPos mid = FootballSavedData.get(level).nearest(base);
        if (mid != null && mid.distSqr(base) > (double) Match.RADIUS * Match.RADIUS) {
            mid = null;
        }
        Vec3 goal = goalCenter();
        Vec3 out = (mid != null ? Vec3.atCenterOf(mid) : center()).subtract(goal);
        if (net != null) { // para fora pela boca do gol, que é o lado mais largo
            boolean wideX = net.getXsize() >= net.getZsize();
            double side = wideX ? out.z : out.x;
            if (Math.abs(side) > 0.1D) {
                front = wideX ? new Vec3(0.0D, 0.0D, Math.signum(side)) : new Vec3(Math.signum(side), 0.0D, 0.0D);
                return;
            }
        }
        out = out.multiply(1.0D, 0.0D, 1.0D);
        front = out.lengthSqr() > 1.0D ? out.normalize() : Vec3.directionFromRotation(0.0F, getYRot());
    }

    private boolean inNet(Vec3 at) {
        return net != null && net.inflate(0.45D).contains(at.x, Mth.clamp(at.y, net.minY, net.maxY - 0.01D), at.z);
    }

    // ------------------------------------------------------------------ tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (tickCount % 40 == 0 && getHealth() < getMaxHealth()) {
            heal(1.0F);
        }
        if (diveCooldown > 0) {
            diveCooldown--;
        }
        if (diveTicks > 0) {
            diveTicks--;
        }
        if (isPassenger()) { // na frente da torre do Gotham
            diveTicks = 0;
            setReady(false);
            return;
        }
        findHome(level);
        if (Keeper.heldBall(this) != null) {
            shotTicks = 0;
            setReady(false);
            holding(level, Keeper.heldBall(this));
            return;
        }
        holdTicks = 0;
        comeBack(level);
        watch(level);
        setReady(ball != null);
        if (ball == null) {
            shotTicks = 0;
            patrol();
        } else {
            defend(level);
        }
    }

    private void setReady(boolean ready) {
        if (ready != isReady()) {
            this.entityData.set(READY, ready);
        }
    }

    /** Levado para longe (torre, explosão) e preso do outro lado do quartzo: volta para o gol. */
    private void comeBack(ServerLevel level) {
        Vec3 c = center();
        double limit = FutebolConfig.KEEPER_NPC_RADIUS.get() + 2.0D;
        if (Math.hypot(getX() - c.x, getZ() - c.z) <= limit && Math.abs(getY() - c.y) < 5.0D && !cutOff(c)) {
            strayTicks = 0;
            return;
        }
        if (++strayTicks < 100 || !level.hasChunkAt(base())) {
            return;
        }
        strayTicks = 0;
        for (int ring = 0; ring <= 3; ring++) {
            for (BlockPos p : BlockPos.betweenClosed(base().offset(-ring, 0, -ring), base().offset(ring, 1, ring))) {
                Vec3 spot = Vec3.upFromBottomCenterOf(p, 1.0D);
                AABB box = getDimensions(getPose()).makeBoundingBox(spot);
                if (level.noCollision(this, box.deflate(0.001D)) && !level.noCollision(this, box.move(0.0D, -0.6D, 0.0D))
                        && !overQuartz(spot.x, spot.y, spot.z) && !inNet(spot)) {
                    level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0D, getZ(), 12, 0.3D, 0.6D, 0.3D, 0.02D);
                    teleportTo(spot.x, spot.y, spot.z);
                    setDeltaMovement(Vec3.ZERO);
                    level.sendParticles(ParticleTypes.POOF, spot.x, spot.y + 1.0D, spot.z, 12, 0.3D, 0.6D, 0.3D, 0.02D);
                    return;
                }
            }
        }
    }

    /** Tem uma linha de quartzo entre ele e o bloco? Confere uma vez por segundo. */
    private boolean cutOff(Vec3 c) {
        if (tickCount % 20 == 0) {
            cut = false;
            Vec3 way = c.subtract(position());
            int steps = Mth.ceil(flat(way) / 0.4D);
            for (int i = 1; i <= steps && !cut; i++) {
                cut = overQuartz(getX() + way.x * i / steps, getY(), getZ() + way.z * i / steps);
            }
            cut = cut && !overQuartz(c.x, getY(), c.z); // o próprio bloco fica no meio do quartzo: não adianta voltar
        }
        return cut;
    }

    /** A bola em jogo mais perto do gol dele. Procura quatro vezes por segundo; no resto do tempo só acompanha. */
    private void watch(ServerLevel level) {
        double sight = FutebolConfig.KEEPER_NPC_SIGHT.get();
        Vec3 c = center();
        if (ball != null && (ball.isRemoved() || ball.isDead() || ball.isHidden() || ball.level() != level || ball.distanceToSqr(c) > (sight + 2.0D) * (sight + 2.0D))) {
            ball = null;
        }
        if ((tickCount + getId()) % 5 != 0) {
            return;
        }
        double best = sight * sight;
        BallEntity found = null;
        for (BallEntity b : level.getEntitiesOfClass(BallEntity.class, AABB.ofSize(c, sight * 2.0D, sight * 2.0D, sight * 2.0D))) {
            double d = b.distanceToSqr(c);
            if (!b.isDead() && !b.isHidden() && d <= best) { // a bola invisível do Demônio engana ele também
                best = d;
                found = b;
            }
        }
        if (found != null) {
            ball = found;
        }
    }

    // ---------------------------------------------------------------- ronda

    private void patrol() {
        if (patrol == null || --patrolTicks <= 0) {
            patrolTicks = 60 + random.nextInt(80);
            patrol = null;
            double radius = Math.min(3.5D, FutebolConfig.KEEPER_NPC_RADIUS.get());
            for (int i = 0; i < 10 && patrol == null; i++) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double far = 1.0D + random.nextDouble() * (radius - 1.0D);
                Vec3 spot = center().add(Math.cos(angle) * far, 0.0D, Math.sin(angle) * far);
                if (!inNet(spot) && !overQuartz(spot.x, spot.y, spot.z)) {
                    patrol = spot;
                }
            }
            if (patrol == null) {
                patrol = center();
            }
        }
        boolean there = flat(patrol.subtract(position())) < 0.3D;
        if (!there) {
            face(patrol, 12.0F);
        }
        steer(patrol, WALK);
    }

    // --------------------------------------------------------------- defesa

    /** Para onde a bola vai: o ponto do caminho que passa mais perto dele. */
    private record Shot(Vec3 at, double side, int ticks) {}

    private void defend(ServerLevel level) {
        Vec3 at = ball.position();
        face(at, 40.0F);
        if (diveTicks > 0) {
            return; // no meio do mergulho não dá para mudar de ideia
        }
        Shot shot = ball.isFree() ? predict() : null;
        if (shot != null) {
            if (shotTicks++ == 0) {
                reaction = FutebolConfig.KEEPER_NPC_REACTION.get() + random.nextInt(3);
            }
            if (shotTicks > reaction) {
                save(level, shot);
            }
            return;
        }
        shotTicks = 0;
        LivingEntity owner = FootballManager.footballer(level, ball.getController());
        boolean mine = ball.isFree() ? ball.getDeltaMovement().horizontalDistanceSqr() < 0.12D
                : owner != null && !isMate(owner) && flat(at.subtract(position())) < 3.5D; // sai nos pés de quem chega perto
        if (mine && at.y < getY() + 2.0D && flat(at.subtract(center())) <= FutebolConfig.KEEPER_NPC_RADIUS.get() + 1.0D && !inNet(at)) {
            steer(at, RUN);
            return;
        }
        steer(guardSpot(at), RUN);
    }

    /** Entre a bola e o gol, um pouco à frente da rede e dentro da área dele. */
    private Vec3 guardSpot(Vec3 at) {
        Vec3 goal = goalCenter();
        Vec3 way = at.subtract(goal).multiply(1.0D, 0.0D, 1.0D);
        double far = way.length();
        way = far < 0.5D || way.dot(front) < 0.0D && net != null ? front : way.scale(1.0D / far); // bola atrás do gol: espera na frente
        Vec3 spot = goal;
        double ahead = 0.0D;
        while (inNet(spot) && ahead < 8.0D) {
            ahead += 0.25D;
            spot = goal.add(way.scale(ahead));
        }
        spot = goal.add(way.scale(Math.min(ahead + 0.7D + Math.min(far * 0.08D, 1.0D), Math.max(ahead, far - 0.5D))));
        Vec3 c = center();
        Vec3 off = spot.subtract(c);
        double radius = FutebolConfig.KEEPER_NPC_RADIUS.get();
        return off.length() > radius ? c.add(off.scale(radius / off.length())) : spot;
    }

    /**
     * Se a bola vem para o gol ou para cima dele, onde ela vai passar. Conta simples (sem paredes nem efeito),
     * refeita a cada tick: um chute com curva engana ele.
     */
    @Nullable
    private Shot predict() {
        Vec3 v = ball.getDeltaMovement();
        if (v.horizontalDistanceSqr() < 0.04D) {
            return null;
        }
        Vec3 at = ball.position();
        double floor = Math.min(at.y, center().y);
        double air = FutebolConfig.BALL_AIR_DRAG.get();
        double friction = FutebolConfig.BALL_GROUND_FRICTION.get();
        AABB goal = net != null ? net.inflate(0.3D) : AABB.ofSize(center().add(0.0D, 1.0D, 0.0D), 4.0D, 3.0D, 4.0D);
        Shot best = null;
        double nearest = Double.MAX_VALUE;
        boolean scores = false;
        for (int i = 1; i <= 30 && !scores && v.horizontalDistanceSqr() > 0.0025D; i++) {
            double drag = at.y <= floor + 1.0E-3D && v.y <= 0.0D ? air * friction : air;
            v = v.add(0.0D, -0.04D, 0.0D).multiply(drag, 0.99D, drag);
            Vec3 next = at.add(v);
            if (next.y < floor) {
                next = new Vec3(next.x, floor, next.z);
                v = new Vec3(v.x, -v.y * 0.45D < 0.09D ? 0.0D : -v.y * 0.45D, v.z);
            }
            Vec3 step = next.subtract(at).multiply(1.0D, 0.0D, 1.0D);
            double k = Mth.clamp(position().subtract(at).dot(step) / Math.max(1.0E-6D, step.lengthSqr()), 0.0D, 1.0D);
            Vec3 q = at.lerp(next, k);
            double side = flat(q.subtract(position()));
            if (side < nearest) {
                nearest = side;
                best = new Shot(q, side, i);
            }
            scores = goal.contains(next) || goal.clip(at, next).isPresent();
            at = next;
        }
        boolean toMe = best != null && best.ticks > 1 && best.side < 1.5D && best.at.y < getY() + 3.0D;
        return scores || toMe ? best : null;
    }

    /** Dá para ir andando? Vai. Senão, pula para onde ela vai passar. */
    private void save(ServerLevel level, Shot shot) {
        double height = shot.at.y + 0.3D - getY();
        double reach = 0.6D + FutebolConfig.KEEPER_STANCE_REACH.get() * FutebolConfig.KEEPER_NPC_REACH.get() * 0.8D; // corpo + bola + braço
        boolean low = height < 2.5D;
        if (low && shot.side <= reach) {
            steer(shot.at, RUN * 0.5D);
            return;
        }
        boolean walk = low && shot.ticks > 6 && RUN * (shot.ticks - 1) + reach >= shot.side;
        if (walk || shot.ticks > 7 || diveCooldown > 0 || !onGround()) {
            steer(shot.at, RUN);
            return;
        }
        Vec3 way = shot.at.subtract(position()).multiply(1.0D, 0.0D, 1.0D);
        double push = Math.min(FutebolConfig.KEEPER_DIVE_SPEED.get() * 0.7D, Math.max(0.0D, shot.side - 0.6D) * 0.6D);
        Vec3 dir = way.lengthSqr() < 1.0E-4D ? Vec3.ZERO : way.normalize();
        double lift = FutebolConfig.KEEPER_DIVE_LIFT.get() * (height < 0.9D ? 0.45D : height < 1.8D ? 0.75D : 1.0D);
        setDeltaMovement(dir.x * push, lift, dir.z * push);
        this.hasImpulse = true;
        diveTicks = FutebolConfig.KEEPER_DIVE_TICKS.get();
        diveCooldown = FutebolConfig.KEEPER_COOLDOWN.get();
        double yaw = Math.toRadians(getYRot());
        double left = dir.x * Math.cos(yaw) + dir.z * Math.sin(yaw);
        double ahead = -dir.x * Math.sin(yaw) + dir.z * Math.cos(yaw);
        Keeper.animate(this, push < 0.1D ? ClientAnimData.CATCH : ahead > Math.abs(left) ? ClientAnimData.DIVE
                : left > 0.0D ? ClientAnimData.DIVE_LEFT : ClientAnimData.DIVE_RIGHT);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1D, getZ(), 6, 0.2D, 0.05D, 0.2D, 0.02D);
        level.playSound(null, blockPosition(), SoundEvents.PHANTOM_SWOOP, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    // ------------------------------------------------------------- reposição

    private void holding(ServerLevel level, BallEntity held) {
        holdTicks++;
        ball = held;
        LivingEntity mate = null;
        double bestDist = PASS_RANGE * PASS_RANGE;
        for (LivingEntity p : FootballManager.footballers(level)) {
            double d = distanceToSqr(p);
            if (d <= bestDist && p.isAlive() && isMate(p)) {
                bestDist = d;
                mate = p;
            }
        }
        face(mate != null ? mate.position() : position().add(front.scale(10.0D)), 20.0F);
        if (diveTicks > 0) {
            return;
        }
        steer(guardSpot(goalCenter().add(front.scale(12.0D))), WALK * 1.5D); // sai de perto da rede
        if (holdTicks < HOLD_TICKS || !onGround() || (inNet(position()) && holdTicks < 100)) {
            return;
        }
        List<Vec3> targets = new ArrayList<>();
        new ArrayList<LivingEntity>(FootballManager.footballers(level)).stream().filter(p -> p.isAlive() && distanceToSqr(p) <= PASS_RANGE * PASS_RANGE && isMate(p))
                .sorted(Comparator.comparingDouble(this::distanceToSqr)).limit(4).forEach(p -> targets.add(p.position()));
        for (double far : new double[]{22.0D, 14.0D, 7.0D}) {
            for (int angle : new int[]{0, 30, -30, 60, -60}) {
                targets.add(center().add(front.scale(far).yRot((float) Math.toRadians(angle))));
            }
        }
        Vec3 last = null; // por cima da parede ou batendo nela, mas sem passar pela rede
        for (Vec3 target : targets) {
            Vec3 way = target.subtract(held.position());
            int ticks = (int) Math.round(16.0D + flat(way) * 0.4D);
            Vec3 speed = Keeper.arc(way, ticks);
            int path = clear(level, held, speed, ticks);
            if (path == 2) {
                toss(level, held, speed, ticks);
                return;
            }
            if (path == 1 && last == null) {
                last = speed;
            }
        }
        if (holdTicks >= 100) { // gol fechado: melhor soltar do que ficar com ela para sempre
            if (last != null) {
                toss(level, held, last, 30);
            } else {
                held.drop(this);
            }
        }
    }

    /** 0 = passaria por uma rede perto daqui, 1 = bate em alguma coisa logo na saída, 2 = livre. */
    private int clear(ServerLevel level, BallEntity held, Vec3 v, int ticks) {
        double air = FutebolConfig.BALL_AIR_DRAG.get();
        Vec3 at = held.position().add(0.0D, 0.3D, 0.0D);
        int result = 2;
        for (int i = 0; i < ticks; i++) {
            v = v.add(0.0D, -0.04D, 0.0D).multiply(air, 0.99D, air);
            Vec3 next = at.add(v);
            if (net != null && (net.inflate(0.4D).contains(next) || net.inflate(0.4D).clip(at, next).isPresent())) {
                return 0;
            }
            if (result == 2 && i < ticks * 0.6D && level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, held)).getType() != HitResult.Type.MISS) {
                result = 1;
            }
            at = next;
        }
        return result;
    }

    private void toss(ServerLevel level, BallEntity held, Vec3 speed, int ticks) {
        held.setOnGround(false); // sem atrito do chão no primeiro tick
        held.launch(speed.scale(1.0D / FutebolConfig.BALL_SPEED_SCALE.get()), this, false);
        held.keepAwayFrom(this, ticks);
        Keeper.animate(this, ClientAnimData.KICK);
        level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 0.9F);
    }

    // ------------------------------------------------------------ movimento

    private static double flat(Vec3 v) {
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }

    /** Vira o corpo e a cabeça para um ponto. */
    private void face(Vec3 to, float turn) {
        Vec3 way = to.subtract(position());
        if (flat(way) > 0.4D) {
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            this.setYRot(Mth.approachDegrees(getYRot(), yaw, turn));
            this.yBodyRot = getYRot();
        }
        this.getLookControl().setLookAt(to.x, to.y + 0.6D, to.z, 40.0F, 40.0F);
    }

    /** Anda em linha reta até lá, sem precisar olhar para o caminho. No ar (mergulho, empurrão) não interfere. */
    private void steer(Vec3 to, double speed) {
        Vec3 v = getDeltaMovement();
        if (!onGround() || v.y > 0.05D) {
            return;
        }
        Vec3 way = to.subtract(position());
        double dist = flat(way);
        double slow = getAttributeValue(Attributes.MOVEMENT_SPEED) / getAttributeBaseValue(Attributes.MOVEMENT_SPEED); // Lentidão
        double run = dist < 0.12D ? 0.0D : Math.min(speed * slow, dist * 0.5D);
        setDeltaMovement(dist < 0.12D ? 0.0D : way.x / dist * run, v.y, dist < 0.12D ? 0.0D : way.z / dist * run);
    }

    /** Todo deslocamento dele passa por aqui (andar, pulo, mergulho, empurrão): na borda do quartzo ele para. */
    @Override
    public void move(MoverType type, Vec3 delta) {
        double len = flat(delta);
        if (level().isClientSide || len < 1.0E-7D || overQuartz(getX(), getY(), getZ())) { // já em cima dele (nasceu ali): pode sair
            super.move(type, delta);
            return;
        }
        int steps = Mth.ceil(len / 0.3D);
        double dx = delta.x / steps;
        double dz = delta.z / steps;
        double x = 0.0D;
        double z = 0.0D;
        for (int i = 0; i < steps; i++) {
            if (!overQuartz(getX() + x + dx, getY(), getZ() + z + dz)) {
                x += dx;
                z += dz;
            } else if (dx != 0.0D && !overQuartz(getX() + x + dx, getY(), getZ() + z)) {
                x += dx;
            } else if (dz != 0.0D && !overQuartz(getX() + x, getY(), getZ() + z + dz)) {
                z += dz;
            } else {
                break;
            }
        }
        boolean cutX = Math.abs(x - delta.x) > 1.0E-6D;
        boolean cutZ = Math.abs(z - delta.z) > 1.0E-6D;
        super.move(type, new Vec3(cutX ? x : delta.x, delta.y, cutZ ? z : delta.z));
        if (cutX || cutZ) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(cutX ? 0.0D : v.x, v.y, cutZ ? 0.0D : v.z);
        }
    }

    /** Com os pés neste ponto, alguma parte dele estaria em cima (ou acima, pulando) de um bloco de quartzo? */
    private boolean overQuartz(double x, double y, double z) {
        double half = getBbWidth() / 2.0D + 0.01D;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = Mth.floor(x - half); bx <= Mth.floor(x + half); bx++) {
            for (int bz = Mth.floor(z - half); bz <= Mth.floor(z + half); bz++) {
                for (int by = Mth.floor(y + 0.6D); by >= Mth.floor(y) - 4; by--) {
                    BlockState state = level().getBlockState(pos.set(bx, by, bz));
                    if (isQuartz(state)) {
                        return true;
                    }
                    if (!state.isAir() && isFloor(state, level(), pos)) {
                        break;
                    }
                }
            }
        }
        return false;
    }

    /** Tapete, neve fina e grama alta não escondem o quartzo que está embaixo. */
    private static boolean isFloor(BlockState state, BlockGetter level, BlockPos pos) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.4D;
    }

    static boolean isQuartz(BlockState state) {
        return state.is(Blocks.QUARTZ_BLOCK) || state.is(Blocks.SMOOTH_QUARTZ) || state.is(Blocks.QUARTZ_BRICKS)
                || state.is(Blocks.QUARTZ_PILLAR) || state.is(Blocks.CHISELED_QUARTZ_BLOCK)
                || state.is(Blocks.QUARTZ_STAIRS) || state.is(Blocks.SMOOTH_QUARTZ_STAIRS)
                || state.is(Blocks.QUARTZ_SLAB) || state.is(Blocks.SMOOTH_QUARTZ_SLAB);
    }

    // ----------------------------------------------------------- propriedades

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override public boolean canPickUpLoot() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; } // barco e carrinho não levam ele; a torre leva à força
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide) {
            LOADED.add(this);
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        LOADED.remove(this);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LOADED.clear();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) {
            tag.putLong("Post", post.asLong());
        }
        if (home != null) {
            tag.putLong("Home", home.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        post = tag.contains("Post") ? BlockPos.of(tag.getLong("Post")) : null;
        home = tag.contains("Home") ? BlockPos.of(tag.getLong("Home")) : null;
        this.setPersistenceRequired();
        equip(); // a cor vem do tipo dele, não do que estiver salvo
    }
}