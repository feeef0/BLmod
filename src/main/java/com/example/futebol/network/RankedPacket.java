package com.example.futebol.network;

import com.example.futebol.ClientRanked;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Servidor -> cliente: o ranqueado visto por este jogador. phase = fases de Ranked; me e turn = posição em rows (-1 = ninguém);
 * labels = nome da camisa de cada lado; secrets = secretos liberados por alguém da partida, um bit para cada.
 */
public record RankedPacket(int phase, int me, List<Row> rows, List<Component> labels, int bansEach, int turn, int secrets) {
    /** Acabou ou foi cancelado. */
    public static final RankedPacket FREE = new RankedPacket(-1, -1, List.of(), List.of(), 0, -1, 0);

    /** Os bans do adversário vêm vazios até todos confirmarem. */
    public record Row(String name, int side, boolean ready, int pick, List<Integer> bans) {}

    public static void encode(RankedPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.phase);
        buf.writeVarInt(packet.me + 1);
        buf.writeCollection(packet.rows, (b, row) -> {
            b.writeUtf(row.name);
            b.writeVarInt(row.side + 1);
            b.writeBoolean(row.ready);
            b.writeVarInt(row.pick + 1);
            b.writeCollection(row.bans, FriendlyByteBuf::writeVarInt);
        });
        buf.writeCollection(packet.labels, FriendlyByteBuf::writeComponent);
        buf.writeVarInt(packet.bansEach);
        buf.writeVarInt(packet.turn + 1);
        buf.writeVarInt(packet.secrets);
    }

    public static RankedPacket decode(FriendlyByteBuf buf) {
        return new RankedPacket(buf.readByte(), buf.readVarInt() - 1,
                buf.readList(b -> new Row(b.readUtf(), b.readVarInt() - 1, b.readBoolean(), b.readVarInt() - 1, b.readList(FriendlyByteBuf::readVarInt))),
                buf.readList(FriendlyByteBuf::readComponent), buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt());
    }

    public static void handle(RankedPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientRanked.receive(packet));
        ctx.setPacketHandled(true);
    }
}