package com.example.futebol;

import java.util.HashMap;
import java.util.Map;

/** Animações de jogadores (chute, defesa, mergulho) em andamento no cliente. Sem imports de cliente. */
public final class ClientAnimData {
    public static final int KICK = 1;
    public static final int DIVE = 2;
    public static final int CATCH = 3;
    public static final int DIVE_LEFT = 4;
    public static final int DIVE_RIGHT = 5;

    public record Active(int type, float progress) {
        public boolean isDive() {
            return type == DIVE || type == DIVE_LEFT || type == DIVE_RIGHT;
        }

        /** Quanto o corpo já está deitado no mergulho: 0 = em pé, 1 = esticado. */
        public float lean() {
            return Math.min(1.0F, Math.min(progress, 1.0F - progress) * 7.0F);
        }
    }

    private static final Map<Integer, long[]> ANIMS = new HashMap<>();

    public static void start(int entityId, int type) {
        ANIMS.put(entityId, new long[]{type, System.currentTimeMillis()});
    }

    /** Animação ativa do jogador (progresso de 0 a 1) ou null. */
    public static Active get(int entityId) {
        long[] anim = ANIMS.get(entityId);
        if (anim == null) {
            return null;
        }
        long duration = durationMs((int) anim[0]);
        long elapsed = System.currentTimeMillis() - anim[1];
        if (elapsed >= duration) {
            ANIMS.remove(entityId);
            return null;
        }
        return new Active((int) anim[0], elapsed / (float) duration);
    }

    public static boolean isEmpty() {
        return ANIMS.isEmpty();
    }

    public static void clear() {
        ANIMS.clear();
    }

    private static long durationMs(int type) {
        switch (type) {
            case KICK: return 450L;
            case CATCH: return 650L;
            default: return 750L; // um pouco mais que o mergulho (14 ticks)
        }
    }

    private ClientAnimData() {}
}
