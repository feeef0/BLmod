package com.example.futebol;

import net.minecraftforge.common.ForgeConfigSpec;

public enum FootballSkill {
    COBRA("cobra"), CHAMELEON("camaleao"), DESTROYER("destruidor"), LION("leao"), LEOPARD("leopardo"), STREET("rua"), EMPEROR("imperador"), SHARK("tubarao"), CROW("corvo"), DRAGON("dragao"), NINJA("ninja"), BELO("belo"), MONK("monge"), GOTHAM("gotham"),
    JOKER("coringa"), GUARDIAN("guardiao"), MAGE("mago"), GENERAL("general"),
    ZOMBIE("zumbi"), GENIUS("genio"), GHOUL("ghoul"),
    DEMON("demonio"), DRIBBLER("monstro"),
    EGOIST("egoista"), VAMPIRE("vampiro"), UMBER("umber"),
    SECOND("segundo"), SPEEDSTER("velocista"),
    EGO("ego"),
    BLOCKER("modosex"),
    BEST("melhor"), BOSS("chefe"), BODY("perfeito"), DANCER("dancarino");

    private final String id;

    FootballSkill(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String key() {
        return "skill.futebol." + id;
    }

    /** Só aparece no menu de quem desbloqueou com o item secreto dela. */
    public boolean isSecret() {
        return this == GOTHAM || this == GENERAL || this == VAMPIRE || this == UMBER;
    }

    /** Segundos para a barra da ULT ir de 0 a 100%. */
    public int rechargeSeconds() {
        return rechargeConfig().get();
    }

    /** Opção do config com o tempo desta skill (usada também pelo comando que altera o valor). */
    public ForgeConfigSpec.IntValue rechargeConfig() {
        switch (this) {
            case COBRA: return FutebolConfig.RECHARGE_COBRA;
            case CHAMELEON: return FutebolConfig.RECHARGE_CHAMELEON;
            case DESTROYER: return FutebolConfig.RECHARGE_DESTROYER;
            case LION: return FutebolConfig.RECHARGE_LION;
            case LEOPARD: return FutebolConfig.RECHARGE_LEOPARD;
            case EMPEROR: return FutebolConfig.RECHARGE_EMPEROR;
            case SHARK: return FutebolConfig.RECHARGE_SHARK;
            case CROW: return FutebolConfig.RECHARGE_CROW;
            case DRAGON: return FutebolConfig.RECHARGE_DRAGON;
            case NINJA: return FutebolConfig.RECHARGE_NINJA;
            case BELO: return FutebolConfig.RECHARGE_BELO;
            case MONK: return FutebolConfig.RECHARGE_MONK;
            case GOTHAM: return FutebolConfig.RECHARGE_GOTHAM;
            case JOKER: return FutebolConfig.RECHARGE_JOKER;
            case GUARDIAN: return FutebolConfig.RECHARGE_GUARDIAN;
            case MAGE: return FutebolConfig.RECHARGE_MAGE;
            case GENERAL: return FutebolConfig.RECHARGE_GENERAL;
            case ZOMBIE: return FutebolConfig.RECHARGE_ZOMBIE;
            case GENIUS: return FutebolConfig.RECHARGE_GENIUS;
            case GHOUL: return FutebolConfig.RECHARGE_GHOUL;
            case DEMON: return FutebolConfig.RECHARGE_DEMON;
            case DRIBBLER: return FutebolConfig.RECHARGE_DRIBBLER;
            case EGOIST: return FutebolConfig.RECHARGE_EGOIST;
            case VAMPIRE: return FutebolConfig.RECHARGE_VAMPIRE;
            case UMBER: return FutebolConfig.RECHARGE_UMBER;
            case SECOND: return FutebolConfig.RECHARGE_SECOND;
            case SPEEDSTER: return FutebolConfig.RECHARGE_SPEEDSTER;
            case EGO: return FutebolConfig.RECHARGE_EGO;
            case BLOCKER: return FutebolConfig.RECHARGE_BLOCKER;
            case BEST: return FutebolConfig.RECHARGE_BEST;
            case BOSS: return FutebolConfig.RECHARGE_BOSS;
            case BODY: return FutebolConfig.RECHARGE_BODY;
            case DANCER: return FutebolConfig.RECHARGE_DANCER;
            default: return FutebolConfig.RECHARGE_STREET;
        }
    }

    public static FootballSkill byId(int ordinal) {
        FootballSkill[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
