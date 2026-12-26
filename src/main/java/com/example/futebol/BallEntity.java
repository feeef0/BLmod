package com.example.futebol;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A bola. Toda a física roda só no servidor (o cliente só recebe a posição), em passos pequenos
 * quando está rápida para não atravessar paredes, jogadores nem o gol.
 */
public class BallEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DEAD = SynchedEntityData.defineId(BallEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double GRAVITY = 0.04D;
    private static final double GROUND_FRICTION = 0.94D;
    private static final double WALL_BOUNCE = 0.7D;
    private static final double GROUND_BOUNCE = 0.55D;
    private static final int MAX_STEPS = 9;
    private static final double CATCH_RADIUS = 2.2D;
    private static final double MAX_CATCH_SPEED = 3.2D;

    @Nullable private UUID lastToucher;
    @Nullable private UUID holder;
    private boolean fiery;
    private int noCatchTicks;
    private int deadTicks;
    private final Set<UUID> hitByShot = new HashSet<>();

    public BallEntity(EntityType<? extends BallEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DEAD, false);
    }

    public boolean isDead() {
        return this.entityData.get(DEAD);
    }

    private void setDead(boolean dead) {
        this.entityData.set(DEAD, dead);
    }

    @Nullable public UUID getLastToucher() { return lastToucher; }
    @Nullable public UUID getHolder() { return holder; }
    public boolean isFiery() { return fiery; }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (noCatchTicks > 0) {
            noCatchTicks--;
        }
        if (isDead()) {
            tickDead(level);
            return;
        }
        if (getY() < level.getMinBuildHeight() - 8 || isInLava()) {
            killBall(level, 20); // caiu no vazio/lava: volta para o meio campo
            return;
        }
        if (holder != null) {
            tickHeld(level);
            return;
        }
        touchPlayers(level);
        if (holder != null) {
            return;
        }
        physics(level);
        if (fiery && getDeltaMovement().horizontalDistanceSqr() < 0.64D) {
            fiery = false;
        }
        if (fiery) {
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.3D, getZ(), 3, 0.15D, 0.15D, 0.15D, 0.02D);
        }
    }

    // ------------------------------------------------------------- física

    private void physics(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        boolean water = isInWater();
        v = v.add(0.0D, water ? 0.01D : -GRAVITY, 0.0D);
        double air = water ? 0.85D : 0.995D;
        v = v.multiply(air, 0.99D, air);
        if (onGround()) {
            v = v.multiply(GROUND_FRICTION, 1.0D, GROUND_FRICTION);
        }

        int steps = (int) Math.max(1, Math.min(MAX_STEPS, Math.ceil(v.length() / 0.45D)));
        for (int i = 0; i < steps; i++) {
            Vec3 step = v.scale(1.0D / steps);
            Vec3 before = position();
            move(MoverType.SELF, step);
            Vec3 moved = position().subtract(before);

            if (Math.abs(moved.x - step.x) > 1.0E-5D) {
                v = new Vec3(-v.x * WALL_BOUNCE, v.y, v.z);
            }
            if (Math.abs(moved.z - step.z) > 1.0E-5D) {
                v = new Vec3(v.x, v.y, -v.z * WALL_BOUNCE);
            }
            if (Math.abs(moved.y - step.y) > 1.0E-5D) {
                if (step.y < 0.0D) { // bateu no chão
                    double vy = -v.y * GROUND_BOUNCE;
                    v = new Vec3(v.x, Math.abs(vy) < 0.09D ? 0.0D : vy, v.z);
                } else {             // bateu no teto
                    v = new Vec3(v.x, -v.y * 0.3D, v.z);
                }
            }
            if (checkGoal(level)) {
                return;
            }
            if (fiery) {
                lionStep(level, i);
            }
            if (isRemoved()) {
                return;
            }
        }
        if (v.lengthSqr() < 1.0E-4D && onGround()) {
            v = Vec3.ZERO;
        }
        setDeltaMovement(v);
    }

    // ------------------------------------------------------------ interação

    private void touchPlayers(ServerLevel level) {
        AABB box = getBoundingBox().inflate(CATCH_RADIUS, 1.0D, CATCH_RADIUS);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.isSpectator() || !p.isAlive()) {
                continue;
            }
            double speed = getDeltaMovement().length();
            if (noCatchTicks == 0 && !fiery && speed < MAX_CATCH_SPEED
                    && FootballManager.hasGloves(p) && distanceToSqr(p) <= CATCH_RADIUS * CATCH_RADIUS) {
                catchBy(p);
                return;
            }
            if (FootballManager.hasBoots(p)) {
                dribble(p);
            }
        }
    }

    /** Conduzir: correr em direção à bola empurra ela para a frente. */
    private void dribble(ServerPlayer p) {
        double dx = getX() - p.getX();
        double dz = getZ() - p.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > 0.95D || dist < 1.0E-4D || Math.abs(getY() - p.getY()) > 1.2D || isProtectedFrom(p)) {
            return;
        }
        Vec3 pv = new Vec3(p.getX() - p.xo, 0.0D, p.getZ() - p.zo);
        if (pv.lengthSqr() < 0.0004D) {
            return; // parado não empurra
        }
        Vec3 dir = new Vec3(dx / dist, 0.0D, dz / dist);
        if (pv.normalize().dot(dir) < 0.3D) {
            return;
        }
        Vec3 nv = pv.scale(1.15D).add(dir.scale(0.04D));
        setDeltaMovement(nv.x, Math.max(getDeltaMovement().y, 0.0D), nv.z);
        lastToucher = p.getUUID();
    }

    private void catchBy(ServerPlayer p) {
        holder = p.getUUID();
        lastToucher = p.getUUID();
        setDeltaMovement(Vec3.ZERO);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    private void tickHeld(ServerLevel level) {
        ServerPlayer h = level.getServer().getPlayerList().getPlayer(holder);
        if (h == null || !h.isAlive() || h.level() != level || !FootballManager.hasGloves(h)) {
            release();
            return;
        }
        Vec3 target = h.getEyePosition().add(h.getLookAngle().scale(0.8D));
        setPos(target.x, target.y - 0.3125D - 0.1D, target.z);
        setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
    }

    public void release() {
        holder = null;
        noCatchTicks = 15;
    }

    // ------------------------------------------------------- ações dos jogadores

    /** Dá a velocidade à bola (chute, passe, lançamento). */
    public void launch(Vec3 velocity, @Nullable ServerPlayer toucher, boolean fiery) {
        this.holder = null;
        this.noCatchTicks = 12;
        if (toucher != null) {
            this.lastToucher = toucher.getUUID();
        }
        this.fiery = fiery;
        this.hitByShot.clear();
        setDeltaMovement(velocity);
        this.hasImpulse = true;
    }

    /** A bola vai para os pés de quem roubou. */
    public void stolenBy(ServerPlayer thief) {
        this.holder = null;
        this.noCatchTicks = 15;
        this.fiery = false;
        Vec3 look = thief.getLookAngle();
        Vec3 fwd = new Vec3(look.x, 0.0D, look.z).normalize();
        setPos(thief.getX() + fwd.x * 0.9D, thief.getY() + 0.1D, thief.getZ() + fwd.z * 0.9D);
        setDeltaMovement(fwd.scale(0.2D));
        this.lastToucher = thief.getUUID();
    }

    /** O Destruidor ativo protege a bola que ele tocou por último contra adversários. */
    public boolean isProtectedFrom(ServerPlayer thief) {
        if (lastToucher == null || lastToucher.equals(thief.getUUID())) {
            return false;
        }
        long now = level().getGameTime();
        if (!FootballManager.isDestroyerActive(lastToucher, now)) {
            return false;
        }
        ServerPlayer owner = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(lastToucher);
        return owner == null || !Teams.sameTeam(owner, thief);
    }

    // ------------------------------------------------------------------ gol

    private boolean checkGoal(ServerLevel level) {
        AABB b = getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(b.minX); x <= Mth.floor(b.maxX); x++) {
            for (int y = Mth.floor(b.minY); y <= Mth.floor(b.maxY); y++) {
                for (int z = Mth.floor(b.minZ); z <= Mth.floor(b.maxZ); z++) {
                    p.set(x, y, z);
                    if (level.getBlockState(p).getBlock() instanceof GoalBlock) {
                        score(level);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void score(ServerLevel level) {
        ServerPlayer scorer = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        Component name = scorer != null ? scorer.getDisplayName() : Component.literal("?");
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.futebol.goal", name), false);
        level.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 0.3D, getZ(), 40, 0.5D, 0.5D, 0.5D, 0.15D);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 2.0F, 1.0F);
        killBall(level, 60);
    }

    /** Bola "morta": some e, depois de um tempo, reaparece no meio campo mais próximo. */
    private void killBall(ServerLevel level, int ticksUntilRespawn) {
        setDead(true);
        deadTicks = ticksUntilRespawn;
        holder = null;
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
        setPos(mid.getX() + 0.5D, mid.getY() + 1.0D, mid.getZ() + 0.5D);
        setDeltaMovement(0.0D, 0.25D, 0.0D);
        lastToucher = null;
        setDead(false);
        level.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 15, 0.3D, 0.3D, 0.3D, 0.03D);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    // ----------------------------------------------------------------- leão

    private void lionStep(ServerLevel level, int stepIndex) {
        if (FutebolConfig.LION_FIRE.get() && ((tickCount + stepIndex) & 1) == 0) {
            BlockPos fp = blockPosition();
            if (level.isEmptyBlock(fp)) {
                BlockState fire = BaseFireBlock.getState(level, fp);
                if (fire.canSurvive(level, fp)) {
                    level.setBlockAndUpdate(fp, fire);
                }
            }
        }
        ServerPlayer shooter = lastToucher != null ? level.getServer().getPlayerList().getPlayer(lastToucher) : null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35D))) {
            if (e == shooter || hitByShot.contains(e.getUUID()) || (shooter != null && Teams.sameTeam(shooter, e))) {
                continue;
            }
            hitByShot.add(e.getUUID());
            DamageSource source = shooter != null ? level.damageSources().playerAttack(shooter) : level.damageSources().magic();
            e.hurt(source, FutebolConfig.LION_DAMAGE.get().floatValue());
            e.setSecondsOnFire(5);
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

    /** Agachado e sem chuteiras: guarda a bola de volta no inventário. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && !FootballManager.hasBoots(player)) {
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
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Dead", isDead());
        tag.putInt("DeadTicks", deadTicks);
    }
}
