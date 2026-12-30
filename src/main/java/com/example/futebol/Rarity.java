package com.example.futebol;

import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;
import java.util.List;

/** Classificações dos personagens (v38) e o sorteio usado pela Partida Aleatória e pela ULT do EGO. */
public enum Rarity {
    NORMAL("normal", 50, 0xD8D8D8, List.of(FootballSkill.BELO, FootballSkill.GUARDIAN, FootballSkill.MONK, FootballSkill.NINJA,
            FootballSkill.SHARK, FootballSkill.STREET, FootballSkill.CROW)),
    ROUGH_DIAMOND("diamante", 25, 0x5FD8FF, List.of(FootballSkill.CHAMELEON, FootballSkill.JOKER, FootballSkill.COBRA, FootballSkill.DEMON,
            FootballSkill.DRAGON, FootballSkill.LION, FootballSkill.LEOPARD, FootballSkill.DRIBBLER, FootballSkill.ZOMBIE)),
    NEW_GEN("newgen", 15, 0xC77DFF, List.of(FootballSkill.SPEEDSTER, FootballSkill.EMPEROR, FootballSkill.MAGE, FootballSkill.SECOND,
            FootballSkill.GENIUS)),
    EGOIST("egoista", 10, 0xFFC83D, List.of(FootballSkill.DESTROYER, FootballSkill.EGOIST, FootballSkill.EGO));

    private final String id;
    /** Chance da classificação, em %. As quatro somam 100; dentro dela todos têm a mesma chance. */
    public final int chance;
    public final int color;
    public final List<FootballSkill> skills;

    Rarity(String id, int chance, int color, List<FootballSkill> skills) {
        this.id = id;
        this.chance = chance;
        this.color = color;
        this.skills = skills;
    }

    public String key() {
        return "rarity.futebol." + id;
    }

    /** Classificação dela, ou null: os secretos e o Ghoul não entram em sorteio. */
    @Nullable
    public static Rarity of(FootballSkill skill) {
        for (Rarity rarity : values()) {
            if (rarity.skills.contains(skill)) {
                return rarity;
            }
        }
        return null;
    }

    /** Sorteia a classificação e depois o personagem. Nunca devolve o que estiver em except (pode ser null). */
    public static FootballSkill roll(RandomSource random, @Nullable FootballSkill except) {
        int n = random.nextInt(100);
        Rarity rarity = EGOIST;
        for (Rarity r : values()) {
            if (n < r.chance) {
                rarity = r;
                break;
            }
            n -= r.chance;
        }
        List<FootballSkill> options = rarity.skills.stream().filter(s -> s != except).toList();
        return options.get(random.nextInt(options.size()));
    }
}