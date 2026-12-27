package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.FootballBootsItem;
import com.example.futebol.ClientAnimData;
import com.example.futebol.FutebolConfig;
import com.example.futebol.GlovesItem;
import com.example.futebol.FutebolMod;
import com.example.futebol.network.DashPacket;
import com.example.futebol.network.DivePacket;
import com.example.futebol.network.DropPacket;
import com.example.futebol.network.KickPacket;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.PassPacket;
import com.example.futebol.network.TacklePacket;
import com.example.futebol.network.UltPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Entrada do jogador (só cliente). Com as chuteiras, as teclas de bater/usar viram chute/passe,
 * e o resto vira uma ação de futebol; o servidor valida tudo.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FootballClient {
    /** Ticks que o botão de chute está segurado (para a barra de carga). */
    public static int charge = 0;

    private static boolean prevLob;
    private static boolean prevUse;
    private static final boolean[] PREV_MOVE = new boolean[4];
    private static final long[] LAST_PRESS = {-100, -100, -100, -100};
    private static final int[] FORWARD = {1, 0, -1, 0};
    private static final int[] STRAFE = {0, 1, 0, -1};
    private static long tick = 0;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        tick++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) {
            reset();
            return;
        }

        // teclas próprias (valem com ou sem chuteiras; o servidor confere)
        while (ModKeys.SKILL_MENU.consumeClick()) {
            mc.setScreen(new SkillScreen());
            return;
        }
        // soltar a bola: vale para quem conduz (chuteiras) ou segura (goleiro)
        while (ModKeys.DROP.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new DropPacket());
        }
        boolean boots = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem;
        while (ModKeys.ULT.consumeClick()) {
            if (boots) {
                ModNetwork.CHANNEL.sendToServer(new UltPacket());
            }
        }
        if (!boots) {
            reset();
            return;
        }

        boolean attack = physicallyDown(mc.options.keyAttack);
        boolean use = physicallyDown(mc.options.keyUse);
        // desliga as ações normais (quebrar/colocar/comer) enquanto está de chuteiras
        mc.options.keyAttack.setDown(false);
        mc.options.keyUse.setDown(false);
        while (mc.options.keyAttack.consumeClick()) { }
        while (mc.options.keyUse.consumeClick()) { }

        // chute: carrega enquanto segura, chuta ao soltar (a mira vale no instante do chute)
        // o botão de bater dá o chute normal; a tecla G dá o chute por cima
        boolean lob = physicallyDown(ModKeys.LOB);
        int full = FutebolConfig.CHARGE_FULL_TICKS.get();
        if (attack || lob) {
            charge = Math.min(charge + 1, full);
            prevLob = lob;
        } else {
            if (charge > 0) {
                ModNetwork.CHANNEL.sendToServer(new KickPacket(charge, prevLob, AimLock.spin()));
            }
            charge = 0;
            prevLob = false;
        }

        AimLock.update(player, charge > 0);
        if (AimLock.isLocked()) { // chutando: nada de passe, carrinho ou dash
            while (mc.options.keySwapOffhand.consumeClick()) { }
            prevUse = use;
            return;
        }

        // passe
        if (use && !prevUse) {
            ModNetwork.CHANNEL.sendToServer(new PassPacket());
        }
        prevUse = use;

        // carrinho (com Ctrl) ou investida: usa a tecla de "trocar item de mão" (F)
        // goleiro (luvas na mão): a mesma tecla vira o salto longo, na direção em que está andando
        boolean keeper = player.getMainHandItem().getItem() instanceof GlovesItem
                || player.getOffhandItem().getItem() instanceof GlovesItem;
        while (mc.options.keySwapOffhand.consumeClick()) {
            if (keeper) {
                int forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
                int strafe = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
                ModNetwork.CHANNEL.sendToServer(new DivePacket(forward, strafe));
            } else {
                ModNetwork.CHANNEL.sendToServer(new TacklePacket(physicallyDown(mc.options.keySprint)));
            }
        }

        // dash: tocar duas vezes numa tecla de andar
        KeyMapping[] keys = {mc.options.keyUp, mc.options.keyLeft, mc.options.keyDown, mc.options.keyRight};
        for (int i = 0; i < 4; i++) {
            boolean down = keys[i].isDown();
            if (down && !PREV_MOVE[i]) {
                if (tick - LAST_PRESS[i] <= 7) {
                    ModNetwork.CHANNEL.sendToServer(new DashPacket(FORWARD[i], STRAFE[i]));
                    LAST_PRESS[i] = -100;
                } else {
                    LAST_PRESS[i] = tick;
                }
            }
            PREV_MOVE[i] = down;
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientFootballData.reset();
        ClientAnimData.clear();
        reset();
    }

    private static void reset() {
        AimLock.release();
        charge = 0;
        prevLob = false;
        prevUse = false;
        for (int i = 0; i < 4; i++) {
            PREV_MOVE[i] = false;
        }
    }

    /** Estado real do botão/tecla (a gente zera o estado "lógico" para o jogo não quebrar blocos). */
    private static boolean physicallyDown(KeyMapping mapping) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        InputConstants.Key key = mapping.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, key.getValue());
        }
        return false;
    }

    private FootballClient() {}
}
