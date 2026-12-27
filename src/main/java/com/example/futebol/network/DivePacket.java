package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: salto longo do goleiro (forward 1/-1, strafe 1 = esquerda / -1 = direita). */
public class DivePacket {
    private final int forward;
    private final int strafe;

    public DivePacket(int forward, int strafe) {
        this.forward = forward;
        this.strafe = strafe;
    }

    public static void encode(DivePacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.forward);
        buf.writeByte(packet.strafe);
    }

    public static DivePacket decode(FriendlyByteBuf buf) {
        return new DivePacket(buf.readByte(), buf.readByte());
    }

    public static void handle(DivePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.dive(player, packet.forward, packet.strafe);
            }
        });
        ctx.setPacketHandled(true);
    }
}
