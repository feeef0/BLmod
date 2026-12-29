package com.example.futebol;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** O Egoista, no cliente de quem está no fluxo. Sem imports de cliente. */
public final class ClientEgoistData {
    private static final int EXPIRE = 40; // o servidor repete a cada 3 ticks: parou de chegar, apaga

    public static boolean on;
    @Nullable public static Vec3 landing;
    public static int[] players = new int[0];
    public static int[] left = new int[0];
    private static int expire;

    public static void set(boolean active, @Nullable Vec3 at, int[] ids, int[] seconds) {
        if (!active || ids.length != seconds.length) {
            clear();
            return;
        }
        on = true;
        landing = at;
        players = ids;
        left = seconds;
        expire = EXPIRE;
    }

    public static void clear() {
        on = false;
        landing = null;
        players = new int[0];
        left = new int[0];
        expire = 0;
    }

    /** Um tick do cliente. */
    public static void tick() {
        if (expire > 0 && --expire == 0) {
            clear();
        }
    }

    private ClientEgoistData() {}
}
