package com.example.futebol.client;

import com.example.futebol.FutebolMod;
import com.example.futebol.ModEntities;
import com.example.futebol.ModItems;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Registros do cliente (barramento do mod). */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BALL.get(), BallRenderer::new);
        event.registerEntityRenderer(ModEntities.ROOK.get(), RookRenderer::new);
        event.registerEntityRenderer(ModEntities.KING_SPIRIT.get(), KingSpiritRenderer::new);
        event.registerEntityRenderer(ModEntities.KEEPER_BLUE.get(), KeeperNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.KEEPER_RED.get(), KeeperNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.PLAYER_NPC.get(), PlayerNpcRenderer::new);
    }

    /** O modelo da torre não é de nenhum bloco nem item: precisa pedir para o jogo carregar. */
    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        event.register(RookRenderer.MODEL);
    }

    /** Cria os renderizadores de jogador animados (usados só durante chute/defesa/mergulho). */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        FootballPlayerRenderer.DEFAULT = new FootballPlayerRenderer(event.getContext(), false);
        FootballPlayerRenderer.SLIM = new FootballPlayerRenderer(event.getContext(), true);

        PlayerRenderer normal = event.getSkin("default");
        PlayerRenderer slim = event.getSkin("slim");
        for (PlayerRenderer renderer : new PlayerRenderer[]{normal, slim,
                FootballPlayerRenderer.DEFAULT, FootballPlayerRenderer.SLIM}) {
            if (renderer != null) {
                renderer.addLayer(new SkillLayer(renderer));
                renderer.addLayer(new HaloLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ModKeys.ULT);
        event.register(ModKeys.SKILL_MENU);
        event.register(ModKeys.LOB);
        event.register(ModKeys.DROP);
        event.register(ModKeys.KICK);
        event.register(ModKeys.PASS);
        event.register(ModKeys.TACKLE);
        event.register(ModKeys.DASH);
        event.register(ModKeys.DRIBBLE);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("futebol", FootballHud::render);
        event.registerAboveAll("futebol_falas", SpeechHud::render);
        event.registerBelowAll("futebol_fluxo", FootballHud::renderFlow);
        event.registerBelowAll("futebol_demonio", DemonClient::renderScreen);
        event.registerBelowAll("futebol_egoista", EgoistVision::renderScreen);
        event.registerBelowAll("futebol_tempo", TimeStopClient::renderScreen);
    }

    /** O ícone do colete leva a cor da tinta. */
    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer > 0 ? -1 : ((DyeableLeatherItem) stack.getItem()).getColor(stack),
                ModItems.VEST.get());
    }
}
