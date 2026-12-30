package com.example.futebol;

import java.util.ArrayList;
import java.util.List;

/** Fila das mãos mágicas do Umber que o cliente ainda vai desenhar. Sem imports de cliente. */
public final class MagicHandFx {
    /** Uma mão que agarra a bola e chega ao dono em "ticks". */
    public record Grab(int ownerId, int ballId, int ticks) {}

    private static final List<Grab> QUEUE = new ArrayList<>();

    public static void add(Grab grab) {
        if (QUEUE.size() < 16) {
            QUEUE.add(grab);
        }
    }

    public static List<Grab> take() {
        if (QUEUE.isEmpty()) {
            return List.of();
        }
        List<Grab> all = List.copyOf(QUEUE);
        QUEUE.clear();
        return all;
    }

    private MagicHandFx() {}
}