package com.example.futebol;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Monstro dos Dribles, no cliente de quem está no fluxo: aliados que brilham e o monstro. Sem imports de cliente. */
public final class ClientDribblerData {
    private static final int EXPIRE = 40;    // o servidor repete a cada 5 ticks: parou de chegar, apaga
    public static final int KICK_TICKS = 10;

    public static int[] allies = new int[0];
    @Nullable public static Vec3 monster;
    public static float kickYaw;
    public static int kick;                  // ticks que faltam da animação do chute
    private static int left;

    public static void set(boolean on, int[] glowing, @Nullable Vec3 at, float yaw) {
        if (!on) {
            clear();
            return;
        }
        allies = glowing;
        if (at == null || !at.equals(monster)) {
            kick = 0;
        }
        monster = at;
        if (Float.isFinite(yaw)) {
            kickYaw = yaw;
            kick = KICK_TICKS;
        }
        left = EXPIRE;
    }

    public static void clear() {
        allies = new int[0];
        monster = null;
        kick = 0;
        left = 0;
    }

    /** Um tick do cliente. */
    public static void tick() {
        if (left > 0 && --left == 0) {
            clear();
        }
        if (kick > 0) {
            kick--;
        }
    }

    /** Partes do corpo: centro para o lado, meia largura, base, topo, meia fundura e quantos pontos por tick. */
    private static final double[][] BODY = {
            {0.0D, 0.22D, 1.42D, 1.86D, 0.22D, 13},  // cabeça
            {0.0D, 0.2D, 0.72D, 1.38D, 0.1D, 18},    // tronco
            {-0.37D, 0.08D, 0.7D, 1.38D, 0.08D, 8},  // braços
            {0.37D, 0.08D, 0.7D, 1.38D, 0.08D, 8},
            {-0.13D, 0.08D, 0.03D, 0.7D, 0.08D, 9},  // pernas (a segunda é a direita, que chuta)
            {0.13D, 0.08D, 0.03D, 0.7D, 0.08D, 9}};

    public static int parts() {
        return BODY.length;
    }

    public static int points(int part) {
        return (int) BODY[part][5];
    }

    /** Ponto sorteado dentro da parte do corpo: x para a direita dele, y para cima, z para a frente. swing: 0 a 1 no chute. */
    public static Vec3 point(int part, RandomSource random, double swing) {
        double[] b = BODY[part];
        double x = b[0] + (random.nextDouble() * 2.0D - 1.0D) * b[1];
        double y = b[2] + random.nextDouble() * (b[3] - b[2]);
        double z = (random.nextDouble() * 2.0D - 1.0D) * b[4];
        if (part == BODY.length - 1 && swing > 0.0D) {
            double down = b[3] - y;
            y = b[3] - down * Math.cos(swing * 1.3D);
            z += down * Math.sin(swing * 1.3D);
        }
        return new Vec3(x, y, z);
    }

    private ClientDribblerData() {}
}