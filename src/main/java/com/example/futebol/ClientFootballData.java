package com.example.futebol;

/** Cópia, no cliente, do estado de skill/ULT do jogador local. Sem imports de cliente. */
public final class ClientFootballData {
    public static int skill = -1;
    public static int ult = 0;
    public static boolean active = false;
    public static boolean street = false;

    public static void reset() {
        skill = -1;
        ult = 0;
        active = false;
        street = false;
    }

    private ClientFootballData() {}
}
