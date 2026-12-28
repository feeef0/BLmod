package com.example.futebol.network;

import com.example.futebol.Keeper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: defesa do goleiro (forward 1/-1, strafe 1 = esquerda / -1 = direita, jump = com o pulo). */
public class DivePacket {
    private final int forward;
    private final int strafe;
    private final boolean jump;

    public DivePacket(int forward, int strafe, boolean jump) {
        this.forward = forward;
        this.strafe = strafe;
        this.jump = jump;
    }

    public static void encode(DivePacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.forward);
        buf.writeByte(packet.strafe);
        buf.writeBoolean(packet.jump);
    }

    public static DivePacket decode(FriendlyByteBuf buf) {
        return new DivePacket(buf.readByte(), buf.readByte(), buf.readBoolean());
    }

    public static void handle(DivePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                Keeper.dive(player, packet.forward, packet.strafe, packet.jump);
            }
        });
        ctx.setPacketHandled(true);
    }
}