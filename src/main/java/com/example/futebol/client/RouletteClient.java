package com.example.futebol.client;

import com.example.futebol.ClientRoulette;
import com.example.futebol.FutebolMod;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.RouletteActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Anda com a roleta a cada tick (animação, sons e pedidos ao servidor) e mantém a tela dela aberta enquanto for preciso. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RouletteClient {

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null || mc.isPaused()) {
            return; // pausado, o servidor deste mundo também está parado
        }
        int sound = ClientRoulette.tick();
        boolean showing = ClientRoulette.showing();
        if (showing && sound == ClientRoulette.CLICK) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 0.5F));
        } else if (showing && sound == ClientRoulette.END) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.7F));
        }
        int action = ClientRoulette.toSend();
        if (action >= 0) {
            ModNetwork.CHANNEL.sendToServer(new RouletteActionPacket(action));
        }
        if (!showing) {
            if (mc.screen instanceof RouletteScreen) {
                mc.setScreen(null);
            }
        } else if (mc.player.isAlive() && mc.getOverlay() == null && replaceable(mc.screen)) {
            if (mc.screen instanceof AbstractContainerScreen) {
                mc.player.closeContainer(); // avisa o servidor que fechou o baú ou a mochila
            }
            mc.setScreen(new RouletteScreen());
        }
    }

    /** Telas que dão lugar à roleta. O menu de pausa, o de morte e o de carregar o mundo ficam até fecharem. */
    private static boolean replaceable(Screen screen) {
        return screen == null || screen instanceof MatchScreen || screen instanceof SkillScreen || screen instanceof ChatScreen
                || screen instanceof AbstractContainerScreen;
    }

    private RouletteClient() {}
}
