package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A bola. A física roda só no servidor. Estados:
 * livre (física), dominada (grudada nos pés de um jogador de chuteiras, que anda com ela),
 * segurada (nas mãos de um goleiro de luvas) e morta (depois de um gol, até voltar ao meio campo).
 */
public class BallEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DEAD = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.BOOLEAN);

    /** -1 = sem passe do Tubarão; 0..1 = quanto a bola está enterrada. */
    private static final EntityDataAccessor<Float> SHARK = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FIN_YAW = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.FLOAT);
    /** Id do goleiro que está com ela na mão (0 = ninguém): o cliente desenha a bola grudada nele. */
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.INT);
    /** Chute do Demônio: ninguém vê a bola (nem a sombra, nem o brilho, nem as partículas dela). */
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double SHARK_SPEED = 0.7D;

    private static final double GRAVITY = 0.04D;
    private static final double WALL_BOUNCE = 0.7D;
    private static final double GROUND_BOUNCE = 0.45D;
    private static final int MAX_STEPS = 9;
    private static final double ZIGZAG_WIDTH = 0.9D;                 // blocos para cada lado
    private static final double ZIGZAG_TURN = Math.PI * 2.0D / 14.0D; // vai e volta em 14 ticks

    @Nullable private UUID lastToucher;
    @Nullable private UUID striker;      // quem chutou ou passou e ninguém ficou com ela ainda: é o que a pontuação do ranqueado olha
    @Nullable private UUID holder;       // goleiro segurando
    @Nullable private UUID controller;   // jogador conduzindo
    @Nullable private UUID droppedBy;    // quem largou só pega de novo depois de se afastar
    private boolean fiery;
    private Vec3 curve = Vec3.ZERO;     // efeito do chute
    private int curveTicks;
    private int zigzagAge = -1;         // bola torta do Perfect Body: há quantos ticks ela serpenteia; -1 = não serpenteia
    private Vec3 zigzagSide = Vec3.ZERO; // para que lado ela vai primeiro (1 bloco)
    private int noCatchTicks;
    @Nullable private UUID noCatchFor;   // só este goleiro não pode pegar agora (null = nenhum pode)
    private boolean netSafe;             // veio de um goleiro: dentro da rede não é gol enquanto não sair dela
    @Nullable private BlockPos ground;   // bloco em que ela está apoiada e que já foi conferido (fora)
    private final List<LivingEntity> keepers = new ArrayList<>(2); // goleiros (jogadores ou NPC) que alcançam a bola neste tick
    private int noControlTicks;
    @Nullable private UUID passTarget;   // quem vai receber o passe pode dominar já, mesmo com noControlTicks
    @Nullable private UUID bumpBy;       // com o Berserker do Chefe: quem está encostado tentando roubar
    private int bumpCount;
    private int bumpLast;
    private int noBumpTicks;             // acabou de trocar de dono: trombada não rouba ainda
    @Nullable private UUID bumpLoser;    // quem acabou de perder a bola: só rouba na trombada depois de desencostar
    private int deadTicks;
    private boolean afterGoal;           // morreu num gol: quando voltar, os jogadores voltam para o Bloco de Times
    private int emperorTicks;           // chute do Imperador em voo
    @Nullable private UUID sharkTarget;  // aliado que vai receber o passe do Tubarão
    private int sharkTicks;
    private boolean ghost;              // este "tubarão" é o passe invisível do Segundo Lugar
    private double ghostSpeed;
    private boolean mageShot;           // o chute em voo (emperorTicks) é o super chute do Mago: efeito roxo
    @Nullable private UUID mageTarget;   // aliado marcado pelo Mago
    private int mageTicks;
    @Nullable private DribblerPass dribblerPass; // passe do Monstro dos Dribles em voo
    private int hiddenTicks;            // chute do Demônio: quanto falta para ela reaparecer
    @Nullable private UUID demonTarget;  // aliado que vai receber o passe do Demônio (vale até alguém tocar nela)
    @Nullable private Vec3 demonLast;    // onde esse aliado estava no tick anterior
    @Nullable private UUID grabber;      // goleiro que está puxando ela com as Mãos Mágicas (Umber)
    private int grabAge;
    private Vec3 grabFrom = Vec3.ZERO;
    private Vec3 grabFree = Vec3.ZERO;   // último lugar do caminho fora de blocos: é onde ela fica se a mão soltar
    private final Set<UUID> hitByShot = new HashSet<>();

    public BallEntity(EntityType<? extends BallEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DEAD, false);
        this.entityData.define(SHARK, -1.0F);
        this.entityData.define(FIN_YAW, 0.0F);
        this.entityData.define(HOLDER, 0);
        this.entityData.define(HIDDEN, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (HOLDER.equals(key) && level().isClientSide && getHolderId() != 0) {
            ClientFootballData.held(getHolderId(), this);
        }
    }

    public boolean isDead() {
        return this.entityData.get(DEAD);
    }

    private void setDead(boolean dead) {
        this.entityData.set(DEAD, dead);
    }

    @Nullable public UUID getLastToucher() { return lastToucher; }
    @Nullable public UUID getHolder() { return holder; }
    public int getHolderId() { return this.entityData.get(HOLDER); }
    @Nullable public UUID getController() { return controller; }
    public boolean isFiery() { return fiery; }
    public float getSharkSink() { return this.entityData.get(SHARK); }
    public float getFinYaw() { return this.entityData.get(FIN_YAW); }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (VampireSkill.frozen(this)) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (noCatchTicks > 0) {
            noCatchTicks--;
        }
        if (noControlTicks > 0) {
            noControlTicks--;
        }
        if (hiddenTicks > 0 && --hiddenTicks == 0) {
            reveal();
        }
        if (isDead()) {
            tickDead(level);
            return;
        }
        if (grabber != null) { // Mãos Mágicas: nem física, nem gol, nem goleiro no caminho
            tickGrab(level);
            return;
        }
        if (getY() < level.getMinBuildHeight() - 8 || isInLava()) {
            killBall(20); // caiu no vazio/lava: volta para o meio campo
            return;
        }
        if (getVehicle() instanceof RookEntity) { // na frente da torre do Gotham: é ela quem move a bola
            checkGoal(level);
            return;
        }
        if (holder != null || controller != null) {
            curveTicks = 0;
            zigzagAge = -1;
        }
        if (holder != null) {
            tickHeld(level);
            return;
        }
        if (mageTarget != null) { // passe do Mago: ninguém pega no caminho
            tickMage(level);
            return;
        }
        forgetDropper(level);
        findKeepers(level);
        if (keeperCatch(getDeltaMovement().length())) {
            return;
        }
        if (dribblerPass != null) {
            dribblerPass.tick(level, this);
            return;
        }
        if (controller == null) {
            touchPlayers(level);
        }
        if (controller != null) {
            tickControlled(level);
            return;
        }
        if (sharkTarget != null) {
            tickShark(level);
            return;
        }
        if (demonTarget != null) {
            tickDemon(level);
        }
        physics(level);
        if (emperorTicks > 0) {
            emperorTick(level);
        }
        if (fiery && getDeltaMovement().horizontalDistanceSqr() < 0.64D) {
            explode(level);
        }
        if (fiery && !isHidden()) { // explosões visuais ao longo de todo o caminho do chute do Leão
            for (int i = 0; i < 3; i++) {
                double k = i / 3.0D;
                level.sendParticles(ParticleTypes.EXPLOSION, Mth.lerp(k, getX(), xo), Mth.lerp(k, getY(), yo) + 0.3D,
                        Mth.lerp(k, getZ(), zo), 1, 0.1D, 0.1D, 0.1D, 0.0D);
            }
        }
    }

    // ------------------------------------------------------------- física livre

    public void setCurve(Vec3 acceleration) {
        this.curve = acceleration;
        this.curveTicks = 30;
    }

    /** Perfect Body: voa em zigue-zague em volta da linha do chute, até bater em alguém ou numa parede. */
    void startZigzag() {
        Vec3 v = getDeltaMovement();
        double flat = v.horizontalDistance();
        if (flat > 1.0E-3D) {
            zigzagAge = 0;
            zigzagSide = new Vec3(-v.z / flat, 0.0D, v.x / flat).scale(random.nextBoolean() ? 1.0D : -1.0D);
        }
    }

    /** Quanto ela anda de lado neste tick. Somado, vai e volta: a bola não sai do rumo. */
    static double zigzagStep(int age) {
        return ZIGZAG_WIDTH * (Math.sin((age + 1) * ZIGZAG_TURN) - Math.sin(age * ZIGZAG_TURN));
    }

    private void physics(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        if (curveTicks > 0) {
            curveTicks--;
            v = v.add(curve);
        }
        boolean water = isInWater();
        boolean emperor = emperorTicks > 0; // quase não cai nem perde força: vai longe
        v = v.add(0.0D, water ? 0.01D : -(emperor ? 0.012D : GRAVITY), 0.0D);
        double air = water ? 0.85D : emperor ? 0.995D : FutebolConfig.BALL_AIR_DRAG.get();
        v = v.multiply(air, 0.99D, air);
        if (onGround()) {
            double friction = emperor ? 0.97D : FutebolConfig.BALL_GROUND_FRICTION.get();
            v = v.multiply(friction, 1.0D, friction);
            if (v.horizontalDistanceSqr() < 0.04D) { // devagar: para logo, sem ficar "deslizando"
                v = v.multiply(0.75D, 1.0D, 0.75D);
            }
        }

        Vec3 zigzag = Vec3.ZERO;
        if (zigzagAge >= 0 && !onGround() && !water) { // no chão ela rola reto
            zigzag = zigzagSide.scale(zigzagStep(zigzagAge++));
            v = v.add(zigzag);
            if (!isHidden()) {
                level.sendParticles(MasterSkills.LIGHT_BLUE, getX(), getY() + 0.25D, getZ(), 2, 0.05D, 0.05D, 0.05D, 0.0D);
            }
        }

        int steps = (int) Math.max(1, Math.min(MAX_STEPS, Math.ceil(v.length() / 0.45D)));
        for (int i = 0; i < steps; i++) {
            Vec3 step = v.scale(1.0D / steps);
            Vec3 before = position();
            move(MoverType.SELF, step);
            Vec3 moved = position().subtract(before);

            if (Math.abs(moved.x - step.x) > 1.0E-5D) {
                v = new Vec3(-v.x * WALL_BOUNCE, v.y, v.z);
                zigzag = Vec3.ZERO;
                zigzagAge = -1;
                explode(level);
                emperorBoom(level);
                curveTicks = 0; // bater na parede acaba com o efeito
            }
            if (Math.abs(moved.z - step.z) > 1.0E-5D) {
                v = new Vec3(v.x, v.y, -v.z * WALL_BOUNCE);
                zigzag = Vec3.ZERO;
                zigzagAge = -1;
                explode(level);
                emperorBoom(level);
                curveTicks = 0;
            }
            if (Math.abs(moved.y - step.y) > 1.0E-5D) {
                if (step.y < 0.0D) { // bateu no chão
                    if (checkOut(level, getOnPos())) {
                        return;
                    }
                    double vy = -v.y * GROUND_BOUNCE;
                    v = new Vec3(v.x, Math.abs(vy) < 0.09D ? 0.0D : vy, v.z);
                } else {             // bateu no teto
                    v = new Vec3(v.x, -v.y * 0.3D, v.z);
                }
            }
            if (keeperCatch(v.length()) || geniusCatch(level) || checkGoal(level)) { // o goleiro pega antes de ela entrar
                return;
            }
            if (fiery) {
                lionStep(level);
            }
            if (isRemoved()) {
                return;
            }
        }
        v = v.subtract(zigzag); // o embalo guardado é só o do chute
        if (v.lengthSqr() < 9.0E-4D && onGround()) {
            v = Vec3.ZERO;
        }
        setDeltaMovement(v);
        if (!onGround()) {
            ground = null;
        }
    }

    // ------------------------------------------------------------ interação

    /** Bola solta que acerta a cabeça de quem está de chuteiras quica para cima (dá tempo de cabecear). */
    private boolean bounceOnHead(ServerPlayer p) {
        Vec3 v = getDeltaMovement();
        double height = getY() + getBbHeight() / 2.0D - p.getY();
        double dx = getX() - p.getX();
        double dz = getZ() - p.getZ();
        if (height < 1.35D || height > 2.2D || dx * dx + dz * dz > 0.4D || v.lengthSqr() < 0.02D
                || !(p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem)
                || Keeper.is(p)) {
            return false;
        }
        setDeltaMovement(-v.x * 0.2D, 0.3D, -v.z * 0.2D);
        noControlTicks = 10;
        lastToucher = p.getUUID();
        this.hasImpulse = true;
        playSound(SoundEvents.SLIME_BLOCK_HIT, 0.8F, 1.2F);
        return true;
    }

    /** Goleiros que podem alcançar a bola neste tick. Quase sempre fica vazia, e aí o resto da conta nem acontece. */
    private void findKeepers(ServerLevel level) {
        keepers.clear();
        if (fiery) {
            return; // o chute do Leão não pode ser defendido
        }
        double range = Keeper.maxReach() + getDeltaMovement().length() + 1.5D;
        for (ServerPlayer p : level.players()) {
            double dx = getX() - p.getX();
            double dz = getZ() - p.getZ();
            if (dx * dx + dz * dz > range * range || Math.abs(getY() - p.getY()) > range + 2.0D
                    || !Keeper.is(p) || !p.isAlive() || p.isSpectator() || Keeper.heldBall(p) != null || MasterSkills.held(p)) {
                continue;
            }
            UUID id = p.getUUID();
            boolean blocked = noCatchTicks > 0 && (noCatchFor == null || noCatchFor.equals(id));
            if (!blocked && !id.equals(droppedBy) && !isStreetLocked(p) && !passesThrough(p)) {
                keepers.add(p);
            }
        }
        for (KeeperNpc npc : KeeperNpc.LOADED) {
            if (npc.level() == level && distanceToSqr(npc) <= (range + 2.0D) * (range + 2.0D) && !VampireSkill.frozen(npc) && npc.canCatch(this)
                    && (noCatchTicks == 0 || (noCatchFor != null && !noCatchFor.equals(npc.getUUID())))
                    && !npc.getUUID().equals(droppedBy) && !isStreetLocked(npc) && !passesThrough(npc)) {
                keepers.add(npc);
            }
        }
    }

    /** O goleiro mais perto pega a bola, se alcançar. */
    boolean keeperCatch(double speed) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < keepers.size(); i++) {
            double d = Keeper.grab(keepers.get(i), getBoundingBox(), speed);
            if (d >= 0.0D && d < bestDist) {
                bestDist = d;
                best = keepers.get(i);
            }
        }
        if (best == null) {
            return false;
        }
        catchBy(best);
        return true;
    }

    /** Quem largou a bola só pega de novo depois de se afastar dela. */
    private void forgetDropper(ServerLevel level) {
        Entity p = droppedBy == null ? null : level.getEntity(droppedBy);
        if (p == null || distanceToSqr(p) > (Keeper.isAny(p) ? 7.5D : 3.6D)) { // o goleiro pega de mais longe
            droppedBy = null;
        }
    }

    /** Bola livre encostando em quem está de chuteiras: quica na cabeça ou é dominada. */
    private void touchPlayers(ServerLevel level) {
        if (geniusCatch(level)) {
            return;
        }
        if (noControlTicks > 0) {
            LivingEntity ally = FootballManager.footballer(level, passTarget);
            if (ally != null && ally.level() == level && ally.isAlive() && !ally.isSpectator() && FootballManager.hasBoots(ally) && !VampireSkill.frozen(ally)) {
                tryControl(ally, getDeltaMovement().length());
            }
            return;
        }
        double speed = getDeltaMovement().length();
        for (LivingEntity p : FootballManager.footballers(level)) {
            double dx = getX() - p.getX();
            double dz = getZ() - p.getZ();
            if (dx * dx + dz * dz > 0.81D || Math.abs(getY() - p.getY()) > 2.5D || p.isSpectator() || !p.isAlive()
                    || p.getUUID().equals(droppedBy) || !FootballManager.hasBoots(p) || MasterSkills.held(p) || passesThrough(p)) {
                continue;
            }
            if ((!fiery && p instanceof ServerPlayer player && !p.getUUID().equals(demonTarget) && bounceOnHead(player)) || tryControl(p, speed)) { // o passe do Demônio não quica na cabeça de quem recebe
                return;
            }
        }
    }

    /** Gênio Preguiçoso: qualquer bola aérea que passe por ele é dominada, venha na velocidade que vier (menos o chute do Leão). */
    private boolean geniusCatch(ServerLevel level) {
        if (!ModeSkills.anyGenius() || fiery || onGround() || !isFree()
                || (noCatchTicks > 0 && noCatchFor == null)) { // o chute do Leão acabou de explodir nele
            return false;
        }
        for (ServerPlayer p : level.players()) {
            UUID id = p.getUUID();
            if ((noControlTicks > 0 && (lastToucher == null || lastToucher.equals(id))) || id.equals(droppedBy) // acabou de sair do pé dele
                    || !ModeSkills.geniusReaches(p, this) || isProtectedFrom(p) || MasterSkills.held(p)) {
                continue;
            }
            Vec3 from = position();
            stolenBy(p);
            ModeSkills.geniusTrap(p, from);
            return true;
        }
        return false;
    }

    private boolean tryControl(LivingEntity p, double speed) {
        double dx = getX() - p.getX();
        double dz = getZ() - p.getZ();
        if (dx * dx + dz * dz > 0.81D || Math.abs(getY() - p.getY()) > 1.3D
                || (speed > FutebolConfig.CONTROL_MAX_SPEED.get() && !p.getUUID().equals(demonTarget)) || isProtectedFrom(p)) {
            return false;
        }
        RankedScore.received((ServerLevel) level(), striker, p);
        striker = null;
        touchedBy(p);
        endShark();
        emperorTicks = 0;
        netSafe = netSafe && p.getUUID().equals(lastToucher); // era o goleiro e tirou a luva: ainda não é gol
        controller = p.getUUID();
        passTarget = null;
        noBumpTicks = 10;
        bumpLoser = null;
        lastToucher = controller;
        fiery = false;
        hitByShot.clear();
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.6F, 1.5F);
        return true;
    }

    /** Bola dominada: fica um pouco à frente dos pés, "quicando" enquanto o jogador corre. */
    private void tickControlled(ServerLevel level) {
        LivingEntity c = FootballManager.footballer(level, controller);
        if (c == null || !c.isAlive() || c.isSpectator() || c.level() != level
                || !FootballManager.hasBoots(c) || distanceToSqr(c) > 9.0D) {
            loseControl();
            return;
        }
        if (bumped(level, c)) {
            return;
        }
        double mx = c.getX() - c.xo;
        double mz = c.getZ() - c.zo;
        double speed = Math.sqrt(mx * mx + mz * mz);
        double dirX;
        double dirZ;
        if (speed > 0.03D) {
            dirX = mx / speed;
            dirZ = mz / speed;
        } else {
            Vec3 look = c.getLookAngle();
            double len = Math.sqrt(look.x * look.x + look.z * look.z);
            dirX = len > 1.0E-4D ? look.x / len : 0.0D;
            dirZ = len > 1.0E-4D ? look.z / len : 1.0D;
        }
        double wobble = speed > 0.03D ? 0.18D * Math.sin(tickCount * 0.85D) : 0.0D;
        double dist = 0.72D + wobble;
        Vec3 target = new Vec3(c.getX() + dirX * dist, c.getY(), c.getZ() + dirZ * dist);

        // se o ponto está dentro de um bloco, chega mais perto do jogador
        if (!level.noCollision(this, getBoundingBox().move(target.x - getX(), target.y - getY(), target.z - getZ()))) {
            target = new Vec3(c.getX() + dirX * 0.3D, c.getY(), c.getZ() + dirZ * 0.3D);
            if (!level.noCollision(this, getBoundingBox().move(target.x - getX(), target.y - getY(), target.z - getZ()))) {
                return;
            }
        }
        setPos(target.x, target.y, target.z);
        setDeltaMovement(dirX * speed, 0.0D, dirZ * speed); // se soltar, segue com o embalo
        this.fallDistance = 0.0F;
        if (checkOut(level, BlockPos.containing(getX(), getY() - 0.1D, getZ()))) {
            return; // saiu conduzindo pela lateral (pular por cima do bloco com a bola não conta)
        }
        if (Keeper.isAny(c)) {
            netSafe = true; // goleiro anda pela rede com a bola sem ser gol
        }
        if (!keeperCatch(0.0D)) {
            checkGoal(level); // correr com a bola para dentro do gol também vale
        }
    }

    /**
     * Trombada: o adversário que encosta em quem conduz a bola fica com ela. Não vale se ele driblar ou estiver fora do chão.
     * Do Jogador NPC até os companheiros tiram: ele não sabe devolver.
     */
    private boolean bumped(ServerLevel level, LivingEntity owner) {
        AABB body = owner.getBoundingBox().inflate(0.1D, 0.0D, 0.1D); // jogadores se empurram: encostar já conta
        if (bumpLoser != null) {
            Player loser = level.getPlayerByUUID(bumpLoser);
            if (loser == null || !body.intersects(loser.getBoundingBox())) {
                bumpLoser = null;
            }
        }
        if (noBumpTicks > 0) {
            noBumpTicks--;
            return false;
        }
        if (!owner.onGround() || owner.isPassenger() || (owner instanceof ServerPlayer o && FootballManager.isDribbling(o))) {
            return false;
        }
        for (ServerPlayer p : level.players()) {
            int boss = p != owner && p.distanceToSqr(owner) < 9.0D ? BossSkill.aura(p) : BossSkill.NONE; // o modo do Chefe do time dele
            if (p == owner || p.getUUID().equals(bumpLoser) || !p.isAlive() || p.isSpectator() || p.isPassenger()
                    || !body.intersects(BlockerSkill.guarding(p.getUUID(), level.getGameTime()) ? BlockerSkill.wall(p) // na parede do Modo Sex a bola também fica
                            : boss == BossSkill.WALL ? p.getBoundingBox().inflate(BossSkill.WALL_REACH, 0.0D, BossSkill.WALL_REACH) : p.getBoundingBox())
                    || !FootballManager.hasBoots(p) || (Teams.sameTeam(owner, p) && !(owner instanceof PlayerNpc))) {
                continue;
            }
            if (MasterSkills.held(p)) {
                continue; // parado no tempo (ou dançando) não tromba em ninguém
            }
            if (owner instanceof ServerPlayer o && MasterSkills.trip(o, p)) {
                continue;
            }
            if (isProtectedFrom(p) || (boss == BossSkill.BERSERKER && !insists(p))) {
                continue;
            }
            if (owner instanceof ServerPlayer o && DribblerSkill.dodgesBump(o, p)) {
                continue;
            }
            stolenBy(p);
            FootballManager.msg(owner, "message.futebol.bumped", p.getDisplayName());
            level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1.0F, 0.8F);
            return true;
        }
        return false;
    }

    /** Com o Berserker, só rouba depois de ficar um tempo encostado. */
    private boolean insists(ServerPlayer p) {
        if (!p.getUUID().equals(bumpBy) || tickCount - bumpLast > 3) {
            bumpBy = p.getUUID();
            bumpCount = 0;
        }
        bumpLast = tickCount;
        return ++bumpCount >= BossSkill.BERSERKER_TICKS;
    }

    private void loseControl() {
        controller = null;
        noControlTicks = 10;
    }

    private void setHolder(@Nullable LivingEntity p) {
        if (holder != null) {
            Keeper.setHeld(holder, null);
        }
        holder = p == null ? null : p.getUUID();
        if (p != null) {
            Keeper.setHeld(holder, this);
        }
        this.entityData.set(HOLDER, p == null ? 0 : p.getId());
    }

    private void catchBy(LivingEntity p) {
        RankedScore.caught((ServerLevel) level(), controller != null ? controller : striker, p);
        striker = null;
        touchedBy(p);
        endShark();
        emperorBoom((ServerLevel) level());
        setHolder(p);
        controller = null;
        passTarget = null;
        droppedBy = null;
        lastToucher = p.getUUID();
        fiery = false;
        netSafe = true;
        ground = null;
        curveTicks = 0;
        if (!Keeper.isDiving(p)) { // no mergulho continua a animação dele
            Keeper.animate(p, ClientAnimData.CATCH);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.7F);
        moveToHands(p);
    }

    private void tickHeld(ServerLevel level) {
        LivingEntity h = level.getServer().getPlayerList().getPlayer(holder);
        if (h == null && level.getEntity(holder) instanceof KeeperNpc npc) {
            h = npc; // morreu, sumiu ou o chunk dele descarregou: cai no release aqui embaixo
        }
        if (h == null || !h.isAlive() || h.isSpectator() || h.level() != level || !Keeper.isAny(h)) {
            release();
            return;
        }
        moveToHands(h);
    }

    private void moveToHands(LivingEntity p) {
        setPos(handsOf(p, p.getEyePosition(), p.getLookAngle()));
        setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
    }

    /** Onde fica a bola na mão do goleiro: na frente do peito e nunca enterrada no chão (deitado, o olho fica baixo). */
    public static Vec3 handsOf(Entity keeper, Vec3 eye, Vec3 look) {
        double feet = eye.y - keeper.getEyeHeight();
        return new Vec3(eye.x + look.x * 0.75D, Math.max(feet + 0.02D, eye.y + look.y * 0.75D - 0.7625D), eye.z + look.z * 0.75D);
    }

    public void release() {
        leavePlayer(null);
        noCatchTicks = 15;
        noCatchFor = null;
        noControlTicks = 15;
    }

    /** Sai da mão ou do pé de quem estava com ela. Só fica imune ao gol se veio de um goleiro dentro da rede. */
    private void leavePlayer(@Nullable LivingEntity toucher) {
        netSafe = netSafe && (toucher == null || Keeper.isAny(toucher)) && isInNet((ServerLevel) level());
        setHolder(null);
        controller = null;
        passTarget = null;
        ground = null;
    }

    // ------------------------------------------------------- ações dos jogadores

    /** Dá a velocidade à bola (chute, passe, lançamento). */
    public void launch(Vec3 velocity, @Nullable LivingEntity toucher, boolean fiery) {
        stopRiding(); // chutada para fora da torre do Gotham
        touchedBy(null);
        endShark();
        this.emperorTicks = 0;
        this.droppedBy = null;
        leavePlayer(toucher);
        this.noCatchTicks = 12; // só quem chutou: goleiro defende chute à queima-roupa
        this.noCatchFor = toucher == null ? null : toucher.getUUID();
        this.noControlTicks = 12;
        this.passTarget = null;
        if (toucher != null) {
            RankedScore.received((ServerLevel) level(), striker, toucher); // tocou de primeira
            this.lastToucher = toucher.getUUID();
        }
        this.striker = toucher == null ? null : toucher.getUUID();
        this.fiery = fiery;
        this.hitByShot.clear();
        this.curveTicks = 0;
        this.zigzagAge = -1;
        setDeltaMovement(velocity.scale(FutebolConfig.BALL_SPEED_SCALE.get()));
        this.hasImpulse = true;
    }

    /** Chamado logo depois do launch de um passe: o aliado pode dominar assim que a bola chegar. */
    public void passTo(LivingEntity ally) {
        this.passTarget = ally.getUUID();
    }

    /** Passe por cima: quem lançou não pega de volta enquanto ela ainda está no ar. */
    public void keepAwayFrom(LivingEntity thrower, int ticks) {
        this.noCatchFor = thrower.getUUID();
        this.noCatchTicks = ticks;
    }

    /** Larga a bola parada onde está (se estava nas mãos, cai no chão). */
    public void drop(LivingEntity p) {
        endShark();
        emperorTicks = 0;
        leavePlayer(p);
        this.striker = null;
        this.droppedBy = p.getUUID();
        this.lastToucher = p.getUUID();
        setDeltaMovement(Vec3.ZERO);
        this.hasImpulse = true;
    }

    /** Roubada (carrinho, investida, Cobra): quem roubou passa a conduzir a bola. */
    public void stolenBy(LivingEntity thief) {
        UUID owner = controller != null ? controller : holder;
        if (owner != null) {
            RankedScore.stolen((ServerLevel) level(), owner, thief);
        } else {
            RankedScore.received((ServerLevel) level(), striker, thief); // passe guiado que chegou
        }
        striker = null;
        touchedBy(thief);
        endShark();
        emperorTicks = 0;
        this.droppedBy = null;
        this.bumpLoser = controller;
        leavePlayer(thief);
        this.controller = thief.getUUID();
        this.lastToucher = thief.getUUID();
        this.noCatchTicks = 15;
        this.noCatchFor = null;
        this.noControlTicks = 0;
        this.passTarget = null;
        this.noBumpTicks = 20;
        this.fiery = false;
        Vec3 look = thief.getLookAngle();
        Vec3 fwd = new Vec3(look.x, 0.0D, look.z).normalize();
        setPos(thief.getX() + fwd.x * 0.7D, thief.getY(), thief.getZ() + fwd.z * 0.7D);
        setDeltaMovement(Vec3.ZERO);
    }

    /** Com o Estilo de Rua, quem está com a bola não pode ser desarmado por ninguém. */
    private boolean isStreetLocked(LivingEntity other) {
        if (controller == null || controller.equals(other.getUUID())) {
            return false;
        }
        long now = level().getGameTime();
        if (FootballManager.isStreetActive(controller, now) || BlockerSkill.guarding(controller, now) || MasterSkills.unstealable(controller, now)) {
            return true;
        }
        ServerPlayer owner = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(controller);
        return owner != null && NewSkills.mageLocked(owner, now); // Imperador com o super chute do Mago
    }

    /** Só no cliente: brilha apenas para quem está com o Estilo de Rua ou com o Destruidor. */
    @Override
    public boolean isCurrentlyGlowing() {
        if (isHidden()) {
            return false; // chute do Demônio: some até para quem veria o contorno dela
        }
        return (level().isClientSide && (ClientFootballData.street || ClientFootballData.destroyer) && !isDead()) || super.isCurrentlyGlowing();
    }

    /** Torre do Gotham, Estilo de Rua e o Imperador marcado pelo Mago: ninguém rouba. */
    public boolean isProtectedFrom(LivingEntity thief) {
        if (getVehicle() instanceof RookEntity) {
            return true; // ninguém rouba a bola que a torre está levando
        }
        if (grabber != null) {
            return true; // já está nas Mãos Mágicas
        }
        if (dribblerPass != null && dribblerPass.lockedFor(thief)) {
            return true;
        }
        return isStreetLocked(thief);
    }

    // ------------------------------------------------------------ gol e fora

    boolean checkGoal(ServerLevel level) {
        GoalBlock net = netAt(level);
        if (net == null) {
            netSafe = false;
            return false;
        }
        if (netSafe) {
            return false;
        }
        score(level, net);
        return true;
    }

    private boolean isInNet(ServerLevel level) {
        return netAt(level) != null;
    }

    /** Rede em que ela está encostando, ou null. Entre uma normal e uma colorida vale a colorida, que conta no placar. */
    @Nullable
    private GoalBlock netAt(ServerLevel level) {
        GoalBlock found = null;
        AABB b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(b.minX); x <= Mth.floor(b.maxX); x++) {
            for (int y = Mth.floor(b.minY); y <= Mth.floor(b.maxY); y++) {
                for (int z = Mth.floor(b.minZ); z <= Mth.floor(b.maxZ); z++) {
                    p.set(x, y, z);
                    if (level.getBlockState(p).getBlock() instanceof GoalBlock net) {
                        if (net.color() != null) {
                            return net;
                        }
                        found = net;
                    }
                }
            }
        }
        return found;
    }

    /**
     * Fora: a bola caiu (ou rolou) em cima de um bloco de Fora e vai para a mão do goleiro daquela cor.
     * Sem goleiro da cor em campo não acontece nada. Cada bloco é conferido uma vez só enquanto ela está em cima dele.
     */
    private boolean checkOut(ServerLevel level, BlockPos below) {
        if (below.equals(ground)) {
            return false;
        }
        ground = below;
        if (!(level.getBlockState(below).getBlock() instanceof OutBlock out)) {
            return false;
        }
        if (!ghost) {
            reveal(); // o passe invisível só aparece se um goleiro ficar com ela (catchBy)
        }
        LivingEntity keeper = Keeper.nearest(level, position(), out.color());
        if (keeper == null) { // sem goleiro jogador: serve o NPC
            keeper = KeeperNpc.nearest(level, position(), out.color());
        }
        if (keeper == null) {
            return false;
        }
        double range = FutebolConfig.OUT_RANGE.get();
        Component text = Component.translatable("message.futebol.out", keeper.getDisplayName());
        for (ServerPlayer p : level.players()) {
            if (distanceToSqr(p) <= range * range) {
                p.displayClientMessage(text, true);
            }
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 2.0F, 1.9F); // apito
        controller = null; // foi entregue a ele: não é defesa
        striker = null;
        catchBy(keeper);
        return true;
    }

    private void score(ServerLevel level, GoalBlock net) {
        Entity scorer = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        if (scorer == null && lastToucher != null) {
            scorer = level.getEntity(lastToucher); // goleiro NPC
        }
        Component name = scorer != null ? scorer.getDisplayName() : Component.literal("?");
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.futebol.goal", name), false);
        level.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 0.3D, getZ(), 40, 0.5D, 0.5D, 0.5D, 0.15D);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 2.0F, 1.0F);
        RankedScore.goal(level, lastToucher, blockPosition(), net.color());
        Match.goal(level, blockPosition(), net.color());
        if (scorer instanceof ServerPlayer player) {
            Speech.goal(level, player, position(), net.color());
        }
        VampireSkill.goal(level);
        Match.playersAround(level, blockPosition()).forEach(FootballManager::endModes);
        killBall(60);
        afterGoal = true;
    }

    /** Partida começou ou acabou: volta agora para o meio de campo, esteja em que estado estiver. */
    void reset(ServerLevel level, BlockPos mid) {
        killBall(0);
        revive(level, mid);
    }

    /** Bola "morta": some e, depois de um tempo, reaparece no meio campo mais próximo. */
    private void killBall(int ticksUntilRespawn) {
        touchedBy(null);
        emperorBoom((ServerLevel) level());
        endShark();
        stopRiding();
        setDead(true);
        curveTicks = 0;
        deadTicks = ticksUntilRespawn;
        setHolder(null);
        controller = null;
        striker = null;
        passTarget = null;
        netSafe = false;
        ground = null;
        fiery = false;
        setDeltaMovement(Vec3.ZERO);
    }

    private void tickDead(ServerLevel level) {
        if (--deadTicks > 0) {
            return;
        }
        BlockPos mid = FootballSavedData.get(level).nearest(blockPosition());
        if (mid == null) {
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.futebol.no_midfield"), false);
            discard();
            return;
        }
        if (!level.hasChunkAt(mid)) {
            deadTicks = 20; // espera o chunk carregar
            return;
        }
        boolean goal = afterGoal;
        revive(level, mid);
        if (goal) {
            Match.afterGoal(level, mid);
        }
    }

    void cancelReturn() {
        afterGoal = false;
    }

    private void revive(ServerLevel level, BlockPos mid) {
        afterGoal = false;
        setPos(mid.getX() + 0.5D, mid.getY() + 1.0D, mid.getZ() + 0.5D);
        setDeltaMovement(0.0D, 0.25D, 0.0D);
        lastToucher = null;
        noControlTicks = 20;
        setDead(false);
        level.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 15, 0.3D, 0.3D, 0.3D, 0.03D);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    // ------------------------------------------------------------- imperador

    /** Chamado logo depois do launch. */
    public void startEmperor() {
        emperorTicks = 60;
        mageShot = false;
        boom((ServerLevel) level());
    }

    /** Super chute dado pelo Mago: voa como o do Imperador, em roxo. Chamado logo depois do launch. */
    public void startMageShot() {
        emperorTicks = 60;
        mageShot = true;
        boom((ServerLevel) level());
    }

    /** Explosão azul (Imperador) ou roxa (Mago). Com a bola invisível fica só o som. */
    private void boom(ServerLevel level) {
        Vec3 at = position().add(0.0D, 0.3D, 0.0D);
        if (isHidden()) {
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0F, 1.0F);
        } else if (mageShot) {
            NewSkills.mageBlast(level, at);
        } else {
            SkillFx.blast(level, at);
        }
    }

    private void emperorTick(ServerLevel level) {
        if (mageShot && !isHidden()) {
            NewSkills.mageTrail(level, new Vec3(xo, yo, zo), position());
        } else if (!isHidden()) {
            SkillFx.emperorTrail(level, position().add(0.0D, 0.3D, 0.0D));
        }
        ServerPlayer shooter = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        boolean hit = !level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4D),
                e -> e != shooter && !e.isSpectator() && (shooter == null || !Teams.sameTeam(shooter, e))).isEmpty();
        if (hit || --emperorTicks <= 0 || getDeltaMovement().lengthSqr() < 0.64D) {
            emperorBoom(level);
        }
    }

    /** Explosão só visual e sonora: não quebra blocos, não dá dano e não empurra. */
    private void emperorBoom(ServerLevel level) {
        if (emperorTicks == 0) {
            return;
        }
        emperorTicks = 0;
        boom(level);
    }

    // --------------------------------------------------------------- demônio

    /** Chute do Demônio: some para todo mundo. Chamado logo depois do launch, antes de qualquer efeito do chute. */
    void hide(int ticks) {
        hiddenTicks = ticks;
        this.entityData.set(HIDDEN, true);
    }

    private void reveal() {
        hiddenTicks = 0;
        this.entityData.set(HIDDEN, false);
    }

    public boolean isHidden() {
        return this.entityData.get(HIDDEN);
    }

    /** Alguém dominou, agarrou ou chutou (ou ela saiu do jogo): reaparece, e o passe do Demônio só vale se foi o aliado certo. */
    private void touchedBy(@Nullable LivingEntity p) {
        VampireSkill.release(this);
        reveal();
        UUID target = demonTarget;
        demonTarget = null;
        demonLast = null;
        if (p != null && p.getUUID().equals(target)) {
            DemonSkill.received(p);
        }
    }

    /** Passe do Demônio: sai do pé já marcado para o aliado. A direção vem de aimDemon, chamado logo depois. */
    void startDemon(ServerPlayer passer, LivingEntity ally) {
        launch(Vec3.ZERO, passer, false);
        passTo(ally);
        demonTarget = ally.getUUID();
        this.setOnGround(false);
    }

    /** Arco alto, puxado para o lado por "pull", que cai no pé do aliado depois de "ticks". */
    void aimDemon(LivingEntity ally, Vec3 pull, int ticks) {
        curve = pull;
        curveTicks = ticks;
        setDeltaMovement(DemonSkill.aim(ally.position().subtract(position()), pull, ticks));
    }

    /** No voo ela acompanha o aliado se ele andar. Bateu em algo, ou ele foi teleportado: segue como bola comum. */
    private void tickDemon(ServerLevel level) {
        LivingEntity ally = FootballManager.footballer(level, demonTarget);
        if (curveTicks <= 0 || ally == null || !ally.isAlive() || ally.isSpectator() || ally.level() != level
                || (demonLast != null && demonLast.distanceToSqr(ally.position()) > 9.0D)) {
            return;
        }
        Vec3 change = DemonSkill.aim(ally.position().subtract(position()), curve, curveTicks).subtract(getDeltaMovement());
        double much = change.length();
        setDeltaMovement(getDeltaMovement().add(much > 0.35D ? change.scale(0.35D / much) : change));
        if (demonLast == null || curveTicks % 4 == 0) {
            DemonSkill.trail(this, path(curveTicks));
        }
        demonLast = ally.position();
    }

    /** Invisível: também sem sombra, e sem a caixa do F3+B. */
    @Override
    public boolean isInvisible() {
        return isHidden() || super.isInvisible();
    }

    /** Cair na água respingaria no lugar exato em que ela está. */
    @Override
    protected void doWaterSplashEffect() {
        if (!isHidden()) {
            super.doWaterSplashEffect();
        }
    }

    // ------------------------------------------------------------------ mago

    private static final double MAGE_SPEED = 1.8D; // era 2.5 até a v29

    /** Passe reto e muito rápido até o pé do aliado marcado. */
    public void startMage(ServerPlayer passer, LivingEntity ally) {
        launch(Vec3.ZERO, passer, false);
        mageTarget = ally.getUUID();
        mageTicks = 60;
        this.setOnGround(false);
    }

    private void tickMage(ServerLevel level) {
        LivingEntity ally = FootballManager.footballer(level, mageTarget);
        if (--mageTicks <= 0 || ally == null || !ally.isAlive() || ally.isSpectator() || ally.level() != level) {
            mageTarget = null;
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 from = position();
        Vec3 to = ally.position().add(0.0D, 0.05D, 0.0D).subtract(from);
        double dist = to.length();
        double run = Math.min(MAGE_SPEED, dist);
        int steps = Math.max(1, (int) Math.ceil(run / 0.4D));
        Vec3 step = dist < 1.0E-4D ? Vec3.ZERO : to.scale(run / dist / steps);
        for (int i = 0; i < steps; i++) {
            Vec3 before = position();
            move(MoverType.SELF, step);
            Vec3 moved = position().subtract(before);
            boolean blocked = Math.abs(moved.x - step.x) > 1.0E-5D || Math.abs(moved.z - step.z) > 1.0E-5D;
            if (blocked) { // degrau de 1 bloco: passa por cima; parede: o passe acaba ali
                if (!level.noCollision(this, getBoundingBox().move(step.x, 1.05D, step.z))) {
                    mageTarget = null;
                    setDeltaMovement(Vec3.ZERO);
                    return;
                }
                setPos(getX() + step.x, getY() + 1.05D, getZ() + step.z);
            }
            double dx = ally.getX() - getX();
            double dz = ally.getZ() - getZ();
            if (dx * dx + dz * dz < 1.0D && Math.abs(ally.getY() - getY()) < 2.0D) { // chegou no pé
                NewSkills.mageTrail(level, from, position());
                if (FootballManager.hasBoots(ally)) {
                    stolenBy(ally);
                    NewSkills.mageArrived(ally);
                } else {
                    mageTarget = null;
                    setDeltaMovement(Vec3.ZERO);
                }
                return;
            }
            if (checkGoal(level)) {
                return;
            }
        }
        setDeltaMovement(step.scale(steps));
        NewSkills.mageTrail(level, from, position());
    }

    // -------------------------------------------------------------- guardião

    /** Passe do Mago em voo: ninguém intercepta. */
    public boolean isMagePass() {
        return mageTarget != null;
    }

    /** Solta de verdade: não está com ninguém, nem na torre, nem num passe teleguiado. */
    public boolean isFree() {
        return grabber == null && holder == null && controller == null && sharkTarget == null && mageTarget == null && dribblerPass == null && !isPassenger();
    }

    /** Monstro dos Dribles: sai já na velocidade do passe, para o goleiro ser conferido desde o primeiro tick. */
    void startDribblerPass(ServerPlayer passer, DribblerPass pass, Vec3 goal) {
        launch(Vec3.ZERO, passer, false);
        dribblerPass = pass;
        setDeltaMovement(goal.subtract(position()).normalize().scale(DribblerPass.SPEED));
        this.setOnGround(false);
    }

    void endDribblerPass(Vec3 velocity) {
        dribblerPass = null;
        setDeltaMovement(velocity);
    }

    /** O Guardião pode agarrar agora? As mesmas proibições de findKeepers, para bola solta. */
    boolean canBeCaughtBy(ServerPlayer p) {
        UUID id = p.getUUID();
        return !isDead() && !fiery && isFree() && !(noCatchTicks > 0 && (noCatchFor == null || noCatchFor.equals(id)))
                && !id.equals(droppedBy) && !isProtectedFrom(p);
    }

    /** O Guardião se teleportou até ela: vai para as mãos dele. */
    void caughtInAir(ServerPlayer p) {
        catchBy(p);
    }

    /** Onde ela vai estar em cada um dos próximos ticks, até bater em alguma coisa. Repete a conta de physics. */
    public List<Vec3> path(int ticks) {
        List<Vec3> path = new ArrayList<>(ticks + 1);
        Vec3 at = position();
        Vec3 v = getDeltaMovement();
        path.add(at);
        double normalAir = FutebolConfig.BALL_AIR_DRAG.get();
        for (int i = 0; i < ticks; i++) {
            boolean emperor = emperorTicks > i;
            if (curveTicks > i) {
                v = v.add(curve);
            }
            double air = emperor ? 0.995D : normalAir;
            v = v.add(0.0D, -(emperor ? 0.012D : GRAVITY), 0.0D).multiply(air, 0.99D, air);
            Vec3 next = at.add(v);
            HitResult hit = level().clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                path.add(hit.getLocation());
                break;
            }
            path.add(next);
            at = next;
        }
        return path;
    }

    /** Onde ela vai cair, contando a curva e as batidas em parede e teto. Null se não cair em nada nos próximos 10 segundos. */
    @Nullable
    Vec3 landing() {
        Vec3 at = position();
        Vec3 v = getDeltaMovement();
        double normalAir = FutebolConfig.BALL_AIR_DRAG.get();
        Vec3 bend = curve;
        int bendTicks = curveTicks;
        int strong = emperorTicks;
        for (int i = 0; i < 200; i++) {
            if (bendTicks-- > 0) {
                v = v.add(bend);
            }
            boolean emperor = strong-- > 0;
            double air = emperor ? 0.995D : normalAir;
            v = v.add(0.0D, -(emperor ? 0.012D : GRAVITY), 0.0D).multiply(air, 0.99D, air);
            BlockHitResult hit = level().clip(new ClipContext(at, at.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.MISS) {
                at = at.add(v);
                continue;
            }
            Direction face = hit.getDirection();
            if (face == Direction.UP) {
                return hit.getLocation();
            }
            at = hit.getLocation().add(face.getStepX() * 0.01D, face.getStepY() * 0.01D, face.getStepZ() * 0.01D);
            v = switch (face.getAxis()) { // as mesmas perdas de physics
                case X -> new Vec3(-v.x * WALL_BOUNCE, v.y, v.z);
                case Z -> new Vec3(v.x, v.y, -v.z * WALL_BOUNCE);
                case Y -> new Vec3(v.x, -v.y * 0.3D, v.z);
            };
            bendTicks = face.getAxis().isHorizontal() ? 0 : bendTicks;
            strong = face.getAxis().isHorizontal() ? 0 : strong;
        }
        return null;
    }

    // --------------------------------------------------------- mãos mágicas

    public boolean isGrabbed() {
        return grabber != null;
    }

    boolean isGrabbedBy(UUID id) {
        return id.equals(grabber) && !isRemoved();
    }

    /** Umber: a mão agarrou. Ela fica parada um instante e depois viaja até as mãos dele (tickGrab). */
    void startGrab(ServerPlayer p) {
        stopRiding();
        touchedBy(null);
        endShark();
        leavePlayer(null);
        emperorTicks = 0;
        curveTicks = 0;
        droppedBy = null;
        bumpLoser = null;
        fiery = false;
        hitByShot.clear();
        lastToucher = p.getUUID();
        grabber = p.getUUID();
        grabAge = 0;
        grabFrom = position();
        grabFree = grabFrom;
        setDeltaMovement(Vec3.ZERO);
        this.hasImpulse = true;
    }

    private void tickGrab(ServerLevel level) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(grabber);
        if (p == null || !p.isAlive() || p.isSpectator() || p.level() != level || MasterSkills.held(p)) {
            dropGrab();
            return;
        }
        this.fallDistance = 0.0F;
        setDeltaMovement(Vec3.ZERO);
        if (++grabAge <= UmberSkill.GRAB_HOLD) {
            return; // sendo agarrada
        }
        double k = Math.min(1.0D, (grabAge - UmberSkill.GRAB_HOLD) / (double) (UmberSkill.GRAB_TICKS - UmberSkill.GRAB_HOLD));
        Vec3 hands = handsOf(p, p.getEyePosition(), p.getLookAngle());
        Vec3 next = grabFrom.lerp(hands, k * k * (3.0D - 2.0D * k)); // sai e chega devagar
        if (!level.isPositionEntityTicking(BlockPos.containing(next))) {
            next = hands; // no meio do caminho há um pedaço do mundo que não está carregado: ela sumiria lá
        }
        setPos(next);
        if (level.noCollision(this)) {
            grabFree = next;
        }
        if (grabAge < UmberSkill.GRAB_TICKS) {
            return;
        }
        if (Keeper.is(p) && Keeper.heldBall(p) == null) {
            catchBy(p);
        } else if (FootballManager.hasBoots(p)) { // guardou as luvas no caminho: chega no pé
            stolenBy(p);
        } else {
            dropGrab();
        }
    }

    /** A mão soltou (ele morreu, saiu, o tempo parou...): cai de onde está. Não faz nada se ela não estava sendo puxada. */
    void dropGrab() {
        if (grabber == null) {
            return;
        }
        grabber = null;
        setPos(grabFree);
        setDeltaMovement(Vec3.ZERO);
        netSafe = true; // solta dentro de uma rede não é gol; saiu dela, volta a valer
        this.hasImpulse = true;
    }

    // --------------------------------------------------------------- tubarão

    /** Passe rasteiro que persegue o aliado. */
    public void startShark(ServerPlayer passer, LivingEntity ally) {
        launch(Vec3.ZERO, passer, false);
        sharkTarget = ally.getUUID();
        sharkTicks = 120;
        updateShark(ally.position().subtract(position()));
    }

    /**
     * Passe do Segundo Lugar: rasteiro e guiado como o do Tubarão, mas invisível o caminho inteiro, sem barbatana nem rastro.
     * Só o aliado escolhido ou um adversário param ela no caminho.
     */
    void startGhost(ServerPlayer passer, LivingEntity ally, double speed, int ticks) {
        launch(Vec3.ZERO, passer, false);
        passTo(ally);
        sharkTarget = ally.getUUID();
        sharkTicks = ticks;
        ghost = true;
        ghostSpeed = speed;
        hide(ticks + 20);
    }

    /** O passe invisível não para em quem deu nem nos outros companheiros que estiverem no caminho. */
    private boolean passesThrough(LivingEntity e) {
        if (!ghost || sharkTarget == null || e.getUUID().equals(sharkTarget)) {
            return false;
        }
        LivingEntity passer = FootballManager.footballer((ServerLevel) level(), lastToucher);
        return passer != null && (passer == e || Teams.sameTeam(passer, e));
    }

    private void updateShark(Vec3 to) {
        if (ghost) {
            return;
        }
        double dist = Math.sqrt(to.x * to.x + to.z * to.z);
        // enterrada no caminho; sai do chão quando chega perto do aliado
        this.entityData.set(SHARK, (float) Mth.clamp((dist - 1.0D) / 2.0D, 0.0D, 1.0D));
        this.entityData.set(FIN_YAW, (float) Math.toDegrees(Math.atan2(-to.x, to.z)));
    }

    private void endShark() {
        mageTarget = null; // o passe do Mago acaba nas mesmas situações
        dribblerPass = null; // e o do Monstro dos Dribles também
        grabber = null; // e as Mãos Mágicas
        if (sharkTarget == null) {
            return;
        }
        sharkTarget = null;
        if (ghost) {
            ghost = false;
            reveal();
            return;
        }
        this.entityData.set(SHARK, -1.0F);
        SkillFx.splash((ServerLevel) level(), position());
    }

    private void tickShark(ServerLevel level) {
        LivingEntity ally = FootballManager.footballer(level, sharkTarget);
        if (--sharkTicks <= 0 || ally == null || !ally.isAlive() || ally.isSpectator() || ally.level() != level) {
            endShark();
            return;
        }
        Vec3 to = ally.position().subtract(position());
        double dist = Math.sqrt(to.x * to.x + to.z * to.z);
        if (dist < 1.1D && Math.abs(to.y) < 2.0D) { // chegou
            if (FootballManager.hasBoots(ally)) {
                stolenBy(ally);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.8F, 1.3F);
            } else {
                endShark();
                setDeltaMovement(Vec3.ZERO);
            }
            return;
        }
        double step = Math.min(ghost ? ghostSpeed : SHARK_SPEED, dist);
        double vx = dist < 0.01D ? 0.0D : to.x / dist * step;
        double vz = dist < 0.01D ? 0.0D : to.z / dist * step;
        double vy = onGround() ? -GRAVITY : getDeltaMovement().y - GRAVITY;
        Vec3 before = position();
        move(MoverType.SELF, new Vec3(vx, vy, vz));
        double movedX = getX() - before.x;
        double movedZ = getZ() - before.z;
        if (Math.abs(movedX - vx) > 1.0E-5D || Math.abs(movedZ - vz) > 1.0E-5D) { // degrau de 1 bloco ou parede
            if (level.noCollision(this, getBoundingBox().move(vx, 1.05D, vz))) {
                setPos(getX() + vx, getY() + 1.05D, getZ() + vz);
            } else {
                endShark();
                return;
            }
        }
        setDeltaMovement(vx, vy, vz);
        updateShark(to);
        if (tickCount % 2 == 0 && !ghost) {
            SkillFx.wake(level, position());
        }
        if ((!onGround() || !checkOut(level, getOnPos())) && !keeperCatch(step)) {
            checkGoal(level);
        }
    }

    // ------------------------------------------------------------------ torre

    /** A torre do Gotham pegou a bola. Devolve false se ela está com alguém protegido (aí segue com o dono). */
    public boolean takenByRook(@Nullable ServerPlayer gotham) {
        if (grabber != null) {
            return false; // as Mãos Mágicas não largam ela
        }
        if (gotham != null && (controller != null || holder != null) && isProtectedFrom(gotham)) {
            return false;
        }
        ServerLevel level = (ServerLevel) level();
        touchedBy(null);
        explode(level); // super chute que acerta a torre explode nela
        emperorBoom(level);
        endShark();
        curveTicks = 0;
        droppedBy = null;
        leavePlayer(null);
        striker = null;
        netSafe = false;
        if (gotham != null) {
            lastToucher = gotham.getUUID(); // gol empurrado pela torre é dele
        }
        setDeltaMovement(Vec3.ZERO);
        return true;
    }

    /** A torre bateu: a bola fica livre de novo. */
    public void leaveRook(Vec3 velocity) {
        noCatchTicks = 8;
        noCatchFor = null;
        noControlTicks = 8;
        setDeltaMovement(velocity);
        this.hasImpulse = true;
    }

    // ----------------------------------------------------------------- leão

    private void lionStep(ServerLevel level) {
        ServerPlayer shooter = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35D))) {
            if (e == shooter || hitByShot.contains(e.getUUID()) || (shooter != null && Teams.sameTeam(shooter, e))) {
                continue;
            }
            hitByShot.add(e.getUUID());
            DamageSource source = shooter != null ? level.damageSources().playerAttack(shooter) : level.damageSources().magic();
            e.hurt(source, FutebolConfig.LION_DAMAGE.get().floatValue());
            explode(level);
            return;
        }
    }

    /** Explosão só de efeito: empurra os adversários, sem quebrar blocos nem acender fogo. */
    private void explode(ServerLevel level) {
        if (!fiery) {
            return;
        }
        fiery = false;
        noCatchTicks = 12; // o chute do Leão não pode ser defendido, nem logo depois de explodir no goleiro
        noCatchFor = null;
        ServerPlayer shooter = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        if (!isHidden()) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.3D, getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3D, getZ(), 40, 0.6D, 0.4D, 0.6D, 0.12D);
        }
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 1.1F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.0D))) {
            if (e == shooter || e.isSpectator() || (shooter != null && Teams.sameTeam(shooter, e))) {
                continue;
            }
            Vec3 away = new Vec3(e.getX() - getX(), 0.0D, e.getZ() - getZ());
            double dist = away.length();
            if (dist > 4.0D) {
                continue;
            }
            away = dist < 0.01D ? new Vec3(1.0D, 0.0D, 0.0D) : away.scale(1.0D / dist);
            if (BlockerSkill.steady(e)) {
                continue;
            }
            double force = 1.6D - dist * 0.2D;
            e.setDeltaMovement(away.x * force, 0.55D, away.z * force);
            e.hurtMarked = true; // envia o empurrão para o cliente do jogador
        }
    }

    // ------------------------------------------------------- criar / recolher

    public static BallEntity spawnAt(ServerLevel level, BlockPos midfieldPos) {
        BallEntity ball = ModEntities.BALL.get().create(level);
        if (ball == null) {
            return null;
        }
        ball.setPos(midfieldPos.getX() + 0.5D, midfieldPos.getY() + 1.0D, midfieldPos.getZ() + 0.5D);
        level.addFreshEntity(ball);
        return ball;
    }

    /** Agachado, sem chuteiras e sem ser goleiro: guarda a bola de volta no inventário. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && !FootballManager.hasBoots(player) && !Keeper.is(player) && grabber == null) {
            if (!level().isClientSide) {
                if (!player.getInventory().add(new ItemStack(ModItems.BALL.get()))) {
                    player.drop(new ItemStack(ModItems.BALL.get()), false);
                }
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    // --------------------------------------------------------------- propriedades

    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setDead(tag.getBoolean("Dead"));
        deadTicks = tag.getInt("DeadTicks");
        afterGoal = tag.getBoolean("AfterGoal");
        netSafe = tag.getBoolean("NetSafe"); // fechou o mundo com o goleiro segurando a bola dentro da rede
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Dead", isDead());
        tag.putInt("DeadTicks", deadTicks);
        tag.putBoolean("AfterGoal", afterGoal);
        tag.putBoolean("NetSafe", netSafe);
    }
}
