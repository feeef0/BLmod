package com.example.futebol.network;

import com.example.futebol.client.MatchScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> cliente: estado de um Bloco de Partida. open = abrir o menu; senão só atualiza se ele estiver aberto.
 * drawing = na roleta da Partida Aleatória, com ready de total já decididos.
 */
public record MatchStatePacket(BlockPos pos, int seconds, boolean running, int left, int red, int blue, boolean open,
                               boolean drawing, int ready, int total) {

    public static void encode(MatchStatePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeVarInt(packet.seconds);
        buf.writeBoolean(packet.running);
        buf.writeVarInt(packet.left);
        buf.writeVarInt(packet.red);
        buf.writeVarInt(packet.blue);
        buf.writeBoolean(packet.open);
        buf.writeBoolean(packet.drawing);
        buf.writeVarInt(packet.ready);
        buf.writeVarInt(packet.total);
    }

    public static MatchStatePacket decode(FriendlyByteBuf buf) {
        return new MatchStatePacket(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(MatchStatePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MatchScreen.receive(packet)));
        ctx.setPacketHandled(true);
    }
}
