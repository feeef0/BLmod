package com.example.futebol.network;

import com.example.futebol.ClientSpeech;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes: um personagem falou. Vai só o nome da fala; o texto está no idioma do cliente. */
public class SpeechPacket {
    private final int speaker;
    private final Component name;
    private final int skill;
    private final String line;
    private final boolean goal;
    private final String target; // nick que entra no lugar do %s da fala, ou vazio

    public SpeechPacket(int speaker, Component name, int skill, String line, boolean goal, String target) {
        this.speaker = speaker;
        this.name = name;
        this.skill = skill;
        this.line = line;
        this.goal = goal;
        this.target = target.length() > 64 ? target.substring(0, 64) : target;
    }

    public static void encode(SpeechPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.speaker);
        buf.writeComponent(packet.name);
        buf.writeVarInt(packet.skill);
        buf.writeUtf(packet.line, 32);
        buf.writeBoolean(packet.goal);
        buf.writeUtf(packet.target, 64);
    }

    public static SpeechPacket decode(FriendlyByteBuf buf) {
        return new SpeechPacket(buf.readVarInt(), buf.readComponent(), buf.readVarInt(), buf.readUtf(32), buf.readBoolean(), buf.readUtf(64));
    }

    public static void handle(SpeechPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> ClientSpeech.add(packet.speaker, packet.name, packet.skill, packet.line, packet.goal, packet.target));
        ctx.setPacketHandled(true);
    }
}
