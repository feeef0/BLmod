package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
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
import net.minecraft.world.phys.Vec3;

/** Uma peça de quebra-cabeça girando em volta da cabeça do Egoista. A posição é refeita a cada quadro: acompanha ele sem atraso. */
public final class PuzzleParticle extends TextureSheetParticle {
    private static final int LIFE = 40;

    private final LivingEntity owner;
    private final float start;  // ângulo em que apareceu
    private final float turn;   // quanto gira por tick
    private final float radius;
    private final float height; // em relação aos olhos
    private final float spin;

    private PuzzleParticle(ClientLevel level, LivingEntity owner, TextureAtlasSprite sprite) {
        super(level, owner.getX(), owner.getEyeY(), owner.getZ());
        this.owner = owner;
        this.start = this.random.nextFloat() * Mth.TWO_PI;
        this.turn = 0.09F + this.random.nextFloat() * 0.06F;
        this.radius = 0.55F + this.random.nextFloat() * 0.3F;
        this.height = -0.15F + this.random.nextFloat() * 0.6F;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.12F;
        this.lifetime = LIFE;
        this.hasPhysics = false;
        this.quadSize = 0.1F + this.random.nextFloat() * 0.04F;
        setSprite(sprite);
        switch (this.random.nextInt(3)) {
            case 0 -> setColor(0.1F, 0.75F, 1.0F);
            case 1 -> setColor(0.12F, 0.3F, 1.0F);
            default -> setColor(0.85F, 0.97F, 1.0F);
        }
        follow(1.0F);
    }

    static void spawn(Minecraft mc, ClientLevel level, LivingEntity owner) {
        if (mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas) {
            mc.particleEngine.add(new PuzzleParticle(level, owner, atlas.getSprite(new ResourceLocation(FutebolMod.MOD_ID, "peca"))));
        }
    }

    private void follow(float partialTick) {
        float now = this.age + partialTick;
        float angle = this.start + now * this.turn;
        Vec3 eye = this.owner.getEyePosition(partialTick);
        setPos(eye.x + Mth.cos(angle) * this.radius, eye.y + this.height + Mth.sin(now * 0.15F + this.start) * 0.06F, eye.z + Mth.sin(angle) * this.radius);
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.roll = this.start + now * this.spin;
        this.oRoll = this.roll;
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime || this.owner.isRemoved() || !this.owner.isAlive() || this.owner.isInvisible()) {
            remove();
            return;
        }
        if (this.age < this.lifetime - 5 && (ClientPlayerFx.get(this.owner.getId()) & 16) == 0) {
            this.age = this.lifetime - 5; // o fluxo acabou: some logo
        }
        follow(1.0F);
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        if (this.owner == camera.getEntity() && !camera.isDetached()) {
            return; // assistindo pelos olhos dele, taparia a visão
        }
        follow(partialTick);
        super.render(consumer, camera, partialTick);
    }

    /** Aparece e some crescendo e encolhendo. */
    @Override
    public float getQuadSize(float partialTick) {
        float now = this.age + partialTick;
        return this.quadSize * Mth.clamp(Math.min(now / 4.0F, (this.lifetime + 1 - now) / 5.0F), 0.0F, 1.0F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public boolean shouldCull() {
        return false; // a cabeça anda entre dois ticks
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
