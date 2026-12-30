package com.example.futebol.network;

import com.example.futebol.BallEntity;
import com.example.futebol.MagicHandFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Servidor -> clientes: a mão roxa do Umber agarra a bola e a leva até ele. */
public class MagicHandPacket {
    private static final double RANGE = 160.0D; // até onde os jogadores e a bola aparecem (quem não vê a bola ignora)

    private final MagicHandFx.Grab grab;

    private MagicHandPacket(MagicHandFx.Grab grab) {
        this.grab = grab;
    }

    /** "ticks": do agarrão até a entrega (os dedos fecham nos primeiros 4). Uma vez só para cada um, o dono incluído. */
    public static void send(ServerPlayer owner, BallEntity ball, int ticks) {
        MagicHandPacket packet = new MagicHandPacket(new MagicHandFx.Grab(owner.getId(), ball.getId(), ticks));
        for (ServerPlayer p : owner.serverLevel().players()) {
            if (p == owner || p.distanceToSqr(ball) < RANGE * RANGE || p.distanceToSqr(owner) < RANGE * RANGE) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
            }
        }
    }

    public static void encode(MagicHandPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.grab.ownerId());
        buf.writeVarInt(packet.grab.ballId());
        buf.writeVarInt(packet.grab.ticks());
    }

    public static MagicHandPacket decode(FriendlyByteBuf buf) {
        return new MagicHandPacket(new MagicHandFx.Grab(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
    }

    public static void handle(MagicHandPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> MagicHandFx.add(packet.grab));
        ctx.setPacketHandled(true);
    }
}