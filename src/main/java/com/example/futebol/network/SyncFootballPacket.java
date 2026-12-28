package com.example.futebol.network;

import com.example.futebol.ClientFootballData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: skill, % da ULT, se há um efeito de skill ativo e se o Gotham está desbloqueado. */
public class SyncFootballPacket {
    private final int skill;
    private final int ult;
    private final boolean active;
    private final boolean street;
    private final boolean gotham;

    public SyncFootballPacket(int skill, int ult, boolean active, boolean street, boolean gotham) {
        this.skill = skill;
        this.ult = ult;
        this.active = active;
        this.street = street;
        this.gotham = gotham;
    }

    public static void encode(SyncFootballPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.skill + 1);
        buf.writeVarInt(packet.ult);
        buf.writeBoolean(packet.active);
        buf.writeBoolean(packet.street);
        buf.writeBoolean(packet.gotham);
    }

    public static SyncFootballPacket decode(FriendlyByteBuf buf) {
        return new SyncFootballPacket(buf.readVarInt() - 1, buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean());
    }

    public static void handle(SyncFootballPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ClientFootballData.skill = packet.skill;
            ClientFootballData.ult = packet.ult;
            ClientFootballData.active = packet.active;
            ClientFootballData.street = packet.street;
            ClientFootballData.gotham = packet.gotham;
        });
        ctx.setPacketHandled(true);
    }
}
