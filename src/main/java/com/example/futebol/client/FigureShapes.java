package com.example.futebol.client;

import java.util.ArrayList;
import java.util.List;

/**
 * As formas das figuras de partículas (v33), só com contas: onde fica cada pontinho e de que cor.
 * Tudo é medido a partir dos pés do jogador: x para a direita dele, y para cima e z para trás.
 */
public final class FigureShapes {
    /** Recebe os pontinhos. size é a metade do tamanho; front puxa o ponto para perto da câmera, para ele ficar na frente dos vizinhos. */
    public interface Dots {
        void dot(double x, double y, double z, double size, int argb, double front);

        /** Pontinho deitado no chão. */
        void flat(double x, double y, double z, double size, int argb);
    }

    private static double sin(double a) {
        return Math.sin(a);
    }

    private static double cos(double a) {
        return Math.cos(a);
    }

    /** Número fixo de 0 a 1 para cada semente. */
    private static double noise(int seed) {
        int h = seed * 0x9E3779B9;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    private static int alpha(int rgb, double alpha) {
        return (int) (Math.max(0.0D, Math.min(1.0D, alpha)) * 255.0D) << 24 | rgb & 0xFFFFFF;
    }

    // ------------------------------------------------------------- leopardo

    private static final int BODY = 0;
    private static final int TAIL = 5; // de 1 a 4 são as patas
    private static final double HIP = 0.62D;

    /** x para a direita dele, y para cima e z para a FRENTE. */
    private record Fur(double x, double y, double z, double size, int color, int part) {}

    private static final List<Fur> LEOPARD = leopard();

    private static List<Fur> leopard() {
        List<Fur> l = new ArrayList<>();
        // tronco: peito mais fundo que a barriga
        for (int i = 0; i <= 26; i++) {
            double t = i / 26.0D;
            double z = -0.62D + t * 1.24D;
            double round = Math.sqrt(Math.max(0.0D, 1.0D - Math.pow(Math.abs(t * 2.0D - 1.0D), 5.0D)));
            double r = (0.2D + 0.05D * t) * Math.max(0.35D, round);
            for (int k = 0; k < 26; k++) {
                double a = k * Math.PI / 13.0D;
                l.add(new Fur(sin(a) * r * 0.85D, 0.76D + cos(a) * r + 0.03D * sin(t * Math.PI), z, 0.036D, fur(t * 9.0D, k / 26.0D * 7.0D, cos(a)), BODY));
            }
        }
        // pescoço e cabeça
        ball(l, 0.0D, 0.9D, 0.66D, 0.17D, 11);
        ball(l, 0.0D, 1.0D, 0.86D, 0.175D, 12);
        for (int i = 0; i < 40; i++) { // focinho
            double a = i * 2.4D;
            double q = Math.sqrt(i / 40.0D) * 0.1D;
            l.add(new Fur(cos(a) * q, 0.94D + sin(a) * q * 0.75D, 1.07D - q * 0.4D, 0.034D, 0xFFD3E8, BODY));
        }
        l.add(new Fur(0.0D, 0.98D, 1.09D, 0.04D, 0x7A0F45, BODY)); // nariz
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) {
                l.add(new Fur(s * (0.08D + i * 0.012D), 1.05D, 1.0D - i * 0.012D, 0.026D, 0xFFFFFF, BODY)); // olho aceso
            }
            for (int i = 0; i < 9; i++) { // orelha
                l.add(new Fur(s * (0.1D + (i % 3 - 1) * 0.035D), 1.15D + i / 3 * 0.035D, 0.8D, 0.032D, i < 6 ? 0xE0408C : 0x9C1A58, BODY));
            }
        }
        // patas
        for (int leg = 1; leg <= 4; leg++) {
            double x = (leg % 2 == 0 ? 0.13D : -0.13D);
            double z = leg <= 2 ? 0.46D : -0.46D;
            for (int i = 0; i <= 13; i++) {
                double t = i / 13.0D;
                double r = i == 13 ? 0.085D : 0.1D - 0.045D * t;
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4.0D;
                    l.add(new Fur(x + sin(a) * r * 0.8D, HIP - t * 0.6D, z + cos(a) * r + (i == 13 ? 0.04D : 0.0D), 0.036D, fur(t * 4.0D + leg * 3.0D, k * 0.4D, 0.5D), leg));
                }
            }
        }
        for (int i = 0; i <= 20; i++) { // cauda, reta aqui e curvada na hora de desenhar
            for (int k = 0; k < 5; k++) {
                double a = k * Math.PI * 0.4D;
                l.add(new Fur(sin(a) * 0.035D, cos(a) * 0.035D, i / 20.0D, 0.034D, i % 5 == 4 || i > 17 ? 0x9C1A58 : 0xFF6FB2, TAIL));
            }
        }
        return l;
    }

    private static void ball(List<Fur> l, double x, double y, double z, double r, int rings) {
        for (int i = 0; i <= rings; i++) {
            double a = i * Math.PI / rings;
            int n = Math.max(1, (int) (sin(a) * r * 6.3D / 0.05D));
            for (int k = 0; k < n; k++) {
                double b = k * Math.PI * 2.0D / n;
                l.add(new Fur(x + cos(b) * sin(a) * r, y + cos(a) * r, z + sin(b) * sin(a) * r, 0.036D, fur(i * 0.75D + 20.0D, k * 0.33D, cos(a)), BODY));
            }
        }
    }

    /** Pelo rosa com rosetas escuras, mais claro na barriga. */
    private static int fur(double u, double v, double up) {
        int cu = (int) Math.floor(u);
        int cv = (int) Math.floor(v);
        double du = u - cu - 0.5D - (noise(cu * 31 + cv * 7) - 0.5D) * 0.3D;
        double dv = v - cv - 0.5D - (noise(cu * 13 + cv * 57 + 5) - 0.5D) * 0.3D;
        double far = Math.sqrt(du * du + dv * dv);
        if (up > -0.6D && far > 0.17D && far < 0.4D) {
            return 0x8E1450;
        }
        return up < -0.5D ? 0xFFC4DF : far <= 0.17D ? 0xE94C97 : 0xFF74B6;
    }

    /** Aqui x, y e z saem no sistema do próprio leopardo, já com z para trás. run vai de 0 (parado) a 1 (correndo). */
    public static void leopard(Dots d, double phase, double run, double time) {
        double bob = 0.05D * run * sin(phase * 2.0D);
        for (Fur q : LEOPARD) {
            double x = q.x();
            double y = q.y();
            double z = q.z();
            if (q.part() == TAIL) {
                double t = q.z();
                x += 0.22D * t * sin(time * 0.18D + t * 3.0D);
                z = -0.6D - t * 0.62D;
                y += 0.8D - 0.25D * sin(t * Math.PI * 0.7D) + 0.75D * t * t;
            } else if (q.part() != BODY) {
                double pace = phase + (q.part() == 1 ? 0.0D : q.part() == 2 ? 0.6D : q.part() == 3 ? 3.4D : 4.0D); // galope
                double hip = q.part() <= 2 ? 0.46D : -0.46D;
                double down = HIP - y;
                double swing = run * 0.85D * sin(pace);
                double knee = Math.max(0.0D, down - 0.3D) * run * (0.5D + 0.5D * cos(pace)) * 1.2D;
                double deep = z - hip;
                z = hip + deep * cos(swing) + down * sin(swing) - knee;
                y = HIP - down * cos(swing) + deep * sin(swing) + knee * 0.45D;
            } else {
                y += 0.06D * run * sin(phase + z * 2.0D);
            }
            d.dot(x, y + bob, -z, q.size(), 0xFF000000 | q.color(), 0.0D);
        }
        for (int i = 0; i < 34; i++) { // brilho magenta que se solta dele
            double t = (time * (0.02D + 0.02D * noise(i + 90)) + noise(i)) % 1.0D;
            double z = 0.9D - noise(i + 300) * 1.7D;
            d.dot((noise(i + 600) - 0.5D) * 0.75D, 0.45D + noise(i + 900) * 0.7D + t * 0.5D, -z + t * 0.6D, 0.07D * (1.0D - t) + 0.015D,
                    alpha(i % 3 == 0 ? 0xFFFFFF : 0xFF3FC4, 0.7D * (1.0D - t)), 0.0D);
        }
    }

    // ---------------------------------------------------------------- ghoul

    private static final double[][] UPPER = {{0.1D, 1.25D, 0.2D}, {0.7D, 1.6D, 1.2D}, {2.1D, 3.4D, 0.9D}, {1.7D, 2.9D, -0.5D}};
    private static final double[][] LOWER = {{0.1D, 0.95D, 0.2D}, {0.9D, 0.8D, 1.1D}, {2.4D, 1.6D, 0.7D}, {1.8D, 0.9D, -0.7D}};
    private static final int JOINTS = 44;

    /** Quatro tentáculos grossos que afinam até a ponta, vermelhos com borda escura. */
    public static void tentacles(Dots d, double time) {
        for (int i = 0; i < 4; i++) {
            double[][] c = i < 2 ? UPPER : LOWER;
            double side = i % 2 == 0 ? 1.0D : -1.0D;
            double phase = time * 0.15D + i * 1.7D;
            for (int k = 0; k <= JOINTS; k++) {
                double t = k / (double) JOINTS;
                double u = 1.0D - t;
                double[] w = {u * u * u, 3.0D * u * u * t, 3.0D * u * t * t, t * t * t};
                double x = 0.0D;
                double y = cos(phase * 0.8D + t * 3.0D) * 0.25D * t;
                double z = sin(phase + t * 2.5D) * 0.25D * t; // a ponta balança mais que a base
                for (int q = 0; q < 4; q++) {
                    x += c[q][0] * side * w[q];
                    y += c[q][1] * w[q];
                    z += c[q][2] * w[q];
                }
                double r = 0.17D * (1.0D - t * 0.85D);
                boolean ring = k % 6 == 0;
                d.dot(x, y, z, r + 0.045D, 0xFF24000A, 0.0D);
                d.dot(x, y, z, r, ring ? 0xFF8C0018 : t > 0.8D ? 0xFFFF4A5C : 0xFFE4102C, 0.2D);
                d.dot(x, y + r * 0.45D, z, r * 0.35D, ring ? 0xFFC83048 : 0xFFFF93A0, 0.32D);
            }
        }
    }

    // ----------------------------------------------------------------- leão

    /** Aura aterrorizante: o chão racha em vermelho, chamas pretas e vermelhas sobem do corpo e raios negros estalam em volta. */
    public static void terror(Dots d, double ground, double time, boolean onlyGround) {
        double y = ground + 0.05D;
        double pulse = 0.6D + 0.4D * Math.abs(sin(time * 0.16D)) * Math.abs(sin(time * 0.05D + 1.0D));
        for (int i = 0; i < 220; i++) { // poça de sombra
            double r = Math.sqrt(noise(i + 11)) * 1.35D;
            double a = noise(i + 500) * Math.PI * 2.0D + time * 0.02D;
            d.flat(cos(a) * r, y, sin(a) * r, 0.13D, alpha(0x080002, 0.75D * (1.0D - r / 1.6D)));
        }
        for (int i = 0; i < 13; i++) { // rachaduras
            double a = i * Math.PI * 2.0D / 13.0D + noise(i + 40) * 0.3D;
            double length = 1.3D + 1.1D * noise(i + 60);
            for (int k = 0; k < 44; k++) {
                double t = k / 43.0D;
                double r = 0.25D + length * t;
                double bend = zigzag(i * 50, t * 7.0D) * 0.22D * (0.3D + t);
                double x = cos(a) * r - sin(a) * bend;
                double z = sin(a) * r + cos(a) * bend;
                double size = 0.055D * (1.0D - 0.75D * t);
                d.flat(x, y + 0.004D, z, size * 1.9D, 0xFF0C0002);
                d.flat(x, y + 0.025D, z, size * 1.15D, mixed(0x7A0006, 0xFF2A18, pulse * (1.0D - 0.5D * t)));
            }
        }
        if (onlyGround) {
            return; // em primeira pessoa: só o chão, para não tapar a visão
        }
        for (int i = 0; i < 520; i++) { // chamas: vermelhas por dentro, pretas por fora, mais altas que ele
            double t = (time * (0.03D + 0.03D * noise(i + 1000)) + noise(i)) % 1.0D;
            boolean black = i % 5 < 3;
            double tongue = 0.75D + 0.45D * noise(i % 13 + 77); // cada labareda tem a altura dela
            double a = (i % 13 + noise(i + 2000) * 0.9D) * Math.PI * 2.0D / 13.0D + 0.35D * sin(time * 0.07D + i % 13);
            double r = (black ? 0.72D : 0.52D) * (1.0D - 0.55D * t * t) + 0.07D * sin(time * 0.4D + i + t * 6.0D);
            int color = black ? i % 2 == 0 ? 0x050001 : 0x1E0004 : i % 5 == 3 ? 0xD00010 : 0xFF2212;
            d.dot(cos(a) * r, t * 3.0D * tongue, sin(a) * r, (black ? 0.125D : 0.11D) * (1.0D - t) + 0.025D, alpha(color, 0.92D * Math.min(1.0D, (1.0D - t) * 1.8D)), 0.0D);
        }
        long beat = (long) (time / 4.0D);
        for (int i = 0; i < 9; i++) { // raios negros com o miolo vermelho, que trocam de lugar a toda hora
            int seed = (int) (beat + i * 3L) / 3 * 131 + i * 977;
            double a = noise(seed) * Math.PI * 2.0D;
            double from = 0.3D + 1.3D * noise(seed + 1);
            double rise = 0.3D + 1.5D * noise(seed + 2);
            double length = 0.9D + 0.9D * noise(seed + 3);
            for (int k = 0; k < 40; k++) {
                double t = k / 39.0D;
                double r = 0.3D + length * t;
                double side = zigzag(seed, t * 6.0D) * 0.3D * t;
                double up = from + rise * t + zigzag(seed + 9, t * 6.0D) * 0.25D * t;
                double x = cos(a) * r - sin(a) * side;
                double z = sin(a) * r + cos(a) * side;
                double size = 0.05D * (1.0D - 0.7D * t);
                d.dot(x, up, z, size * 1.7D, 0xFF080001, 0.0D);
                d.dot(x, up, z, size * 0.75D, 0xFFFF2A1C, 0.09D);
            }
        }
        for (int i = 0; i < 50; i++) { // brasas
            double t = (time * (0.02D + 0.02D * noise(i + 70)) + noise(i + 5)) % 1.0D;
            double a = noise(i + 300) * Math.PI * 2.0D + t * 2.0D;
            double r = 0.7D + 0.8D * noise(i + 350);
            d.dot(cos(a) * r, t * 3.0D, sin(a) * r, 0.04D * (1.0D - t) + 0.01D, alpha(i % 4 == 0 ? 0xFF7A30 : 0xFF1A10, 1.0D - t), 0.0D);
        }
    }

    /** Linha quebrada de -1 a 1: muda de rumo a cada número inteiro. */
    private static double zigzag(int seed, double t) {
        int i = (int) Math.floor(t);
        double a = i == 0 ? 0.5D : noise(seed + i);
        return ((a + (noise(seed + i + 1) - a) * (t - i)) - 0.5D) * 2.0D;
    }

    private static int mixed(int a, int b, double t) {
        int r = (int) ((a >> 16 & 255) * (1.0D - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1.0D - t) + (b >> 8 & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | (int) ((a & 255) * (1.0D - t) + (b & 255) * t);
    }

    // --------------------------------------------------------- carta coringa

    /** Labaredas laranja subindo em volta do corpo. */
    public static void aura(Dots d, double time) {
        for (int i = 0; i < 340; i++) {
            double t = (time * (0.035D + 0.03D * noise(i + 1000)) + noise(i)) % 1.0D;
            double turn = noise(i + 2000) * Math.PI * 2.0D + t * 1.4D;
            double r = (0.62D + 0.22D * noise(i + 3000)) * (1.0D - 0.62D * t * t);
            double lick = 0.09D * sin(time * 0.35D + i) * t;
            int rgb = i % 7 == 0 ? 0xFFC040 : i % 3 == 0 ? 0xFF4A00 : 0xFF7800;
            d.dot(cos(turn) * r + lick, t * 2.6D, sin(turn) * r, 0.14D * (1.0D - t) + 0.035D, alpha(rgb, 0.9D * Math.min(1.0D, (1.0D - t) * 1.6D)), 0.0D);
        }
        for (int ring = 0; ring < 2; ring++) { // anéis no chão
            for (int i = 0; i < 40; i++) {
                double turn = i * Math.PI / 20.0D + time * 0.06D * (ring == 0 ? 1.0D : -1.0D);
                double r = 0.85D + ring * 0.25D + 0.05D * sin(i * 3.0D + time * 0.3D);
                d.dot(cos(turn) * r, 0.07D + 0.08D * Math.abs(sin(i * 1.7D + time * 0.25D)), sin(turn) * r, 0.055D, ring == 0 ? 0xFFFF6A00 : 0xE0FFA020, 0.0D);
            }
        }
    }

    // ----------------------------------------------------------------- mago

    /** Runas de 3x5, uma linha a cada 3 bits. */
    private static final int[] RUNES = {0b101_111_010_010_111, 0b110_101_110_100_100, 0b010_111_101_010_010, 0b111_001_010_100_111,
            0b101_101_111_001_001, 0b010_101_010_101_010, 0b111_100_110_001_110, 0b100_110_101_110_100};

    /** Círculo de ritual no chão: anéis, runas girando, estrela de cinco pontas, cinco velas e faíscas subindo. */
    public static void ritual(Dots d, double ground, double time) {
        double y = ground + 0.05D;
        double pulse = 0.8D + 0.2D * sin(time * 0.15D);
        ring(d, 2.45D, y, 0.05D, alpha(0xB43CFF, pulse));
        ring(d, 2.3D, y, 0.03D, 0xFFE9B8FF);
        ring(d, 1.68D, y, 0.045D, alpha(0xC65CFF, pulse));
        ring(d, 0.5D, y, 0.04D, 0xFFE9B8FF);
        double turn = time * 0.012D;
        for (int i = 0; i < 16; i++) {
            double a = turn + i * Math.PI / 8.0D;
            int rune = RUNES[i % RUNES.length];
            for (int bit = 0; bit < 15; bit++) {
                if ((rune >> 14 - bit & 1) != 0) {
                    double r = 2.15D - bit / 3 * 0.075D;
                    double b = a + (bit % 3 - 1) * 0.075D / r;
                    d.flat(cos(b) * r, y + 0.004D, sin(b) * r, 0.042D, 0xFFFF9CF2);
                }
            }
        }
        double star = -time * 0.02D;
        for (int i = 0; i < 5; i++) {
            double a = star + i * Math.PI * 0.4D;
            double b = star + (i + 2) * Math.PI * 0.4D;
            for (int k = 0; k < 64; k++) {
                double t = k / 64.0D;
                d.flat((cos(a) * (1.0D - t) + cos(b) * t) * 1.68D, y + 0.008D, (sin(a) * (1.0D - t) + sin(b) * t) * 1.68D, 0.045D, 0xFFF0D0FF);
            }
            candle(d, cos(a) * 1.68D, y, sin(a) * 1.68D, time + i * 11.0D);
        }
        for (int i = 0; i < 60; i++) { // a energia sobe do anel de fora
            double t = (time * (0.015D + 0.015D * noise(i + 50)) + noise(i)) % 1.0D;
            double a = noise(i + 400) * Math.PI * 2.0D;
            d.dot(cos(a) * 2.4D, y + t * 1.5D, sin(a) * 2.4D, 0.045D * (1.0D - t) + 0.01D, alpha(i % 4 == 0 ? 0xFFFFFF : 0xC050FF, 0.9D * (1.0D - t)), 0.0D);
        }
    }

    private static void ring(Dots d, double r, double y, double size, int argb) {
        int n = (int) (r * Math.PI * 2.0D / (size * 1.15D));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0D / n;
            d.flat(cos(a) * r, y, sin(a) * r, size, argb);
        }
    }

    private static void candle(Dots d, double x, double y, double z, double time) {
        for (int i = 0; i < 7; i++) {
            d.dot(x, y + 0.04D + i * 0.05D, z, 0.055D, i < 6 ? 0xFFE8DCC8 : 0xFFFFF6E0, 0.0D);
        }
        double lick = 0.015D * sin(time * 0.7D);
        for (int i = 0; i < 5; i++) {
            d.dot(x + lick * i, y + 0.42D + i * 0.045D, z, 0.06D - i * 0.01D, i < 2 ? 0xFFFFE27A : i < 4 ? 0xFFFF9A2E : 0xFFFF5A1E, 0.05D);
        }
    }

    private FigureShapes() {}
}
