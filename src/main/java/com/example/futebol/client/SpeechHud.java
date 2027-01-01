package com.example.futebol.client;

import com.example.futebol.ClientSpeech;
import com.example.futebol.FootballSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Falas dos personagens: a da ULT em cima da hotbar e a do gol, grande. Palavra toda em maiúsculo treme. */
public final class SpeechHud {
    private static final int ROW = 11;

    /** Uma letra no lugar dela, contando do canto esquerdo da linha. */
    public record Glyph(String letter, float x, int row, int index, boolean shakes) {}

    public record Layout(List<Glyph> glyphs, float[] widths) {
        public int rows() {
            return widths.length;
        }
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        ClientSpeech.Line ult = ClientSpeech.ult();
        if (ult != null) {
            float alpha = fade(ClientSpeech.ultAge(), ult.millis());
            Layout layout = layout(ult.text(), mc.font::width, Math.min(width - 24, 300), allShake(ult.skill())); // a do EGO é toda em maiúsculo, menos o nick
            // logo acima dos avisos do mod (barra de ação), que sobem junto com a vida e a armadura
            int bottom = height - Math.max(Math.max(gui.leftHeight, gui.rightHeight) + 9, 68) - 4;
            int top = bottom - layout.rows() * ROW;
            g.drawManaged(() -> {
                draw(g, mc.font, layout, ult.skill(), width / 2.0F, top, alpha);
                if (ult.speaker() != mc.player.getId() && alpha > 0.05F) {
                    g.drawString(mc.font, ult.name(), (width - mc.font.width(ult.name())) / 2, top - 10, argb(0xC8C8C8, alpha), true);
                }
            });
        }
        ClientSpeech.Line goal = ClientSpeech.goal();
        if (goal != null) {
            int age = ClientSpeech.goalAge();
            float alpha = fade(age, goal.millis());
            float scale = goalScale(goal, mc.font::width, width, height);
            Layout layout = goalLayout(goal, mc.font::width, width, scale);
            float late = 1.0F - Mth.clamp(age / 180.0F, 0.0F, 1.0F);
            g.pose().pushPose();
            g.pose().translate(width / 2.0F, height * 0.36F, 0.0F);
            scale *= 1.0F + 0.5F * late * late; // chega maior e encaixa
            g.pose().scale(scale, scale, 1.0F);
            g.drawManaged(() -> draw(g, mc.font, layout, goal.skill(), 0.0F, -layout.rows() * ROW / 2.0F, alpha));
            g.pose().popPose();
        }
    }

    private static float fade(int age, int millis) {
        return Mth.clamp(Math.min(age / 150.0F, (millis - age) / 450.0F), 0.0F, 1.0F);
    }

    public static Layout goalLayout(ClientSpeech.Line line, ToIntFunction<String> font, int width, float scale) {
        return layout(line.text(), font, width * 0.92F / scale, line.skill() != FootballSkill.EGO && allShake(line.skill()));
    }

    /** Fala toda em maiúsculo com um nick no meio: treme o nick também. */
    private static boolean allShake(FootballSkill skill) {
        return skill == FootballSkill.DESTROYER || skill == FootballSkill.EGO || skill == FootballSkill.BODY || skill == FootballSkill.DANCER;
    }

    /** A maior letra que cabe: sem passar dos lados e sem cobrir mais que uns 40% da altura. */
    public static float goalScale(ClientSpeech.Line line, ToIntFunction<String> font, int width, int height) {
        for (float scale = 4.5F; scale > 1.0F; scale -= 0.25F) {
            Layout layout = goalLayout(line, font, width, scale);
            boolean fits = layout.rows() * ROW * scale <= height * 0.42F;
            for (float w : layout.widths()) {
                fits &= w * scale <= width * 0.92F;
            }
            if (fits) {
                return scale;
            }
        }
        return 1.0F;
    }

    // ---------------------------------------------------------------- texto

    public static Layout layout(String text, ToIntFunction<String> font, float max, boolean allShake) {
        String[] words = text.split("\\s+");
        List<Glyph> glyphs = new ArrayList<>();
        List<Float> widths = new ArrayList<>();
        int space = font.applyAsInt(" ");
        float x = 0.0F;
        int index = 0;
        for (int w = 0; w < words.length; w++) {
            float size = 0.0F;
            for (int c : words[w].codePoints().toArray()) {
                size += font.applyAsInt(Character.toString(c));
            }
            if (x > 0.0F && x + space + size > max) {
                widths.add(x);
                x = 0.0F;
            } else if (x > 0.0F) {
                x += space;
            }
            boolean shakes = allShake || shakes(words, w);
            for (int c : words[w].codePoints().toArray()) {
                String letter = Character.toString(c);
                glyphs.add(new Glyph(letter, x, widths.size(), index++, shakes));
                x += font.applyAsInt(letter);
            }
        }
        widths.add(x);
        float[] sizes = new float[widths.size()];
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = widths.get(i);
        }
        return new Layout(glyphs, sizes);
    }

    /** Toda em maiúsculo. Palavra de uma letra só ("A", "É") vale se a vizinha também for. */
    public static boolean shakes(String[] words, int i) {
        int letters = capitals(words[i]);
        return letters > 1 || (letters == 1 && ((i > 0 && capitals(words[i - 1]) > 1) || (i + 1 < words.length && capitals(words[i + 1]) > 1)));
    }

    /** Quantas letras tem, se forem todas maiúsculas; senão, 0. */
    private static int capitals(String word) {
        int n = 0;
        for (int c : word.codePoints().toArray()) {
            if (Character.isLetter(c)) {
                if (!Character.isUpperCase(c)) {
                    return 0;
                }
                n++;
            }
        }
        return n;
    }

    // -------------------------------------------------------------- desenho

    private static void draw(GuiGraphics g, Font font, Layout layout, FootballSkill skill, float centerX, float top, float alpha) {
        if (alpha < 0.05F) {
            return; // a fonte do jogo desenha opaco quando a transparência é quase total
        }
        int total = layout.glyphs().size();
        int outline = argb(skill == FootballSkill.SECOND ? 0xFF3D68 : lightOutline(skill, total) ? 0xE6E6E6 : 0x101010, alpha * alpha); // preto com aura vermelha rosada
        long beat = System.currentTimeMillis() / 45L;
        for (int pass = 0; pass < 2; pass++) { // primeiro todos os contornos, depois as letras
            for (Glyph q : layout.glyphs()) {
                float x = centerX - layout.widths()[q.row()] / 2.0F + q.x();
                float y = top + q.row() * ROW;
                if (q.shakes()) {
                    x += jitter(beat, q.index() * 2);
                    y += jitter(beat, q.index() * 2 + 1);
                }
                if (pass == 0 && alpha > 0.3F) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            if (dx != 0 || dy != 0) {
                                g.drawString(font, q.letter(), x + dx * 0.7F, y + dy * 0.7F, outline, false);
                            }
                        }
                    }
                } else if (pass == 1) {
                    g.drawString(font, q.letter(), x, y, argb(color(skill, q.index(), total), alpha), false);
                }
            }
        }
    }

    /** Tremida de cada letra, de -0,9 a 0,9 pixel, trocada umas 22 vezes por segundo. */
    public static float jitter(long beat, int seed) {
        int h = Mth.murmurHash3Mixer((int) beat * 31 + seed * 7919 + 17);
        return ((h & 1023) / 1023.0F - 0.5F) * 1.8F;
    }

    private static int argb(int rgb, float alpha) {
        return Math.max(8, (int) (alpha * 255.0F)) << 24 | rgb;
    }

    /** Letra escura (preto, marrom, roxo) leva contorno claro para dar para ler. */
    public static boolean lightOutline(FootballSkill skill, int total) {
        for (int i = 0; i < total; i++) {
            int c = color(skill, i, total);
            if ((c >> 16 & 255) * 0.3F + (c >> 8 & 255) * 0.59F + (c & 255) * 0.11F < 100.0F) {
                return true;
            }
        }
        return false;
    }

    public static int color(FootballSkill skill, int index, int total) {
        return switch (skill) {
            case COBRA -> 0x3BD65A;
            case CHAMELEON -> 0xB45CFF;
            case DESTROYER -> 0x2FF3FF;
            case LION -> 0xFF2A2A;
            case LEOPARD -> 0xFF4F7B;
            case STREET -> 0xFF8C1A;
            case EMPEROR, DEMON -> 0x7FD4FF;
            case SHARK -> 0xFF8AD0;
            case CROW -> 0x5B1FA0;
            case DRAGON -> 0xFFC21F;
            case NINJA -> 0x9CFF8A;
            case BELO, SECOND -> 0x080808;
            case SPEEDSTER -> 0xFFA01E;
            case BLOCKER -> 0xFFE11A;
            case BEST -> 0xE8F6FF;
            case BOSS -> 0x7CFF4F;
            case BODY -> 0x5CE1FF;
            case DANCER -> 0xFF4FE0;
            case EGO -> index % 2 == 0 ? 0x89CFF0 : 0xFFFFFF; // letra azul bebê, letra branca
            case MONK -> 0x8A5430;
            case JOKER, DRIBBLER -> 0xFF7A1A;
            case GUARDIAN, GENIUS -> 0xFFFFFF;
            case MAGE -> 0xC9B0FF;
            case EGOIST -> 0x3A78FF;
            case ZOMBIE -> switch (Mth.murmurHash3Mixer(index + 5) & 3) { // roxo estragado: manchado de podre
                case 0 -> 0x5E6B3A;
                case 1 -> 0x4E3352;
                default -> 0x7A4A86;
            };
            case GHOUL -> (int) (255.0F * (1.0F - 0.95F * index / Math.max(1, total - 1))) << 16 | 0x0A0A0A; // de vermelho a preto
            case GOTHAM -> 0xE8E8E8;
            case GENERAL -> 0xFFD75E;
            case VAMPIRE -> 0xC0102A;
            case UMBER -> { // de preto a roxo
                float t = index / (float) Math.max(1, total - 1);
                yield (int) (10.0F + 134.0F * t) << 16 | (int) (10.0F + 20.0F * t) << 8 | (int) (10.0F + 225.0F * t);
            }
        };
    }

    private SpeechHud() {}
}
