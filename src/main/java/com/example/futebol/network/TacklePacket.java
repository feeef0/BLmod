package com.example.futebol.network;

import com.example.futebol.FootballManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: tecla do carrinho/investida (ctrl = estava segurando Ctrl). */
public class TacklePacket {
    private final boolean ctrl;

    public TacklePacket(boolean ctrl) {
        this.ctrl = ctrl;
    }

    public static void encode(TacklePacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.ctrl);
    }

    public static TacklePacket decode(FriendlyByteBuf buf) {
        return new TacklePacket(buf.readBoolean());
    }

    public static void handle(TacklePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                FootballManager.tackle(player, packet.ctrl);
            }
        });
        ctx.setPacketHandled(true);
    }
}
