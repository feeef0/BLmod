package com.example.futebol.network;

import com.example.futebol.FootballManager;
import com.example.futebol.FootballSkill;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: escolha de skill no menu. */
public class SelectSkillPacket {
    private final int skill;

    public SelectSkillPacket(int skill) {
        this.skill = skill;
    }

    public static void encode(SelectSkillPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.skill);
    }

    public static SelectSkillPacket decode(FriendlyByteBuf buf) {
        return new SelectSkillPacket(buf.readVarInt());
    }

    public static void handle(SelectSkillPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            FootballSkill skill = FootballSkill.byId(packet.skill);
            if (player != null && skill != null) {
                FootballManager.setSkill(player, skill);
            }
        });
        ctx.setPacketHandled(true);
    }
}
