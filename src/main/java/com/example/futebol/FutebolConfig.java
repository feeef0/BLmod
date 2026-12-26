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
