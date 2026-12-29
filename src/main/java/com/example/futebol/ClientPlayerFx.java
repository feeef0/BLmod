package com.example.futebol;

import java.util.HashMap;
import java.util.Map;

/** No cliente: quais jogadores estão azuis (1), de óculos (2), de auréola (4), com ela girando (8) e no fluxo do Egoista (16). Expira sozinho. Sem imports de cliente. */
public final class ClientPlayerFx {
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
