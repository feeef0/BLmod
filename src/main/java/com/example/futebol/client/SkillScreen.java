package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.FootballSkill;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.SelectSkillPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Menu de escolha da skill (tecla H), em páginas de 10. Trocar de skill zera a barra de ULT. */
public class SkillScreen extends Screen {
    private List<FootballSkill> skills = List.of();   // todas, na ordem do menu
    private List<FootballSkill> shown = List.of();    // as desta página
    private final List<ItemStack> icons = new ArrayList<>();
    private int page = -1; // -1 = ainda não abriu
    private int left;
    private int top;

    public SkillScreen() {
        super(Component.translatable("screen.futebol.skills"));
    }

    @Override
    protected void init() {
        left = (this.width - SkillMenu.PANEL_W) / 2;
        top = (this.height - SkillMenu.PANEL_H) / 2;
        skills = SkillMenu.order(ClientFootballData::unlocked); // os secretos só entram na lista de quem desbloqueou
        page = page < 0 ? SkillMenu.pageOf(skills, FootballSkill.byId(ClientFootballData.skill)) : SkillMenu.clampPage(page, skills.size());
        shown = SkillMenu.page(skills, page);
        icons.clear();
        for (int i = 0; i < shown.size(); i++) {
            final FootballSkill skill = shown.get(i);
            icons.add(SkillMenu.icon(skill));
            this.addRenderableWidget(Button.builder(Component.translatable(skill.key()), b -> choose(skill))
                    .bounds(left + SkillMenu.buttonX(i), top + SkillMenu.buttonY(i), SkillMenu.BUTTON_W, SkillMenu.BUTTON_H).build());
        }
        arrow("<", left + 14, -1);
        arrow(">", left + SkillMenu.PANEL_W - 14 - SkillMenu.ARROW_W, 1);
    }

    private void arrow(String text, int x, int step) {
        Button button = this.addRenderableWidget(Button.builder(Component.literal(text), b -> turn(step))
                .bounds(x, top + SkillMenu.ARROW_Y, SkillMenu.ARROW_W, SkillMenu.ARROW_H).build());
        button.active = SkillMenu.clampPage(page + step, skills.size()) != page;
    }

    private boolean turn(int step) {
        int next = SkillMenu.clampPage(page + step, skills.size());
        if (next == page) {
            return false;
        }
        page = next;
        this.rebuildWidgets();
        return true;
    }

    /** Desbloqueou com o menu aberto: a opção nova aparece na hora, sem sair da página. */
    @Override
    public void tick() {
        if (!SkillMenu.order(ClientFootballData::unlocked).equals(skills)) {
            this.rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return (delta != 0.0D && turn(delta > 0.0D ? -1 : 1)) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            turn(key == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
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
        g.fill(left, top, left + SkillMenu.PANEL_W, top + SkillMenu.PANEL_H, 0xE0181820);
        g.renderOutline(left, top, SkillMenu.PANEL_W, SkillMenu.PANEL_H, 0xFFB0A080);
        g.drawCenteredString(this.font, this.title, left + SkillMenu.PANEL_W / 2, top + 7, 0xFFFFFF);
        g.drawCenteredString(this.font, (page + 1) + "/" + SkillMenu.pages(skills.size()),
                left + SkillMenu.PANEL_W / 2, top + SkillMenu.ARROW_Y + 6, 0xFFFFFF);

        FootballSkill current = FootballSkill.byId(ClientFootballData.skill);
        FootballSkill described = current;
        for (int i = 0; i < shown.size(); i++) {
            int x = left + SkillMenu.buttonX(i);
            int y = top + SkillMenu.buttonY(i);
            drawIcon(g, shown.get(i), icons.get(i), x - SkillMenu.ICON, y + 2);
            if (shown.get(i) == current) {
                g.renderOutline(x - 2, y - 2, SkillMenu.BUTTON_W + 4, SkillMenu.BUTTON_H + 4, 0xFFFFAA00);
            }
            if (mouseX >= x && mouseX < x + SkillMenu.BUTTON_W && mouseY >= y && mouseY < y + SkillMenu.BUTTON_H) {
                described = shown.get(i); // descrição da skill sob o mouse (ou da escolhida)
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (described != null) {
            describe(g, this.font, Component.translatable(described.key() + ".desc"), left + 10, top + SkillMenu.DESC_Y);
        }
    }

    /** Quadradinho cinza de 18x18, como o do inventário (os ícones escuros sumiam no painel), com o ícone no meio. */
    static void drawIcon(GuiGraphics g, FootballSkill skill, ItemStack stack, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        SkillMenu.Picture pic = SkillMenu.picture(skill);
        if (pic == null) {
            SkillIcon.item(g, skill, stack, x + 9, y + 9);
            return;
        }
        RenderSystem.enableBlend(); // os efeitos têm bordas meio transparentes
        g.blit(pic.texture(), x + (18 - pic.drawW()) / 2, y + (18 - pic.drawH()) / 2, pic.drawW(), pic.drawH(),
                pic.u(), pic.v(), pic.w(), pic.h(), pic.texW(), pic.texH());
        RenderSystem.disableBlend();
    }

    /** Até 3 linhas; se o texto for maior, a letra diminui para continuar cabendo no painel. */
    static void describe(GuiGraphics g, Font font, Component text, int x, int y) {
        int width = SkillMenu.PANEL_W - 20;
        float scale = 1.0F;
        List<FormattedCharSequence> lines = font.split(text, width);
        while (lines.size() * 9 * scale > SkillMenu.DESC_H && scale > 0.5F) {
            scale -= 0.125F;
            lines = font.split(text, (int) (width / scale));
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), 0, i * 9, 0xBBBBBB, false);
        }
        g.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
