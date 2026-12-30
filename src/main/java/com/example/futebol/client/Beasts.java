package com.example.futebol.client;

import java.util.ArrayList;
import java.util.List;

/**
 * O leão e a caveira em 3D (v34), feitos de pontinhos como o leopardo de FigureShapes. Só contas.
 * Aqui x é para a direita da figura, y para cima e z para a FRENTE; na hora de desenhar o z é invertido.
 */
public final class Beasts {
    private record Point(double x, double y, double z, double size, int color, int part) {}

    private interface Keep {
        boolean test(double x, double y, double z);
    }

    private static final int FIXED = 0;
    private static final int JAW = 9; // de 1 a 4 são as patas

    private static double noise(int seed) {
        int h = seed * 0x9E3779B9;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    private static int mix(int a, int b, double t) {
        t = Math.max(0.0D, Math.min(1.0D, t));
        int r = (int) ((a >> 16 & 255) * (1.0D - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1.0D - t) + (b >> 8 & 255) * t);
        int c = (int) ((a & 255) * (1.0D - t) + (b & 255) * t);
        return r << 16 | g << 8 | c;
    }

    private static int fade(int rgb, double alpha) {
        return (int) (Math.max(0.0D, Math.min(1.0D, alpha)) * 255.0D) << 24 | rgb;
    }

    /** Casca de um ovo, com os pontos bem espalhados e sombreada: clara em cima e na frente, escura embaixo. */
    private static void egg(List<Point> l, double cx, double cy, double cz, double rx, double ry, double rz, double gap, int dark, int light, int part, Keep keep) {
        double p = 1.6D; // área aproximada de um elipsoide
        double area = 4.0D * Math.PI * Math.pow((Math.pow(rx * ry, p) + Math.pow(rx * rz, p) + Math.pow(ry * rz, p)) / 3.0D, 1.0D / p);
        int n = Math.max(8, (int) (area / (gap * gap)));
        for (int i = 0; i < n; i++) {
            double ny = 1.0D - 2.0D * (i + 0.5D) / n;
            double ring = Math.sqrt(1.0D - ny * ny);
            double a = i * 2.399963D;
            double nx = Math.cos(a) * ring;
            double nz = Math.sin(a) * ring;
            double x = cx + nx * rx;
            double y = cy + ny * ry;
            double z = cz + nz * rz;
            if (keep == null || keep.test(x, y, z)) {
                double lit = 0.5D + 0.38D * ny + 0.16D * nz + (noise(i * 7 + l.size()) - 0.5D) * 0.22D;
                l.add(new Point(x, y, z, gap * 0.68D, mix(dark, light, lit), part));
            }
        }
    }

    /** Dente ou garra: vai de grosso a fino. */
    private static void spike(List<Point> l, double x, double y, double z, double dx, double dy, double dz, double size, int part) {
        for (int i = 0; i <= 6; i++) {
            double t = i / 6.0D;
            l.add(new Point(x + dx * t, y + dy * t, z + dz * t, size * (1.0D - 0.75D * t), mix(0xFFF2DC, 0xFFFFFF, t), part));
        }
    }

    // ----------------------------------------------------------------- leão

    private static final double LEG = 1.0D;                 // altura do quadril
    private static final double[] JAW_LION = {1.43D, 1.2D}; // onde a mandíbula gira: y e z
    private static final int TUFTS = 34;
    private static final int LAYERS = 6;
    private static final List<Point> LION = lionBody();

    private static List<Point> lionBody() {
        List<Point> l = new ArrayList<>();
        int dark = 0x6A0308;
        int light = 0xFF4A30;
        egg(l, 0.0D, 1.08D, 0.38D, 0.36D, 0.42D, 0.5D, 0.056D, dark, light, FIXED, null);   // peito
        egg(l, 0.0D, 1.06D, -0.25D, 0.29D, 0.32D, 0.62D, 0.056D, dark, light, FIXED, null); // barriga
        egg(l, 0.0D, 1.08D, -0.78D, 0.31D, 0.35D, 0.36D, 0.056D, dark, light, FIXED, null); // quadril
        egg(l, 0.0D, 1.46D, 0.84D, 0.47D, 0.52D, 0.36D, 0.06D, 0x300004, 0xA80A14, FIXED, null); // massa da juba
        // cabeça
        egg(l, 0.0D, 1.61D, 1.18D, 0.31D, 0.29D, 0.28D, 0.044D, 0x8E0A0E, 0xFF6A44, FIXED, null);
        egg(l, 0.0D, 1.52D, 1.4D, 0.2D, 0.135D, 0.17D, 0.038D, 0xC02418, 0xFFA07A, FIXED, null); // focinho
        egg(l, 0.0D, 1.6D, 1.55D, 0.065D, 0.04D, 0.035D, 0.03D, 0x120002, 0x3A0408, FIXED, null); // nariz
        egg(l, 0.0D, 1.42D, 1.3D, 0.15D, 0.05D, 0.2D, 0.04D, 0x1C0003, 0x4A0008, FIXED, null);     // céu da boca
        for (int s = -1; s <= 1; s += 2) {
            egg(l, s * 0.135D, 1.745D, 1.37D, 0.1D, 0.035D, 0.07D, 0.034D, 0x3A0004, 0x8E0A0E, FIXED, null); // sobrancelha brava
            egg(l, s * 0.13D, 1.67D, 1.425D, 0.055D, 0.035D, 0.04D, 0.026D, 0xFFD23A, 0xFFFFC8, FIXED, null); // olho aceso
            egg(l, s * 0.27D, 1.88D, 1.02D, 0.1D, 0.11D, 0.05D, 0.042D, 0x7A0508, 0xFF5A3A, FIXED, null); // orelha
            spike(l, s * 0.11D, 1.43D, 1.5D, 0.0D, -0.2D, 0.02D, 0.036D, FIXED); // presas
            for (int i = 0; i < 4; i++) {
                spike(l, s * (0.02D + i * 0.022D), 1.42D, 1.55D - i * 0.008D, 0.0D, -0.05D, 0.0D, 0.018D, FIXED);
            }
            spike(l, s * 0.09D, 1.36D, 1.46D, 0.0D, 0.14D, 0.02D, 0.03D, JAW);
        }
        egg(l, 0.0D, 1.33D, 1.32D, 0.15D, 0.06D, 0.21D, 0.036D, 0x8E0A0E, 0xFF7A54, JAW, null);  // mandíbula
        egg(l, 0.0D, 1.385D, 1.32D, 0.085D, 0.03D, 0.16D, 0.034D, 0xE0506A, 0xFF9AA8, JAW, null); // língua
        egg(l, 0.0D, 1.24D, 1.36D, 0.09D, 0.1D, 0.1D, 0.042D, 0x300004, 0x9A0A12, JAW, null);     // barbicha
        // patas
        for (int leg = 1; leg <= 4; leg++) {
            double x = leg % 2 == 0 ? 0.23D : -0.23D;
            double z = leg <= 2 ? 0.45D : -0.78D;
            egg(l, x, 0.86D, z, 0.15D, 0.32D, 0.19D, 0.054D, dark, light, leg, null);
            egg(l, x, 0.42D, z, 0.095D, 0.36D, 0.105D, 0.05D, dark, 0xF03A28, leg, null);
            egg(l, x, 0.09D, z + 0.07D, 0.14D, 0.09D, 0.18D, 0.045D, 0x8E0A0E, 0xFF7A54, leg, null);
            for (int c = -1; c <= 1; c++) {
                spike(l, x + c * 0.075D, 0.08D, z + 0.22D, 0.0D, -0.05D, 0.1D, 0.026D, leg);
            }
        }
        return l;
    }

    /** phase e run são os mesmos do leopardo: passada e quanto ele está correndo. */
    public static void lion(FigureShapes.Dots d, double phase, double run, double time) {
        double bob = 0.05D * run * Math.sin(phase * 2.0D) + 0.012D * Math.sin(time * 0.1D);
        double open = 0.42D + 0.2D * Math.sin(time * 0.11D); // rugindo
        double shake = 0.012D * Math.sin(time * 1.9D) * Math.max(0.0D, Math.sin(time * 0.11D));
        double sinJ = Math.sin(open);
        double cosJ = Math.cos(open);
        for (Point q : LION) {
            double x = q.x();
            double y = q.y();
            double z = q.z();
            if (q.part() == JAW) {
                double dy = y - JAW_LION[0];
                double dz = z - JAW_LION[1];
                y = JAW_LION[0] + dy * cosJ - dz * sinJ;
                z = JAW_LION[1] + dz * cosJ + dy * sinJ;
            } else if (q.part() != FIXED) {
                double pace = phase + (q.part() == 1 ? 0.0D : q.part() == 2 ? 0.6D : q.part() == 3 ? 3.4D : 4.0D);
                double hip = q.part() <= 2 ? 0.45D : -0.78D;
                double down = LEG - y;
                double swing = run * 0.75D * Math.sin(pace);
                double knee = Math.max(0.0D, down - 0.5D) * run * (0.5D + 0.5D * Math.cos(pace));
                double deep = z - hip;
                z = hip + deep * Math.cos(swing) + down * Math.sin(swing) - knee;
                y = LEG - down * Math.cos(swing) + deep * Math.sin(swing) + knee * 0.45D;
            }
            d.dot(x + (z > 1.0D ? shake : 0.0D), y + bob, -z, q.size(), 0xFF000000 | q.color(), 0.0D);
        }
        mane(d, bob, run, time);
        for (int i = 0; i <= 26; i++) { // cauda com o tufo na ponta
            double t = i / 26.0D;
            double x = 0.32D * t * Math.sin(time * 0.14D + t * 3.0D);
            double y = 1.18D - 0.55D * Math.sin(t * Math.PI * 0.75D) + 0.75D * t * t;
            d.dot(x, y + bob, 1.08D + t * 0.95D, 0.055D - 0.02D * t, 0xFF000000 | mix(0xE02A1C, 0x8E0A0E, t), 0.0D);
            if (i > 20) {
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3.0D;
                    d.dot(x + Math.cos(a) * 0.05D, y + bob + Math.sin(a) * 0.05D, 1.08D + t * 0.95D, 0.045D, 0xFF3A0006, 0.0D);
                }
            }
        }
    }

    /** Mechas em camadas em volta da cabeça e, por fora, as pontas pretas que se retorcem como no desenho. */
    private static void mane(FigureShapes.Dots d, double bob, double run, double time) {
        for (int layer = 0; layer < LAYERS; layer++) {
            for (int i = 0; i < TUFTS; i++) {
                int seed = layer * 100 + i;
                double a = (i + layer * 0.5D) * Math.PI * 2.0D / TUFTS;
                double root = 0.25D + layer * 0.045D;
                double length = (0.3D + 0.2D * noise(seed)) * (Math.sin(a) < -0.3D ? 1.25D : 1.0D); // mais comprida embaixo
                double z = 1.17D - layer * 0.12D;
                for (int k = 0; k < 11; k++) {
                    double t = k / 10.0D;
                    double wave = 0.05D * t * Math.sin(time * 0.2D + seed + t * 3.0D);
                    double r = root + length * t;
                    int color = mix(layer < 2 ? 0xF03A1E : 0xB80E16, 0x240003, t * (0.75D + 0.25D * noise(seed + 7)));
                    d.dot(Math.cos(a + wave) * r, 1.57D - layer * 0.02D + Math.sin(a + wave) * r + bob,
                            -(z + 0.1D * (1.0D - t) - t * t * (0.24D + 0.2D * run)), 0.055D * (1.0D - 0.55D * t), 0xFF000000 | color, 0.0D);
                }
            }
        }
        for (int i = 0; i < 26; i++) { // raios soltos da juba
            double a = i * Math.PI * 2.0D / 26.0D + 0.1D * Math.sin(time * 0.05D + i);
            double length = 0.45D + 0.45D * noise(i + 40);
            for (int k = 0; k < 34; k++) {
                double t = k / 33.0D;
                double bend = 0.16D * t * Math.sin(k * 0.45D + i * 2.0D + time * 0.12D);
                double r = 0.62D + length * t;
                d.dot(Math.cos(a) * r - Math.sin(a) * bend, 1.52D + Math.sin(a) * r + Math.cos(a) * bend + bob,
                        -(0.72D - t * 0.55D), 0.04D * (1.0D - 0.6D * t), 0xFF000000 | mix(0x9A0A12, 0x1A0002, t * 1.3D), 0.0D);
            }
        }
        for (int i = 0; i < 30; i++) { // fagulhas vermelhas
            double t = (time * (0.02D + 0.02D * noise(i + 70)) + noise(i)) % 1.0D;
            d.dot((noise(i + 300) - 0.5D) * 1.5D, 0.5D + noise(i + 500) * 1.4D + t * 0.7D, -(1.1D - noise(i + 700) * 2.0D) + t * 0.5D,
                    0.05D * (1.0D - t) + 0.012D, fade(i % 3 == 0 ? 0xFFA040 : 0xFF2018, 0.85D * (1.0D - t)), 0.0D);
        }
    }

    // --------------------------------------------------------------- caveira

    private static final double[] JAW_SKULL = {-0.2D, 0.02D};
    private static final List<Point> SKULL = skullBones();

    private static boolean socket(double x, double y, double z) {
        double dx = (Math.abs(x) - 0.17D) / 0.135D;
        double dy = (y - 0.0D) / 0.13D;
        return z > 0.0D && dx * dx + dy * dy < 1.0D;
    }

    private static boolean nose(double x, double y, double z) {
        return z > 0.0D && y < -0.08D && y > -0.25D && Math.abs(x) < 0.02D + (-0.08D - y) * 0.38D;
    }

    private static List<Point> skullBones() {
        List<Point> l = new ArrayList<>();
        int dark = 0x5E8096;
        int light = 0xFFFFFF;
        Keep holes = (x, y, z) -> !socket(x, y, z) && !nose(x, y, z);
        egg(l, 0.0D, 0.16D, -0.08D, 0.42D, 0.42D, 0.5D, 0.038D, dark, light, FIXED, (x, y, z) -> holes.test(x, y, z) && !(y < -0.12D && z > -0.1D));
        egg(l, 0.0D, -0.17D, 0.17D, 0.25D, 0.2D, 0.25D, 0.034D, dark, light, FIXED, holes); // rosto
        for (int s = -1; s <= 1; s += 2) {
            egg(l, s * 0.29D, -0.1D, 0.2D, 0.085D, 0.055D, 0.16D, 0.032D, dark, light, FIXED, holes); // maçã do rosto
            for (int i = 0; i < 26; i++) { // beirada do olho, saltada
                double a = i * Math.PI * 2.0D / 26.0D;
                double x = s * 0.17D + Math.cos(a) * 0.145D;
                double y = Math.sin(a) * 0.14D;
                double z = 0.39D - Math.abs(x) * 0.35D + (Math.sin(a) > 0.2D ? 0.03D : 0.0D);
                l.add(new Point(x, y, z, 0.03D, mix(0xB8D0DC, light, 0.5D + 0.5D * Math.sin(a)), FIXED));
            }
            egg(l, s * 0.165D, 0.0D, 0.14D, 0.15D, 0.145D, 0.1D, 0.036D, 0x02060E, 0x0A1A30, FIXED, null); // fundo do olho
            for (int i = 0; i <= 8; i++) { // lateral da mandíbula, até a articulação
                double t = i / 8.0D;
                for (int k = 0; k < 4; k++) {
                    l.add(new Point(s * (0.29D - 0.02D * t), -0.2D - t * 0.3D, -0.02D + k * 0.035D + t * 0.05D, 0.027D, mix(0x86A6B8, light, 0.35D + k * 0.18D), JAW));
                }
            }
        }
        egg(l, 0.0D, -0.16D, 0.24D, 0.09D, 0.1D, 0.06D, 0.034D, 0x02060E, 0x0A1A30, FIXED, null); // fundo do nariz
        egg(l, 0.0D, -0.36D, 0.06D, 0.2D, 0.06D, 0.2D, 0.04D, 0x02060E, 0x0A1A30, FIXED, null);   // boca por dentro
        for (int i = -5; i <= 5; i++) { // dentes em arco, com um vão escuro entre eles
            double a = i * 0.25D;
            double fang = Math.abs(i) == 3 ? 1.6D : 1.0D;
            for (int k = 0; k < 5; k++) {
                double w = 0.03D * (k == 4 ? 0.7D : 1.0D);
                l.add(new Point(Math.sin(a) * 0.235D, -0.33D - k * 0.023D * fang, 0.1D + Math.cos(a) * 0.29D, w, mix(0xE8E2CC, light, 1.0D - k * 0.12D), FIXED));
                l.add(new Point(Math.sin(a) * 0.225D, -0.46D + k * 0.02D, 0.1D + Math.cos(a) * 0.27D, w * 0.95D, mix(0xE8E2CC, light, 1.0D - k * 0.12D), JAW));
            }
        }
        for (int i = 0; i <= 44; i++) { // osso da mandíbula, em ferradura
            double a = (i / 44.0D - 0.5D) * Math.PI * 1.15D;
            for (int k = 0; k < 6; k++) {
                double r = 1.0D + 0.03D * Math.sin(k * 0.6D);
                l.add(new Point(Math.sin(a) * 0.265D * r, -0.48D - k * 0.028D, 0.08D + Math.cos(a) * 0.3D * r, 0.028D, mix(light, dark, k / 6.0D + 0.25D * Math.abs(a) / 1.8D), JAW));
            }
        }
        for (int side = -1; side <= 1; side += 2) { // rachaduras acesas no crânio
            double y = 0.3D;
            for (int i = 0; i < 26; i++) {
                double z = 0.3D - i * 0.024D;
                y += (noise(i / 3 + 20 + side) - 0.5D) * 0.045D;
                double inside = 1.0D - Math.pow((y - 0.16D) / 0.42D, 2.0D) - Math.pow((z + 0.08D) / 0.5D, 2.0D);
                l.add(new Point(side * 0.432D * Math.sqrt(Math.max(0.0D, inside)), y, z, 0.02D, i % 4 == 0 ? 0xE8FFFF : 0x30D8FF, FIXED));
            }
        }
        return l;
    }

    /** O meio da cabeça da caveira fica em (0, up, back) e ela olha em volta devagar. */
    public static void skull(FigureShapes.Dots d, double up, double back, double scale, double time) {
        double turn = 0.4D * Math.sin(time * 0.045D);
        double sin = Math.sin(turn);
        double cos = Math.cos(turn);
        double open = 0.5D + 0.16D * Math.sin(time * 0.13D);
        double sinJ = Math.sin(open);
        double cosJ = Math.cos(open);
        double middle = up + 0.06D * Math.sin(time * 0.08D);
        for (Point q : SKULL) {
            double y = q.y();
            double z = q.z();
            if (q.part() == JAW) {
                double dy = y - JAW_SKULL[0];
                double dz = z - JAW_SKULL[1];
                y = JAW_SKULL[0] + dy * cosJ - dz * sinJ;
                z = JAW_SKULL[1] + dz * cosJ + dy * sinJ + open * 0.24D; // desce e avança, para a boca abrir de verdade
                y -= open * 0.12D;
            }
            place(d, q.x(), y, z, sin, cos, middle, back, scale, q.size(), 0xFF000000 | q.color());
        }
        double pulse = 0.85D + 0.15D * Math.sin(time * 0.3D);
        for (int s = -1; s <= 1; s += 2) { // olhos: brasa azul, com a chama escapando para trás e para cima
            place(d, s * 0.17D, 0.0D, 0.27D, sin, cos, middle, back, scale, 0.085D * pulse, 0xFF1890FF);
            place(d, s * 0.17D, 0.0D, 0.33D, sin, cos, middle, back, scale, 0.055D * pulse, 0xFF60F0FF);
            place(d, s * 0.17D, 0.0D, 0.37D, sin, cos, middle, back, scale, 0.028D * pulse, 0xFFFFFFFF);
            for (int i = 0; i < 12; i++) {
                double t = (time * 0.05D + i / 12.0D) % 1.0D;
                place(d, s * (0.19D + t * 0.14D) + 0.02D * Math.sin(time * 0.4D + i), t * 0.3D, 0.4D - t * 0.3D, sin, cos, middle, back, scale,
                        0.045D * (1.0D - t) + 0.008D, fade(i % 3 == 0 ? 0xB0FFFF : 0x20A8FF, 0.9D * (1.0D - t)));
            }
        }
        for (int i = 0; i < 36; i++) { // energia saindo da boca
            double t = (time * (0.03D + 0.02D * noise(i + 9)) + noise(i)) % 1.0D;
            double a = noise(i + 60) * Math.PI * 2.0D;
            place(d, Math.cos(a) * 0.15D * (0.4D + t), -0.44D + Math.sin(a) * 0.08D * (0.4D + t) - t * 0.06D, 0.18D + t * 0.5D, sin, cos, middle, back, scale,
                    0.05D * (1.0D - t) + 0.012D, fade(i % 4 == 0 ? 0xFFFFFF : i % 2 == 0 ? 0x40E0FF : 0x1070F0, 0.9D * (1.0D - t)));
        }
        for (int i = 0; i < 90; i++) { // sombra escura e azul se desfazendo atrás
            double t = (time * (0.018D + 0.015D * noise(i + 100)) + noise(i + 200)) % 1.0D;
            double a = noise(i + 300) * Math.PI * 2.0D;
            double r = 0.34D + 0.12D * noise(i + 400);
            place(d, Math.cos(a) * r, 0.1D + Math.sin(a) * r + t * 0.12D, -0.35D - t * 0.8D, sin, cos, middle, back, scale,
                    0.045D * (1.0D - t) + 0.01D, fade(i % 5 == 0 ? 0x2090FF : i % 5 == 1 ? 0x20C8D8 : 0x0A1020, 0.85D * (1.0D - t)));
        }
    }

    private static void place(FigureShapes.Dots d, double x, double y, double z, double sin, double cos, double up, double back, double scale, double size, int argb) {
        d.dot((x * cos + z * sin) * scale, up + y * scale, back - (z * cos - x * sin) * scale, size * scale, argb, 0.0D);
    }

    private Beasts() {}
}
