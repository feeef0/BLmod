package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: cabeçada. */
public class HeaderPacket {
    public static void encode(HeaderPacket packet, FriendlyByteBuf buf) {}

    public static HeaderPacket decode(FriendlyByteBuf buf) {
        return new HeaderPacket();
    }

    public static void handle(HeaderPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.header(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
