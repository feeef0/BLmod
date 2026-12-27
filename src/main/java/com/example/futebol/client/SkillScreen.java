package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.FootballSkill;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.SelectSkillPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menu de escolha da skill (tecla H). Trocar de skill zera a barra de ULT. */
public class SkillScreen extends Screen {
    private static final int PANEL_W = 250;
    private static final int PANEL_H = 214;

    private int left;
    private int top;

    public SkillScreen() {
        super(Component.translatable("screen.futebol.skills"));
    }

    @Override
    protected void init() {
        left = (this.width - PANEL_W) / 2;
        top = (this.height - PANEL_H) / 2;
        FootballSkill[] skills = FootballSkill.values();
        for (int i = 0; i < skills.length; i++) {
            final FootballSkill skill = skills[i];
            this.addRenderableWidget(Button.builder(Component.translatable(skill.key()), b -> choose(skill))
                    .bounds(left + 40, top + 28 + i * 22, 170, 20).build());
        }
    }

    private void choose(FootballSkill skill) {
        if (ClientFootballData.skill != skill.ordinal()) {
            ModNetwork.CHANNEL.sendToServer(new SelectSkillPacket(skill.ordinal()));
        }
        this.onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE0181820);
        g.renderOutline(left, top, PANEL_W, PANEL_H, 0xFFB0A080);
        g.drawCenteredString(this.font, this.title, left + PANEL_W / 2, top + 10, 0xFFFFFF);

        FootballSkill[] skills = FootballSkill.values();
        ItemStack[] icons = {new ItemStack(Items.SPIDER_EYE), new ItemStack(Items.SLIME_BALL),
                new ItemStack(Items.TNT), new ItemStack(Items.BLAZE_POWDER),
                new ItemStack(Items.RABBIT_FOOT), new ItemStack(Items.ENDER_EYE)};
        FootballSkill current = FootballSkill.byId(ClientFootballData.skill);
        for (int i = 0; i < skills.length; i++) {
            g.renderItem(icons[i], left + 16, top + 30 + i * 22);
            if (skills[i] == current) {
                g.renderOutline(left + 38, top + 27 + i * 22, 174, 22, 0xFFFFAA00);
            }
        }
        super.render(g, mouseX, mouseY, partialTick);

        FootballSkill shown = current;
        for (int i = 0; i < skills.length; i++) { // descrição da skill sob o mouse (ou da escolhida)
            int by = top + 28 + i * 22;
            if (mouseX >= left + 40 && mouseX <= left + 210 && mouseY >= by && mouseY <= by + 20) {
                shown = skills[i];
            }
        }
        if (shown != null) {
            g.drawWordWrap(this.font, Component.translatable(shown.key() + ".desc"), left + 14, top + 164, PANEL_W - 28, 0xBBBBBB);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
