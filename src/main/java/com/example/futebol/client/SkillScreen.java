package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.FootballSkill;
import com.example.futebol.ModItems;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.SelectSkillPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Menu de escolha da skill (tecla H). Trocar de skill zera a barra de ULT. */
public class SkillScreen extends Screen {
    private static final int PANEL_W = 316;
    private static final int PANEL_H = 220;

    private static final int BUTTON_W = 78;

    private final List<FootballSkill> skills = new ArrayList<>();
    private int left;
    private int top;

    public SkillScreen() {
        super(Component.translatable("screen.futebol.skills"));
    }

    @Override
    protected void init() {
        left = (this.width - PANEL_W) / 2;
        top = (this.height - PANEL_H) / 2;
        skills.clear();
        for (FootballSkill skill : FootballSkill.values()) { // os secretos só entram na lista de quem desbloqueou
            if (ClientFootballData.unlocked(skill)) {
                skills.add(skill);
            }
        }
        for (int i = 0; i < skills.size(); i++) {
            final FootballSkill skill = skills.get(i);
            this.addRenderableWidget(Button.builder(Component.translatable(skill.key()), b -> choose(skill))
                    .bounds(buttonX(i), buttonY(i), BUTTON_W, 18).build());
        }
    }

    /** Desbloqueou com o menu aberto: a opção nova aparece na hora. */
    @Override
    public void tick() {
        for (FootballSkill skill : FootballSkill.values()) {
            if (ClientFootballData.unlocked(skill) && !skills.contains(skill)) {
                this.rebuildWidgets();
                return;
            }
        }
    }

    // três colunas: as 21 skills cabem na tela mesmo com a escala de interface grande
    private int buttonX(int i) {
        return left + 26 + (i % 3) * 100;
    }

    private int buttonY(int i) {
        return top + 28 + (i / 3) * 20;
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

        ItemStack[] icons = {new ItemStack(Items.SPIDER_EYE), new ItemStack(Items.SLIME_BALL),
                new ItemStack(Items.TNT), new ItemStack(Items.BLAZE_POWDER),
                new ItemStack(Items.RABBIT_FOOT), new ItemStack(Items.ENDER_EYE),
                new ItemStack(Items.CORNFLOWER), new ItemStack(Items.PRISMARINE_SHARD),
                new ItemStack(Items.FEATHER), new ItemStack(Items.DRAGON_BREATH),
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.BLACK_DYE),
                new ItemStack(Items.BROWN_MUSHROOM), new ItemStack(ModItems.KING.get()),
                new ItemStack(Items.PAPER), new ItemStack(Items.SHIELD),
                new ItemStack(Items.AMETHYST_SHARD), new ItemStack(ModItems.HALO.get()),
                new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.WHITE_BED), new ItemStack(Items.REDSTONE)}; // na ordem do FootballSkill
        FootballSkill current = FootballSkill.byId(ClientFootballData.skill);
        for (int i = 0; i < skills.size(); i++) {
            g.renderItem(icons[skills.get(i).ordinal()], buttonX(i) - 20, buttonY(i) + 1);
            if (skills.get(i) == current) {
                g.renderOutline(buttonX(i) - 2, buttonY(i) - 1, BUTTON_W + 4, 20, 0xFFFFAA00);
            }
        }
        super.render(g, mouseX, mouseY, partialTick);

        FootballSkill shown = current;
        for (int i = 0; i < skills.size(); i++) { // descrição da skill sob o mouse (ou da escolhida)
            int bx = buttonX(i);
            int by = buttonY(i);
            if (mouseX >= bx && mouseX <= bx + BUTTON_W && mouseY >= by && mouseY <= by + 18) {
                shown = skills.get(i);
            }
        }
        if (shown != null) {
            g.drawWordWrap(this.font, Component.translatable(shown.key() + ".desc"), left + 14, top + 174, PANEL_W - 28, 0xBBBBBB);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
