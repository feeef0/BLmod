package com.example.futebol.network;

import com.example.futebol.ClientSecondData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Servidor -> só o Segundo Lugar no modo: onde a bola vai cair. */
public class SecondPacket {
    private final boolean on;
    @Nullable private final Vec3 landing;

    public SecondPacket(boolean on, @Nullable Vec3 landing) {
        this.on = on;
        this.landing = landing;
    }

    public static void encode(SecondPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.on);
        buf.writeBoolean(packet.landing != null);
        if (packet.landing != null) {
            buf.writeDouble(packet.landing.x);
            buf.writeDouble(packet.landing.y);
            buf.writeDouble(packet.landing.z);
        }
    }

    public static SecondPacket decode(FriendlyByteBuf buf) {
        boolean on = buf.readBoolean();
        return new SecondPacket(on, buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null);
    }

    public static void handle(SecondPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientSecondData.set(packet.on, packet.landing));
        ctx.setPacketHandled(true);
    }
}
