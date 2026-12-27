package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: largar a bola. */
public class DropPacket {
    public static void encode(DropPacket packet, FriendlyByteBuf buf) {
    }

    public static DropPacket decode(FriendlyByteBuf buf) {
        return new DropPacket();
    }

    public static void handle(DropPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.drop(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
