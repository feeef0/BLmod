package com.example.futebol.network;

import com.example.futebol.ClientEgoData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> só o EGO: o personagem (ordinal) de cada jogador que ele pode ver. */
public class EgoPacket {
    private final boolean on;
    private final int[] players;
    private final int[] skills;

    public EgoPacket(boolean on, int[] players, int[] skills) {
        this.on = on;
        this.players = players;
        this.skills = skills;
    }

    public static void encode(EgoPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.on);
        buf.writeVarIntArray(packet.players);
        buf.writeVarIntArray(packet.skills);
    }

    public static EgoPacket decode(FriendlyByteBuf buf) {
        return new EgoPacket(buf.readBoolean(), buf.readVarIntArray(), buf.readVarIntArray());
    }

    public static void handle(EgoPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientEgoData.set(packet.on, packet.players, packet.skills));
        ctx.setPacketHandled(true);
    }
}