package com.example.futebol.network;

import com.example.futebol.FutebolMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FutebolMod.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, DashPacket.class, DashPacket::encode, DashPacket::decode, DashPacket::handle);
        CHANNEL.registerMessage(id++, TacklePacket.class, TacklePacket::encode, TacklePacket::decode, TacklePacket::handle);
        CHANNEL.registerMessage(id++, KickPacket.class, KickPacket::encode, KickPacket::decode, KickPacket::handle);
        CHANNEL.registerMessage(id++, PassPacket.class, PassPacket::encode, PassPacket::decode, PassPacket::handle);
        CHANNEL.registerMessage(id++, UltPacket.class, UltPacket::encode, UltPacket::decode, UltPacket::handle);
        CHANNEL.registerMessage(id++, SelectSkillPacket.class, SelectSkillPacket::encode, SelectSkillPacket::decode, SelectSkillPacket::handle);
        CHANNEL.registerMessage(id++, SyncFootballPacket.class, SyncFootballPacket::encode, SyncFootballPacket::decode, SyncFootballPacket::handle);
    }

    private ModNetwork() {}
}
