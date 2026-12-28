package com.example.futebol.network;

import com.example.futebol.FootballManager;
import com.example.futebol.Keeper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: passe para o aliado. high = passe forte do goleiro, por cima. */
public class PassPacket {
    private final boolean high;

    public PassPacket(boolean high) {
        this.high = high;
    }

    public static void encode(PassPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.high);
    }

    public static PassPacket decode(FriendlyByteBuf buf) {
        return new PassPacket(buf.readBoolean());
    }

    public static void handle(PassPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (packet.high) {
                Keeper.pass(player);
            } else {
                FootballManager.pass(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}