package com.example.futebol;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** O Segundo Lugar, no cliente de quem está no modo. Sem imports de cliente. */
public final class ClientSecondData {
    private static final int EXPIRE = 40; // o servidor repete a cada 3 ticks: parou de chegar, apaga

    public static boolean on;
    @Nullable public static Vec3 landing;
    private static int expire;

    public static void set(boolean active, @Nullable Vec3 at) {
        on = active;
        landing = active ? at : null;
        expire = active ? EXPIRE : 0;
    }

    public static void clear() {
        set(false, null);
    }

    /** Um tick do cliente. */
    public static void tick() {
        if (expire > 0 && --expire == 0) {
            clear();
        }
    }

    private ClientSecondData() {}
}
