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
    public static final ForgeConfigSpec.IntValue DRIBBLE_TICKS;
    public static final ForgeConfigSpec.IntValue DRIBBLE_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue SLIDE_SPEED;

    public static final ForgeConfigSpec.DoubleValue BALL_SPEED_SCALE;
    public static final ForgeConfigSpec.DoubleValue BALL_GROUND_FRICTION;
    public static final ForgeConfigSpec.DoubleValue BALL_AIR_DRAG;
    public static final ForgeConfigSpec.DoubleValue CONTROL_MAX_SPEED;

    public static final ForgeConfigSpec.DoubleValue KEEPER_REACH;
    public static final ForgeConfigSpec.DoubleValue KEEPER_STANCE_REACH;
    public static final ForgeConfigSpec.DoubleValue KEEPER_DIVE_REACH;
    public static final ForgeConfigSpec.IntValue KEEPER_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue KEEPER_SLIDE_SPEED;
    public static final ForgeConfigSpec.DoubleValue KEEPER_DIVE_SPEED;
    public static final ForgeConfigSpec.DoubleValue KEEPER_DIVE_LIFT;
    public static final ForgeConfigSpec.IntValue KEEPER_DIVE_TICKS;
    public static final ForgeConfigSpec.DoubleValue KEEPER_DASH_SPEED;
    public static final ForgeConfigSpec.IntValue OUT_RANGE;

    public static final ForgeConfigSpec.DoubleValue KEEPER_NPC_RADIUS;
    public static final ForgeConfigSpec.DoubleValue KEEPER_NPC_SIGHT;
    public static final ForgeConfigSpec.IntValue KEEPER_NPC_REACTION;
    public static final ForgeConfigSpec.DoubleValue KEEPER_NPC_REACH;

    public static final ForgeConfigSpec.IntValue RECHARGE_COBRA;
    public static final ForgeConfigSpec.IntValue RECHARGE_CHAMELEON;
    public static final ForgeConfigSpec.IntValue RECHARGE_DESTROYER;
    public static final ForgeConfigSpec.IntValue RECHARGE_LION;
    public static final ForgeConfigSpec.IntValue RECHARGE_LEOPARD;
    public static final ForgeConfigSpec.IntValue RECHARGE_STREET;
    public static final ForgeConfigSpec.IntValue LEOPARD_SECONDS;
    public static final ForgeConfigSpec.IntValue LEOPARD_SLOW_SECONDS;
    public static final ForgeConfigSpec.IntValue STREET_SECONDS;
    public static final ForgeConfigSpec.DoubleValue COBRA_RANGE;
    public static final ForgeConfigSpec.IntValue COBRA_SLOW_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SECONDS;
    public static final ForgeConfigSpec.IntValue DESTROYER_SPEED_LEVEL;
    public static final ForgeConfigSpec.DoubleValue DESTROYER_CURVE;
    public static final ForgeConfigSpec.DoubleValue LION_SPEED;
    public static final ForgeConfigSpec.DoubleValue LION_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue LEOPARD_KICK_BOOST;
    public static final ForgeConfigSpec.IntValue LION_ARMED_SECONDS;

    public static final ForgeConfigSpec.IntValue RECHARGE_EMPEROR;
    public static final ForgeConfigSpec.IntValue RECHARGE_SHARK;
    public static final ForgeConfigSpec.IntValue RECHARGE_CROW;
    public static final ForgeConfigSpec.IntValue RECHARGE_DRAGON;
    public static final ForgeConfigSpec.DoubleValue EMPEROR_SPEED;
    public static final ForgeConfigSpec.DoubleValue MAGE_SHOT_SPEED;
    public static final ForgeConfigSpec.IntValue SHARK_BUFF_SECONDS;
    public static final ForgeConfigSpec.DoubleValue CROW_RANGE;
    public static final ForgeConfigSpec.DoubleValue DRAGON_RANGE;
    public static final ForgeConfigSpec.DoubleValue DRAGON_SPEED;
    public static final ForgeConfigSpec.IntValue ARMED_SECONDS;

    public static final ForgeConfigSpec.IntValue RECHARGE_NINJA;
    public static final ForgeConfigSpec.IntValue RECHARGE_BELO;
    public static final ForgeConfigSpec.IntValue RECHARGE_MONK;
    public static final ForgeConfigSpec.IntValue RECHARGE_GOTHAM;
    public static final ForgeConfigSpec.IntValue RECHARGE_JOKER;
    public static final ForgeConfigSpec.IntValue RECHARGE_GUARDIAN;
    public static final ForgeConfigSpec.IntValue RECHARGE_MAGE;
    public static final ForgeConfigSpec.IntValue RECHARGE_GENERAL;
    public static final ForgeConfigSpec.IntValue RECHARGE_ZOMBIE;
    public static final ForgeConfigSpec.IntValue RECHARGE_GENIUS;
    public static final ForgeConfigSpec.IntValue RECHARGE_GHOUL;
    public static final ForgeConfigSpec.IntValue RECHARGE_DEMON;
    public static final ForgeConfigSpec.IntValue RECHARGE_DRIBBLER;
    public static final ForgeConfigSpec.IntValue RECHARGE_EGOIST;
    public static final ForgeConfigSpec.IntValue RECHARGE_VAMPIRE;
    public static final ForgeConfigSpec.IntValue RECHARGE_UMBER;
    public static final ForgeConfigSpec.IntValue RECHARGE_SECOND;
    public static final ForgeConfigSpec.IntValue RECHARGE_SPEEDSTER;
    public static final ForgeConfigSpec.IntValue RECHARGE_EGO;
    public static final ForgeConfigSpec.IntValue RECHARGE_BLOCKER;
    public static final ForgeConfigSpec.IntValue RECHARGE_BEST;
    public static final ForgeConfigSpec.IntValue RECHARGE_BOSS;
    public static final ForgeConfigSpec.IntValue RECHARGE_BODY;
    public static final ForgeConfigSpec.IntValue RECHARGE_DANCER;
    public static final ForgeConfigSpec.DoubleValue EGOIST_KICK_BOOST;
    public static final ForgeConfigSpec.DoubleValue JOKER_GOAL_BOOST;
    public static final ForgeConfigSpec.IntValue SPEECH_RANGE;
    public static final ForgeConfigSpec.DoubleValue ROOK_SPEED;
    public static final ForgeConfigSpec.DoubleValue ROOK_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue ROOK_MAX_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Movimentos (só funcionam com as chuteiras)").push("movimentos");
        DASH_COOLDOWN = b.comment("Recarga do dash (ticks)").defineInRange("dashRecharge", 80, 0, 1200);
        DASH_SPEED = b.comment("Força do dash").defineInRange("dashSpeed", 0.95D, 0.1D, 4.0D);
        KICK_MIN_SPEED = b.comment("Velocidade do chute sem carregar").defineInRange("kickSpeedMin", 0.8D, 0.1D, 6.0D);
        KICK_MAX_SPEED = b.comment("Velocidade do chute totalmente carregado").defineInRange("kickSpeedMax", 3.0D, 0.1D, 6.0D);
        CHARGE_FULL_TICKS = b.comment("Ticks segurando o botão para carga total").defineInRange("chargeFullTicks", 30, 5, 200);
        KICK_REACH = b.comment("Distância máxima até a bola para chutar/passar (praticamente encostado)").defineInRange("kickContactReach", 1.3D, 0.8D, 8.0D);
        BALL_CURVE = b.comment("Força do efeito (curva) na bola").defineInRange("ballCurve", 0.025D, 0.0D, 0.1D);
        LOB_MIN_SPEED = b.comment("Força do chute por cima sem carregar").defineInRange("lobMinSpeed", 0.9D, 0.1D, 6.0D);
        LOB_MAX_SPEED = b.comment("Força do chute por cima totalmente carregado").defineInRange("lobMaxSpeed", 1.4D, 0.1D, 6.0D);
        LOB_ANGLE = b.comment("Ângulo do chute por cima (graus)").defineInRange("lobAngle", 50.0D, 20.0D, 75.0D);
        TACKLE_COOLDOWN = b.comment("Recarga do carrinho (ticks)").defineInRange("slideCooldown", 60, 0, 1200);
        SLIDE_TICKS = b.comment("Duração do carrinho (ticks)").defineInRange("slideTicks", 12, 4, 60);
        DRIBBLE_TICKS = b.comment("Quanto tempo o drible deixa imune a carrinho e trombada (ticks)").defineInRange("dribbleTicks", 10, 1, 100);
        DRIBBLE_COOLDOWN = b.comment("Recarga do drible (ticks)").defineInRange("dribbleCooldown", 40, 0, 1200);
        SLIDE_SPEED = b.comment("Impulso do carrinho").defineInRange("slideSpeed", 1.35D, 0.1D, 4.0D);
        b.pop();

        b.comment("Física e domínio da bola").push("jogo");
        BALL_SPEED_SCALE = b.comment("Multiplicador da velocidade de todos os chutes e passes (1.0 = valor original)")
                .defineInRange("kickStrength", 0.5D, 0.2D, 2.0D);
        BALL_GROUND_FRICTION = b.comment("Atrito da bola rolando no chão (menor = para mais rápido; 0.94 era 'gelo')")
                .defineInRange("ballRollFriction", 0.78D, 0.5D, 0.999D);
        BALL_AIR_DRAG = b.comment("Resistência do ar (menor = a bola perde velocidade mais rápido)")
                .defineInRange("ballAirDrag", 0.985D, 0.8D, 1.0D);
        CONTROL_MAX_SPEED = b.comment("Velocidade máxima da bola para o jogador conseguir dominá-la ao passar por cima")
                .defineInRange("controlMaxSpeed", 2.0D, 0.3D, 6.0D);
        b.pop();

        b.comment("Goleiro: uma luva em cada mão, com ou sem chuteiras").push("goleiro");
        KEEPER_REACH = b.comment("Alcance das mãos em pé (blocos, contados a partir do corpo)")
                .defineInRange("keeperReach", 1.0D, 0.0D, 5.0D);
        KEEPER_STANCE_REACH = b.comment("Alcance das mãos na postura defensiva (Shift)")
                .defineInRange("keeperStanceReach", 1.5D, 0.0D, 5.0D);
        KEEPER_DIVE_REACH = b.comment("Alcance das mãos durante o carrinho e os mergulhos")
                .defineInRange("keeperDiveReach", 2.0D, 0.0D, 5.0D);
        KEEPER_COOLDOWN = b.comment("Recarga do carrinho/mergulho e do reposicionamento (ticks)").defineInRange("keeperCooldown", 20, 0, 1200);
        KEEPER_SLIDE_SPEED = b.comment("Impulso do carrinho de goleiro (F)").defineInRange("keeperSlideSpeed", 1.35D, 0.1D, 4.0D);
        KEEPER_DIVE_SPEED = b.comment("Impulso do mergulho (F + pulo)").defineInRange("keeperDiveSpeed", 0.95D, 0.1D, 4.0D);
        KEEPER_DIVE_LIFT = b.comment("Altura do mergulho").defineInRange("keeperDiveLift", 0.42D, 0.0D, 1.5D);
        KEEPER_DIVE_TICKS = b.comment("Duração do carrinho e dos mergulhos (ticks)").defineInRange("keeperDiveTicks", 14, 4, 60);
        KEEPER_DASH_SPEED = b.comment("Impulso do reposicionamento (Shift + G + A/D)").defineInRange("keeperDashSpeed", 0.8D, 0.1D, 4.0D);
        OUT_RANGE = b.comment("Bola no bloco de Fora: até quantos blocos dela o goleiro ainda conta como \"em campo\"")
                .defineInRange("outRange", 160, 16, 1000);
        b.pop();

        b.comment("Goleiro Vermelho e Goleiro Azul (NPC)").push("goleiroNpc");
        KEEPER_NPC_RADIUS = b.comment("Até quantos blocos do bloco Gol Azul/Vermelho ele anda").defineInRange("npcRadius", 5.0D, 1.0D, 16.0D);
        KEEPER_NPC_SIGHT = b.comment("Bola a menos blocos que isto do gol dele conta como ataque").defineInRange("npcSight", 16.0D, 4.0D, 40.0D);
        KEEPER_NPC_REACTION = b.comment("Quanto ele demora para reagir a um chute (ticks; maior = mais fácil fazer gol)")
                .defineInRange("npcReaction", 10, 0, 40);
        KEEPER_NPC_REACH = b.comment("Alcance das mãos dele em relação ao de um goleiro jogador (1.0 = igual)")
                .defineInRange("npcReach", 0.75D, 0.1D, 1.0D);
        b.pop();

        b.comment("Skills de ULT").push("skills");
        RECHARGE_COBRA = recharge(b, "rechargeCobra", "da Cobra", 30);
        RECHARGE_CHAMELEON = recharge(b, "rechargeChameleon", "do Camaleão", 100);
        RECHARGE_DESTROYER = recharge(b, "rechargeDestroyer", "do Destruidor", 10);
        RECHARGE_LION = recharge(b, "rechargeLion", "do Leão", 60);
        COBRA_RANGE = b.comment("Alcance do teleporte da Cobra (blocos)").defineInRange("cobraTeleportReach", 6.0D, 1.0D, 15.0D);
        COBRA_SLOW_SECONDS = b.comment("Segundos de Lentidão V do adversário mais próximo da Cobra").defineInRange("cobraSlowTime", 1, 1, 60);
        RECHARGE_LEOPARD = recharge(b, "rechargeLeopard", "do Leopardo", 100);
        RECHARGE_STREET = recharge(b, "rechargeStreet", "do Estilo de Rua", 60);
        LEOPARD_SECONDS = b.comment("Duração do Leopardo (segundos)").defineInRange("leopardTime", 20, 1, 600);
        LEOPARD_SLOW_SECONDS = b.comment("Lentidão depois do Leopardo (segundos)").defineInRange("leopardTiredTime", 5, 0, 600);
        STREET_SECONDS = b.comment("Duração do Estilo de Rua (segundos)").defineInRange("streetTime", 30, 1, 600);
        DESTROYER_SECONDS = b.comment("Duração do Destruidor (segundos)").defineInRange("destroyerTime", 30, 1, 120);
        DESTROYER_SPEED_LEVEL = b.comment("Nível de Velocidade do Destruidor (1 = Velocidade I)").defineInRange("destroyerSpeedLevel", 3, 1, 5);
        DESTROYER_CURVE = b.comment("Força do efeito (curva) nos chutes do Destruidor").defineInRange("destroyerCurve", 0.1D, 0.0D, 0.5D);
        LION_SPEED = b.comment("Velocidade do chute do Leão").defineInRange("lionSpeed", 4.0D, 1.0D, 8.0D);
        LION_DAMAGE = b.comment("Dano do chute do Leão (2 = 1 coração)").defineInRange("lionDamage", 10.0D, 0.0D, 100.0D);
        LEOPARD_KICK_BOOST = b.comment("Multiplicador da força do chute durante o Leopardo").defineInRange("leopardKickBoost", 1.5D, 1.0D, 3.0D);
        LION_ARMED_SECONDS = b.comment("Tempo para dar o chute do Leão depois de ativar (segundos)").defineInRange("lionArmedSeconds", 15, 1, 120);
        RECHARGE_EMPEROR = recharge(b, "rechargeEmperor", "do Imperador", 60);
        RECHARGE_SHARK = recharge(b, "rechargeShark", "do Tubarão", 40);
        RECHARGE_CROW = recharge(b, "rechargeCrow", "do Corvo", 45);
        RECHARGE_DRAGON = recharge(b, "rechargeDragon", "do Dragão", 60);
        EMPEROR_SPEED = b.comment("Velocidade do chute do Imperador").defineInRange("emperorSpeed", 6.0D, 1.0D, 8.0D);
        MAGE_SHOT_SPEED = b.comment("Velocidade do super chute que o aliado ganha com o passe do Mago").defineInRange("mageShotSpeed", 3.6D, 1.0D, 8.0D);
        SHARK_BUFF_SECONDS = b.comment("Segundos de Velocidade II para o aliado que recebe o passe do Tubarão").defineInRange("sharkBuffTime", 3, 1, 60);
        CROW_RANGE = b.comment("Alcance do teleporte do Corvo (blocos)").defineInRange("crowReach", 6.0D, 1.0D, 15.0D);
        DRAGON_RANGE = b.comment("Alcance do teleporte do Dragão (blocos)").defineInRange("dragonRange", 5.0D, 1.0D, 15.0D);
        DRAGON_SPEED = b.comment("Velocidade do chute do Dragão").defineInRange("dragonSpeed", 4.0D, 1.0D, 8.0D);
        RECHARGE_NINJA = recharge(b, "rechargeNinja", "do Ninja", 35);
        RECHARGE_BELO = recharge(b, "rechargeBelo", "do Belo", 20);
        RECHARGE_MONK = recharge(b, "rechargeMonk", "do Monge", 180);
        RECHARGE_GOTHAM = recharge(b, "rechargeGotham", "do Gotham", 100);
        RECHARGE_JOKER = recharge(b, "rechargeJoker", "do Carta Coringa", 30);
        RECHARGE_GUARDIAN = recharge(b, "rechargeGuardian", "do Guardião", 40);
        RECHARGE_MAGE = recharge(b, "rechargeMage", "do Mago", 40);
        RECHARGE_GENERAL = recharge(b, "rechargeGeneral", "do General Divino", 45);
        RECHARGE_ZOMBIE = recharge(b, "rechargeZombie", "do Zumbi", 40);
        RECHARGE_GENIUS = recharge(b, "rechargeGenius", "do Gênio Preguiçoso", 35);
        RECHARGE_GHOUL = recharge(b, "rechargeGhoul", "do Ghoul", 50);
        RECHARGE_DEMON = recharge(b, "rechargeDemon", "do Demônio Traiçoeiro", 30);
        RECHARGE_DRIBBLER = recharge(b, "rechargeDribbler", "do Monstro dos Dribles", 35);
        RECHARGE_EGOIST = recharge(b, "rechargeEgoist", "do Egoista", 45);
        RECHARGE_VAMPIRE = recharge(b, "rechargeVampire", "do Deus Vampiro", 60);
        RECHARGE_UMBER = recharge(b, "rechargeUmber", "do Umber", 35);
        RECHARGE_SECOND = recharge(b, "rechargeSecond", "do Segundo Lugar", 35);
        RECHARGE_SPEEDSTER = recharge(b, "rechargeSpeedster", "do Deus Velocista", 100);
        RECHARGE_EGO = recharge(b, "rechargeEgo", "do EGO", 45);
        RECHARGE_BLOCKER = recharge(b, "rechargeBlocker", "do Modo Sex", 35);
        RECHARGE_BEST = recharge(b, "rechargeBest", "do Melhor do Mundo", 45);
        RECHARGE_BOSS = recharge(b, "rechargeBoss", "do Chefe", 10);
        RECHARGE_BODY = recharge(b, "rechargeBody", "do Perfect Body", 45);
        RECHARGE_DANCER = recharge(b, "rechargeDancer", "do Dançarino", 45);
        EGOIST_KICK_BOOST = b.comment("Multiplicador da força do chute durante o fluxo do Egoista").defineInRange("egoistKickBoost", 1.1D, 1.0D, 3.0D);
        JOKER_GOAL_BOOST = b.comment("Multiplicador da força do chute da Carta Coringa a até 20 blocos de um gol azul ou vermelho").defineInRange("jokerGoalBoost", 1.25D, 1.0D, 3.0D);
        SPEECH_RANGE = b.comment("Falas dos personagens: até quantos blocos elas aparecem na tela dos jogadores (0 = desligadas)").defineInRange("speechRange", 160, 0, 1000);
        ROOK_MAX_DISTANCE = b.comment("Distância máxima da torre do Gotham (blocos)").defineInRange("rookMaxDistance", 20.0D, 1.0D, 500.0D);
        ROOK_SPEED = b.comment("Velocidade da torre do Gotham (blocos por tick; 0.7 = 14 blocos por segundo)").defineInRange("rookSpeed", 0.7D, 0.2D, 1.5D);
        ROOK_MAX_SECONDS = b.comment("Tempo máximo da torre do Gotham se ela não achar parede (segundos)").defineInRange("rookMaxTime", 10, 1, 60);
        ARMED_SECONDS = b.comment("Tempo para usar o chute do Imperador ou o passe do Tubarão depois de ativar (segundos)").defineInRange("armedSeconds", 15, 1, 120);
        b.pop();

        SPEC = b.build();
    }

    /** Tempo para a barra da ULT ir de 0 a 100% (também muda pelo /futebol skill <nome> <segundos>). */
    private static ForgeConfigSpec.IntValue recharge(ForgeConfigSpec.Builder b, String key, String skill, int seconds) {
        return b.comment("Segundos para carregar a ULT " + skill).defineInRange(key, seconds, 1, 3600);
    }

    private FutebolConfig() {}
}
