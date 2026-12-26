package com.example.futebol.network;

import com.example.futebol.ClientFootballData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: skill, % da ULT e se há um efeito de skill ativo. */
public class SyncFootballPacket {
    private final int skill;
    private final int ult;
    private final boolean active;

    public SyncFootballPacket(int skill, int ult, boolean active) {
        this.skill = skill;
        this.ult = ult;
        this.active = active;
    }

    public static void encode(SyncFootballPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.skill + 1);
        buf.writeVarInt(packet.ult);
        buf.writeBoolean(packet.active);
    }

    public static SyncFootballPacket decode(FriendlyByteBuf buf) {
        return new SyncFootballPacket(buf.readVarInt() - 1, buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(SyncFootballPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ClientFootballData.skill = packet.skill;
            ClientFootballData.ult = packet.ult;
            ClientFootballData.active = packet.active;
        });
        ctx.setPacketHandled(true);
    }
}
