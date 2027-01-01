package com.example.futebol.client;

import com.example.futebol.FootballSkill;
import com.example.futebol.FutebolMod;
import com.example.futebol.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Contas do menu H (ordem, páginas e posições), sem nada de janela: dá para testar sozinho. */
public final class SkillMenu {
    public static final int ROWS = 5;
    public static final int PER_PAGE = ROWS * 2;

    /** Sempre no fim da última página, nesta ordem. Isto é só a ordem do menu: quem fica trancado é FootballSkill.isSecret. */
    private static final List<FootballSkill> LAST = List.of(FootballSkill.GHOUL, FootballSkill.GOTHAM, FootballSkill.GENERAL, FootballSkill.VAMPIRE, FootballSkill.UMBER);

    /** As normais em ordem alfabética do nome em português, sem contar o artigo ("O Belo" fica no B). Vale igual em qualquer idioma. */
    private static final List<FootballSkill> ALPHABETICAL = List.of(
            FootballSkill.BELO, FootballSkill.CHAMELEON, FootballSkill.JOKER, FootballSkill.BOSS, FootballSkill.COBRA, FootballSkill.CROW,
            FootballSkill.DANCER, FootballSkill.DEMON, FootballSkill.DESTROYER, FootballSkill.SPEEDSTER, FootballSkill.DRAGON, FootballSkill.EGO, FootballSkill.EGOIST, FootballSkill.STREET,
            FootballSkill.GENIUS, FootballSkill.GUARDIAN, FootballSkill.EMPEROR, FootballSkill.LION, FootballSkill.LEOPARD,
            FootballSkill.MAGE, FootballSkill.BEST, FootballSkill.BLOCKER, FootballSkill.MONK, FootballSkill.DRIBBLER, FootballSkill.NINJA, FootballSkill.BODY, FootballSkill.SECOND, FootballSkill.SHARK,
            FootballSkill.ZOMBIE);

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

    /** Todas as que o jogador pode ver: as normais em ordem alfabética e, depois, as especiais. */
    public static List<FootballSkill> order(Predicate<FootballSkill> unlocked) {
        List<FootballSkill> list = new ArrayList<>();
        for (FootballSkill skill : ALPHABETICAL) {
            if (unlocked.test(skill)) {
                list.add(skill);
            }
        }
        for (FootballSkill skill : FootballSkill.values()) { // skill nova que esqueceram de pôr nas listas: não some do menu
            if (!ALPHABETICAL.contains(skill) && !LAST.contains(skill) && unlocked.test(skill)) {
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

    /** Ícone tirado de uma imagem: o pedaço (u, v, w, h) de uma textura de texW x texH, desenhado com drawW x drawH. */
    public record Picture(ResourceLocation texture, int u, int v, int w, int h, int texW, int texH, int drawW, int drawH) {
        private static Picture effect(String name) {
            return whole(new ResourceLocation("textures/mob_effect/" + name + ".png"), 18, 18, 1);
        }

        private static Picture whole(ResourceLocation texture, int w, int h, int zoom) {
            return new Picture(texture, 0, 0, w, h, w, h, w * zoom, h * zoom);
        }
    }

    /** Imagem da skill, ou null para as que usam um item (veja icon). */
    @Nullable
    public static Picture picture(FootballSkill skill) {
        return switch (skill) {
            case COBRA -> Picture.effect("poison");
            case STREET -> Picture.effect("blindness");
            case BELO -> Picture.effect("invisibility");
            case GENIUS -> Picture.effect("glowing");
            case DEMON -> Picture.effect("darkness");
            case DRIBBLER -> Picture.effect("bad_omen");
            case LEOPARD -> Picture.effect("speed");
            // estas duas são de versões mais novas do jogo e vão dentro do mod
            case DESTROYER -> Picture.whole(new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/destruidor.png"), 18, 18, 1);
            case LION -> Picture.whole(new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/leao.png"), 8, 7, 2);
            case NINJA -> Picture.whole(new ResourceLocation("textures/item/empty_armor_slot_helmet.png"), 16, 16, 1);
            case JOKER -> Picture.whole(new ResourceLocation("textures/particle/angry.png"), 8, 8, 2);
            case GUARDIAN -> new Picture(new ResourceLocation("textures/gui/accessibility.png"), 2, 2, 16, 16, 32, 64, 16, 16); // só o miolo do botão
            default -> null;
        };
    }

    public static ItemStack icon(FootballSkill skill) {
        return new ItemStack(switch (skill) {
            case COBRA -> Items.SPIDER_EYE;
            case CHAMELEON -> Items.REPEATING_COMMAND_BLOCK;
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
            case MONK -> Items.BROWN_DYE;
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
            case UMBER -> ModItems.UMBER_GLASSES.get();
            case SECOND -> Items.WITHER_ROSE;
            case SPEEDSTER -> Items.FIRE_CHARGE;
            case EGO -> ModItems.BALL.get();
            case BLOCKER -> Items.GOLDEN_CHESTPLATE;
            case BEST -> Items.NETHER_STAR;
            case BOSS -> Items.GOAT_HORN;
            case BODY -> Items.DIAMOND_CHESTPLATE;
            case DANCER -> Items.MUSIC_DISC_PIGSTEP;
            default -> Items.NETHER_STAR; // skill nova sem ícone: não derruba o menu
        });
    }

    private SkillMenu() {}
}
