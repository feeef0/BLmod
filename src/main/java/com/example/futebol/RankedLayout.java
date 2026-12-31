package com.example.futebol;

/** Medidas da tela do ranqueado, sem nada de janela: dá para testar sozinho. Tudo é numa folha W x H, que encolhe para caber na tela. */
public final class RankedLayout {
    public static final int W = 320;
    public static final int H = 318;

    public static final int PANEL_X = 2;
    public static final int PANEL_Y = 50; // o painel é do tamanho do menu H (316x218)
    public static final int PANEL_W = 316;
    public static final int PANEL_H = 218;
    public static final int MY_ROW = 0;       // o time dele em cima do painel, o adversário embaixo
    public static final int ENEMY_ROW = 270;
    public static final int LABEL_H = 11;
    public static final int SLOT = 34;        // com muita gente os quadradinhos encolhem

    public static final int CONFIRM_W = 110;
    public static final int CONFIRM_H = 20;
    public static final int CONFIRM_X = (W - CONFIRM_W) / 2;
    public static final int CONFIRM_Y = PANEL_Y + 154;

    public static float scale(int width, int height) {
        return Math.min(1.0F, Math.min(width / (float) (W + 4), height / (float) (H + 4)));
    }

    public static float left(int width, int height) {
        return (width - W * scale(width, height)) / 2.0F;
    }

    public static float top(int width, int height) {
        return (height - H * scale(width, height)) / 2.0F;
    }

    /** Tamanho para n quadradinhos caberem em room, com 3 de folga entre eles. */
    public static int slotSize(int n, int room) {
        return Math.min(SLOT, room / Math.max(1, n) - 3);
    }

    /** Nos bans: metade de cada lado, com um vão no meio, como na imagem de referência. */
    public static int banX(int i, int n) {
        int size = slotSize(n, W - 40);
        int half = (n + 1) / 2;
        return i < half ? 6 + i * (size + 3) : W - 6 - (n - i) * (size + 3) + 3;
    }

    /** Na escolha: os bans encolhidos à esquerda. */
    public static int smallBanX(int i, int n) {
        return 6 + i * (slotSize(n, 140) + 3);
    }

    /** Na escolha: os personagens do time à direita. */
    public static int pickX(int i, int n) {
        return W - 6 - (n - i) * (slotSize(n, 160) + 3) + 3;
    }

    public static boolean inside(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private RankedLayout() {}
}