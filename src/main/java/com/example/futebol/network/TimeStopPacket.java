package com.example.futebol.network;

import com.example.futebol.ClientTimeStop;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes: o Deus Vampiro parou (ou soltou) o tempo, e quem está parado agora. */
public class TimeStopPacket {
    private final boolean on;
    private final int owner;
    private final int left;   // ticks que faltam
    private final int[] held; // ids das entidades paradas

    public TimeStopPacket(boolean on, int owner, int left, int[] held) {
        this.on = on;
        this.owner = owner;
        this.left = left;
        this.held = held;
    }

    public static void encode(TimeStopPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.on);
        buf.writeVarInt(packet.owner);
        buf.writeVarInt(packet.left);
        buf.writeVarIntArray(packet.held);
    }

    public static TimeStopPacket decode(FriendlyByteBuf buf) {
        return new TimeStopPacket(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarIntArray());
    }

    public static void handle(TimeStopPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientTimeStop.set(packet.on, packet.owner, packet.left, packet.held));
        ctx.setPacketHandled(true);
    }
}
