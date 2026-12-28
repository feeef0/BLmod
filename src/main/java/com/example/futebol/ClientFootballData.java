package com.example.futebol;

import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** Cópia, no cliente, do estado de skill/ULT do jogador local. Sem imports de cliente. */
public final class ClientFootballData {
    public static int skill = -1;
    public static int ult = 0;
    /** A ULT está fazendo efeito: a barra fica cheia e só zera quando ele acabar. */
    public static boolean active = false;
    public static boolean street = false;
    /** Personagem secreto desbloqueado (aparece no menu). */
    public static boolean gotham = false;
    private static final Map<Integer, BallEntity> HELD = new HashMap<>(); // id do goleiro -> bola na mão dele

    static void held(int keeperId, BallEntity ball) {
        HELD.put(keeperId, ball);
    }

    /** A bola que está na mão deste jogador, ou null. */
    @Nullable
    public static BallEntity heldBy(Entity keeper) {
        BallEntity ball = HELD.get(keeper.getId());
        if (ball != null && (ball.isRemoved() || ball.level() != keeper.level() || ball.getHolderId() != keeper.getId())) {
            HELD.remove(keeper.getId());
            return null;
        }
        return ball;
    }

    public static void reset() {
        skill = -1;
        ult = 0;
        active = false;
        street = false;
        gotham = false;
        HELD.clear();
    }

    private ClientFootballData() {}
}
