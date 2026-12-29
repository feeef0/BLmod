package com.example.futebol.client;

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

/**
 * Um pontinho do rosto do demônio (o mesmo desenho da poeira de redstone). Em vez de voar, fica preso na cabeça do jogador:
 * a posição é refeita a cada quadro, então o rosto acompanha para onde ele olha sem atraso.
 */
public final class DemonFaceParticle extends TextureSheetParticle {
    /** O rosto visto de frente: P pele, d borda, E olho, M boca, W dente. */
    static final String[] FACE = {
            ".d.............d.",
            ".d.............d.",
            "dPd...........dPd",
            "dPd...........dPd",
            "dPPd.........dPPd",
            ".dPPd.......dPPd.",
            ".dPPPdddddddPPPd.",
            ".dPPPPPPPPPPPPPd.",
            "..dPPPPPPPPPPPd..",
            "..dPPPPPPPPPPPd..",
            ".dPPPPPPPPPPPPPd.",
            ".dPPPPPPPPPPPPPd.",
            "dEEPPPPPPPPPPPEEd",
            ".dEEEEPPPPPEEEEd.",
            ".dPEEEEPPPEEEEPd.",
            ".dPPEEEPPPEEEPPd.",
            ".dPPPPPPPPPPPPPd.",
            ".dPMPPPPPPPPPMPd.",
            "..dMMMPPPPPMMMd..",
            "..dPMWMMMMMWMPd..",
            "..dPPMWWMWWMPPd..",
            "...dPPMWWWMPPd...",
            "...dPPPMMMPPPd...",
            "....dPPPPPPPd....",
            ".....ddddddd....."};
    private static final int CENTER_COLUMN = 8;
    private static final int CENTER_ROW = 14;     // a linha dos olhos fica na altura dos olhos dele
    private static final double CELL = 0.042D;    // distância entre dois pontinhos, em blocos
    private static final float DOT = 0.031F;      // metade do tamanho de cada um
    private static final int LIFE = 30;           // 1,5 s
    private static final double NECK = 0.22D;     // do pescoço, onde a cabeça gira, até os olhos

    private final LivingEntity owner;
    private final double right; // a partir do pescoço, com ele olhando reto
    private final double up;
    private final double front;

    private DemonFaceParticle(ClientLevel level, LivingEntity owner, TextureAtlasSprite sprite, int row, int column, char kind) {
        super(level, owner.getX(), owner.getEyeY(), owner.getZ());
        this.owner = owner;
        this.right = (CENTER_COLUMN - column) * CELL; // visto de frente, a direita dele é a esquerda do desenho
        this.up = NECK + (CENTER_ROW - row) * CELL;
        boolean detail = kind != 'P' && kind != 'd';
        this.front = 0.4D - this.right * this.right * 0.6D + (detail ? 0.02D : 0.0D); // levemente curvo, como uma máscara
        this.lifetime = LIFE;
        this.hasPhysics = false;
        this.quadSize = DOT;
        setSprite(sprite);
        switch (kind) {
            case 'P' -> setColor(0.99F, 0.4F, 0.53F);
            case 'd' -> setColor(0.7F, 0.28F, 0.41F);
            case 'E' -> setColor(0.47F, 0.07F, 0.19F);
            case 'M' -> setColor(0.41F, 0.05F, 0.16F);
            default -> setColor(1.0F, 0.88F, 0.9F);
        }
        follow(1.0F);
    }

    static void spawn(Minecraft mc, ClientLevel level, LivingEntity owner) {
        if (!(mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)) {
            return;
        }
        TextureAtlasSprite sprite = atlas.getSprite(new ResourceLocation("generic_7")); // o pontinho cheio da poeira
        for (int row = 0; row < FACE.length; row++) {
            for (int column = 0; column < FACE[row].length(); column++) {
                char kind = FACE[row].charAt(column);
                if (kind != '.') {
                    mc.particleEngine.add(new DemonFaceParticle(level, owner, sprite, row, column, kind));
                }
            }
        }
    }

    /** Onde este pontinho fica, com a cabeça virada para "look". */
    static Vec3 place(Vec3 eye, float yaw, float pitch, double right, double up, double front) {
        double y = Math.toRadians(yaw);
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        Vec3 side = new Vec3(-Math.cos(y), 0.0D, -Math.sin(y)); // a direita dele
        Vec3 top = side.cross(look);
        return eye.subtract(0.0D, NECK, 0.0D).add(side.scale(right)).add(top.scale(up)).add(look.scale(front));
    }

    private void follow(float partialTick) {
        Vec3 at = place(owner.getEyePosition(partialTick), owner.getViewYRot(partialTick), owner.getViewXRot(partialTick), right, up, front);
        setPos(at.x, at.y, at.z);
        this.xo = at.x;
        this.yo = at.y;
        this.zo = at.z;
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime || owner.isRemoved() || !owner.isAlive() || owner.isInvisible()) {
            remove();
            return;
        }
        follow(1.0F);
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        if (owner == camera.getEntity() && !camera.isDetached()) {
            return; // em primeira pessoa taparia a visão dele
        }
        follow(partialTick);
        super.render(consumer, camera, partialTick);
    }

    /** Aparece e some crescendo e encolhendo. */
    @Override
    public float getQuadSize(float partialTick) {
        float now = this.age + partialTick;
        return this.quadSize * Mth.clamp(Math.min(now / 3.0F, (this.lifetime + 1 - now) / 5.0F), 0.0F, 1.0F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT; // brilha também no escuro
    }

    @Override
    public boolean shouldCull() {
        return false; // a cabeça anda entre dois ticks: a caixa antiga cortaria pontinhos na beira da tela
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
