package com.example.futebol.network;

import com.example.futebol.ClientRoulette;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> cliente: a roleta deste jogador e se a troca de personagem está travada. skill = a sorteada (-1 = sem roleta);
 * seed identifica o giro; elapsed = ticks que ele já rodou; ready/total = quantos já escolheram.
 */
public record RoulettePacket(boolean locked, int skill, int seed, int elapsed, boolean rerolled, boolean confirmed, boolean drawing,
                             int ready, int total) {
    /** Acabou: fecha a roleta e destrava. */
    public static final RoulettePacket FREE = new RoulettePacket(false, -1, 0, 0, false, false, false, 0, 0);

    public static void encode(RoulettePacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.locked);
        buf.writeVarInt(packet.skill + 1);
        buf.writeInt(packet.seed);
        buf.writeVarInt(packet.elapsed);
        buf.writeBoolean(packet.rerolled);
        buf.writeBoolean(packet.confirmed);
        buf.writeBoolean(packet.drawing);
        buf.writeVarInt(packet.ready);
        buf.writeVarInt(packet.total);
    }

    public static RoulettePacket decode(FriendlyByteBuf buf) {
        return new RoulettePacket(buf.readBoolean(), buf.readVarInt() - 1, buf.readInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(RoulettePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientRoulette.receive(packet));
        ctx.setPacketHandled(true);
    }
}
