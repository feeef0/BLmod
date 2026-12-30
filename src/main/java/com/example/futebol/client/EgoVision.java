package com.example.futebol.client;

import com.example.futebol.ClientEgoData;
import com.example.futebol.FootballSkill;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Passiva do EGO (só na tela dele): a caixa com o ícone do personagem em cima da cabeça de cada jogador, com o seletor apontando para ela.
 * Usa só os RenderType de texto do jogo, os mesmos do nome visto através da parede: eles ligam e desligam o próprio estado, sem mexer no resto.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EgoVision {
    private static final float BOX = 26.0F; // o ícone tem 16 a 18: mesma proporção de SkillIcon
    private static final int WHITE = 0xFFFFFF;

    private record Target(Entity entity, FootballSkill skill, Vec3 at) {}

    private static ClientLevel world;
    private static boolean broken; // deu erro uma vez: não tenta mais, em vez de derrubar o jogo

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            ClientEgoData.clear();
        }
        if (mc.level != null && !mc.isPaused()) {
            ClientEgoData.tick();
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (broken || !ClientEgoData.on || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        try {
            PoseStack pose = new PoseStack(); // cópia: a do jogo não é tocada
            pose.last().pose().set(event.getPoseStack().last().pose());
            pose.last().normal().set(event.getPoseStack().last().normal());
            for (Target t : targets(mc, event.getPartialTick(), event.getCamera().getPosition())) {
                BakedModel model = SkillMenu.picture(t.skill()) != null ? null
                        : mc.getItemRenderer().getModel(SkillMenu.icon(t.skill()), mc.level, null, 0);
                draw(pose, buffers, t.at(), t.entity().getBbHeight(), event.getCamera().rotation(), t.skill(), model);
            }
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            LogUtils.getLogger().error("Futebol: ícones do EGO desligados por causa de um erro", e);
        } finally {
            buffers.endBatch();
        }
    }

    /** Do mais longe para o mais perto: sem profundidade, quem é desenhado por último fica na frente. */
    private static List<Target> targets(Minecraft mc, float partial, Vec3 camera) {
        List<Target> list = new ArrayList<>();
        for (int i = 0; i < ClientEgoData.players.length; i++) {
            Entity e = mc.level.getEntity(ClientEgoData.players[i]);
            FootballSkill skill = FootballSkill.byId(ClientEgoData.skills[i]);
            if (e != null && e != mc.player && skill != null && e.isAlive() && !e.isInvisible()) {
                list.add(new Target(e, skill, e.getPosition(partial).subtract(camera)));
            }
        }
        list.sort(Comparator.comparingDouble((Target t) -> t.at().lengthSqr()).reversed());
        return list;
    }

    /** at = pés do jogador, a partir da câmera. model = modelo do item, para os personagens que não têm imagem. */
    static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 at, float height, Quaternionf facing, FootballSkill skill, @Nullable BakedModel model) {
        pose.pushPose();
        pose.translate(at.x, at.y + height + 0.95D, at.z); // cresce daqui para cima: o texto do Egoista vai de 0,85 para baixo
        pose.mulPose(facing);
        float size = 0.025F * (float) Math.max(1.0D, at.length() / 14.0D); // de longe cresce, como o texto do Egoista
        pose.scale(-size, -size, size); // agora x vai para a direita, y para baixo e z para longe

        quad(pose, buffers, SkillIcon.BOX, -BOX / 2.0F, -BOX, BOX, BOX, 0.0F, 0.0F, 1.0F, 1.0F);
        if (SkillIcon.dark(skill)) {
            fill(pose, buffers, -9.0F, -BOX / 2.0F - 9.0F, 18.0F, 18.0F, 0xFFB4BCC4); // ícone escuro: sumia na caixa preta
        }
        SkillMenu.Picture pic = SkillMenu.picture(skill);
        if (pic != null) {
            quad(pose, buffers, pic.texture(), -pic.drawW() / 2.0F, (-BOX - pic.drawH()) / 2.0F, pic.drawW(), pic.drawH(),
                    pic.u() / (float) pic.texW(), pic.v() / (float) pic.texH(), (pic.u() + pic.w()) / (float) pic.texW(), (pic.v() + pic.h()) / (float) pic.texH());
        } else if (model != null) {
            item(pose, buffers, model);
        }
        // só o desenho da textura do seletor (33x32), a seta quase encostando na caixa
        quad(pose, buffers, SkillIcon.SELECTOR, -15.5F, -BOX - 9.0F, 31.0F, 8.0F, 1.0F / 33.0F, 0.0F, 32.0F / 33.0F, 8.0F / 32.0F);
        pose.popPose();
    }

    /** Retângulo de uma textura, com os cantos na mesma ordem das letras do jogo. */
    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        VertexConsumer out = buffers.getBuffer(RenderType.textSeeThrough(texture));
        Matrix4f m = pose.last().pose();
        vertex(out, m, x, y, 0.0F, WHITE, u0, v0);
        vertex(out, m, x, y + h, 0.0F, WHITE, u0, v1);
        vertex(out, m, x + w, y + h, 0.0F, WHITE, u1, v1);
        vertex(out, m, x + w, y, 0.0F, WHITE, u1, v0);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z, int rgb, float u, float v) {
        out.vertex(m, x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    private static void fill(PoseStack pose, MultiBufferSource buffers, float x, float y, float w, float h, int argb) {
        VertexConsumer out = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        Matrix4f m = pose.last().pose();
        out.vertex(m, x, y, 0.0F).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m, x, y + h, 0.0F).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m, x + w, y + h, 0.0F).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m, x + w, y, 0.0F).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /** O item como no inventário, mas pelo mesmo RenderType do resto: o desenho normal de item sumiria atrás das paredes. */
    private static void item(PoseStack pose, MultiBufferSource buffers, BakedModel model) {
        pose.pushPose();
        pose.translate(0.0F, -BOX / 2.0F, 0.0F);
        PoseStack own = new PoseStack(); // só o jeito que o item fica no inventário
        own.scale(16.0F, -16.0F, -16.0F);
        BakedModel gui = model.applyTransform(ItemDisplayContext.GUI, own, false);
        own.translate(-0.5F, -0.5F, -0.5F);
        boolean solid = gui.isGui3d();
        RandomSource random = RandomSource.create(42L);
        List<BakedQuad> all = new ArrayList<>(gui.getQuads(null, null, random));
        for (Direction side : Direction.values()) {
            all.addAll(gui.getQuads(null, side, random));
        }
        if (solid) {
            fit(pose, own.last().pose(), all);
        }
        Matrix4f m = new Matrix4f(pose.last().pose()).mul(own.last().pose());
        quads(buffers.getBuffer(RenderType.textSeeThrough(InventoryMenu.BLOCK_ATLAS)), m, all, solid);
        pose.popPose();
    }

    /** Modelo 3D (a bola): põe no meio da caixa e diminui se passar dela. */
    private static void fit(PoseStack pose, Matrix4f m, List<BakedQuad> quads) {
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        Vector3f p = new Vector3f();
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertices();
            int step = data.length / 4;
            for (int at = 0; step >= 6 && at < step * 4; at += step) {
                m.transformPosition(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]), p);
                x0 = Math.min(x0, p.x);
                y0 = Math.min(y0, p.y);
                x1 = Math.max(x1, p.x);
                y1 = Math.max(y1, p.y);
            }
        }
        float size = Math.max(x1 - x0, y1 - y0);
        if (size > 0.0F && size < 1000.0F) {
            float scale = Math.min(1.0F, 19.0F / size);
            pose.scale(scale, scale, scale);
            pose.translate(-(x0 + x1) / 2.0F, -(y0 + y1) / 2.0F, 0.0F);
        }
    }

    private static void quads(VertexConsumer out, Matrix4f m, List<BakedQuad> quads, boolean solid) {
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertices();
            int step = data.length / 4; // posição, cor, u, v, luz, normal
            if (step < 6 || !solid && quad.getDirection() != Direction.SOUTH) {
                continue; // item chato: só a frente
            }
            int light = !solid ? 255 : switch (quad.getDirection().getAxis()) {
                case Y -> 255;
                case Z -> 215;
                case X -> 175;
            };
            for (int i = 0; i < 4; i++) {
                int at = i * step;
                vertex(out, m, Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]),
                        light << 16 | light << 8 | light, Float.intBitsToFloat(data[at + 4]), Float.intBitsToFloat(data[at + 5]));
            }
        }
    }

    private EgoVision() {}
}