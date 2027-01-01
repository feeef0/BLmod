package com.example.futebol.network;

import com.example.futebol.ClientRankedTable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Servidor -> cliente: a tabela do ranqueado, já em ordem de pontos. me = a linha deste jogador (-1 = só assiste). Sem linhas = acabou. */
public record RankedTablePacket(int me, List<Row> rows) {
    public static final RankedTablePacket NONE = new RankedTablePacket(-1, List.of());

    public record Row(String name, int side, int goals, int passes, int steals, int saves) {}

    public static void encode(RankedTablePacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.me + 1);
        buf.writeCollection(packet.rows, (b, row) -> {
            b.writeUtf(row.name);
            b.writeVarInt(row.side);
            b.writeVarInt(row.goals);
            b.writeVarInt(row.passes);
            b.writeVarInt(row.steals);
            b.writeVarInt(row.saves);
        });
    }

    public static RankedTablePacket decode(FriendlyByteBuf buf) {
        return new RankedTablePacket(buf.readVarInt() - 1,
                buf.readList(b -> new Row(b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt())));
    }

    public static void handle(RankedTablePacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientRankedTable.receive(packet));
        ctx.setPacketHandled(true);
    }
}