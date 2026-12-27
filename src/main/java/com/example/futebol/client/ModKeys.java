package com.example.futebol.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Teclas próprias. As demais ações usam as teclas que já existem no jogo (e que você pode trocar em Controles):
 * bater/quebrar = chutar, usar/colocar = passar, "trocar item de mão" (F) = carrinho/investida, andar duas vezes = dash.
 */
public final class ModKeys {
    public static final String CATEGORY = "key.categories.futebol";

    public static final KeyMapping ULT = new KeyMapping("key.futebol.ult",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R), CATEGORY);

    public static final KeyMapping SKILL_MENU = new KeyMapping("key.futebol.skill_menu_h",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_H), CATEGORY);

    public static final KeyMapping LOB = new KeyMapping("key.futebol.lob",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_G), CATEGORY);

    public static final KeyMapping DROP = new KeyMapping("key.futebol.drop",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_V), CATEGORY);

    private ModKeys() {}
}
