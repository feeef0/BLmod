package com.example.futebol.client;

import com.example.futebol.FootballSkill;
import com.example.futebol.ModItems;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Contas do menu H (ordem, páginas e posições), sem nada de janela: dá para testar sozinho. */
public final class SkillMenu {
    public static final int ROWS = 5;
    public static final int PER_PAGE = ROWS * 2;

    /** Sempre no fim da última página, nesta ordem. Isto é só a ordem do menu: quem fica trancado é FootballSkill.isSecret. */
    private static final List<FootballSkill> LAST = List.of(FootballSkill.GHOUL, FootballSkill.GOTHAM, FootballSkill.GENERAL, FootballSkill.VAMPIRE);

    // medidas do painel (a tela mínima do jogo é 320x240)
    public static final int PANEL_W = 316;
    public static final int PANEL_H = 218;
    public static final int BUTTON_W = 124;
    public static final int BUTTON_H = 22;
    public static final int ICON = 20;          // espaço do ícone à esquerda do botão
    public static final int ARROW_W = 40;
    public static final int ARROW_H = 20;
    public static final int ARROW_Y = 154;
    public static final int DESC_Y = 180;
    public static final int DESC_H = 30;        // três linhas
    private static final int MARGIN = 10;
    private static final int COLUMN = 152;
    private static final int FIRST_ROW = 22;
    private static final int ROW = 26;

    /** Todas as que o jogador pode ver: as normais na ordem do enum e, depois, as especiais. */
    public static List<FootballSkill> order(Predicate<FootballSkill> unlocked) {
        List<FootballSkill> list = new ArrayList<>();
        for (FootballSkill skill : FootballSkill.values()) {
            if (!LAST.contains(skill) && unlocked.test(skill)) {
                list.add(skill);
            }
        }
        for (FootballSkill skill : LAST) {
            if (unlocked.test(skill)) {
                list.add(skill);
            }
        }
        return list;
    }

    public static int pages(int skills) {
        return Math.max(1, (skills + PER_PAGE - 1) / PER_PAGE);
    }

    public static int clampPage(int page, int skills) {
        return Mth.clamp(page, 0, pages(skills) - 1);
    }

    /** Página em que ela está, ou a primeira se não estiver na lista. */
    public static int pageOf(List<FootballSkill> skills, FootballSkill skill) {
        return Math.max(0, skills.indexOf(skill)) / PER_PAGE;
    }

    public static List<FootballSkill> page(List<FootballSkill> skills, int page) {
        int from = Math.min(page * PER_PAGE, skills.size());
        return skills.subList(from, Math.min(from + PER_PAGE, skills.size()));
    }

    // posições dentro do painel: enche a coluna da esquerda e depois a da direita

    public static int buttonX(int slot) {
        return MARGIN + ICON + slot / ROWS * COLUMN;
    }

    public static int buttonY(int slot) {
        return FIRST_ROW + slot % ROWS * ROW;
    }

    public static ItemStack icon(FootballSkill skill) {
        return new ItemStack(switch (skill) {
            case COBRA -> Items.SPIDER_EYE;
            case CHAMELEON -> Items.SLIME_BALL;
            case DESTROYER -> Items.TNT;
            case LION -> Items.BLAZE_POWDER;
            case LEOPARD -> Items.RABBIT_FOOT;
            case STREET -> Items.ENDER_EYE;
            case EMPEROR -> Items.CORNFLOWER;
            case SHARK -> Items.PRISMARINE_SHARD;
            case CROW -> Items.FEATHER;
            case DRAGON -> Items.DRAGON_BREATH;
            case NINJA -> Items.ENDER_PEARL;
            case BELO -> Items.BLACK_DYE;
            case MONK -> Items.BROWN_MUSHROOM;
            case GOTHAM -> ModItems.KING.get();
            case JOKER -> Items.PAPER;
            case GUARDIAN -> Items.SHIELD;
            case MAGE -> Items.AMETHYST_SHARD;
            case GENERAL -> ModItems.HALO.get();
            case ZOMBIE -> Items.ROTTEN_FLESH;
            case GENIUS -> Items.WHITE_BED;
            case GHOUL -> Items.REDSTONE;
            case DEMON -> Items.PINK_DYE;
            case DRIBBLER -> Items.CARVED_PUMPKIN;
            case EGOIST -> Items.DIAMOND;
            case VAMPIRE -> ModItems.MASK.get();
            default -> Items.NETHER_STAR; // skill nova sem ícone: não derruba o menu
        });
    }

    private SkillMenu() {}
}
