package com.example.futebol;

import java.util.HashSet;
import java.util.Set;

/** O tempo parado, no cliente: quem está congelado e o tamanho do anel na tela. Sem imports de cliente. */
public final class ClientTimeStop {
    private static final int EXPIRE = 60;       // o servidor repete a cada 20 ticks: parou de chegar, tudo volta
    public static final int OPEN = 14;          // ticks para o anel cobrir a tela
    public static final int CLOSE = 8;          // e para se fechar no fim

    public static boolean on;
    public static int owner;
    public static int left;                     // ticks que faltam
    private static Set<Integer> held = Set.of();
    private static int expire;
    private static int ring;                    // 0 a OPEN: quanto o anel já abriu na tela de quem está parado
    private static int ringBefore;

    public static void set(boolean active, int ownerId, int ticks, int[] ids) {
        if (!active) {
            clear();
            return;
        }
        Set<Integer> now = new HashSet<>();
        for (int id : ids) {
            now.add(id);
        }
        on = true;
        owner = ownerId;
        left = ticks;
        held = now;
        expire = EXPIRE;
    }

    /** O tempo voltou. O anel ainda se fecha. */
    public static void clear() {
        on = false;
        owner = 0;
        left = 0;
        held = Set.of();
        expire = 0;
    }

    /** Saiu do mundo. */
    public static void reset() {
        clear();
        ring = 0;
        ringBefore = 0;
    }

    public static boolean isHeld(int id) {
        return on && held.contains(id);
    }

    public static Set<Integer> held() {
        return held;
    }

    /** Um tick do cliente. "me" é o id do jogador local. */
    public static void tick(int me) {
        if (expire > 0 && --expire == 0) {
            clear();
        }
        if (left > 0) {
            left--;
        }
        ringBefore = ring;
        if (isHeld(me)) {
            ring = Math.min(OPEN, ring + 1);
        } else if (ring > 0) {
            ring = Math.max(0, ring - Math.max(1, OPEN / CLOSE));
        }
    }

    /** Tamanho do anel: 0 = nada, 1 = a tela inteira. */
    public static float open(float partialTick) {
        float t = (ringBefore + (ring - ringBefore) * partialTick) / OPEN;
        return t * t * (3.0F - 2.0F * t); // começa e termina devagar
    }

    private ClientTimeStop() {}
}
