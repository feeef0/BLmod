package com.example.futebol.network;

import com.example.futebol.ClientPlayerFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes: aparência especial de um jogador. */
public class PlayerFxPacket {
    private final int entityId;
    private final int flags;

    public PlayerFxPacket(int entityId, int flags) {
        this.entityId = entityId;
        this.flags = flags;
    }

    public static void encode(PlayerFxPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        buf.writeVarInt(packet.flags);
    }

    public static PlayerFxPacket decode(FriendlyByteBuf buf) {
        return new PlayerFxPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(PlayerFxPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientPlayerFx.set(packet.entityId, packet.flags));
        ctx.setPacketHandled(true);
    }
}
