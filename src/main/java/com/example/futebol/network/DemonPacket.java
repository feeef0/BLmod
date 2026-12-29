package com.example.futebol.network;

import com.example.futebol.DemonFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Servidor -> clientes: efeitos do Demônio Traiçoeiro (rosto na cabeça, tela rosada ou caminho do passe). */
public class DemonPacket {
    private static final int FACE = 0;
    private static final int SCREEN = 1;
    private static final int PATH = 2;
    private static final int MAX_POINTS = 256;

    private final int kind;
    private final int value;         // rosto: id do jogador; tela: ticks
    private final List<Vec3> points; // só no caminho

    private DemonPacket(int kind, int value, List<Vec3> points) {
        this.kind = kind;
        this.value = value;
        this.points = points;
    }

    public static DemonPacket face(int entityId) {
        return new DemonPacket(FACE, entityId, List.of());
    }

    public static DemonPacket screen(int ticks) {
        return new DemonPacket(SCREEN, ticks, List.of());
    }

    public static DemonPacket path(List<Vec3> points) {
        return new DemonPacket(PATH, 0, points.size() > MAX_POINTS ? points.subList(0, MAX_POINTS) : points);
    }

    public static void encode(DemonPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.kind);
        buf.writeVarInt(packet.value);
        buf.writeVarInt(packet.points.size());
        for (Vec3 p : packet.points) {
            buf.writeFloat((float) p.x);
            buf.writeFloat((float) p.y);
            buf.writeFloat((float) p.z);
        }
    }

    public static DemonPacket decode(FriendlyByteBuf buf) {
        int kind = buf.readByte();
        int value = buf.readVarInt();
        int size = Math.max(0, Math.min(MAX_POINTS, buf.readVarInt()));
        List<Vec3> points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            points.add(new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        return new DemonPacket(kind, value, points);
    }

    public static void handle(DemonPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            switch (packet.kind) {
                case FACE -> DemonFx.FACES.add(packet.value);
                case SCREEN -> DemonFx.screen = packet.value;
                case PATH -> DemonFx.PATHS.add(packet.points);
                default -> { }
            }
        });
        ctx.setPacketHandled(true);
    }
}
