package com.example.futebol;

public enum FootballSkill {
    COBRA("cobra"), CHAMELEON("camaleao"), DESTROYER("destruidor"), LION("leao"), LEOPARD("leopardo"), STREET("rua"), EMPEROR("imperador"), SHARK("tubarao"), CROW("corvo"), DRAGON("dragao"), NINJA("ninja"), BELO("belo"), MONK("monge");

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

    /** Chutes necessários para encher a barra de ULT. */
    public int kicksRequired() {
        switch (this) {
            case COBRA: return FutebolConfig.KICKS_COBRA.get();
            case CHAMELEON: return FutebolConfig.KICKS_CHAMELEON.get();
            case DESTROYER: return FutebolConfig.KICKS_DESTROYER.get();
            case LION: return FutebolConfig.KICKS_LION.get();
            case LEOPARD: return FutebolConfig.KICKS_LEOPARD.get();
            case EMPEROR: return FutebolConfig.KICKS_EMPEROR.get();
            case SHARK: return FutebolConfig.KICKS_SHARK.get();
            case CROW: return FutebolConfig.KICKS_CROW.get();
            case DRAGON: return FutebolConfig.KICKS_DRAGON.get();
            case NINJA: return FutebolConfig.KICKS_NINJA.get();
            case BELO: return FutebolConfig.KICKS_BELO.get();
            case MONK: return FutebolConfig.KICKS_MONK.get();
            default: return FutebolConfig.KICKS_STREET.get();
        }
    }

    public static FootballSkill byId(int ordinal) {
        FootballSkill[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
