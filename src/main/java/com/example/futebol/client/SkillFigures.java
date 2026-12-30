package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Liga as figuras de partículas (v33) de cada jogador, conforme os avisos do servidor em ClientPlayerFx. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SkillFigures {
    /** Cada figura e o aviso dela no PlayerFxPacket. */
    public enum Kind {
        LION(ClientPlayerFx.LION), LEOPARD(ClientPlayerFx.LEOPARD), SKULL(ClientPlayerFx.SKULL),
        GHOUL(ClientPlayerFx.GHOUL), JOKER(ClientPlayerFx.JOKER), RITUAL(ClientPlayerFx.RITUAL);

        final int flag;

        Kind(int flag) {
            this.flag = flag;
        }
    }

    private static final FigureShapes.Art EMPTY = new FigureShapes.Art(1, 1, new int[1]);
    private static final Map<Long, FigureParticle> ALIVE = new HashMap<>();
    static long ticks;
    private static ClientLevel world;
    private static FigureShapes.Art lion;
    private static FigureShapes.Art skull;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != world) {
            ALIVE.clear();
            world = level;
        }
        if (level == null || mc.isPaused()) {
            return;
        }
        ticks++;
        ALIVE.values().removeIf(p -> !p.isAlive() || ticks - p.lastTick > 5L);
        for (AbstractClientPlayer player : level.players()) {
            int flags = ClientPlayerFx.get(player.getId());
            if (flags < ClientPlayerFx.LION || player.isInvisible() || player.isSpectator() || !player.isAlive()) {
                continue;
            }
            for (Kind kind : Kind.values()) {
                long key = (long) player.getId() << 3 | kind.ordinal();
                if ((flags & kind.flag) != 0 && !ALIVE.containsKey(key)
                        && mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas) {
                    FigureParticle p = new FigureParticle(level, player, kind, atlas.getSprite(new ResourceLocation("generic_7")));
                    ALIVE.put(key, p);
                    mc.particleEngine.add(p);
                }
            }
        }
    }

    static FigureShapes.Art lion() {
        if (lion == null) {
            lion = load("leao");
        }
        return lion;
    }

    static FigureShapes.Art skull() {
        if (skull == null) {
            skull = load("caveira");
        }
        return skull;
    }

    private static FigureShapes.Art load(String name) {
        ResourceLocation at = new ResourceLocation(FutebolMod.MOD_ID, "textures/figuras/" + name + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(at)) {
            return read(in);
        } catch (Exception e) { // sem o desenho a figura não aparece, mas o jogo segue
            LogUtils.getLogger().warn("Futebol: nao deu para ler {}", at, e);
            return EMPTY;
        }
    }

    public static FigureShapes.Art read(InputStream in) throws java.io.IOException {
        try (NativeImage image = NativeImage.read(in)) {
            int[] argb = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int c = image.getPixelRGBA(x, y); // vem como ABGR
                    argb[y * image.getWidth() + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
                }
            }
            return new FigureShapes.Art(image.getWidth(), image.getHeight(), argb);
        }
    }

    private SkillFigures() {}
}
