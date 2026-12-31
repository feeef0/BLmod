package com.example.futebol.client;

import com.example.futebol.FootballSkill;
import com.example.futebol.FutebolMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Ícone do personagem dentro da "caixa de personagem" (roleta e barra da ULT). */
public final class SkillIcon {
    public static final ResourceLocation BOX = new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/roleta/caixa.png");      // 16x16
    public static final ResourceLocation SELECTOR = new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/roleta/seletor.png"); // 33x32, desenho em (1,0)-(31,7)
    public static final ResourceLocation REROLL = new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/roleta/rerrol.png");    // 64x64, desenho em (2,17)-(61,42)

    public static final ResourceLocation BAN = new ResourceLocation(FutebolMod.MOD_ID, "textures/gui/roleta/ban.png");          // 16x16, só a moldura

    /** Quadradinho vermelho de banimento; sem personagem, vazio. */
    public static void ban(GuiGraphics g, @Nullable FootballSkill skill, int x, int y, int size) {
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xA0141418);
        draw(g, skill, x, y, size, BAN);
    }

    /** Caixa de size x size com o ícone no meio (ou vazia). */
    public static void draw(GuiGraphics g, @Nullable FootballSkill skill, float x, float y, int size) {
        draw(g, skill, x, y, size, BOX);
    }

    private static void draw(GuiGraphics g, @Nullable FootballSkill skill, float x, float y, int size, ResourceLocation frame) {
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.blit(frame, 0, 0, size, size, 0.0F, 0.0F, 16, 16, 16, 16);
        if (skill == null) {
            g.pose().popPose();
            RenderSystem.disableBlend();
            return;
        }
        g.pose().translate(size / 2.0F, size / 2.0F, 0.0F);
        float scale = size / 26.0F; // o ícone tem 16 a 18 pixels
        g.pose().scale(scale, scale, 1.0F);
        if (dark(skill)) {
            g.fill(-9, -9, 9, 9, 0xFFB4BCC4);
        }
        SkillMenu.Picture pic = SkillMenu.picture(skill);
        if (pic == null) {
            item(g, skill, SkillMenu.icon(skill), 0.0F, 0.0F);
            RenderSystem.enableBlend();
        } else {
            RenderSystem.enableBlend();
            g.blit(pic.texture(), -pic.drawW() / 2, -pic.drawH() / 2, pic.drawW(), pic.drawH(), pic.u(), pic.v(), pic.w(), pic.h(), pic.texW(), pic.texH());
        }
        g.pose().popPose();
        RenderSystem.disableBlend();
    }

    /** Ícone escuro: sumia na caixa preta e ganha um fundo claro. */
    static boolean dark(FootballSkill skill) {
        return skill == FootballSkill.NINJA || skill == FootballSkill.DEMON || skill == FootballSkill.SECOND || skill == FootballSkill.UMBER;
    }

    /** Item com o meio em (x, y). O modelo da bola é maior que um item e fica baixo no inventário: aqui encolhe e sobe. */
    static void item(GuiGraphics g, FootballSkill skill, ItemStack stack, float x, float y) {
        boolean ball = skill == FootballSkill.EGO;
        g.pose().pushPose();
        g.pose().translate(x, ball ? y - 4.9F : y, 0.0F);
        if (ball) {
            g.pose().scale(0.76F, 0.76F, 1.0F);
        }
        g.renderItem(stack, -8, -8);
        g.pose().popPose();
    }

    private SkillIcon() {}
}