package com.example.futebol.client;

import java.util.ArrayList;
import java.util.List;

/**
 * A mão roxa do Umber em 3D (v36), feita de pontinhos: palma, quatro dedos e o polegar, com juntas que dobram. Só contas.
 * O meio da bola é a origem: x para o lado do polegar, y para a ponta dos dedos e z para onde a palma está virada.
 */
public final class MagicHandShape {
    /** Recebe cada pontinho já no lugar, com a direção da pele nele (0, 0, 0 = energia solta, sem lado). */
    public interface Skin {
        void dot(double x, double y, double z, double nx, double ny, double nz, double size, int argb, int seed);
    }

    private record Point(double x, double y, double z, double nx, double ny, double nz, double size, int color, int bone) {}

    private static final double GAP = 0.06D;       // distância entre os pontinhos
    private static final double PALM_Y = -0.2D;    // a bola fica um pouco acima do meio da palma
    private static final double PALM_Z = -0.5D;
    private static final double WRIST = -0.72D;    // na altura da palma

    private static final int DARK = 0x4A10B4;
    private static final int LIGHT = 0xB858FF;
    private static final int CREASE = 0x2A0670;
    private static final int GLOW = 0xE9C6FF;

    /** Dedos: x da base, y da base, tamanho, grossura e abertura para o lado, em graus. O primeiro é o indicador. */
    private static final double[][] FINGERS = {
            {0.37D, 0.44D, 1.02D, 0.118D, 9.0D}, {0.125D, 0.5D, 1.14D, 0.123D, 2.5D},
            {-0.12D, 0.47D, 1.05D, 0.118D, -4.5D}, {-0.355D, 0.38D, 0.84D, 0.102D, -13.0D}};
    private static final double[] PART = {0.42D, 0.32D, 0.26D};           // tamanho de cada osso
    private static final double[] OPEN = {6.0D, 9.0D, 8.0D};              // quanto cada junta dobra
    private static final double[] SHUT = {52.0D, 50.0D, 50.0D};
    private static final double[] THUMB = {0.4D, -0.24D, 0.06D};          // base do polegar, na palma
    private static final double[] THUMB_PART = {0.36D, 0.3D, 0.26D};
    private static final double[][] THUMB_OPEN = {{0.84D, 0.5D, 0.22D}, {0.62D, 0.76D, 0.2D}, {0.46D, 0.86D, 0.22D}};
    private static final double[][] THUMB_SHUT = {{0.36D, 0.12D, 0.92D}, {-0.45D, 0.2D, 0.87D}, {-0.97D, 0.22D, 0.1D}};
    private static final int BONES = 16; // 0 = palma; depois 3 de cada dedo; os 3 últimos são o polegar

    private static final List<Point> HAND = hand();

    static double noise(int seed) {
        int h = seed * 0x9E3779B9;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    static int mix(int a, int b, double t) {
        t = Math.max(0.0D, Math.min(1.0D, t));
        int r = (int) ((a >> 16 & 255) * (1.0D - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1.0D - t) + (b >> 8 & 255) * t);
        int c = (int) ((a & 255) * (1.0D - t) + (b & 255) * t);
        return r << 16 | g << 8 | c;
    }

    private static void add(List<Point> l, double x, double y, double z, double nx, double ny, double nz, int color, int bone) {
        l.add(new Point(x, y, z, nx, ny, nz, GAP * 0.72D, color, bone));
    }

    private static List<Point> hand() {
        List<Point> l = new ArrayList<>();
        for (double y = WRIST; y <= 0.5D; y += GAP) { // palma: fatias arredondadas, mais finas no pulso
            double t = Math.max(0.0D, Math.min(1.0D, (y - WRIST) / 0.5D));
            t = t * t * (3.0D - 2.0D * t);
            double wide = 0.27D + 0.22D * t;
            double deep = 0.15D + 0.02D * t;
            if (y > 0.4D) { // fecha em cima, entre os dedos
                deep *= 1.0D - (y - 0.4D) * 3.0D;
            }
            double flat = wide - deep;                        // contorno: duas retas e duas meias voltas
            double round = Math.PI * deep;
            double around = 4.0D * flat + 2.0D * round;
            int n = (int) (around / GAP);
            for (int i = 0; i < n; i++) {
                double p = (i + 0.5D * ((int) Math.round(y / GAP) & 1)) * around / n;
                int side = p < around / 2.0D ? 1 : -1;        // frente e depois as costas
                p %= around / 2.0D;
                double a = Math.max(0.0D, p - 2.0D * flat) / deep;
                double nx = side * (p <= 2.0D * flat ? 0.0D : Math.sin(a));
                double nz = side * (p <= 2.0D * flat ? 1.0D : Math.cos(a));
                double x = side * (Math.min(p, 2.0D * flat) - flat) + nx * deep;
                double z = nz * deep;
                double hollow = z > 0.0D ? -0.05D * Math.max(0.0D, 1.0D - x * x / 0.12D - y * y / 0.12D) : 0.0D; // côncava
                add(l, x, y, z + hollow, nx, 0.0D, nz, palmLine(x, y, z) ? CREASE : 0, 0);
            }
        }
        ball(l, 0.27D, -0.27D, 0.09D, 0.19D, 0.3D, 0.14D, 0, 0);   // base gordinha do polegar
        ball(l, -0.3D, -0.25D, 0.07D, 0.15D, 0.32D, 0.12D, 0, 0);  // e o outro lado da palma
        for (int f = 0; f < 5; f++) {
            for (int k = 0; k < 3; k++) {
                double length = f < 4 ? PART[k] * FINGERS[f][2] : THUMB_PART[k];
                double thick = (f < 4 ? FINGERS[f][3] : 0.135D) * (1.0D - 0.07D * k);
                finger(l, length, thick, k, 1 + f * 3 + k);
            }
        }
        return l;
    }

    /** As linhas da palma. */
    private static boolean palmLine(double x, double y, double z) {
        return z > 0.0D && (Math.abs(y - 0.2D - x * 0.22D) < 0.03D && x < 0.3D && x > -0.36D || Math.abs(y - 0.06D + x * 0.2D) < 0.03D && x > -0.32D && x < 0.36D);
    }

    /** Um osso do dedo: tubo mais grosso nas juntas, com uma bolinha na dobra e a ponta redonda. */
    private static void finger(List<Point> l, double length, double thick, int k, int bone) {
        int n = (int) (Math.PI * 2.0D * thick / GAP);
        int rings = Math.max(3, (int) Math.round(length / GAP));
        for (int i = 0; i <= rings; i++) {
            double t = i / (double) rings;
            double r = thick * (1.0D + 0.07D * Math.cos(t * Math.PI * 2.0D));
            for (int q = 0; q < n; q++) {
                double a = (q + (i & 1) * 0.5D) * Math.PI * 2.0D / n;
                double x = Math.cos(a);
                double z = Math.sin(a);
                int color = i == 0 && z > 0.1D ? CREASE : k == 2 && z < -0.65D && t > 0.5D ? GLOW : 0; // dobra e unha
                add(l, x * r, t * length, z * r, x, 0.0D, z, color, bone);
            }
        }
        ball(l, 0.0D, 0.0D, 0.0D, thick * 1.05D, thick * 1.05D, thick * 1.05D, 0, bone);
        if (k == 2) {
            ball(l, 0.0D, length, 0.0D, thick * 1.06D, thick * 1.2D, thick * 1.06D, 1, bone);
        }
    }

    /** Casca de um ovo; "half" 1 = só a metade de cima. */
    private static void ball(List<Point> l, double cx, double cy, double cz, double rx, double ry, double rz, int half, int bone) {
        int n = (int) (4.2D * Math.PI * Math.pow(rx * ry * rz, 2.0D / 3.0D) / (GAP * GAP));
        for (int i = 0; i < n; i++) {
            double ny = 1.0D - 2.0D * (i + 0.5D) / n;
            if (half == 1 && ny < 0.0D) {
                break;
            }
            double ring = Math.sqrt(1.0D - ny * ny);
            double a = i * 2.399963D;
            double nx = Math.cos(a) * ring;
            double nz = Math.sin(a) * ring;
            add(l, cx + nx * rx, cy + ny * ry, cz + nz * rz, nx, ny, nz, half == 1 && nz < -0.55D ? GLOW : 0, bone); // a unha vai até a ponta
        }
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Escreve o osso: origem, lado, comprimento e frente. "f" é uma direção aproximada da frente. */
    private static void bone(double[][] all, int i, double[] at, double[] u, double[] f) {
        double ul = Math.sqrt(u[0] * u[0] + u[1] * u[1] + u[2] * u[2]);
        double ux = u[0] / ul;
        double uy = u[1] / ul;
        double uz = u[2] / ul;
        double rx = uy * f[2] - uz * f[1];
        double ry = uz * f[0] - ux * f[2];
        double rz = ux * f[1] - uy * f[0];
        double rl = Math.max(1.0E-4D, Math.sqrt(rx * rx + ry * ry + rz * rz));
        rx /= rl;
        ry /= rl;
        rz /= rl;
        all[i] = new double[]{at[0], at[1], at[2], rx, ry, rz, ux, uy, uz, ry * uz - rz * uy, rz * ux - rx * uz, rx * uy - ry * ux};
    }

    private static double[] along(double[] at, double[] b, double length) {
        return new double[]{at[0] + b[6] * length, at[1] + b[7] * length, at[2] + b[8] * length};
    }

    private static double[][] pose(double shut) {
        double[][] all = new double[BONES][];
        all[0] = new double[]{0.0D, PALM_Y, PALM_Z, 1.0D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 0.0D, 1.0D};
        for (int i = 0; i < 4; i++) {
            double[] f = FINGERS[i];
            double late = Math.max(0.0D, Math.min(1.0D, shut * 1.3D - i * 0.1D)); // o indicador fecha primeiro
            double side = Math.toRadians(f[4] * (1.0D - 0.75D * late));
            double[] at = {f[0], PALM_Y + f[1], PALM_Z};
            double bend = 0.0D;
            for (int k = 0; k < 3; k++) {
                bend += Math.toRadians(lerp(OPEN[k], SHUT[k], late));
                double c = Math.cos(bend);
                double s = Math.sin(bend);
                bone(all, 1 + i * 3 + k, at, new double[]{Math.sin(side) * c, Math.cos(side) * c, s},
                        new double[]{-Math.sin(side) * s, -Math.cos(side) * s, c});
                at = along(at, all[1 + i * 3 + k], PART[k] * f[2]);
            }
        }
        double[] at = {THUMB[0], PALM_Y + THUMB[1], PALM_Z + THUMB[2]};
        for (int k = 0; k < 3; k++) {
            double[] a = THUMB_OPEN[k];
            double[] b = THUMB_SHUT[k];
            bone(all, 13 + k, at, new double[]{lerp(a[0], b[0], shut), lerp(a[1], b[1], shut), lerp(a[2], b[2], shut)},
                    new double[]{-0.75D, -0.2D, 0.63D});
            at = along(at, all[13 + k], THUMB_PART[k]);
        }
        return all;
    }

    /** "shut": 0 = aberta, 1 = fechada na bola. "time" em ticks, para a energia correr. */
    public static void draw(Skin skin, double shut, double time) {
        double[][] bones = pose(shut);
        int seed = 0;
        for (Point q : HAND) {
            double[] b = bones[q.bone()];
            double nx = b[3] * q.nx() + b[6] * q.ny() + b[9] * q.nz();
            double ny = b[4] * q.nx() + b[7] * q.ny() + b[10] * q.nz();
            double nz = b[5] * q.nx() + b[8] * q.ny() + b[11] * q.nz();
            double x = b[0] + b[3] * q.x() + b[6] * q.y() + b[9] * q.z();
            double y = b[1] + b[4] * q.x() + b[7] * q.y() + b[10] * q.z();
            double z = b[2] + b[5] * q.x() + b[8] * q.y() + b[11] * q.z();
            double wave = 0.12D * Math.sin(y * 7.0D - time * 0.7D); // brilho subindo pela mão
            double lit = 0.46D + 0.3D * ny + 0.14D * nx + wave + (noise(seed) - 0.5D) * 0.16D;
            int color = q.color() == 0 ? mix(DARK, LIGHT, lit) : q.color();
            skin.dot(x, y, z, nx, ny, nz, q.size(), 0xFF000000 | color, seed++);
        }
        for (int i = 0; i < 260; i++) { // braço de energia: sai do pulso e afina para trás e para baixo
            double t = (noise(i) + time * 0.035D) % 1.0D;
            double a = i * 2.399963D + t * 7.0D + time * 0.12D;
            double r = 0.2D * Math.pow(1.0D - t, 0.7D) + 0.02D;
            double y = PALM_Y + WRIST + 0.06D - t * 0.75D;
            double z = PALM_Z - t * t * 2.1D;
            int color = i % 5 == 0 ? GLOW : mix(LIGHT, DARK, t * 0.9D);
            int alpha = (int) (235.0D * Math.min(1.0D, (1.0D - t) * 1.6D));
            skin.dot(Math.cos(a) * r, y, z + Math.sin(a) * r * 0.8D, 0.0D, 0.0D, 0.0D, 0.05D * (1.0D - t * 0.65D), alpha << 24 | color, seed++);
        }
    }

    private MagicHandShape() {}
}
