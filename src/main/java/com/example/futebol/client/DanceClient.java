package com.example.futebol.client;

import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.example.futebol.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** O Dançarino no cliente: a dança dos braços, a música do fluxo e a paralisia de quem tentou roubar a bola dele. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DanceClient {
    private static final float VOLUME = 3.0F; // ouvida a 48 blocos

    private static final Map<Integer, Music> PLAYING = new HashMap<>();
    private static ClientLevel world;

    static boolean flowing(Player p) {
        return (ClientPlayerFx.get(p.getId()) & ClientPlayerFx.DANCER) != 0;
    }

    /** Este jogador está paralisado, dançando? */
    static boolean stunned(Player p) {
        return (ClientPlayerFx.get(p.getId()) & ClientPlayerFx.STUNNED) != 0;
    }

    static boolean dances(Player p) {
        return (ClientPlayerFx.get(p.getId()) & (ClientPlayerFx.DANCER | ClientPlayerFx.STUNNED)) != 0;
    }

    // --------------------------------------------------------------- música

    /** Acompanha o Dançarino e para junto com o fluxo. */
    static final class Music extends AbstractTickableSoundInstance {
        private final Player dancer;

        Music(Player dancer) {
            super(ModSounds.DANCA.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.dancer = dancer;
            this.volume = VOLUME;
            follow();
        }

        private void follow() {
            this.x = dancer.getX();
            this.y = dancer.getY();
            this.z = dancer.getZ();
        }

        @Override
        public void tick() {
            if (dancer.isRemoved() || !flowing(dancer)) {
                stop();
            } else {
                follow();
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            PLAYING.clear();
        }
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        PLAYING.values().removeIf(m -> m.isStopped() || m.dancer.isRemoved() || !flowing(m.dancer));
        for (AbstractClientPlayer p : mc.level.players()) {
            if (flowing(p) && !PLAYING.containsKey(p.getId())) {
                Music music = new Music(p);
                PLAYING.put(p.getId(), music);
                mc.getSoundManager().play(music);
            }
        }
    }

    // ------------------------------------------------------------ paralisia

    /** Dançando sem querer: não anda nem pula (as outras teclas quem corta é TimeStopClient). Se estava no ar, cai normalmente. */
    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        Player p = event.getEntity();
        if (!stunned(p)) {
            return;
        }
        still(event.getInput());
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(0.0D, v.y, 0.0D);
        p.setSprinting(false);
    }

    static void still(Input input) {
        input.leftImpulse = 0.0F;
        input.forwardImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    // ---------------------------------------------------------------- dança

    static void pose(PlayerModel<?> model) {
        pose(model, (System.currentTimeMillis() % 1_200_000L) / 1000.0F);
    }

    /** Braços para cima balançando de um lado para o outro, um subindo enquanto o outro desce, e a cabeça no ritmo. */
    static void pose(PlayerModel<?> model, float seconds) {
        float beat = seconds * (float) Math.PI * 2.0F; // uma volta por segundo
        float swing = Mth.sin(beat);
        float bounce = Mth.sin(beat * 2.0F);
        model.rightArm.xRot = -2.2F + 0.55F * swing;
        model.leftArm.xRot = -2.2F - 0.55F * swing;
        model.rightArm.yRot = 0.0F;
        model.leftArm.yRot = 0.0F;
        model.rightArm.zRot = 0.35F + 0.45F * bounce;
        model.leftArm.zRot = -0.35F + 0.45F * bounce;
        model.head.xRot += 0.12F * bounce;
        model.hat.copyFrom(model.head);
    }

    private DanceClient() {}
}