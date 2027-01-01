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
    /** Fluxo do Destruidor: tela azul escura e a bola brilhando. */
    public static boolean destroyer = false;
    /** Personagens secretos liberados (aparecem no menu): um bit para cada, na posição do ordinal. */
    public static int secrets = 0;
    /** Partida Aleatória ou Ranqueado: não pode trocar de personagem até acabar. */
    public static boolean locked = false;
    private static final Map<Integer, BallEntity> HELD = new HashMap<>(); // id do goleiro -> bola na mão dele

    /** Esta skill aparece no menu deste jogador? */
    public static boolean unlocked(FootballSkill skill) {
        return !skill.isSecret() || (secrets & (1 << skill.ordinal())) != 0;
    }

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
        destroyer = false;
        secrets = 0;
        locked = false;
        ClientRoulette.reset();
        ClientRanked.reset();
        ClientRankedTable.reset();
        HELD.clear();
    }

    private ClientFootballData() {}
}
