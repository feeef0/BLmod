package com.example.futebol.network;

import com.example.futebol.Roulette;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: ficar com o sorteado ou usar o rerrol (ações em Roulette). O servidor confere se pode. */
public record RouletteActionPacket(int action) {

    public static void encode(RouletteActionPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.action);
    }

    public static RouletteActionPacket decode(FriendlyByteBuf buf) {
        return new RouletteActionPacket(buf.readByte());
    }

    public static void handle(RouletteActionPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                Roulette.action(player, packet.action);
            }
        });
        ctx.setPacketHandled(true);
    }
}
