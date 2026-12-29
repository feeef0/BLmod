package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.Tags;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * THE ROOOOOOK, a torre da ULT do Gotham. Anda em linha reta, sempre no chão, com o jogador em cima, e leva tudo
 * o que estiver na frente até bater numa parede. A explosão é só efeito: não quebra blocos nem dá dano.
 * Quem é levado vira passageiro da torre: fica grudado na frente dela e não treme na tela de ninguém.
 */
public class RookEntity extends Entity {
    public static final float WIDTH = 2.0F;
    public static final float HEIGHT = 3.0F;
    /** Piso entre as ameias (25 dos 29 pixels de altura do modelo). */
    public static final double FLOOR = HEIGHT * 25.0D / 29.0D;
    /** O Gotham monta como num cavalo ou carrinho: sentado nesse piso. */
    private static final double SEAT = FLOOR - 0.5D;

    private static final EntityDataAccessor<Integer> RIDER = SynchedEntityData.defineId(RookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FACING = SynchedEntityData.defineId(RookEntity.class, EntityDataSerializers.FLOAT);
    /** Quanto cada entidade levada está para o lado (id da entidade -> blocos). */
    private static final EntityDataAccessor<CompoundTag> CARGO = SynchedEntityData.defineId(RookEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** Alturas testadas para quem está na frente: chão, tapete, laje e degrau. */
    private static final double[] LIFTS = {0.0D, 0.1D, 0.5D, 1.0D};

    @Nullable private UUID gotham;    // quem usou a ULT
    @Nullable private Entity letGo;   // passageiro que pode sair agora
    private boolean crashed;
    private double travelled;         // quantos blocos já andou
    @Nullable private Vec3 target;    // só no cliente: última posição que veio do servidor
    public boolean drawSeated;        // só no cliente: quem está sendo desenhado é o Gotham (sentado) ou alguém levado (em pé)

    public RookEntity(EntityType<? extends RookEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.0F); // sobe degrau de 1 bloco; 2 blocos já é parede
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(RIDER, 0);
        this.entityData.define(FACING, 0.0F);
        this.entityData.define(CARGO, new CompoundTag());
    }

    public boolean isRider(Entity e) {
        return e.getId() == this.entityData.get(RIDER);
    }

    public float getFacing() {
        return this.entityData.get(FACING);
    }

    // --------------------------------------------------------------- criação

    /** Faz a torre nascer embaixo do jogador, virada para onde ele olha. Devolve null se ela não couber ali. */
    @Nullable
    public static RookEntity summon(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        RookEntity rook = ModEntities.ROOK.get().create(level);
        if (rook == null || !rook.findRoom(p)) {
            return null;
        }
        rook.gotham = p.getUUID();
        rook.entityData.set(RIDER, p.getId());
        rook.entityData.set(FACING, Mth.wrapDegrees(p.getYRot()));

        Vec3 spot = rook.position(); // usou a ULT no ar: a torre nasce já no chão, se ele estiver perto
        rook.move(MoverType.SELF, new Vec3(0.0D, -4.0D, 0.0D));
        if (!rook.onGround()) {
            rook.setPos(spot);
        }
        level.addFreshEntity(rook);
        if (!p.startRiding(rook, true)) {
            rook.discard();
            return null;
        }
        // a bola que está com ele vai para a frente da torre, esteja onde estiver
        for (BallEntity ball : level.getEntitiesOfClass(BallEntity.class, rook.getBoundingBox().inflate(4.0D))) {
            if (p.getUUID().equals(ball.getController()) || p.getUUID().equals(ball.getHolder())) {
                rook.carry(ball);
            }
        }
        rook.grab(level);
        return rook;
    }

    /** Procura o lugar livre mais perto do jogador, contando também o espaço dele em cima da torre. */
    private boolean findRoom(ServerPlayer p) {
        Vec3 best = null;
        double bestCost = Double.MAX_VALUE;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = 0; y <= 2; y++) {
                    double cost = x * x + z * z + y * y * 4;
                    if (cost >= bestCost) {
                        continue;
                    }
                    Vec3 spot = p.position().add(x * 0.25D, y * 0.5D, z * 0.25D);
                    if (isFree(this, this.getDimensions(this.getPose()).makeBoundingBox(spot))
                            && isFree(p, boxAt(p, spot.add(0.0D, SEAT, 0.0D)))) {
                        best = spot;
                        bestCost = cost;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        this.setPos(best);
        return true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            glide();
            return;
        }
        if (VampireSkill.frozen(this)) {
            this.tickCount--; // tempo parado não gasta o tempo da torre
            return;
        }
        Vec3 step = direction().scale(FutebolConfig.ROOK_SPEED.get() * Math.min(1.0D, (this.tickCount + 2) / 10.0D));
        double left = FutebolConfig.ROOK_MAX_DISTANCE.get() - this.travelled;
        boolean last = step.length() >= left; // o último passo para certinho no limite
        if (last) {
            step = direction().scale(Math.max(0.0D, left));
        }
        if (this.tickCount > FutebolConfig.ROOK_MAX_SECONDS.get() * 20 || level.getNearestPlayer(this, 64.0D) == null
                || !level.isPositionEntityTicking(BlockPos.containing(this.position().add(step)))) {
            crash(); // não achou parede: termina do mesmo jeito
            return;
        }

        Vec3 before = this.position();
        this.move(MoverType.SELF, new Vec3(step.x, -3.1D, step.z)); // cola a torre no chão, mesmo num desnível
        this.setDeltaMovement(step);                                // o cliente usa para deslizar sem tremer
        this.travelled += this.position().subtract(before).horizontalDistance();
        this.resetFallDistance();
        boolean wall = this.horizontalCollision;
        Entity rider = getRider();
        if (rider != null && !isFree(rider, boxAt(rider, seat()))) { // quem está em cima bateu (teto, travessão)
            this.setPos(before);
            wall = true;
        }
        for (RookEntity other : level.getEntitiesOfClass(RookEntity.class, this.getBoundingBox(), r -> r != this)) {
            other.crash(); // torre contra torre
            wall = true;
        }
        if (wall) {
            crash();
            return;
        }

        for (Entity e : this.getPassengers()) { // morreu ou foi para outro mundo: a torre larga
            if (!e.isAlive() || e.isSpectator() || e.level() != level) {
                release(e);
            }
        }
        grab(level);
        SkillFx.rookDust(level, this);
        if (last) {
            crash(); // chegou na distância máxima
        }
    }

    /** Cliente: segue na velocidade da torre e corrige aos poucos para a posição do servidor. */
    private void glide() {
        if (this.target == null) {
            return;
        }
        Vec3 next = this.position().add(this.getDeltaMovement());
        Vec3 gap = this.target.subtract(next);
        if (gap.lengthSqr() > 64.0D) {
            this.setPos(this.target);
            return;
        }
        double y = Math.abs(gap.y) < 0.01D ? this.target.y : next.y + gap.y * 0.5D;
        this.setPos(next.x + gap.x * 0.35D, y, next.z + gap.z * 0.35D);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        this.target = new Vec3(x, y, z);
    }

    // ---------------------------------------------------------- o que ela leva

    public Vec3 direction() {
        double yaw = Math.toRadians(getFacing());
        return new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
    }

    private Vec3 left() {
        double yaw = Math.toRadians(getFacing());
        return new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
    }

    private Vec3 seat() {
        return this.position().add(0.0D, SEAT, 0.0D);
    }

    /** O Gotham, enquanto estiver em cima da torre. */
    @Nullable
    private Entity getRider() {
        for (Entity e : this.getPassengers()) {
            if (e.getUUID().equals(this.gotham)) {
                return e;
            }
        }
        return null;
    }

    /** Pega tudo o que está encostado na frente. */
    private void grab(ServerLevel level) {
        for (Entity e : level.getEntities(this, this.getBoundingBox().inflate(4.0D, 1.5D, 4.0D), this::canCarry)) {
            if (isInFront(e)) {
                carry(e);
            }
        }
    }

    private boolean canCarry(Entity e) {
        if (!e.isAlive() || e.isSpectator() || e.isPassenger() || e.getUUID().equals(this.gotham)
                || e.getPistonPushReaction() == PushReaction.IGNORE || e.getType().is(Tags.EntityTypes.BOSSES)) {
            return false;
        }
        if (e instanceof BallEntity ball) {
            return !ball.isDead();
        }
        return e instanceof LivingEntity || e instanceof ItemEntity || e.isPushable(); // isPushable: barcos e carrinhos
    }

    private boolean isInFront(Entity e) {
        double half = e.getBbWidth() / 2.0D;
        if (reaches(e.position(), half)) {
            return true;
        }
        if (e instanceof BallEntity) { // bola chutada pode atravessar a torre de um tick para o outro: olha o caminho
            Vec3 old = new Vec3(e.xo, e.yo, e.zo);
            for (int i = 0; i < 6; i++) {
                if (reaches(old.lerp(e.position(), i / 6.0D), half)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean reaches(Vec3 pos, double half) {
        Vec3 rel = pos.subtract(this.position());
        double ahead = rel.dot(direction());
        return rel.y > -1.1D && rel.y < HEIGHT && ahead > -0.25D && ahead < WIDTH / 2.0D + half + 0.35D
                && Math.abs(rel.dot(left())) < WIDTH / 2.0D + half * 0.8D;
    }

    private void carry(Entity e) {
        ServerPlayer owner = this.gotham == null ? null : ((ServerLevel) this.level()).getServer().getPlayerList().getPlayer(this.gotham);
        if (e instanceof BallEntity ball && !ball.takenByRook(owner)) {
            return; // bola protegida (Estilo de Rua): continua com o dono, que é levado junto
        }
        double room = Math.max(0.0D, (WIDTH - e.getBbWidth()) / 2.0D);
        CompoundTag cargo = this.entityData.get(CARGO).copy();
        cargo.putFloat(Integer.toString(e.getId()), (float) Mth.clamp(e.position().subtract(this.position()).dot(left()), -room, room));
        this.entityData.set(CARGO, cargo); // antes de subir: a posição dele já sai certa
        e.startRiding(this, true);
    }

    /** Lugar de quem é levado: encostado na frente da torre. Com uma parede logo ali, recua para não entrar no bloco. */
    private Vec3 front(Entity e) {
        Vec3 dir = direction();
        Vec3 base = this.position().add(left().scale(this.entityData.get(CARGO).getFloat(Integer.toString(e.getId()))));
        for (double ahead = (WIDTH + e.getBbWidth()) / 2.0D + 0.1D; ahead > 0.0D; ahead -= 0.25D) {
            for (double lift : LIFTS) {
                Vec3 spot = base.add(dir.x * ahead, lift, dir.z * ahead);
                if (isFree(e, boxAt(e, spot))) {
                    return spot;
                }
            }
        }
        return base;
    }

    private static AABB boxAt(Entity e, Vec3 spot) {
        return e.getBoundingBox().move(spot.subtract(e.position()));
    }

    /** Só blocos contam. A folga embaixo evita "bater" no próprio chão por causa de arredondamento. */
    private boolean isFree(Entity e, AABB box) {
        AABB inner = new AABB(box.minX + 0.001D, box.minY + 0.05D, box.minZ + 0.001D, box.maxX - 0.001D, box.maxY - 0.001D, box.maxZ - 0.001D);
        for (VoxelShape shape : this.level().getBlockCollisions(e, inner)) {
            if (!shape.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (this.hasPassenger(passenger)) {
            Vec3 spot = isRider(passenger) ? seat() : front(passenger);
            move.accept(passenger, spot.x, spot.y, spot.z);
        }
    }

    // ----------------------------------------------------------------- saída

    /** Quem está sendo levado não consegue sair agachando; quem está em cima pode pular fora quando quiser. */
    public boolean holds(Entity e) {
        return !this.crashed && !this.isRemoved() && e != this.letGo && !e.getUUID().equals(this.gotham);
    }

    private void release(Entity e) {
        this.letGo = e;
        e.stopRiding();
        this.letGo = null;
    }

    /** Saiu do servidor: precisa descer antes de o jogo salvar, senão a torre some levando a bola junto. */
    public void playerLeft(ServerPlayer p) {
        if (p.getUUID().equals(this.gotham)) {
            crash();
        } else {
            release(p);
        }
    }

    /** Bateu: explosão só de efeito, e todo mundo é solto onde está. */
    public void crash() {
        if (this.crashed || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.crashed = true;
        Vec3 back = direction().scale(-0.25D);
        for (Entity e : this.getPassengers()) {
            this.positionRider(e);
            e.stopRiding();
            if (e instanceof BallEntity ball) {
                ball.leaveRook(new Vec3(back.x, 0.25D, back.z));
            } else if (!e.getUUID().equals(this.gotham)) { // quem estava em cima só cai em pé
                e.setDeltaMovement(back.x, 0.2D, back.z);
                e.hurtMarked = true;
            }
        }
        SkillFx.rookCrash(level, this.position());
        this.discard();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return passenger.position();
    }

    // --------------------------------------------------------------- propriedades

    @Override public boolean shouldRiderSit() { return this.drawSeated; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean canCollideWith(Entity other) { return false; } // barcos não param a torre: ela leva
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public void makeStuckInBlock(BlockState state, Vec3 slow) { } // teia não segura
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override protected Entity.MovementEmission getMovementEmission() { return Entity.MovementEmission.NONE; }

    /** Girada, a torre passa um pouco da caixa de colisão: sem isso ela sumiria no canto da tela. */
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(0.5D); }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
