package com.example.futebol.network;

import com.example.futebol.MasterSkills;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: está segurando o chute. Só o Melhor do Mundo manda, algumas vezes por segundo. */
public class ChargePacket {
    public static void encode(ChargePacket packet, FriendlyByteBuf buf) {
    }

    public static ChargePacket decode(FriendlyByteBuf buf) {
        return new ChargePacket();
    }

    public static void handle(ChargePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                MasterSkills.charging(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}