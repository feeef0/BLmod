package com.example.futebol.client;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** Renderizador de jogador com o modelo animado. Só é usado enquanto o jogador está numa animação de futebol. */
public class FootballPlayerRenderer extends PlayerRenderer {
    public static FootballPlayerRenderer DEFAULT;
    public static FootballPlayerRenderer SLIM;

    public FootballPlayerRenderer(EntityRendererProvider.Context context, boolean slim) {
        super(context, slim);
        this.model = new FootballPlayerModel(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
    }

    public static FootballPlayerRenderer forPlayer(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName()) ? SLIM : DEFAULT;
    }
}
