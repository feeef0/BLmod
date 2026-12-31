package com.example.futebol.network;

import com.example.futebol.Ranked;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: clique na tela do ranqueado (ações em Ranked; skill = -1 quando não se aplica). */
public record RankedActionPacket(int action, int skill) {

    public static void encode(RankedActionPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.action);
        buf.writeVarInt(packet.skill + 1);
    }

    public static RankedActionPacket decode(FriendlyByteBuf buf) {
        return new RankedActionPacket(buf.readByte(), buf.readVarInt() - 1);
    }

    public static void handle(RankedActionPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                Ranked.action(player, packet.action, packet.skill);
            }
        });
        ctx.setPacketHandled(true);
    }
}