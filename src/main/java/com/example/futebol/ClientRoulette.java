package com.example.futebol;

import com.example.futebol.network.RoulettePacket;

import javax.annotation.Nullable;
import java.util.List;

/** Cópia, no cliente, da roleta do jogador local e o andamento da animação. Sem imports de cliente. */
public final class ClientRoulette {
    public static final int SILENT = 0;
    public static final int CLICK = 1;
    public static final int END = 2;
    private static final int NOTHING = -1;
    private static final int RETRY = 10;      // o servidor pode estar atrasado: o clique é repetido até valer
    private static final int CLOSE_AFTER = 40; // com o jogo já rolando, a tela sai sozinha depois do resultado

    @Nullable
    public static FootballSkill skill;
    public static List<FootballSkill> strip = List.of();
    public static int ticks;
    public static boolean rerolled;
    public static boolean confirmed;
    /** A partida ainda não começou: está esperando os outros. */
    public static boolean drawing;
    public static int ready;
    public static int total;
    private static int seed;
    private static boolean hidden;
    private static int wanted = NOTHING;
    private static int waited;
    private static int closing;

    public static void receive(RoulettePacket packet) {
        ClientFootballData.locked = packet.locked();
        FootballSkill drawn = FootballSkill.byId(packet.skill());
        if (drawn == null) {
            reset();
            return;
        }
        if (skill == null || seed != packet.seed()) { // giro novo
            strip = RouletteMath.strip(packet.seed(), drawn, strip);
            ticks = packet.elapsed();
            wanted = NOTHING;
            closing = 0;
            hidden = packet.confirmed() && !packet.drawing(); // voltou ao servidor com o jogo rolando
        } else if (drawing && !packet.drawing() && packet.confirmed()) {
            hidden = true; // começou a partida
        }
        skill = drawn;
        seed = packet.seed();
        rerolled = packet.rerolled();
        confirmed = packet.confirmed();
        drawing = packet.drawing();
        ready = packet.ready();
        total = packet.total();
        if (confirmed) {
            wanted = NOTHING;
        }
    }

    /** Um tick de animação. Devolve o som deste tick: SILENT, CLICK (passou uma caixa) ou END (parou). */
    public static int tick() {
        if (skill == null) {
            return SILENT;
        }
        if (ticks < RouletteMath.SPIN) {
            int before = RouletteMath.middle(ticks);
            ticks++;
            return ticks == RouletteMath.SPIN ? END : RouletteMath.middle(ticks) != before ? CLICK : SILENT;
        }
        if (confirmed && !drawing && ++closing >= CLOSE_AFTER) {
            hidden = true;
        }
        return SILENT;
    }

    public static boolean finished() {
        return ticks >= RouletteMath.SPIN;
    }

    /** A tela da roleta deve estar aberta? */
    public static boolean showing() {
        return skill != null && !hidden;
    }

    /** Já escolheu e já viu o resultado: pode fechar a tela. */
    public static boolean canClose() {
        return confirmed && finished();
    }

    public static void hide() {
        hidden = true;
    }

    public static boolean canPick() {
        return skill != null && finished() && !confirmed && !rerolled && wanted == NOTHING;
    }

    /** Clicou: guarda o pedido até o servidor responder. */
    public static void want(int action) {
        if (canPick()) {
            wanted = action;
            waited = 0;
        }
    }

    /** Pedido para mandar ao servidor neste tick, ou -1. */
    public static int toSend() {
        return wanted != NOTHING && waited++ % RETRY == 0 ? wanted : NOTHING;
    }

    public static void reset() {
        skill = null;
        strip = List.of();
        ticks = 0;
        rerolled = false;
        confirmed = false;
        drawing = false;
        ready = 0;
        total = 0;
        seed = 0;
        hidden = false;
        wanted = NOTHING;
        closing = 0;
    }

    private ClientRoulette() {}
}
