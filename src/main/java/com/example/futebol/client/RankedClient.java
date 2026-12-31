package com.example.futebol.client;

import com.example.futebol.ClientRanked;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Abre e fecha a tela do ranqueado conforme o que o servidor manda, e avisa com um sino quando chega a vez dele. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RankedClient {

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null) {
            return;
        }
        if (ClientRanked.takeTurn()) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F, 1.0F));
        }
        if (!ClientRanked.showing()) {
            if (mc.screen instanceof RankedScreen) {
                mc.setScreen(null);
            }
        } else if (mc.player.isAlive() && mc.getOverlay() == null && RouletteClient.replaceable(mc.screen)) {
            if (mc.screen instanceof AbstractContainerScreen) {
                mc.player.closeContainer(); // avisa o servidor que fechou o baú ou a mochila
            }
            mc.setScreen(new RankedScreen());
        }
    }

    private RankedClient() {}
}