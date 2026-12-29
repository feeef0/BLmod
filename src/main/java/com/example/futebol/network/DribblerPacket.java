package com.example.futebol.network;

import com.example.futebol.ClientDribblerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Servidor -> só quem está no fluxo do Monstro dos Dribles: aliados que brilham e onde está o monstro. */
public class DribblerPacket {
    private final boolean on;
    private final int[] allies;
    @Nullable private final Vec3 monster;
    private final float kickYaw; // NaN = não está chutando

    public DribblerPacket(boolean on, int[] allies, @Nullable Vec3 monster, float kickYaw) {
        this.on = on;
        this.allies = allies;
        this.monster = monster;
        this.kickYaw = kickYaw;
    }

    public static void encode(DribblerPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.on);
        buf.writeVarIntArray(packet.allies);
        buf.writeBoolean(packet.monster != null);
        if (packet.monster != null) {
            buf.writeDouble(packet.monster.x);
            buf.writeDouble(packet.monster.y);
            buf.writeDouble(packet.monster.z);
        }
        buf.writeFloat(packet.kickYaw);
    }

    public static DribblerPacket decode(FriendlyByteBuf buf) {
        boolean on = buf.readBoolean();
        int[] allies = buf.readVarIntArray();
        Vec3 monster = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
        return new DribblerPacket(on, allies, monster, buf.readFloat());
    }

    public static void handle(DribblerPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientDribblerData.set(packet.on, packet.allies, packet.monster, packet.kickYaw));
        ctx.setPacketHandled(true);
    }
}