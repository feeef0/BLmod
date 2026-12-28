package com.example.futebol;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Animação de "O Rei": rodeia o jogador subindo, para na frente dele e entra no peito. É só visual. */
public class KingSpiritEntity extends Entity {
    private static final int ORBIT_TICKS = 56;
    public static final int TOTAL_TICKS = 76;
    private static final double TURNS = 3.0D;
    private static final double RADIUS = 1.25D;

    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(KingSpiritEntity.class, EntityDataSerializers.INT);

    public KingSpiritEntity(EntityType<? extends KingSpiritEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(OWNER, 0);
    }

    public void follow(Player owner) {
        this.entityData.set(OWNER, owner.getId());
        this.setPos(owner.position());
    }

    @Nullable
    public Entity getOwner() {
        return this.level().getEntity(this.entityData.get(OWNER));
    }

    @Override
    public void tick() {
        super.tick();
        Entity owner = getOwner();
        if (owner != null) {
            this.setPos(owner.position());
        }
        if (this.level().isClientSide) {
            if (owner != null && this.tickCount < TOTAL_TICKS) {
                Vec3 p = owner.position().add(path(this.tickCount, owner.getViewYRot(1.0F), owner.getBbHeight()));
                this.level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0D, 0.0D, 0.0D);
            }
        } else if (owner == null || !owner.isAlive() || this.tickCount >= TOTAL_TICKS) {
            this.discard();
        }
    }

    /** Centro do Rei em relação aos pés do dono: voltas subindo, terminando bem na frente, e o mergulho no peito. */
    public static Vec3 path(float age, float yaw, float height) {
        double chest = height * 0.68D;
        double turn = 0.0D;
        double radius;
        double y = chest;
        if (age < ORBIT_TICKS) {
            double t = Math.max(0.0D, age / ORBIT_TICKS);
            turn = (t - 1.0D) * TURNS * Math.PI * 2.0D;
            radius = RADIUS;
            y = Mth.lerp(t, 0.4D, chest) + Math.sin(t * Math.PI) * 0.45D;
        } else { // recua um pouco e entra
            double t = Math.min(1.0D, (age - ORBIT_TICKS) / (TOTAL_TICKS - ORBIT_TICKS));
            radius = RADIUS * (1.0D - t * t * t) + 0.5D * Math.sin(t * Math.PI) * (1.0D - t);
        }
        double angle = Math.toRadians(yaw) + turn;
        return new Vec3(-Math.sin(angle) * radius, y, Math.cos(angle) * radius);
    }

    /** Tamanho em relação ao item: aparece crescendo e encolhe ao entrar. */
    public static float size(float age) {
        if (age < ORBIT_TICKS) {
            return 1.25F * Mth.clamp(age / 6.0F, 0.05F, 1.0F);
        }
        float t = Math.min(1.0F, (age - ORBIT_TICKS) / (TOTAL_TICKS - ORBIT_TICKS));
        return Mth.lerp(t * t * t, 1.25F, 0.25F);
    }

    /** O cliente já segue o dono sozinho. */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) { }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
