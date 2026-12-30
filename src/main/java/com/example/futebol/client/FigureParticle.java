package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Uma figura presa a um jogador (leão, leopardo, caveira, tentáculos, aura ou círculo). É uma partícula só, que desenha
 * todos os pontinhos dela: não enche o limite de partículas do jogo e acompanha o jogador sem atraso.
 */
public final class FigureParticle extends TextureSheetParticle {
    private static final double FAR = 14.0D;  // daqui para longe o desenho vai com menos pontinhos

    final LivingEntity owner;
    final SkillFigures.Kind kind;
    long lastTick; // para saber se o jogo jogou a partícula fora (troca de textura, de mundo)
    private float shown;
    private float shownO;
    private double ground;
    // só o leopardo: anda sozinho atrás do jogador
    private Vec3 beast;
    private Vec3 beastO;
    private float beastYaw;
    private float beastYawO;
    private double phase;
    private double phaseO;
    private double run;

    FigureParticle(ClientLevel level, LivingEntity owner, SkillFigures.Kind kind, TextureAtlasSprite sprite) {
        super(level, owner.getX(), owner.getY(), owner.getZ());
        this.owner = owner;
        this.kind = kind;
        this.hasPhysics = false;
        this.lastTick = SkillFigures.ticks;
        this.ground = owner.getY();
        this.beast = this.beastO = owner.position();
        this.beastYaw = this.beastYawO = owner.getYRot();
        setSprite(sprite);
    }

    @Override
    public void tick() {
        this.lastTick = SkillFigures.ticks;
        this.age++;
        this.shownO = this.shown;
        boolean on = (ClientPlayerFx.get(owner.getId()) & kind.flag) != 0 && owner.isAlive() && !owner.isInvisible();
        this.shown = Mth.clamp(this.shown + (on ? 0.15F : -0.15F), 0.0F, 1.0F);
        if (owner.isRemoved() || (!on && this.shown <= 0.0F)) {
            remove();
            return;
        }
        if (owner.onGround() || Math.abs(owner.getY() - this.ground) > 3.0D) {
            this.ground = owner.getY(); // num pulo, o que fica no chão não sobe junto
        }
        setPos(owner.getX(), owner.getY(), owner.getZ());
        if (kind == SkillFigures.Kind.LEOPARD) {
            tickBeast();
        }
    }

    private void tickBeast() {
        this.beastO = this.beast;
        this.beastYawO = this.beastYaw;
        this.phaseO = this.phase;
        double yaw = Math.toRadians(owner.yBodyRot);
        // atrás e à esquerda, para não tapar a visão
        Vec3 goal = new Vec3(owner.getX() + Math.sin(yaw) * 1.3D + Math.cos(yaw) * 1.25D, this.ground,
                owner.getZ() - Math.cos(yaw) * 1.3D + Math.sin(yaw) * 1.25D);
        if (goal.distanceToSqr(this.beast) > 100.0D) { // teleporte
            this.beast = this.beastO = goal;
        }
        this.beast = this.beast.lerp(goal, 0.3D);
        double dx = this.beast.x - this.beastO.x;
        double dz = this.beast.z - this.beastO.z;
        double moved = Math.sqrt(dx * dx + dz * dz);
        float want = moved > 0.06D ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : owner.yBodyRot;
        this.beastYaw += Mth.wrapDegrees(want - this.beastYaw) * 0.35F;
        this.run += (Math.min(1.0D, moved * 5.0D) - this.run) * 0.3D;
        this.phase += moved * 2.6D;
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        boolean mine = owner == camera.getEntity();
        if (mine && !camera.isDetached() && kind != SkillFigures.Kind.RITUAL && kind != SkillFigures.Kind.LEOPARD) {
            return; // em primeira pessoa taparia a visão dele
        }
        float alpha = Mth.lerp(partialTick, this.shownO, this.shown);
        if (alpha <= 0.02F) {
            return;
        }
        if (mine && (kind == SkillFigures.Kind.LION || kind == SkillFigures.Kind.SKULL)) {
            alpha *= 0.4F; // para ele mesmo fica meio transparente: dá para ver o campo
        }
        Vec3 feet = owner.getPosition(partialTick);
        double time = this.age + partialTick;
        float yaw = Mth.rotLerp(partialTick, owner.yBodyRotO, owner.yBodyRot);
        boolean far = camera.getPosition().distanceToSqr(feet) > FAR * FAR;
        Pen pen = new Pen(consumer, camera, feet, yaw, alpha);
        switch (kind) {
            case LION -> FigureShapes.picture(pen, SkillFigures.lion(), 3.6D, 3.15D, 1.0D, time, far);
            case SKULL -> FigureShapes.picture(pen, SkillFigures.skull(), 1.55D, 2.5D, 0.75D, time, far);
            case LEOPARD -> {
                pen.move(this.beastO.lerp(this.beast, partialTick), Mth.rotLerp(partialTick, this.beastYawO, this.beastYaw), 1.2D);
                FigureShapes.leopard(pen, Mth.lerp(partialTick, this.phaseO, this.phase), this.run, time);
            }
            case GHOUL -> FigureShapes.tentacles(pen, time);
            case JOKER -> FigureShapes.aura(pen, time);
            case RITUAL -> {
                pen.move(feet, 0.0F, 1.0D);
                FigureShapes.ritual(pen, Math.min(0.0D, this.ground - feet.y), time);
            }
        }
    }

    /** Transforma cada pontinho num quadradinho: virado para a câmera ou deitado no chão. */
    private final class Pen implements FigureShapes.Dots {
        private final VertexConsumer consumer;
        private final Vec3 eye;
        private final float alpha;
        private final float lx;
        private final float ly;
        private final float lz;
        private final float ux;
        private final float uy;
        private final float uz;
        private final Vector3f look;
        private final float u0 = getU0();
        private final float u1 = getU1();
        private final float v0 = getV0();
        private final float v1 = getV1();
        private double ox;
        private double oy;
        private double oz;
        private double sin;
        private double cos;
        private double scale;

        Pen(VertexConsumer consumer, Camera camera, Vec3 origin, float yaw, float alpha) {
            this.consumer = consumer;
            this.eye = camera.getPosition();
            this.alpha = alpha;
            Vector3f left = camera.getLeftVector();
            Vector3f up = camera.getUpVector();
            this.lx = left.x();
            this.ly = left.y();
            this.lz = left.z();
            this.ux = up.x();
            this.uy = up.y();
            this.uz = up.z();
            this.look = camera.getLookVector();
            move(origin, yaw, 1.0D);
        }

        void move(Vec3 origin, float yaw, double size) {
            this.ox = origin.x - this.eye.x;
            this.oy = origin.y - this.eye.y;
            this.oz = origin.z - this.eye.z;
            this.sin = Math.sin(Math.toRadians(yaw));
            this.cos = Math.cos(Math.toRadians(yaw));
            this.scale = size;
        }

        @Override
        public void dot(double x, double y, double z, double size, int argb, double front) {
            float px = (float) (this.ox + (this.sin * z - this.cos * x) * this.scale - this.look.x() * front);
            float py = (float) (this.oy + y * this.scale - this.look.y() * front);
            float pz = (float) (this.oz - (this.cos * z + this.sin * x) * this.scale - this.look.z() * front);
            float s = (float) (size * this.scale);
            int a = (int) ((argb >>> 24) * this.alpha);
            float ax = this.lx * s;
            float ay = this.ly * s;
            float az = this.lz * s;
            float bx = this.ux * s;
            float by = this.uy * s;
            float bz = this.uz * s;
            corner(px - ax - bx, py - ay - by, pz - az - bz, this.u1, this.v1, argb, a);
            corner(px - ax + bx, py - ay + by, pz - az + bz, this.u1, this.v0, argb, a);
            corner(px + ax + bx, py + ay + by, pz + az + bz, this.u0, this.v0, argb, a);
            corner(px + ax - bx, py + ay - by, pz + az - bz, this.u0, this.v1, argb, a);
        }

        @Override
        public void flat(double x, double y, double z, double size, int argb) {
            float px = (float) (this.ox + (this.sin * z - this.cos * x) * this.scale);
            float py = (float) (this.oy + y * this.scale);
            float pz = (float) (this.oz - (this.cos * z + this.sin * x) * this.scale);
            float s = (float) (size * this.scale);
            int a = (int) ((argb >>> 24) * this.alpha);
            corner(px - s, py, pz - s, this.u0, this.v0, argb, a);
            corner(px - s, py, pz + s, this.u0, this.v1, argb, a);
            corner(px + s, py, pz + s, this.u1, this.v1, argb, a);
            corner(px + s, py, pz - s, this.u1, this.v0, argb, a);
        }

        private void corner(float x, float y, float z, float u, float v, int rgb, int a) {
            this.consumer.vertex(x, y, z).uv(u, v).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a)
                    .uv2(LightTexture.FULL_BRIGHT).endVertex();
        }
    }

    @Override
    public boolean shouldCull() {
        return false; // a figura é bem maior que a caixa da partícula
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
