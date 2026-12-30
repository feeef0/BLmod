package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.FutebolMod;
import com.example.futebol.MagicHandFx;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** A mão mágica do Umber: fecha em volta da bola, vai com ela até o dono e se desfaz. Uma partícula só desenha tudo. */
public final class MagicHandParticle extends TextureSheetParticle {
    private static final double BALL_MIDDLE = 0.3125D;
    private static final int CLOSE = 4;    // ticks até os dedos fecharem
    private static final int VANISH = 8;   // ticks se desfazendo
    private static final int GLOW = 0xF0D4FF;

    private final LivingEntity owner;
    private final BallEntity ball;
    private final int trip;
    private int gone = -1;                 // ticks desde que começou a se desfazer (-1 = ainda segura a bola)
    private Vec3 end = Vec3.ZERO;          // onde ela largou a bola
    private float yaw;                     // para onde a palma olha: o dono
    private float yawO;
    private float lie;                     // bola baixa: a mão deita por cima dela, para não entrar no chão
    private float lieO;

    MagicHandParticle(ClientLevel level, LivingEntity owner, BallEntity ball, int ticks, TextureAtlasSprite sprite) {
        super(level, ball.getX(), ball.getY(), ball.getZ());
        this.owner = owner;
        this.ball = ball;
        this.trip = Mth.clamp(ticks, CLOSE, 100);
        this.hasPhysics = false;
        this.yaw = this.yawO = aim(owner.yBodyRot + 180.0F);
        this.lie = this.lieO = lying();
        setSprite(sprite);
    }

    /** Ângulo da bola até o dono; de muito perto fica como estava. */
    private float aim(float old) {
        double dx = owner.getX() - ball.getX();
        double dz = owner.getZ() - ball.getZ();
        return dx * dx + dz * dz < 0.8D ? old : (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** 1 = bola no chão, 0 = alta. */
    private float lying() {
        Vec3 middle = ball.position().add(0.0D, BALL_MIDDLE, 0.0D);
        Vec3 floor = ball.level().clip(new ClipContext(middle, middle.add(0.0D, -1.6D, 0.0D),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ball)).getLocation();
        return (float) Mth.clamp((1.35D - (middle.y - floor.y)) / 0.9D, 0.0D, 1.0D);
    }

    @Override
    public void tick() {
        this.age++;
        this.yawO = this.yaw;
        this.lieO = this.lie;
        if (this.gone >= 0) {
            if (++this.gone >= VANISH) {
                remove();
            }
            return;
        }
        if (ball.isRemoved() || owner.isRemoved() || !owner.isAlive() || ball.isDead() || this.age >= this.trip
                || (this.age > CLOSE && ball.getHolderId() == owner.getId())) { // entregou, ou um dos dois sumiu
            this.gone = 0;
            this.end = ball.getPosition(1.0F);
            return;
        }
        this.yaw += Mth.wrapDegrees(aim(this.yaw) - this.yaw) * 0.5F;
        this.lie += (lying() - this.lie) * 0.4F;
        setPos(ball.getX(), ball.getY(), ball.getZ());
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        double time = this.age + partialTick;
        double away = this.gone < 0 ? 0.0D : Math.min(1.0D, (this.gone + partialTick) / VANISH);
        Vec3 eye = camera.getPosition();
        Vec3 at = (this.gone < 0 ? ball.getPosition(partialTick) : this.end).add(0.0D, BALL_MIDDLE, 0.0D).subtract(eye);
        double far = at.length();
        // chegando perto da câmera ela some, e em primeira pessoa some antes: não tapa a visão do dono
        boolean mine = owner == camera.getEntity() && !camera.isDetached();
        double seen = Mth.clamp(mine ? (far - 1.7D) / 1.8D : (far - 0.8D) / 1.0D, 0.0D, 1.0D);
        if (seen <= 0.0D) {
            return;
        }
        double t = Mth.clamp(time / CLOSE, 0.0D, 1.0D);
        double shut = t * t * (3.0D - 2.0D * t);
        double size = 0.75D + 0.25D * Math.min(1.0D, time / 2.0D); // aparece crescendo
        double back = (1.0D - shut) * 0.3D;                        // e vem de trás para agarrar

        double turn = Math.toRadians(Mth.rotLerp(partialTick, this.yawO, this.yaw));
        double lying = Math.toRadians(80.0D * Mth.lerp(partialTick, this.lieO, this.lie));
        double sin = -Math.sin(turn);
        double cos = Math.cos(turn);
        double up = Math.cos(lying);
        double down = Math.sin(lying);
        // lado (r), dedos (u) e frente da palma (f), no mundo
        double rx = cos;
        double rz = -sin;
        double ux = sin * down;
        double uy = up;
        double uz = cos * down;
        double fx = sin * up;
        double fy = -down;
        double fz = cos * up;

        Vector3f left = camera.getLeftVector();
        Vector3f top = camera.getUpVector();
        float u0 = getU0();
        float u1 = getU1();
        float v0 = getV0();
        float v1 = getV1();
        MagicHandShape.draw((lx, ly, lz, lnx, lny, lnz, dot, argb, seed) -> {
            double luck = MagicHandShape.noise(seed + 5000);
            if (luck > seen || away > 0.35D + luck * 0.65D) {
                return;
            }
            double nx = rx * lnx + ux * lny + fx * lnz;
            double ny = uy * lny + fy * lnz;
            double nz = rz * lnx + uz * lny + fz * lnz;
            double z = lz - back;
            double x = at.x + (rx * lx + ux * ly + fx * z) * size;
            double y = at.y + (uy * ly + fy * z) * size;
            double w = at.z + (rz * lx + uz * ly + fz * z) * size;
            int color = argb;
            double s = dot * size;
            if (lnx != 0.0D || lny != 0.0D || lnz != 0.0D) {
                double facing = -(nx * x + ny * y + nz * w) / Math.max(0.1D, Math.sqrt(x * x + y * y + w * w));
                if (away <= 0.0D && facing < -0.2D) {
                    return; // o lado de lá não aparece: metade do custo
                }
                double rim = 1.0D - Math.min(1.0D, Math.abs(facing) * 1.9D); // borda lilás brilhando
                color = argb & 0xFF000000 | MagicHandShape.mix(argb & 0xFFFFFF, GLOW, rim * 0.95D);
            }
            if (away > 0.0D) { // se desfaz: os pontinhos se soltam, sobem e encolhem
                double go = away * (0.25D + 0.75D * luck);
                x += (nx * 0.7D + MagicHandShape.noise(seed + 9000) - 0.5D) * go;
                y += (ny * 0.7D + MagicHandShape.noise(seed + 13000) * 1.2D) * go;
                w += (nz * 0.7D + MagicHandShape.noise(seed + 17000) - 0.5D) * go;
                s *= 1.0D - away * 0.75D;
                color = color & 0xFF000000 | MagicHandShape.mix(color & 0xFFFFFF, GLOW, away * luck);
            }
            int a = (int) ((color >>> 24) * (1.0D - away * 0.6D) * Math.min(1.0D, 0.3D + seen));
            float px = (float) x;
            float py = (float) y;
            float pz = (float) w;
            float ax = (float) (left.x() * s);
            float ay = (float) (left.y() * s);
            float az = (float) (left.z() * s);
            float bx = (float) (top.x() * s);
            float by = (float) (top.y() * s);
            float bz = (float) (top.z() * s);
            corner(consumer, px - ax - bx, py - ay - by, pz - az - bz, u1, v1, color, a);
            corner(consumer, px - ax + bx, py - ay + by, pz - az + bz, u1, v0, color, a);
            corner(consumer, px + ax + bx, py + ay + by, pz + az + bz, u0, v0, color, a);
            corner(consumer, px + ax - bx, py + ay - by, pz + az - bz, u0, v1, color, a);
        }, shut, time);
    }

    private static void corner(VertexConsumer consumer, float x, float y, float z, float u, float v, int rgb, int a) {
        consumer.vertex(x, y, z).uv(u, v).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    @Override
    public boolean shouldCull() {
        return false; // a mão é bem maior que a caixa da partícula
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Cria as mãos que o servidor pediu. */
    @Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class Spawner {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (level == null) {
                MagicHandFx.take(); // saiu do mundo: joga fora
                return;
            }
            if (mc.isPaused()) {
                return;
            }
            for (MagicHandFx.Grab grab : MagicHandFx.take()) {
                if (level.getEntity(grab.ownerId()) instanceof LivingEntity owner && level.getEntity(grab.ballId()) instanceof BallEntity ball
                        && mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas) {
                    mc.particleEngine.add(new MagicHandParticle(level, owner, ball, grab.ticks(), atlas.getSprite(new ResourceLocation("generic_7"))));
                }
            }
        }

        private Spawner() {}
    }
}
