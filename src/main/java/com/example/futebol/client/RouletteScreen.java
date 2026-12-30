package com.example.futebol.client;

import com.example.futebol.ClientRoulette;
import com.example.futebol.FootballSkill;
import com.example.futebol.Rarity;
import com.example.futebol.Roulette;
import com.example.futebol.RouletteMath;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Roleta da Partida Aleatória. Só anima até o resultado que veio do servidor; quem abre e fecha é RouletteClient. */
public class RouletteScreen extends Screen {
    private static final int GRAY = 0xBBBBBB;

    RouletteScreen() {
        super(Component.translatable("screen.futebol.roulette"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        this.renderBackground(g);
        if (!ClientRoulette.showing()) {
            return; // fecha no próximo tick
        }
        int center = this.width / 2;
        int top = RouletteMath.top(this.height);
        // o "delta" das telas é o tempo do quadro, não a fração do tick: a fita usaria o valor errado e tremeria
        float time = Math.min(RouletteMath.SPIN, ClientRoulette.ticks + this.minecraft.getFrameTime());
        boolean done = ClientRoulette.finished();
        boolean canPick = ClientRoulette.canPick();

        g.drawCenteredString(this.font, this.title, center, top + RouletteMath.TITLE_Y, 0xFFFFFF);

        int boxY = top + RouletteMath.BOX_Y;
        int side = RouletteMath.WINDOW_W / 2;
        g.enableScissor(center - side, boxY, center + side, boxY + RouletteMath.BOX);
        int middle = RouletteMath.middle(time);
        for (int i = middle - 3; i <= middle + 3; i++) {
            if (i >= 0 && i < ClientRoulette.strip.size()) {
                SkillIcon.draw(g, ClientRoulette.strip.get(i), RouletteMath.boxX(this.width, i, time), boxY, RouletteMath.BOX);
            }
        }
        g.disableScissor();

        FootballSkill skill = ClientRoulette.skill;
        Rarity rarity = Rarity.of(skill);
        int color = rarity == null ? 0xFFFFFF : rarity.color;
        if (done) {
            int x = (this.width - RouletteMath.BOX) / 2;
            boolean hover = canPick && RouletteMath.overMiddle(this.width, this.height, mouseX, mouseY);
            g.renderOutline(x - 2, boxY - 2, RouletteMath.BOX + 4, RouletteMath.BOX + 4, hover ? 0xFFFFFFFF : 0xFF000000 | color);
        }

        RenderSystem.enableBlend();
        g.blit(SkillIcon.SELECTOR, center - RouletteMath.SELECTOR_W / 2, top + RouletteMath.SELECTOR_Y, RouletteMath.SELECTOR_W, RouletteMath.SELECTOR_H,
                1.0F, 0.0F, 31, 8, 33, 32);

        if (done) {
            g.drawCenteredString(this.font, Component.translatable(skill.key()), center, top + RouletteMath.NAME_Y, 0xFFFFFF);
            if (rarity != null) {
                g.drawCenteredString(this.font, Component.translatable(rarity.key()), center, top + RouletteMath.RARITY_Y, color);
            }
        }

        boolean hover = canPick && RouletteMath.overButton(this.width, this.height, mouseX, mouseY);
        int buttonY = top + RouletteMath.BUTTON_Y;
        float light = canPick ? 1.0F : 0.4F;
        RenderSystem.enableBlend();
        g.setColor(light, light, light, 1.0F);
        g.blit(SkillIcon.REROLL, center - RouletteMath.BUTTON_W / 2, buttonY, RouletteMath.BUTTON_W, RouletteMath.BUTTON_H, 2.0F, 17.0F,
                RouletteMath.BUTTON_W, RouletteMath.BUTTON_H, 64, 64);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        g.drawCenteredString(this.font, Component.translatable("screen.futebol.roulette.reroll"), center, buttonY + 9,
                hover ? 0xFFFFFF : canPick ? 0x7C9BFF : 0x606070);

        Component status;
        Component hint = null;
        if (!done) {
            status = Component.translatable("screen.futebol.roulette.spinning");
            hint = ClientRoulette.rerolled ? Component.translatable("screen.futebol.roulette.final") : null;
        } else if (!ClientRoulette.confirmed) {
            status = Component.translatable(canPick ? "screen.futebol.roulette.pick" : "screen.futebol.roulette.sending");
            hint = canPick ? Component.translatable("screen.futebol.roulette.once") : null;
        } else {
            status = ClientRoulette.drawing ? Component.translatable("screen.futebol.roulette.waiting", ClientRoulette.ready, ClientRoulette.total)
                    : Component.translatable("screen.futebol.roulette.chosen");
            hint = Component.translatable("screen.futebol.roulette.close");
        }
        g.drawCenteredString(this.font, status, center, top + RouletteMath.STATUS_Y, 0xFFD75E);
        if (hint != null) {
            g.drawCenteredString(this.font, hint, center, top + RouletteMath.HINT_Y, GRAY);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && ClientRoulette.canPick()) {
            boolean box = RouletteMath.overMiddle(this.width, this.height, x, y);
            if (box || RouletteMath.overButton(this.width, this.height, x, y)) {
                ClientRoulette.want(box ? Roulette.CONFIRM : Roulette.REROLL);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    /** ESC. Antes de escolher não dá para fugir da roleta, mas dá para pausar ou sair do mundo: ela volta quando o menu fechar. */
    @Override
    public void onClose() {
        Minecraft mc = this.minecraft;
        boolean leave = ClientRoulette.canClose();
        if (leave) {
            ClientRoulette.hide();
        }
        mc.setScreen(null);
        if (!leave) {
            mc.pauseGame(false); // só abre o menu quando não há outra tela
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
