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
    public static final ForgeConfigSpec.DoubleValue BALL_CURVE;
    public static final ForgeConfigSpec.DoubleValue LOB_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue LOB_MAX_SPEED;
    public static final ForgeConfigSpec.DoubleValue LOB_ANGLE;
    public static final ForgeConfigSpec.IntValue TACKLE_COOLDOWN;
    public static final ForgeConfigSpec.IntValue SLIDE_TICKS;
    public static final ForgeConfigSpec.DoubleValue SLIDE_SPEED;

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

    public static final ForgeConfigSpec.IntValue KICKS_COBRA;
    public static final ForgeConfigSpec.IntValue KICKS_CHAMELEON;
    public static final ForgeConfigSpec.IntValue KICKS_DESTROYER;
    public static final ForgeConfigSpec.IntValue KICKS_LION;
    public static final ForgeConfigSpec.IntValue KICKS_LEOPARD;
    public static final ForgeConfigSpec.IntValue KICKS_STREET;
    public static final ForgeConfigSpec.IntValue LEOPARD_SECONDS;
    public static final ForgeConfigSpec.IntValue LEOPARD_SLOW_SECONDS;
    public static final ForgeConfigSpec.IntValue STREET_SECONDS;
    public static final ForgeConfigSpec.DoubleValue COBRA_RADIUS;
    public static final ForgeConfigSpec.IntValue COBRA_BLIND_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SPEED_LEVEL;
    public static final ForgeConfigSpec.DoubleValue LION_SPEED;
    public static final ForgeConfigSpec.DoubleValue LION_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue LEOPARD_KICK_BOOST;
    public static final ForgeConfigSpec.IntValue LION_ARMED_SECONDS;

    public static final ForgeConfigSpec.IntValue KICKS_EMPEROR;
    public static final ForgeConfigSpec.IntValue KICKS_SHARK;
    public static final ForgeConfigSpec.IntValue KICKS_CROW;
    public static final ForgeConfigSpec.IntValue KICKS_DRAGON;
    public static final ForgeConfigSpec.DoubleValue EMPEROR_SPEED;
    public static final ForgeConfigSpec.IntValue SHARK_BUFF_SECONDS;
    public static final ForgeConfigSpec.DoubleValue CROW_RANGE;
    public static final ForgeConfigSpec.DoubleValue DRAGON_RANGE;
    public static final ForgeConfigSpec.DoubleValue DRAGON_SPEED;
    public static final ForgeConfigSpec.IntValue ARMED_SECONDS;

    public static final ForgeConfigSpec.IntValue KICKS_NINJA;
    public static final ForgeConfigSpec.IntValue KICKS_BELO;
    public static final ForgeConfigSpec.IntValue KICKS_MONK;
    public static final ForgeConfigSpec.IntValue KICKS_GOTHAM;
    public static final ForgeConfigSpec.DoubleValue ROOK_SPEED;
    public static final ForgeConfigSpec.IntValue ROOK_MAX_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Movimentos (só funcionam com as chuteiras)").push("movimentos");
        DASH_COOLDOWN = b.comment("Recarga do dash (ticks)").defineInRange("dashRecharge", 80, 0, 1200);
        DASH_SPEED = b.comment("Força do dash").defineInRange("dashSpeed", 0.95D, 0.1D, 4.0D);
        KICK_MIN_SPEED = b.comment("Velocidade do chute sem carregar").defineInRange("kickMinSpeed", 0.7D, 0.1D, 6.0D);
        KICK_MAX_SPEED = b.comment("Velocidade do chute totalmente carregado").defineInRange("kickMaxSpeed", 2.6D, 0.1D, 6.0D);
        CHARGE_FULL_TICKS = b.comment("Ticks segurando o botão para carga total").defineInRange("chargeFullTicks", 30, 5, 200);
        KICK_REACH = b.comment("Distância máxima até a bola para chutar/passar (praticamente encostado)").defineInRange("kickContactReach", 1.3D, 0.8D, 8.0D);
        BALL_CURVE = b.comment("Força do efeito (curva) na bola").defineInRange("ballCurve", 0.025D, 0.0D, 0.1D);
        LOB_MIN_SPEED = b.comment("Força do chute por cima sem carregar").defineInRange("lobMinSpeed", 0.9D, 0.1D, 6.0D);
        LOB_MAX_SPEED = b.comment("Força do chute por cima totalmente carregado").defineInRange("lobMaxSpeed", 1.4D, 0.1D, 6.0D);
        LOB_ANGLE = b.comment("Ângulo do chute por cima (graus)").defineInRange("lobAngle", 50.0D, 20.0D, 75.0D);
        TACKLE_COOLDOWN = b.comment("Recarga do carrinho (ticks)").defineInRange("slideCooldown", 60, 0, 1200);
        SLIDE_TICKS = b.comment("Duração do carrinho (ticks)").defineInRange("slideTicks", 12, 4, 60);
        SLIDE_SPEED = b.comment("Impulso do carrinho").defineInRange("slideSpeed", 1.35D, 0.1D, 4.0D);
        b.pop();

        b.comment("Domínio de bola, goleiro").push("jogo");
        BALL_SPEED_SCALE = b.comment("Multiplicador da velocidade de todos os chutes e passes (1.0 = valor original)")
                .defineInRange("kickStrength", 0.5D, 0.2D, 2.0D);
        BALL_GROUND_FRICTION = b.comment("Atrito da bola rolando no chão (menor = para mais rápido; 0.94 era 'gelo')")
                .defineInRange("ballRollFriction", 0.78D, 0.5D, 0.999D);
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
        b.pop();

        b.comment("Skills de ULT").push("skills");
        KICKS_COBRA = b.comment("Chutes para carregar a ULT da Cobra").defineInRange("chargeCobra", 4, 1, 100);
        KICKS_CHAMELEON = b.comment("Chutes para carregar a ULT do Camaleão").defineInRange("chargeChameleon", 15, 1, 100);
        KICKS_DESTROYER = b.comment("Chutes para carregar a ULT do Destruidor (demora mais)").defineInRange("chargeDestroyer", 15, 1, 100);
        KICKS_LION = b.comment("Chutes para carregar a ULT do Leão").defineInRange("chargeLion", 6, 1, 100);
        COBRA_RADIUS = b.comment("Raio (blocos) em que a Cobra rouba a bola").defineInRange("cobraReach", 4.0D, 1.0D, 15.0D);
        COBRA_BLIND_SECONDS = b.comment("Segundos de cegueira do adversário").defineInRange("cobraBlindTime", 3, 1, 60);
        KICKS_LEOPARD = b.comment("Chutes para carregar a ULT do Leopardo").defineInRange("chargeLeopard", 6, 1, 100);
        KICKS_STREET = b.comment("Chutes para carregar a ULT do Estilo de Rua").defineInRange("ultKicksStreet", 8, 1, 100);
        LEOPARD_SECONDS = b.comment("Duração do Leopardo (segundos)").defineInRange("leopardTime", 20, 1, 600);
        LEOPARD_SLOW_SECONDS = b.comment("Lentidão depois do Leopardo (segundos)").defineInRange("leopardTiredTime", 5, 0, 600);
        STREET_SECONDS = b.comment("Duração do Estilo de Rua (segundos)").defineInRange("streetTime", 30, 1, 600);
        DESTROYER_SECONDS = b.comment("Duração do Destruidor (segundos)").defineInRange("destroyerTime", 30, 1, 120);
        DESTROYER_SPEED_LEVEL = b.comment("Nível de Velocidade do Destruidor (1 = Velocidade I)").defineInRange("destroyerSpeed", 1, 1, 5);
        LION_SPEED = b.comment("Velocidade do chute do Leão").defineInRange("lionSpeed", 4.0D, 1.0D, 8.0D);
        LION_DAMAGE = b.comment("Dano do chute do Leão (2 = 1 coração)").defineInRange("lionDamage", 10.0D, 0.0D, 100.0D);
        LEOPARD_KICK_BOOST = b.comment("Multiplicador da força do chute durante o Leopardo").defineInRange("leopardKickBoost", 1.5D, 1.0D, 3.0D);
        LION_ARMED_SECONDS = b.comment("Tempo para dar o chute do Leão depois de ativar (segundos)").defineInRange("lionArmedSeconds", 15, 1, 120);
        KICKS_EMPEROR = b.comment("Chutes para carregar a ULT do Imperador").defineInRange("emperorKicks", 10, 1, 100);
        KICKS_SHARK = b.comment("Chutes para carregar a ULT do Tubarão").defineInRange("chargeShark", 6, 1, 100);
        KICKS_CROW = b.comment("Chutes para carregar a ULT do Corvo").defineInRange("chargeCrow", 5, 1, 100);
        KICKS_DRAGON = b.comment("Chutes para carregar a ULT do Dragão").defineInRange("chargeDragon", 7, 1, 100);
        EMPEROR_SPEED = b.comment("Velocidade do chute do Imperador").defineInRange("emperorSpeed", 6.0D, 1.0D, 8.0D);
        SHARK_BUFF_SECONDS = b.comment("Segundos de Velocidade II para o aliado que recebe o passe do Tubarão").defineInRange("sharkBuffTime", 3, 1, 60);
        CROW_RANGE = b.comment("Alcance do teleporte do Corvo (blocos)").defineInRange("crowReach", 6.0D, 1.0D, 15.0D);
        DRAGON_RANGE = b.comment("Alcance do teleporte do Dragão (blocos)").defineInRange("dragonRange", 5.0D, 1.0D, 15.0D);
        DRAGON_SPEED = b.comment("Velocidade do chute do Dragão").defineInRange("dragonSpeed", 4.0D, 1.0D, 8.0D);
        KICKS_NINJA = b.comment("Chutes para carregar a ULT do Ninja").defineInRange("chargeNinja", 7, 1, 100);
        KICKS_BELO = b.comment("Chutes para carregar a ULT do Belo").defineInRange("chargeBelo", 6, 1, 100);
        KICKS_MONK = b.comment("Chutes para carregar a ULT do Monge").defineInRange("chargeMonk", 4, 1, 100);
        KICKS_GOTHAM = b.comment("Chutes para carregar a ULT do Gotham").defineInRange("chargeGotham", 6, 1, 100);
        ROOK_SPEED = b.comment("Velocidade da torre do Gotham (blocos por tick; 0.7 = 14 blocos por segundo)").defineInRange("rookSpeed", 0.7D, 0.2D, 1.5D);
        ROOK_MAX_SECONDS = b.comment("Tempo máximo da torre do Gotham se ela não achar parede (segundos)").defineInRange("rookMaxTime", 10, 1, 60);
        ARMED_SECONDS = b.comment("Tempo para usar o chute do Imperador ou o passe do Tubarão depois de ativar (segundos)").defineInRange("armedSeconds", 15, 1, 120);
        b.pop();

        SPEC = b.build();
    }

    private FutebolConfig() {}
}
