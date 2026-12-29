package com.example.futebol;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** No cliente: o que o Demônio Traiçoeiro mandou desenhar. client.DemonClient esvazia a cada tick. Sem imports de cliente. */
public final class DemonFx {
    /** Ticks que faltam da tela rosada do jogador local. */
    public static int screen = 0;
    public static final List<Integer> FACES = new ArrayList<>();
    public static final List<List<Vec3>> PATHS = new ArrayList<>();

    public static void reset() {
        screen = 0;
        FACES.clear();
        PATHS.clear();
    }

    private DemonFx() {}
}
