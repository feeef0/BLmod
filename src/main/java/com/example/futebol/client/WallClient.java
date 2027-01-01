package com.example.futebol.client;

import com.example.futebol.BlockerSkill;
import com.example.futebol.ClientPlayerFx;
import com.example.futebol.FutebolMod;
import com.example.futebol.Teams;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Modo Sex, do lado de quem se mexe: os adversários param na parede dele, e ele não é empurrado por ninguém. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WallClient {
    private static final double TELEPORT = 4.0D; // andou mais que isto num tick: foi teleportado, não atravessou

    static boolean guarding(Player p) {
        return (ClientPlayerFx.get(p.getId()) & ClientPlayerFx.GUARD) != 0;
    }

    /** O fim do tick do jogador vem antes de ele mandar a posição: o servidor já recebe a corrigida. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (!(event.player instanceof LocalPlayer me) || me != Minecraft.getInstance().player) {
            return;
        }
        boolean start = event.phase == TickEvent.Phase.START;
        if (guarding(me)) {
            for (Player other : me.level().players()) {
                if (other != me) {
                    other.noPhysics = start || other.isSpectator(); // só durante o tick dele: encostar não empurra
                }
            }
        }
        if (start || me.isSpectator() || me.isPassenger() || !me.isAlive()) {
            return;
        }
        for (Player other : me.level().players()) {
            if (other != me && guarding(other) && other.isAlive() && !Teams.sameTeam(me, other) && other.distanceToSqr(me) < 64.0D) {
                block(me, BlockerSkill.wall(other));
            }
        }
    }

    private static void block(LocalPlayer me, AABB wall) {
        Vec3 moved = new Vec3(me.getX() - me.xo, me.getY() - me.yo, me.getZ() - me.zo);
        if (moved.lengthSqr() > TELEPORT * TELEPORT) {
            return;
        }
        AABB from = me.getBoundingBox().move(-moved.x, -moved.y, -moved.z);
        Vec3 allowed = BlockerSkill.stop(from, moved, wall);
        Vec3 fix = allowed.subtract(moved);
        if (fix.lengthSqr() < 1.0E-10D) {
            return;
        }
        Vec3 speed = me.getDeltaMovement();
        if (from.intersects(wall.deflate(1.0E-4D))) {
            me.move(MoverType.SELF, fix); // para fora, sem entrar em bloco
        } else {
            me.setPos(me.getX() + fix.x, me.getY(), me.getZ() + fix.z);
        }
        me.setDeltaMovement(Math.abs(fix.x) > 1.0E-5D ? 0.0D : speed.x, speed.y, Math.abs(fix.z) > 1.0E-5D ? 0.0D : speed.z);
    }

    private WallClient() {}
}