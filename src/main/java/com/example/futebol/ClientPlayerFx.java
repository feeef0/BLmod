package com.example.futebol;

import java.util.HashMap;
import java.util.Map;

/** No cliente: quais jogadores estão azuis (1), de óculos (2), de auréola (4), com ela girando (8) e no fluxo do Egoista (16), e as figuras da v33. Expira sozinho. Sem imports de cliente. */
public final class ClientPlayerFx {
    public static final int LION = 32;
    public static final int LEOPARD = 64;
    public static final int SKULL = 128;   // Gênio Preguiçoso
    public static final int GHOUL = 256;
    public static final int JOKER = 512;
    public static final int RITUAL = 1024; // Mago e quem ele marcou
    public static final int UMBER = 2048;  // Óculos Aurudo no rosto
    public static final int GUARD = 4096;  // Modo Sex de braços abertos: é uma parede para os adversários

    public static final int BEST = 8192;   // fluxo do Melhor do Mundo
    public static final int DANCER = 16384; // fluxo do Dançarino: dança e música
    public static final int STUNNED = 32768; // tentou roubar dele: paralisado, dançando
    public static final int BOSS_WALL = 65536; // o time dele tem um Chefe, no modo Muralha
    public static final int BOSS_BERSERKER = 131072; // ou no Berserker

    private static final Map<Integer, long[]> STATE = new HashMap<>();

    public static void set(int entityId, int flags) {
        STATE.put(entityId, new long[]{flags, System.currentTimeMillis() + 1000L});
    }

    public static int get(int entityId) {
        long[] s = STATE.get(entityId);
        return s != null && System.currentTimeMillis() < s[1] ? (int) s[0] : 0;
    }

    private ClientPlayerFx() {}
}
