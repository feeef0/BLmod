package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.ClientFootballData;
import com.example.futebol.ClientSpeech;
import com.example.futebol.FootballBootsItem;
import com.example.futebol.ClientAnimData;
import com.example.futebol.FutebolConfig;
import com.example.futebol.Keeper;
import com.example.futebol.HaloItem;
import com.example.futebol.KingItem;
import com.example.futebol.MaskItem;
import com.example.futebol.ModItems;
import com.example.futebol.PlayerNpc;
import com.example.futebol.UmberGlassesItem;
import com.example.futebol.FutebolMod;
import com.example.futebol.network.DashPacket;
import com.example.futebol.network.DivePacket;
import com.example.futebol.network.DribblePacket;
import com.example.futebol.network.DropPacket;
import com.example.futebol.network.HeaderPacket;
import com.example.futebol.network.KickPacket;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.PassPacket;
import com.example.futebol.network.TacklePacket;
import com.example.futebol.network.UltPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Entrada do jogador (só cliente). Com as chuteiras, as teclas de bater/usar viram chute/passe,
 * e o resto vira uma ação de futebol. O goleiro (luvas nas duas mãos) tem as ações dele, com ou sem chuteiras.
 * O servidor valida tudo.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FootballClient {
    /** Ticks que o botão de chute está segurado (para a barra de carga). */
    public static int charge = 0;

    private static boolean prevLob;
    private static boolean prevUse;
    private static boolean prevAttack;
    private static boolean prevTackle;
    private static boolean prevDash;
    private static boolean prevDribble;
    private static boolean prevHigh;
    private static int prevStep;
    private static boolean headed;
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
        if (player == null || mc.screen != null || TimeStopClient.frozen()) { // parado no tempo: nenhuma tecla vale
            reset();
            return;
        }

        // teclas próprias (valem com ou sem chuteiras; o servidor confere)
        while (ModKeys.SKILL_MENU.consumeClick()) {
            if (com.example.futebol.ClientRanked.drafting()) { // fechou a tela do ranqueado: volta para ela
                com.example.futebol.ClientRanked.reopen();
                return;
            }
            if (ClientFootballData.locked) { // Partida Aleatória e Ranqueado: fica com ele até o fim
                player.displayClientMessage(Component.translatable("message.futebol.skill_locked"), true);
                continue;
            }
            mc.setScreen(new SkillScreen());
            return;
        }
        // soltar a bola: vale para quem conduz (chuteiras) ou segura (goleiro)
        while (ModKeys.DROP.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new DropPacket());
        }
        boolean boots = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem;
        boolean keeper = Keeper.is(player);
        while (ModKeys.ULT.consumeClick()) {
            if (boots || keeper) { // sem chuteiras só a do Guardião funciona: o servidor confere
                ModNetwork.CHANNEL.sendToServer(new UltPacket());
            }
        }
        if (!boots && !keeper) {
            reset();
            return;
        }

        boolean attack = boots && physicallyDown(ModKeys.KICK);
        boolean use = boots && physicallyDown(ModKeys.PASS);
        boolean king = isSecretItem(player.getMainHandItem()) || isSecretItem(player.getOffhandItem());
        king |= dressing(mc, player); // camisa no Jogador NPC
        king |= MatchScreen.aimsAtBlock(mc, player); // Bloco de Times e de Partida: o clique vai para o bloco
        boolean tackle = physicallyDown(ModKeys.TACKLE);
        boolean dash = boots && physicallyDown(ModKeys.DASH);
        boolean high = physicallyDown(ModKeys.LOB);
        boolean tacklePressed = tackle && !prevTackle;
        boolean dashPressed = dash && !prevDash;
        boolean highPressed = high && !prevHigh;
        prevTackle = tackle;
        prevDash = dash;
        boolean dribble = boots && physicallyDown(ModKeys.DRIBBLE);
        if (dribble && !prevDribble) {
            ModNetwork.CHANNEL.sendToServer(new DribblePacket());
        }
        prevDribble = dribble;
        prevHigh = high;
        // só desliga a ação normal do jogo se ela estiver na mesma tecla de uma ação de futebol
        if (boots) {
            mute(mc.options.keyAttack);
            mute(mc.options.keyDrop); // Q é o drible: não joga o item no chão
            if (!king) { // com um item secreto na mão, o botão de usar usa o item em vez de passar a bola
                mute(mc.options.keyUse);
            }
        }
        mute(mc.options.keySwapOffhand);

        // cabeçada: no ar, com a bola na altura da cabeça, apertou chutar
        if (attack && !prevAttack && !player.onGround() && ballAtHead(player)) {
            ModNetwork.CHANNEL.sendToServer(new HeaderPacket());
            headed = true;
        }
        prevAttack = attack;
        headed &= attack;
        attack &= !headed; // o mesmo clique não vira chute depois

        // chute: carrega enquanto segura, chuta ao soltar (a mira vale no instante do chute)
        // o botão de bater dá o chute normal; a tecla G dá o chute por cima (a do goleiro é o passe por cima)
        boolean lob = high && !keeper;
        int full = FutebolConfig.CHARGE_FULL_TICKS.get();
        if (attack || lob) {
            charge = Math.min(charge + 1, full);
            prevLob = lob;
            if ((charge == 1 || tick % 4 == 0) && (com.example.futebol.ClientPlayerFx.get(player.getId()) & com.example.futebol.ClientPlayerFx.BEST) != 0) {
                ModNetwork.CHANNEL.sendToServer(new com.example.futebol.network.ChargePacket()); // Melhor do Mundo: carregando, ninguém rouba dele
            }
        } else {
            if (charge > 0) {
                ModNetwork.CHANNEL.sendToServer(new KickPacket(charge, prevLob, AimLock.spin()));
            }
            charge = 0;
            prevLob = false;
        }

        AimLock.update(player, charge > 0);
        if (AimLock.isLocked()) { // chutando: nada de passe, carrinho ou dash
            prevUse = use;
            return;
        }

        // passe
        if (use && !prevUse && !king) {
            ModNetwork.CHANNEL.sendToServer(new PassPacket(false));
        }
        prevUse = use;

        int forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        int strafe = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        if (keeper) {
            if (tacklePressed) { // defesa: carrinho no chão ou mergulho com o pulo, na direção em que está andando
                ModNetwork.CHANNEL.sendToServer(new DivePacket(forward, strafe, mc.options.keyJump.isDown()));
            }
            // Shift + G + A/D, apertados em qualquer ordem: reposicionamento. G sozinho: passe forte por cima
            int step = high && player.isShiftKeyDown() ? strafe : 0;
            if (step != 0 && step != prevStep) {
                ModNetwork.CHANNEL.sendToServer(new DashPacket(0, step));
            } else if (highPressed && (strafe == 0 || !mc.options.keyShift.isDown())) {
                ModNetwork.CHANNEL.sendToServer(new PassPacket(true));
            }
            prevStep = step;
        } else if (tacklePressed) {
            ModNetwork.CHANNEL.sendToServer(new TacklePacket(physicallyDown(mc.options.keySprint)));
        }
        if (!boots) {
            return; // daqui para baixo é só com as chuteiras
        }

        if (dashPressed) { // tecla própria de dash (opcional, sem tecla por padrão)
            ModNetwork.CHANNEL.sendToServer(new DashPacket(forward == 0 && strafe == 0 ? 1 : forward, strafe));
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
        ClientSpeech.clear();
        reset();
    }

    private static void reset() {
        AimLock.release();
        charge = 0;
        prevLob = false;
        prevUse = false;
        prevStep = 0;
        for (int i = 0; i < 4; i++) {
            PREV_MOVE[i] = false;
        }
    }

    private static void mute(KeyMapping vanilla) {
        InputConstants.Key key = vanilla.getKey();
        if (key.equals(ModKeys.KICK.getKey()) || key.equals(ModKeys.PASS.getKey()) || key.equals(ModKeys.TACKLE.getKey())
                || key.equals(ModKeys.DRIBBLE.getKey())) {
            vanilla.setDown(false);
            while (vanilla.consumeClick()) { }
        }
    }

    /** O Rei, Auréola Divina, Máscara de Pedra e Óculos Aurudo: precisam do botão de usar mesmo com as chuteiras. */
    private static boolean isSecretItem(ItemStack stack) {
        return stack.getItem() instanceof KingItem || stack.getItem() instanceof HaloItem || stack.getItem() instanceof MaskItem
                || stack.getItem() instanceof UmberGlassesItem || stack.is(ModItems.PLAYER_EGG.get());
    }

    /** Mirando no Jogador NPC para vestir (camisa ou colete na mão) ou tirar a camisa (agachado e de mão vazia). */
    private static boolean dressing(Minecraft mc, LocalPlayer player) {
        ItemStack held = player.getMainHandItem();
        return mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerNpc
                && (PlayerNpc.isShirt(held) || (held.isEmpty() && player.isShiftKeyDown()));
    }

    private static boolean ballAtHead(LocalPlayer player) {
        return !player.level().getEntitiesOfClass(BallEntity.class, player.getBoundingBox().inflate(1.6D),
                ball -> !ball.isDead() && ball.getBoundingBox().getCenter().distanceTo(player.getEyePosition()) <= 1.5D).isEmpty();
    }

    /** Estado real do botão/tecla (a gente zera o estado "lógico" para o jogo não quebrar blocos). */
    private static boolean physicallyDown(KeyMapping mapping) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        InputConstants.Key key = mapping.getKey();
        if (mapping.isUnbound()) {
            return false;
        }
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
