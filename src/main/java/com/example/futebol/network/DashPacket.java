package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: dash (forward 1/-1, strafe 1 = esquerda / -1 = direita). */
public class DashPacket {
    private final int forward;
    private final int strafe;

    public DashPacket(int forward, int strafe) {
        this.forward = forward;
        this.strafe = strafe;
    }

    public static void encode(DashPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.forward);
        buf.writeByte(packet.strafe);
    }

    public static DashPacket decode(FriendlyByteBuf buf) {
        return new DashPacket(buf.readByte(), buf.readByte());
    }

    public static void handle(DashPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.dash(player, packet.forward, packet.strafe);
            }
        });
        ctx.setPacketHandled(true);
    }
}
