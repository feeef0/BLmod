package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.ClientFootballData;
import com.example.futebol.FutebolMod;
import com.example.futebol.Keeper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Postura defensiva (Shift com as luvas): a mira e o corpo acompanham a bola mais próxima. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class KeeperFocus {
    private static final double RANGE = 40.0D;
    private static final float SPEED = 12.0F; // quanto maior, mais rápido a mira chega na bola

    private static BallEntity target;
    private static long lastFrame;

    /** A bola é procurada uma vez por tick, e só enquanto ele está na postura. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        target = null;
        if (player == null || mc.screen != null || AimLock.isLocked() || !Keeper.inStance(player)
                || ClientFootballData.heldBy(player) != null) {
            return;
        }
        double best = RANGE * RANGE;
        for (BallEntity ball : player.level().getEntitiesOfClass(BallEntity.class, player.getBoundingBox().inflate(RANGE))) {
            double d = ball.distanceToSqr(player);
            if (!ball.isDead() && !ball.isHidden() && d <= best) { // a mira não entrega onde está a bola invisível
                best = d;
                target = ball;
            }
        }
    }

    /** A cada quadro, vira suavemente para a bola. */
    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        long now = System.nanoTime();
        float seconds = Math.min((now - lastFrame) / 1.0E9F, 0.1F);
        lastFrame = now;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (target == null || player == null || mc.isPaused() || target.isRemoved() || target.isDead() || target.isHidden()) {
            return;
        }
        Vec3 to = target.getPosition(event.renderTickTime).add(0.0D, 0.3125D, 0.0D).subtract(player.getEyePosition(event.renderTickTime));
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        if (flat < 0.4D) {
            return; // bola no pé: a direção ficaria girando
        }
        float step = 1.0F - (float) Math.exp(-seconds * SPEED);
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - player.getYRot());
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, flat)) - player.getXRot();
        player.turn(yaw * step / 0.15F, pitch * step / 0.15F); // turn() multiplica por 0.15, como no mouse
    }

    /** Na postura (ou com a bola na mão) o corpo inteiro fica virado para onde ele olha, inclusive andando de lado. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase == TickEvent.Phase.END && player.level().isClientSide
                && (Keeper.inStance(player) || ClientFootballData.heldBy(player) != null)) {
            player.yBodyRot = player.yHeadRot;
        }
    }

    private KeeperFocus() {}
}
