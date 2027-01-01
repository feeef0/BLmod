package com.example.futebol.network;

import com.example.futebol.FutebolMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "23";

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
        CHANNEL.registerMessage(id++, DivePacket.class, DivePacket::encode, DivePacket::decode, DivePacket::handle);
        CHANNEL.registerMessage(id++, AnimationPacket.class, AnimationPacket::encode, AnimationPacket::decode, AnimationPacket::handle);
        CHANNEL.registerMessage(id++, DropPacket.class, DropPacket::encode, DropPacket::decode, DropPacket::handle);
        CHANNEL.registerMessage(id++, PlayerFxPacket.class, PlayerFxPacket::encode, PlayerFxPacket::decode, PlayerFxPacket::handle);
        CHANNEL.registerMessage(id++, HeaderPacket.class, HeaderPacket::encode, HeaderPacket::decode, HeaderPacket::handle);
        CHANNEL.registerMessage(id++, MatchStatePacket.class, MatchStatePacket::encode, MatchStatePacket::decode, MatchStatePacket::handle);
        CHANNEL.registerMessage(id++, MatchActionPacket.class, MatchActionPacket::encode, MatchActionPacket::decode, MatchActionPacket::handle);
        CHANNEL.registerMessage(id++, DribblePacket.class, DribblePacket::encode, DribblePacket::decode, DribblePacket::handle);
        CHANNEL.registerMessage(id++, DribblerPacket.class, DribblerPacket::encode, DribblerPacket::decode, DribblerPacket::handle);
        CHANNEL.registerMessage(id++, DemonPacket.class, DemonPacket::encode, DemonPacket::decode, DemonPacket::handle);
        CHANNEL.registerMessage(id++, EgoistPacket.class, EgoistPacket::encode, EgoistPacket::decode, EgoistPacket::handle);
        CHANNEL.registerMessage(id++, TimeStopPacket.class, TimeStopPacket::encode, TimeStopPacket::decode, TimeStopPacket::handle);
        CHANNEL.registerMessage(id++, CobraPacket.class, CobraPacket::encode, CobraPacket::decode, CobraPacket::handle);
        CHANNEL.registerMessage(id++, SpeechPacket.class, SpeechPacket::encode, SpeechPacket::decode, SpeechPacket::handle);
        CHANNEL.registerMessage(id++, MagicHandPacket.class, MagicHandPacket::encode, MagicHandPacket::decode, MagicHandPacket::handle);
        CHANNEL.registerMessage(id++, SecondPacket.class, SecondPacket::encode, SecondPacket::decode, SecondPacket::handle);
        CHANNEL.registerMessage(id++, EgoPacket.class, EgoPacket::encode, EgoPacket::decode, EgoPacket::handle);
        CHANNEL.registerMessage(id++, RoulettePacket.class, RoulettePacket::encode, RoulettePacket::decode, RoulettePacket::handle);
        CHANNEL.registerMessage(id++, RouletteActionPacket.class, RouletteActionPacket::encode, RouletteActionPacket::decode, RouletteActionPacket::handle);
        CHANNEL.registerMessage(id++, RankedPacket.class, RankedPacket::encode, RankedPacket::decode, RankedPacket::handle);
        CHANNEL.registerMessage(id++, RankedActionPacket.class, RankedActionPacket::encode, RankedActionPacket::decode, RankedActionPacket::handle);
        CHANNEL.registerMessage(id++, RankedTablePacket.class, RankedTablePacket::encode, RankedTablePacket::decode, RankedTablePacket::handle);
        CHANNEL.registerMessage(id++, ChargePacket.class, ChargePacket::encode, ChargePacket::decode, ChargePacket::handle);
    }

    private ModNetwork() {}
}
