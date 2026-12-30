package com.example.futebol;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Contas da roleta da Partida Aleatória (fita, tempo e posições na tela), sem nada de janela: dá para testar sozinho. */
public final class RouletteMath {
    /** Duração da roleta em ticks. O servidor só aceita confirmar ou rerrolar depois dela. */
    public static final int SPIN = 100;

    // a fita: a posição é medida em caixas, e a caixa de número igual a ela está bem no meio
    public static final int VISIBLE = 5;
    public static final int START = VISIBLE / 2;       // no começo já há caixas à esquerda
    public static final int TARGET = START + 40;       // a sorteada
    public static final int LENGTH = TARGET + START + 1;

    // medidas (a tela mínima do jogo é 320x240)
    public static final int BOX = 40;
    public static final int PITCH = 60;                // de uma caixa à outra
    public static final int WINDOW_W = VISIBLE * PITCH;
    public static final int SELECTOR_W = 62;
    public static final int SELECTOR_H = 16;
    public static final int BUTTON_W = 60;
    public static final int BUTTON_H = 26;
    public static final int PANEL_H = 162;

    // alturas dentro do painel
    public static final int TITLE_Y = 0;
    public static final int SELECTOR_Y = 14;
    public static final int BOX_Y = 33;
    public static final int NAME_Y = 79;
    public static final int RARITY_Y = 91;
    public static final int BUTTON_Y = 106;
    public static final int STATUS_Y = 139;
    public static final int HINT_Y = 152;

    /** Posição da fita: começa rápida e vai parando até a sorteada ficar exatamente no meio. */
    public static float position(float ticks) {
        float left = 1.0F - Math.max(0.0F, Math.min(1.0F, ticks / SPIN));
        return START + (TARGET - START) * (1.0F - left * left * left);
    }

    /** Caixa que está sob o seletor. */
    public static int middle(float ticks) {
        return Math.round(position(ticks));
    }

    /** Lado esquerdo da caixa. A posição só cresce, então a caixa anda da direita para a esquerda. */
    public static float boxX(int width, int index, float ticks) {
        return width / 2.0F + (index - position(ticks)) * PITCH - BOX / 2.0F;
    }

    public static int top(int height) {
        return (height - PANEL_H) / 2;
    }

    public static boolean overMiddle(int width, int height, double x, double y) {
        return inside(x, y, (width - BOX) / 2, top(height) + BOX_Y, BOX, BOX);
    }

    public static boolean overButton(int width, int height, double x, double y) {
        return inside(x, y, (width - BUTTON_W) / 2, top(height) + BUTTON_Y, BUTTON_W, BUTTON_H);
    }

    private static boolean inside(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    /** A fita inteira, com a sorteada em TARGET. No rerrol ela começa com as caixas que estavam na tela (before), sem pular. */
    public static List<FootballSkill> strip(int seed, FootballSkill result, List<FootballSkill> before) {
        RandomSource random = RandomSource.create(seed);
        List<FootballSkill> strip = new ArrayList<>(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            strip.add(Rarity.roll(random, null));
        }
        if (before.size() == LENGTH) {
            for (int i = 0; i < VISIBLE; i++) {
                strip.set(i, before.get(TARGET - START + i));
            }
        }
        strip.set(TARGET, result);
        return strip;
    }

    private RouletteMath() {}
}
