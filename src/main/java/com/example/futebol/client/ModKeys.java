package com.example.futebol.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Todas as teclas do mod aparecem em Opções > Controles e podem ser trocadas. */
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

    public static final KeyMapping KICK = new KeyMapping("key.futebol.kick",
            KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT), CATEGORY);

    public static final KeyMapping PASS = new KeyMapping("key.futebol.pass",
            KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_RIGHT), CATEGORY);

    public static final KeyMapping TACKLE = new KeyMapping("key.futebol.tackle",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F), CATEGORY);

    public static final KeyMapping DASH = new KeyMapping("key.futebol.dash",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(InputConstants.UNKNOWN.getValue()), CATEGORY);

    public static final KeyMapping DRIBBLE = new KeyMapping("key.futebol.dribble",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Q), CATEGORY);

    private ModKeys() {}
}
