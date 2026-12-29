package com.example.futebol.network;

import com.example.futebol.ClientEgoistData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Servidor -> só o Egoista no fluxo: onde a bola vai cair e quantos segundos faltam para a ULT de cada jogador. */
public class EgoistPacket {
    private final boolean on;
    @Nullable private final Vec3 landing;
    private final int[] players;
    private final int[] left; // veja FootballManager.ultLeft

    public EgoistPacket(boolean on, @Nullable Vec3 landing, int[] players, int[] left) {
        this.on = on;
        this.landing = landing;
        this.players = players;
        this.left = left;
    }

    public static void encode(EgoistPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.on);
        buf.writeBoolean(packet.landing != null);
        if (packet.landing != null) {
            buf.writeDouble(packet.landing.x);
            buf.writeDouble(packet.landing.y);
            buf.writeDouble(packet.landing.z);
        }
        buf.writeVarIntArray(packet.players);
        buf.writeVarIntArray(packet.left);
    }

    public static EgoistPacket decode(FriendlyByteBuf buf) {
        boolean on = buf.readBoolean();
        Vec3 landing = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
        return new EgoistPacket(on, landing, buf.readVarIntArray(), buf.readVarIntArray());
    }

    public static void handle(EgoistPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientEgoistData.set(packet.on, packet.landing, packet.players, packet.left));
        ctx.setPacketHandled(true);
    }
}
