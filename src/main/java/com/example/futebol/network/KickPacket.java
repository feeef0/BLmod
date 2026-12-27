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

    public KickPacket(int charge, boolean lob) {
        this.charge = charge;
        this.lob = lob;
    }

    public static void encode(KickPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.charge);
        buf.writeBoolean(packet.lob);
    }

    public static KickPacket decode(FriendlyByteBuf buf) {
        return new KickPacket(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(KickPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.kick(player, packet.charge, packet.lob);
            }
        });
        ctx.setPacketHandled(true);
    }
}
