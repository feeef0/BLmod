package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: chute, com o tempo (em ticks) que o botão ficou segurado. */
public class KickPacket {
    private final int charge;
    private final boolean lob;
    private final float spin; // graus ao redor da mira (0 = cima, 90 = direita); NaN = sem efeito

    public KickPacket(int charge, boolean lob, float spin) {
        this.charge = charge;
        this.lob = lob;
        this.spin = spin;
    }

    public static void encode(KickPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.charge);
        buf.writeBoolean(packet.lob);
        buf.writeFloat(packet.spin);
    }

    public static KickPacket decode(FriendlyByteBuf buf) {
        return new KickPacket(buf.readVarInt(), buf.readBoolean(), buf.readFloat());
    }

    public static void handle(KickPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.kick(player, packet.charge, packet.lob, packet.spin);
            }
        });
        ctx.setPacketHandled(true);
    }
}
