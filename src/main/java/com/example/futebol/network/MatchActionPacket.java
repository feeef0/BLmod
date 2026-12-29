package com.example.futebol.network;

import com.example.futebol.Match;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: botão do menu do Bloco de Partida (ações em Match; delta = segundos a mais ou a menos). */
public record MatchActionPacket(BlockPos pos, int action, int delta) {

    public static void encode(MatchActionPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeByte(packet.action);
        buf.writeShort(packet.delta);
    }

    public static MatchActionPacket decode(FriendlyByteBuf buf) {
        return new MatchActionPacket(buf.readBlockPos(), buf.readByte(), buf.readShort());
    }

    public static void handle(MatchActionPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                Match.action(player, packet.pos, packet.action, packet.delta);
            }
        });
        ctx.setPacketHandled(true);
    }
}
