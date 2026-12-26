package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: passe para o aliado mais próximo. */
public class PassPacket {
    public static void encode(PassPacket packet, FriendlyByteBuf buf) {
    }

    public static PassPacket decode(FriendlyByteBuf buf) {
        return new PassPacket();
    }

    public static void handle(PassPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.pass(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
