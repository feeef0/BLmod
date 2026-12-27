package com.example.futebol.network;

import com.example.futebol.ClientAnimData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes próximos: toca a animação (chute, defesa, salto longo) num jogador. */
public class AnimationPacket {
    private final int entityId;
    private final int type;

    public AnimationPacket(int entityId, int type) {
        this.entityId = entityId;
        this.type = type;
    }

    public static void encode(AnimationPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        buf.writeVarInt(packet.type);
    }

    public static AnimationPacket decode(FriendlyByteBuf buf) {
        return new AnimationPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(AnimationPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientAnimData.start(packet.entityId, packet.type));
        ctx.setPacketHandled(true);
    }
}
