package com.example.futebol.network;

import com.example.futebol.CobraFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes: a cobra gigante enrolada em quem usou, com a cabeça apontada para onde a bola vai. */
public class CobraPacket {
    private final CobraFx.Strike strike;

    public CobraPacket(Vec3 feet, Vec3 aim) {
        this(new CobraFx.Strike(feet, aim));
    }

    private CobraPacket(CobraFx.Strike strike) {
        this.strike = strike;
    }

    public static void encode(CobraPacket packet, FriendlyByteBuf buf) {
        for (Vec3 v : new Vec3[]{packet.strike.feet(), packet.strike.aim()}) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }
    }

    public static CobraPacket decode(FriendlyByteBuf buf) {
        return new CobraPacket(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }

    public static void handle(CobraPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> CobraFx.add(packet.strike));
        ctx.setPacketHandled(true);
    }
}
