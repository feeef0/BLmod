package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.ClientFootballData;
import com.example.futebol.FutebolMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Estilo de Rua: só neste cliente, as entidades num raio de 30 blocos ficam com contorno. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StreetVision {
    private static final double RADIUS = 30.0D;
    private static final int GLOW_BIT = 0x40; // bit de brilho dos "shared flags" (dado 0 da entidade)
    private static final Set<Integer> LIT = new HashSet<>(); // só as que nós acendemos

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            LIT.clear();
            return;
        }
        boolean active = ClientFootballData.street;
        if (!active && LIT.isEmpty()) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || (entity instanceof BallEntity ball && ball.isHidden())) { // chute do Demônio: sem contorno
                continue;
            }
            boolean wanted = active && entity.distanceToSqr(mc.player) <= RADIUS * RADIUS;
            if (wanted) {
                if (!entity.isCurrentlyGlowing()) {
                    LIT.add(entity.getId());
                    setGlow(entity, true);
                }
            } else if (LIT.remove(entity.getId())) {
                setGlow(entity, false);
            }
        }
        if (!active) {
            LIT.clear();
        }
    }

    static void setGlow(Entity entity, boolean glow) {
        byte flags = 0;
        List<SynchedEntityData.DataValue<?>> values = entity.getEntityData().getNonDefaultValues();
        if (values != null) {
            for (SynchedEntityData.DataValue<?> value : values) {
                if (value.id() == 0) {
                    flags = (Byte) value.value();
                }
            }
        }
        byte changed = (byte) (glow ? flags | GLOW_BIT : flags & ~GLOW_BIT);
        entity.getEntityData().assignValues(List.of(
                new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, changed)));
    }

    private StreetVision() {}
}
