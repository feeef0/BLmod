package com.example.futebol;

import com.example.futebol.network.RankedPacket;

import java.util.ArrayList;
import java.util.List;

/** Cópia, no cliente, do ranqueado do jogador local. Sem imports de cliente. */
public final class ClientRanked {
    public static RankedPacket state = RankedPacket.FREE;
    /** Na escolha: o personagem marcado, esperando o Confirmar. */
    public static int selected = -1;
    private static boolean hidden;
    private static boolean myTurn; // ainda não avisado

    public static void receive(RankedPacket packet) {
        if (packet.phase() != state.phase()) {
            hidden = false;
            selected = -1;
        }
        if (packet.turn() >= 0 && packet.turn() == packet.me() && packet.turn() != state.turn()) {
            myTurn = true;
            hidden = false;
        }
        state = packet;
        if (selected >= 0 && taken(selected)) {
            selected = -1; // acabaram de pegar
        }
        ClientFootballData.locked = packet.phase() >= Ranked.BANS;
    }

    /** Está nas telas de antes da partida? */
    public static boolean drafting() {
        return state.phase() >= Ranked.TEAMS && state.phase() < Ranked.PLAY && me() != null;
    }

    public static boolean showing() {
        return drafting() && !hidden;
    }

    public static RankedPacket.Row me() {
        return state.me() >= 0 && state.me() < state.rows().size() ? state.rows().get(state.me()) : null;
    }

    /** Só não dá para fechar enquanto estão esperando por ele. Nos times ele pode fechar e trocar de camisa. */
    public static boolean canClose() {
        return !drafting() || state.phase() == Ranked.TEAMS || state.phase() == Ranked.BANS && me().ready()
                || state.phase() == Ranked.PICKS && state.turn() != state.me();
    }

    public static void hide() {
        hidden = true;
    }

    public static void reopen() {
        hidden = false;
    }

    /** Chegou a vez dele? Só responde sim uma vez, para tocar o som. */
    public static boolean takeTurn() {
        boolean now = myTurn;
        myTurn = false;
        return now;
    }

    /** Bans de um lado, na ordem dos jogadores. */
    public static List<Integer> bans(boolean mine) {
        List<Integer> all = new ArrayList<>();
        for (RankedPacket.Row row : state.rows()) {
            if (row.side() == me().side() == mine) {
                all.addAll(row.bans());
            }
        }
        return all;
    }

    /** Quadradinhos de ban de um lado. */
    public static int slots(boolean mine) {
        return (int) state.rows().stream().filter(r -> r.side() == me().side() == mine).count() * state.bansEach();
    }

    public static boolean inPool(FootballSkill skill) {
        return Rarity.of(skill) != Rarity.MASTER && (!skill.isSecret() || (state.secrets() & 1 << skill.ordinal()) != 0);
    }

    /** Banido (que ele saiba) ou já escolhido. */
    public static boolean taken(int skill) {
        return state.rows().stream().anyMatch(r -> r.pick() == skill || r.bans().contains(skill));
    }

    public static void reset() {
        state = RankedPacket.FREE;
        selected = -1;
        hidden = false;
        myTurn = false;
    }

    private ClientRanked() {}
}