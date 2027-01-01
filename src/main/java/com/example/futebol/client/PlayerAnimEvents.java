package com.example.futebol.client;

import com.example.futebol.ClientAnimData;
import com.example.futebol.FootballManager;
import com.example.futebol.FutebolMod;
import com.example.futebol.RookEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Troca o renderizador do jogador pelo animado só durante uma animação de futebol ou uma pose de goleiro. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PlayerAnimEvents {
    private static boolean rendering = false;

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        // invisível de chuteira (Ninja): some por inteiro, inclusive chuteira, colete e luvas
        if (event.getEntity().isInvisible() && FootballManager.hasBoots(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (rendering || !(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        if (ClientAnimData.get(player.getId()) == null && !GlovesClient.hasPose(player) && !WallClient.guarding(player) && !DanceClient.dances(player)) {
            return;
        }
        FootballPlayerRenderer renderer = FootballPlayerRenderer.forPlayer(player);
        if (renderer == null) {
            return;
        }
        event.setCanceled(true);
        rendering = true; // o nosso renderizador também dispara este evento
        try {
            float yaw = Mth.lerp(event.getPartialTick(), player.yRotO, player.getYRot());
            renderer.render(player, yaw, event.getPartialTick(), event.getPoseStack(),
                    event.getMultiBufferSource(), event.getPackedLight());
        } finally {
            rendering = false;
        }
    }

    /** Na torre do Gotham, só quem está montado aparece sentado; quem é levado na frente fica em pé. */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof RookEntity rook) {
            rook.drawSeated = rook.isRider(event.getEntity());
        }
    }

    private PlayerAnimEvents() {}
}
