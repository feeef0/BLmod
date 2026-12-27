package com.example.futebol.client;

import com.example.futebol.FootballBootsItem;
import com.example.futebol.FutebolConfig;
import com.example.futebol.FutebolMod;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Câmera estilo Rematch: com as chuteiras, a câmera vai para trás e para cima do jogador, olhando de cima para baixo.
 * É feita com uma entidade-câmera invisível (só no cliente) posicionada a cada quadro; o jogador continua
 * se movendo e mirando normalmente com o mouse. Ao tirar as chuteiras, tudo volta ao normal.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FootballCamera {
    /** O jogo recua a câmera em 3ª pessoa por este tanto, no sentido contrário ao olhar. */
    private static final double VANILLA_ZOOM = 4.0D;

    private static Marker camera;
    private static Level cameraLevel;
    private static boolean active;
    private static CameraType previousType = CameraType.FIRST_PERSON;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean wanted = FutebolConfig.CAMERA_ENABLED.get() && player != null && mc.level != null
                && player.isAlive() && !player.isSpectator()
                && player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem;

        if (wanted) {
            if (!active) {
                previousType = mc.options.getCameraType();
                active = true;
            }
            if (camera == null || cameraLevel != mc.level) {
                camera = new Marker(EntityType.MARKER, mc.level);
                cameraLevel = mc.level;
            }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            if (mc.getCameraEntity() != camera) {
                mc.setCameraEntity(camera);
            }
            update(player, 1.0F);
        } else if (active) {
            restore(mc);
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !active || camera == null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            update(player, event.renderTickTime);
        }
    }

    private static void update(LocalPlayer player, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        float yaw = player.getViewYRot(partialTick);
        float pitch = player.getViewXRot(partialTick);
        // a câmera olha para baixo; mexer o mouse para cima/baixo inclina um pouco (e define a altura do chute)
        float camPitch = Mth.clamp(FutebolConfig.CAMERA_PITCH.get().floatValue() + pitch * 0.5F, 5.0F, 80.0F);

        double yawRad = Math.toRadians(yaw);
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0D, Math.cos(yawRad));
        Vec3 wanted = eye.subtract(forward.scale(FutebolConfig.CAMERA_BACK.get()))
                .add(0.0D, FutebolConfig.CAMERA_HEIGHT.get(), 0.0D);
        // o jogo vai recuar a câmera em VANILLA_ZOOM ao longo do olhar: coloca a "entidade" à frente disso
        Vec3 view = Vec3.directionFromRotation(camPitch, yaw);
        Vec3 pos = wanted.add(view.scale(VANILLA_ZOOM));

        camera.setPos(pos.x, pos.y, pos.z);
        camera.xo = pos.x;
        camera.yo = pos.y;
        camera.zo = pos.z;
        camera.xOld = pos.x;
        camera.yOld = pos.y;
        camera.zOld = pos.z;
        camera.setYRot(yaw);
        camera.setXRot(camPitch);
        camera.yRotO = yaw;
        camera.xRotO = camPitch;
    }

    private static void restore(Minecraft mc) {
        active = false;
        camera = null;
        cameraLevel = null;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        mc.options.setCameraType(previousType);
    }

    private FootballCamera() {}
}
