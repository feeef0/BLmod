package com.example.futebol;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A cobra gigante da ULT: a forma dela, em pontos coloridos, e a fila do que o cliente ainda vai desenhar. Sem imports de cliente. */
public final class CobraFx {
    public static final int GREEN = 0;
    public static final int DARK = 1;
    public static final int BROWN = 2;
    public static final int EYE = 3;
    public static final int WHITE = 4;
    public static final int MOUTH = 5;

    public static final int TICKS = 8;           // ela sai do chão e se enrola em 8 ticks
    private static final int RINGS = 90;         // anéis do corpo, da cauda até o pescoço
    private static final int DOTS = 7;           // pontos em cada anel
    private static final double TURNS = 1.9D;
    private static final double COIL = 0.72D;    // quanto do corpo está enrolado; o resto é o bote

    public record Strike(Vec3 feet, Vec3 aim) {}

    public record Dot(Vec3 at, int color) {}

    private static final List<Strike> QUEUE = new ArrayList<>();

    public static void add(Strike strike) {
        if (QUEUE.size() < 16) {
            QUEUE.add(strike);
        }
    }

    public static List<Strike> take() {
        if (QUEUE.isEmpty()) {
            return List.of();
        }
        List<Strike> all = List.copyOf(QUEUE);
        QUEUE.clear();
        return all;
    }

    /** Meio do corpo: s = 0 na ponta da cauda, 1 no pescoço. "f" é a direção do bote no chão. */
    private static Vec3 spine(Vec3 f, double s) {
        double end = Math.atan2(f.z, f.x) - 0.9D; // a última volta termina saindo para a frente
        double c = Math.min(s / COIL, 1.0D);
        double turn = end - (1.0D - c) * TURNS * Math.PI * 2.0D;
        double r = 1.15D + 0.35D * (1.0D - c);
        Vec3 coil = new Vec3(Math.cos(turn) * r, -0.35D + c * 2.2D, Math.sin(turn) * r);
        if (s <= COIL) {
            return coil;
        }
        double t = (s - COIL) / (1.0D - COIL); // do lado do corpo até a cabeça, lá na frente
        Vec3 tangent = new Vec3(-Math.sin(end), 0.35D, Math.cos(end));
        Vec3 control = coil.add(tangent.scale(1.0D));
        Vec3 head = f.scale(2.6D).add(0.0D, 1.7D, 0.0D);
        double u = 1.0D - t;
        return coil.scale(u * u).add(control.scale(2.0D * u * t)).add(head.scale(t * t));
    }

    /** Os pontos que aparecem neste tick (0 a TICKS - 1). No último vem a cabeça, de boca aberta. */
    public static List<Dot> dots(Strike strike, int tick) {
        Vec3 aim = strike.aim();
        Vec3 flat = new Vec3(aim.x, 0.0D, aim.z);
        Vec3 f = flat.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : flat.normalize();
        List<Dot> dots = new ArrayList<>();
        for (int i = RINGS * tick / TICKS; i < RINGS * (tick + 1) / TICKS; i++) {
            double s = i / (RINGS - 1.0D);
            Vec3 at = spine(f, s);
            Vec3 way = spine(f, Math.min(1.0D, s + 0.01D)).subtract(spine(f, Math.max(0.0D, s - 0.01D))).normalize();
            Vec3 side = new Vec3(-way.z, 0.0D, way.x).normalize();
            Vec3 top = side.cross(way);
            top = top.y < 0.0D ? top.scale(-1.0D) : top;
            double thick = 0.06D + 0.26D * Math.min(1.0D, s * 2.2D);
            for (int k = 0; k < DOTS; k++) {
                double a = Math.PI * 2.0D * k / DOTS + Math.PI / 2.0D; // o ponto 0 fica nas costas
                Vec3 q = at.add(side.scale(Math.cos(a) * thick)).add(top.scale(Math.sin(a) * thick));
                int back = Math.min(k, DOTS - k);              // 0 nas costas, 3 na barriga
                int diamond = Math.abs(i % 10 - 5);            // losangos marrons com a borda escura
                int color = back + diamond <= 2 ? BROWN : back + diamond == 3 ? DARK : GREEN;
                dots.add(new Dot(strike.feet().add(q), color));
            }
        }
        if (tick == TICKS - 1) {
            head(strike.feet().add(spine(f, 1.0D)), f, dots);
        }
        return dots;
    }

    private static void head(Vec3 at, Vec3 f, List<Dot> dots) {
        Vec3 side = new Vec3(-f.z, 0.0D, f.x);
        for (int jaw = 1; jaw >= -1; jaw -= 2) { // em cima e embaixo, abertas
            for (int i = 0; i <= 6; i++) {
                double t = i / 6.0D;
                double wide = 0.42D * (1.0D - t * 0.55D);
                double open = jaw > 0 ? 0.2D + t * 0.42D : -0.16D - t * 0.5D;
                for (int k = -3; k <= 3; k++) {
                    double x = k / 3.0D;
                    double arch = (1.0D - x * x) * 0.16D * jaw;
                    Vec3 q = at.add(f.scale(t * 0.95D)).add(side.scale(x * wide)).add(0.0D, open + arch, 0.0D);
                    dots.add(new Dot(q, Math.abs(k) == 3 ? DARK : jaw > 0 && k == 0 && i < 4 ? BROWN : GREEN));
                    if (Math.abs(k) < 3 && i > 0) { // céu da boca
                        dots.add(new Dot(q.add(0.0D, -0.12D * jaw, 0.0D), MOUTH));
                    }
                }
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) { // presas
                dots.add(new Dot(at.add(f.scale(0.85D)).add(side.scale(s * 0.17D)).add(0.0D, 0.5D - i * 0.08D, 0.0D), WHITE));
                if (i < 2) {
                    dots.add(new Dot(at.add(f.scale(0.85D)).add(side.scale(s * 0.13D)).add(0.0D, -0.55D + i * 0.08D, 0.0D), WHITE));
                }
            }
            for (int i = 0; i < 3; i++) { // olhos e as pontas da língua
                dots.add(new Dot(at.add(f.scale(0.25D + i * 0.06D)).add(side.scale(s * 0.36D)).add(0.0D, 0.42D, 0.0D), EYE));
                dots.add(new Dot(at.add(f.scale(1.25D + i * 0.08D)).add(side.scale(s * i * 0.07D)).add(0.0D, -0.05D, 0.0D), MOUTH));
            }
        }
        for (int i = 0; i < 9; i++) { // língua
            dots.add(new Dot(at.add(f.scale(0.4D + i * 0.1D)).add(0.0D, -0.1D + 0.05D * Math.sin(i), 0.0D), MOUTH));
        }
    }

    private CobraFx() {}
}
