package com.example.futebol.client;

import com.example.futebol.FutebolMod;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;

/**
 * A quarta visão do F5: câmera por cima do ombro direito, com o corpo à esquerda do centro da tela.
 * Para o jogo ela é a terceira pessoa de costas; aqui só muda o lugar da câmera.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ShoulderCamera {
    /** Distância da câmera até os olhos, em blocos. Em FOV 70 e 16:9 o corpo fica em 40% da largura da tela. */
    static final double RIGHT = 1.1D;
    static final double UP = 0.4D;
    static final double BACK = 4.4D;

    /** As visões, na ordem do F5. */
    static final int FIRST = 0;
    static final int THIRD_BACK = 1;
    static final int THIRD_FRONT = 2;
    static final int SHOULDER = 3;

    private static final double CORNER = 0.1D; // folga em volta da câmera, igual à do jogo
    private static final double MARGIN = 0.02D; // para não encostar na parede

    private static boolean shoulder;
    private static boolean searched;
    private static Method setPosition; // null = não achou ou falhou: a visão nova fica desligada

    private static Entity eyeOwner; // altura dos olhos suavizada, como a câmera do jogo faz
    private static float eyeHeight;
    private static float eyeHeightOld;

    /** A visão por cima do ombro está ligada? */
    public static boolean active() {
        return shoulder && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    // ------------------------------------------------------------------ tecla

    /** Roda antes de o jogo olhar a tecla. Gasta todos os toques aqui, para a ordem valer mesmo com vários no mesmo tick. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END) {
            trackEyes(mc);
            return;
        }
        if (mc.player == null || mc.level == null) {
            shoulder = false;
            return;
        }
        shoulder = active(); // outro mod trocou a visão: esquece a nossa
        if (mc.screen != null || mc.getOverlay() != null || !ready()) {
            return; // o jogo também não olharia a tecla agora (ou a visão nova não funciona: fica o F5 normal)
        }
        while (mc.options.keyTogglePerspective.consumeClick()) {
            show(mc, next(view(mc.options.getCameraType(), shoulder)));
        }
    }

    private static int view(CameraType type, boolean overShoulder) {
        return type.isFirstPerson() ? FIRST : type.isMirrored() ? THIRD_FRONT : overShoulder ? SHOULDER : THIRD_BACK;
    }

    /** Troca a visão com os mesmos efeitos da tecla do jogo. */
    private static void show(Minecraft mc, int view) {
        boolean wasFirst = mc.options.getCameraType().isFirstPerson();
        shoulder = view == SHOULDER;
        mc.options.setCameraType(view == FIRST ? CameraType.FIRST_PERSON
                : view == THIRD_FRONT ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
        if (wasFirst != (view == FIRST)) {
            mc.gameRenderer.checkEntityPostEffect(view == FIRST ? mc.getCameraEntity() : null);
        }
        mc.levelRenderer.needsUpdate();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        shoulder = false;
        eyeOwner = null;
    }

    // ------------------------------------------------------------------ câmera

    /** Só no próprio jogador e acordado: na cama ou vendo por outra entidade fica a terceira pessoa normal. */
    private static boolean showing(Minecraft mc) {
        return active() && setPosition != null && mc.player != null && mc.getCameraEntity() == mc.player && !mc.player.isSleeping();
    }

    /** O jogo já pôs a câmera atrás do jogador, e ainda não montou a imagem. Por último, para valer o ângulo final. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = event.getCamera();
        if (!showing(mc) || camera.getEntity() != mc.player) {
            return;
        }
        try {
            Vec3 at = place(mc.player, (float) event.getPartialTick(), event.getYaw(), event.getPitch());
            if (finite(at)) {
                setPosition.invoke(camera, at);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static Vec3 place(LivingEntity player, float partial, float yaw, float pitch) {
        float height = player == eyeOwner ? Mth.lerp(partial, eyeHeightOld, eyeHeight) : player.getEyeHeight();
        Vec3 eyes = new Vec3(Mth.lerp(partial, player.xo, player.getX()), Mth.lerp(partial, player.yo, player.getY()) + height,
                Mth.lerp(partial, player.zo, player.getZ()));
        // parede do lado ou teto baixo: encolhe só aquele lado, sem colar a câmera nas costas
        double right = RIGHT * clear(player, eyes, offset(yaw, pitch, RIGHT, 0.0D, 0.0D));
        double up = UP * clear(player, eyes, offset(yaw, pitch, 0.0D, UP, 0.0D));
        Vec3 move = offset(yaw, pitch, right, up, BACK);
        return eyes.add(move.scale(clear(player, eyes, move)));
    }

    /** Quanto do caminho (0 a 1) está livre, com oito raios em volta como na câmera do jogo. */
    private static double clear(Entity entity, Vec3 from, Vec3 move) {
        double length = move.length();
        double free = 1.0D;
        for (int i = 0; i < 8; i++) {
            Vec3 start = from.add(((i & 1) * 2 - 1) * CORNER, ((i >> 1 & 1) * 2 - 1) * CORNER, ((i >> 2 & 1) * 2 - 1) * CORNER);
            HitResult hit = entity.level().clip(new ClipContext(start, start.add(move), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                free = Math.min(free, freePart(hit.getLocation().distanceTo(start), length));
            }
        }
        return free;
    }

    private static void trackEyes(Minecraft mc) {
        Entity entity = mc.getCameraEntity();
        if (entity == null || mc.isPaused()) {
            return;
        }
        if (entity != eyeOwner) {
            eyeOwner = entity;
            eyeHeight = entity.getEyeHeight();
        }
        eyeHeightOld = eyeHeight;
        eyeHeight += (entity.getEyeHeight() - eyeHeight) * 0.5F;
    }

    /** Procura uma vez só o método protegido que move a câmera. */
    private static boolean ready() {
        if (!searched) {
            searched = true;
            try {
                setPosition = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90581_", Vec3.class); // setPosition(Vec3)
            } catch (RuntimeException | LinkageError e) {
                fail(e);
            }
        }
        return setPosition != null;
    }

    /** Nunca derruba o jogo: avisa uma vez no log e volta para as três visões normais. */
    private static void fail(Throwable e) {
        setPosition = null;
        shoulder = false;
        LogUtils.getLogger().warn("Futebol: a visao por cima do ombro foi desligada", e);
    }

    // ------------------------------------------------------------------ contas (sem o jogo aberto dá para testar)

    /** A visão que vem depois desta no F5. */
    static int next(int view) {
        return (view + 1) % 4;
    }

    /** Deslocamento no mundo para quem olha nesse ângulo (graus): direita, cima e para trás da câmera. */
    static Vec3 offset(float yaw, float pitch, double right, double up, double back) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        double sinY = Math.sin(y);
        double cosY = Math.cos(y);
        double sinP = Math.sin(p);
        double cosP = Math.cos(p);
        return new Vec3(-cosY * right - sinY * sinP * up + sinY * cosP * back,
                cosP * up + sinP * back,
                -sinY * right + cosY * sinP * up - cosY * cosP * back);
    }

    /** Parte do caminho até a batida, já com a folga. Sempre entre 0 e 1. */
    static double freePart(double hit, double length) {
        return length > 1.0E-6D ? Mth.clamp((hit - MARGIN) / length, 0.0D, 1.0D) : 0.0D;
    }

    /** Onde o corpo aparece na largura da tela (0 = esquerda, 1 = direita). */
    static double screenX(double right, double back, double fov, double aspect) {
        return 0.5D - right / (2.0D * back * Math.tan(Math.toRadians(fov) / 2.0D) * aspect);
    }

    static boolean finite(Vec3 v) {
        return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    // ------------------------------------------------------------------ mira

    /** O jogo não desenha mira em terceira pessoa: aqui vai um ponto pequeno no centro. */
    @SubscribeEvent
    public static void onCrosshair(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!showing(mc) || mc.options.hideGui || mc.screen != null || mc.player.isSpectator()) {
            return;
        }
        int x = event.getWindow().getGuiScaledWidth() / 2;
        int y = event.getWindow().getGuiScaledHeight() / 2;
        event.getGuiGraphics().fill(x - 2, y - 2, x + 2, y + 2, 0x50000000);
        event.getGuiGraphics().fill(x - 1, y - 1, x + 1, y + 1, 0xD0FFFFFF);
    }

    private ShoulderCamera() {}
}
