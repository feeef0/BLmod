package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: drible (Q). */
public class DribblePacket {
    public static void encode(DribblePacket packet, FriendlyByteBuf buf) {
    }

    public static DribblePacket decode(FriendlyByteBuf buf) {
        return new DribblePacket();
    }

    public static void handle(DribblePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.dribble(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
