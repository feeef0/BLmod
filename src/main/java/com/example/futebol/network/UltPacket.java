package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: usar a ULT. */
public class UltPacket {
    public static void encode(UltPacket packet, FriendlyByteBuf buf) {
    }

    public static UltPacket decode(FriendlyByteBuf buf) {
        return new UltPacket();
    }

    public static void handle(UltPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.useUlt(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
