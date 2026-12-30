package com.example.futebol;

/** Passiva do EGO, no cliente dele: o personagem de cada jogador. Sem imports de cliente. */
public final class ClientEgoData {
    private static final int EXPIRE = 60; // o servidor repete a cada 20 ticks: parou de chegar, apaga

    public static boolean on;
    public static int[] players = new int[0];
    public static int[] skills = new int[0]; // ordinal de FootballSkill
    private static int expire;

    public static void set(boolean active, int[] ids, int[] ordinals) {
        if (!active || ids.length != ordinals.length) {
            clear();
            return;
        }
        on = true;
        players = ids;
        skills = ordinals;
        expire = EXPIRE;
    }

    public static void clear() {
        on = false;
        players = new int[0];
        skills = new int[0];
        expire = 0;
    }

    /** Um tick do cliente. */
    public static void tick() {
        if (expire > 0 && --expire == 0) {
            clear();
        }
    }

    private ClientEgoData() {}
}