package com.example.futebol;

import net.minecraftforge.common.ForgeConfigSpec;

public enum FootballSkill {
    COBRA("cobra"), CHAMELEON("camaleao"), DESTROYER("destruidor"), LION("leao"), LEOPARD("leopardo"), STREET("rua"), EMPEROR("imperador"), SHARK("tubarao"), CROW("corvo"), DRAGON("dragao"), NINJA("ninja"), BELO("belo"), MONK("monge"), GOTHAM("gotham");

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

    /** Só aparece no menu de quem desbloqueou com o item "O Rei". */
    public boolean isSecret() {
        return this == GOTHAM;
    }

    /** Chutes necessários para encher a barra de ULT. */
    public int kicksRequired() {
        return kicksConfig().get();
    }

    /** Opção do config com os chutes desta skill (usada também pelo comando que altera o valor). */
    public ForgeConfigSpec.IntValue kicksConfig() {
        switch (this) {
            case COBRA: return FutebolConfig.KICKS_COBRA;
            case CHAMELEON: return FutebolConfig.KICKS_CHAMELEON;
            case DESTROYER: return FutebolConfig.KICKS_DESTROYER;
            case LION: return FutebolConfig.KICKS_LION;
            case LEOPARD: return FutebolConfig.KICKS_LEOPARD;
            case EMPEROR: return FutebolConfig.KICKS_EMPEROR;
            case SHARK: return FutebolConfig.KICKS_SHARK;
            case CROW: return FutebolConfig.KICKS_CROW;
            case DRAGON: return FutebolConfig.KICKS_DRAGON;
            case NINJA: return FutebolConfig.KICKS_NINJA;
            case BELO: return FutebolConfig.KICKS_BELO;
            case MONK: return FutebolConfig.KICKS_MONK;
            case GOTHAM: return FutebolConfig.KICKS_GOTHAM;
            default: return FutebolConfig.KICKS_STREET;
        }
    }

    public static FootballSkill byId(int ordinal) {
        FootballSkill[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
