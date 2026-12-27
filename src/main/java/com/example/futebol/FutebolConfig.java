package com.example.futebol;

import net.minecraftforge.common.ForgeConfigSpec;

/** Valores ajustáveis (config/futebol-common.toml). Tempos em ticks (20 = 1 segundo) salvo quando disser segundos. */
public final class FutebolConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue DASH_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue DASH_SPEED;
    public static final ForgeConfigSpec.DoubleValue KICK_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue KICK_MAX_SPEED;
    public static final ForgeConfigSpec.IntValue CHARGE_FULL_TICKS;
    public static final ForgeConfigSpec.DoubleValue KICK_REACH;
    public static final ForgeConfigSpec.IntValue TACKLE_COOLDOWN;
    public static final ForgeConfigSpec.IntValue SLIDE_TICKS;
    public static final ForgeConfigSpec.DoubleValue SLIDE_SPEED;
    public static final ForgeConfigSpec.DoubleValue LUNGE_SPEED;

    public static final ForgeConfigSpec.DoubleValue BALL_SPEED_SCALE;
    public static final ForgeConfigSpec.DoubleValue BALL_GROUND_FRICTION;
    public static final ForgeConfigSpec.DoubleValue BALL_AIR_DRAG;
    public static final ForgeConfigSpec.DoubleValue CATCH_RADIUS;
    public static final ForgeConfigSpec.DoubleValue CONTROL_MAX_SPEED;
    public static final ForgeConfigSpec.IntValue DIVE_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue DIVE_SPEED;
    public static final ForgeConfigSpec.DoubleValue DIVE_LIFT;
    public static final ForgeConfigSpec.IntValue DIVE_TICKS;
    public static final ForgeConfigSpec.DoubleValue DIVE_CATCH_RADIUS;
    public static final ForgeConfigSpec.BooleanValue CAMERA_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CAMERA_BACK;
    public static final ForgeConfigSpec.DoubleValue CAMERA_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue CAMERA_PITCH;

    public static final ForgeConfigSpec.IntValue KICKS_COBRA;
    public static final ForgeConfigSpec.IntValue KICKS_CHAMELEON;
    public static final ForgeConfigSpec.IntValue KICKS_DESTROYER;
    public static final ForgeConfigSpec.IntValue KICKS_LION;
    public static final ForgeConfigSpec.DoubleValue COBRA_RADIUS;
    public static final ForgeConfigSpec.IntValue COBRA_BLIND_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SPEED_LEVEL;
    public static final ForgeConfigSpec.DoubleValue LION_SPEED;
    public static final ForgeConfigSpec.DoubleValue LION_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue LION_FIRE;
    public static final ForgeConfigSpec.IntValue LION_ARMED_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Movimentos (só funcionam com as chuteiras)").push("movimentos");
        DASH_COOLDOWN = b.comment("Recarga do dash (ticks)").defineInRange("dashCooldown", 25, 0, 1200);
        DASH_SPEED = b.comment("Força do dash").defineInRange("dashSpeed", 0.95D, 0.1D, 4.0D);
        KICK_MIN_SPEED = b.comment("Velocidade do chute sem carregar").defineInRange("kickMinSpeed", 0.7D, 0.1D, 6.0D);
        KICK_MAX_SPEED = b.comment("Velocidade do chute totalmente carregado").defineInRange("kickMaxSpeed", 2.6D, 0.1D, 6.0D);
        CHARGE_FULL_TICKS = b.comment("Ticks segurando o botão para carga total").defineInRange("chargeFullTicks", 30, 5, 200);
        KICK_REACH = b.comment("Alcance (blocos) para chutar/passar a bola").defineInRange("kickReach", 3.3D, 1.0D, 8.0D);
        TACKLE_COOLDOWN = b.comment("Recarga do carrinho/investida (ticks)").defineInRange("tackleCooldown", 30, 0, 1200);
        SLIDE_TICKS = b.comment("Duração do carrinho (ticks)").defineInRange("slideTicks", 12, 4, 60);
        SLIDE_SPEED = b.comment("Impulso do carrinho").defineInRange("slideSpeed", 1.35D, 0.1D, 4.0D);
        LUNGE_SPEED = b.comment("Impulso da investida").defineInRange("lungeSpeed", 0.8D, 0.1D, 4.0D);
        b.pop();

        b.comment("Domínio de bola, goleiro e câmera").push("jogo");
        BALL_SPEED_SCALE = b.comment("Multiplicador da velocidade de todos os chutes e passes (1.0 = valor original)")
                .defineInRange("ballSpeedScale", 0.8D, 0.2D, 2.0D);
        BALL_GROUND_FRICTION = b.comment("Atrito da bola rolando no chão (menor = para mais rápido; 0.94 era 'gelo')")
                .defineInRange("ballGroundFriction", 0.86D, 0.5D, 0.999D);
        BALL_AIR_DRAG = b.comment("Resistência do ar (menor = a bola perde velocidade mais rápido)")
                .defineInRange("ballAirDrag", 0.985D, 0.8D, 1.0D);
        CONTROL_MAX_SPEED = b.comment("Velocidade máxima da bola para o jogador conseguir dominá-la ao passar por cima")
                .defineInRange("controlMaxSpeed", 2.0D, 0.3D, 6.0D);
        CATCH_RADIUS = b.comment("Distância (blocos) em que o goleiro de luvas pega a bola")
                .defineInRange("catchRadius", 1.6D, 0.5D, 5.0D);
        DIVE_COOLDOWN = b.comment("Recarga do salto longo do goleiro (ticks)").defineInRange("diveCooldown", 60, 0, 1200);
        DIVE_SPEED = b.comment("Força do salto longo").defineInRange("diveSpeed", 1.25D, 0.2D, 4.0D);
        DIVE_LIFT = b.comment("Altura do salto longo").defineInRange("diveLift", 0.32D, 0.0D, 1.5D);
        DIVE_TICKS = b.comment("Duração do salto longo (ticks)").defineInRange("diveTicks", 16, 6, 60);
        DIVE_CATCH_RADIUS = b.comment("Alcance de defesa durante o salto longo (blocos)")
                .defineInRange("diveCatchRadius", 3.0D, 1.0D, 6.0D);
        CAMERA_ENABLED = b.comment("Câmera em terceira pessoa estilo Rematch enquanto estiver de chuteiras")
                .define("cameraEnabled", true);
        CAMERA_BACK = b.comment("Distância da câmera atrás do jogador").defineInRange("cameraBack", 4.6D, 1.0D, 12.0D);
        CAMERA_HEIGHT = b.comment("Altura da câmera acima da cabeça do jogador").defineInRange("cameraHeight", 2.6D, 0.0D, 10.0D);
        CAMERA_PITCH = b.comment("Inclinação base da câmera para baixo (graus)").defineInRange("cameraPitch", 27.0D, 0.0D, 80.0D);
        b.pop();

        b.comment("Skills de ULT").push("skills");
        KICKS_COBRA = b.comment("Chutes para carregar a ULT da Cobra").defineInRange("kicksCobra", 6, 1, 100);
        KICKS_CHAMELEON = b.comment("Chutes para carregar a ULT do Camaleão").defineInRange("kicksChameleon", 6, 1, 100);
        KICKS_DESTROYER = b.comment("Chutes para carregar a ULT do Destruidor (demora mais)").defineInRange("kicksDestroyer", 14, 1, 100);
        KICKS_LION = b.comment("Chutes para carregar a ULT do Leão").defineInRange("kicksLion", 10, 1, 100);
        COBRA_RADIUS = b.comment("Raio (blocos) em que a Cobra rouba a bola").defineInRange("cobraRadius", 3.0D, 1.0D, 15.0D);
        COBRA_BLIND_SECONDS = b.comment("Segundos de cegueira do adversário").defineInRange("cobraBlindSeconds", 6, 1, 60);
        DESTROYER_SECONDS = b.comment("Duração do Destruidor (segundos)").defineInRange("destroyerSeconds", 15, 1, 120);
        DESTROYER_SPEED_LEVEL = b.comment("Nível de Velocidade do Destruidor (1 = Velocidade I)").defineInRange("destroyerSpeedLevel", 2, 1, 5);
        LION_SPEED = b.comment("Velocidade do chute do Leão").defineInRange("lionSpeed", 4.0D, 1.0D, 8.0D);
        LION_DAMAGE = b.comment("Dano do chute do Leão (2 = 1 coração)").defineInRange("lionDamage", 10.0D, 0.0D, 100.0D);
        LION_FIRE = b.comment("O chute do Leão acende fogo no chão por onde passa?").define("lionFire", true);
        LION_ARMED_SECONDS = b.comment("Tempo para dar o chute do Leão depois de ativar (segundos)").defineInRange("lionArmedSeconds", 15, 1, 120);
        b.pop();

        SPEC = b.build();
    }

    private FutebolConfig() {}
}
