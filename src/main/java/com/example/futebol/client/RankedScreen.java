package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.ClientRanked;
import com.example.futebol.FootballSkill;
import com.example.futebol.Ranked;
import com.example.futebol.RankedLayout;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.RankedActionPacket;
import com.example.futebol.network.RankedPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ranqueado: times, banimentos e escolha. Só mostra o que o servidor mandou e envia os cliques; quem abre e fecha é RankedClient. */
public class RankedScreen extends Screen {
    private static final int GOLD = 0xFFD75E;
    private static final int GRAY = 0xBBBBBB;
    private static final int TEAM_ROWS = 10;

    private final Map<FootballSkill, ItemStack> icons = new HashMap<>();
    private int page;
    private int phase = Ranked.NONE;

    RankedScreen() {
        super(Component.translatable("screen.futebol.ranked"));
    }

    // -------------------------------------------------------------- apoio

    private double sheetX(double x) {
        return (x - RankedLayout.left(this.width, this.height)) / RankedLayout.scale(this.width, this.height);
    }

    private double sheetY(double y) {
        return (y - RankedLayout.top(this.width, this.height)) / RankedLayout.scale(this.width, this.height);
    }

    private static List<FootballSkill> skills() {
        return SkillMenu.order(ClientRanked::inPool);
    }

    private List<FootballSkill> shown() {
        List<FootballSkill> all = skills();
        page = SkillMenu.clampPage(page, all.size());
        return SkillMenu.page(all, page);
    }

    private static boolean myTurn() {
        RankedPacket s = ClientRanked.state;
        return s.phase() == Ranked.PICKS && s.turn() >= 0 && s.turn() == s.me();
    }

    /** Dá para clicar neste personagem agora? */
    private static boolean open(FootballSkill skill) {
        RankedPacket.Row me = ClientRanked.me();
        if (ClientRanked.state.phase() == Ranked.BANS) {
            return !me.ready() && (me.bans().contains(skill.ordinal())
                    || !ClientRanked.taken(skill.ordinal()) && me.bans().size() < ClientRanked.state.bansEach());
        }
        return myTurn() && !ClientRanked.taken(skill.ordinal()) && ClientFootballData.unlocked(skill);
    }

    /** O botão do meio vale agora? */
    private static boolean canConfirm() {
        RankedPacket.Row me = ClientRanked.me();
        return switch (ClientRanked.state.phase()) {
            case Ranked.TEAMS -> me.side() >= 0;
            case Ranked.BANS -> !me.ready() && me.bans().size() == ClientRanked.state.bansEach();
            case Ranked.PICKS -> myTurn() && ClientRanked.selected >= 0;
            default -> false;
        };
    }

    private static void send(int action, int skill) {
        ModNetwork.CHANNEL.sendToServer(new RankedActionPacket(action, skill));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ------------------------------------------------------------- desenho

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        if (!ClientRanked.showing()) {
            return; // fecha no próximo tick
        }
        if (phase != ClientRanked.state.phase()) {
            phase = ClientRanked.state.phase();
            page = 0;
        }
        double mx = sheetX(mouseX);
        double my = sheetY(mouseY);
        float scale = RankedLayout.scale(this.width, this.height);
        g.pose().pushPose();
        g.pose().translate(RankedLayout.left(this.width, this.height), RankedLayout.top(this.width, this.height), 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.fill(RankedLayout.PANEL_X, RankedLayout.PANEL_Y, RankedLayout.PANEL_X + RankedLayout.PANEL_W, RankedLayout.PANEL_Y + RankedLayout.PANEL_H, 0xE0181820);
        g.renderOutline(RankedLayout.PANEL_X, RankedLayout.PANEL_Y, RankedLayout.PANEL_W, RankedLayout.PANEL_H, 0xFFB0A080);
        if (phase == Ranked.TEAMS) {
            teams(g, mx, my);
        } else {
            row(g, true, RankedLayout.MY_ROW);
            row(g, false, RankedLayout.ENEMY_ROW);
            panel(g, mx, my);
        }
        g.pose().popPose();
    }

    private void center(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawCenteredString(this.font, text, x, y, color);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, Component text, boolean active, boolean hover) {
        RenderSystem.enableBlend();
        g.blitNineSliced(AbstractWidget.WIDGETS_LOCATION, x, y, w, h, 20, 4, 200, 20, 0, 46 + (!active ? 0 : hover ? 40 : 20));
        center(g, text, x + w / 2, y + (h - 8) / 2, active ? 0xFFFFFF : 0xA0A0A0);
    }

    private void confirm(GuiGraphics g, String key, double mx, double my) {
        button(g, RankedLayout.CONFIRM_X, RankedLayout.CONFIRM_Y, RankedLayout.CONFIRM_W, RankedLayout.CONFIRM_H, Component.translatable(key),
                canConfirm(), overConfirm(mx, my));
    }

    private static boolean overConfirm(double x, double y) {
        return RankedLayout.inside(x, y, RankedLayout.CONFIRM_X, RankedLayout.CONFIRM_Y, RankedLayout.CONFIRM_W, RankedLayout.CONFIRM_H);
    }

    private void teams(GuiGraphics g, double mx, double my) {
        RankedPacket s = ClientRanked.state;
        int top = RankedLayout.PANEL_Y;
        center(g, Component.translatable("screen.futebol.ranked.teams"), RankedLayout.W / 2, top + 7, 0xFFFFFF);
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? 82 : 238;
            center(g, side < s.labels().size() ? s.labels().get(side) : Component.translatable("screen.futebol.ranked.empty"), x, top + 24, GOLD);
            int line = 0;
            for (RankedPacket.Row row : s.rows()) {
                if (row.side() == side && line < TEAM_ROWS) {
                    String text = (row.ready() ? "✔ " : "") + row.name();
                    center(g, Component.literal(text), x, top + 38 + line++ * 10, row.ready() ? 0x7DFF7D : 0xFFFFFF);
                }
            }
        }
        g.drawCenteredString(this.font, "x", RankedLayout.W / 2, top + 24, GRAY);
        RankedPacket.Row me = ClientRanked.me();
        confirm(g, me.ready() ? "screen.futebol.ranked.not_ready" : "screen.futebol.ranked.ready", mx, my);
        List<String> none = s.rows().stream().filter(r -> r.side() < 0).map(RankedPacket.Row::name).toList();
        Component status = s.labels().size() > 2 ? Component.translatable("screen.futebol.ranked.many", s.labels().size())
                : s.labels().size() < 2 ? Component.translatable("screen.futebol.ranked.few")
                : me.side() < 0 ? Component.translatable("screen.futebol.ranked.no_shirt") : Component.translatable("screen.futebol.ranked.wait_ready");
        center(g, status, RankedLayout.W / 2, top + SkillMenu.DESC_Y, GOLD);
        if (!none.isEmpty()) {
            center(g, Component.literal(this.font.plainSubstrByWidth(Component.translatable("screen.futebol.ranked.watching", String.join(", ", none)).getString(), 300)),
                    RankedLayout.W / 2, top + SkillMenu.DESC_Y + 12, GRAY);
        }
        center(g, Component.translatable("screen.futebol.ranked.close"), RankedLayout.W / 2, top + SkillMenu.DESC_Y + 24, GRAY);
    }

    /** Uma fileira: os bans do time e, na escolha, também os personagens dele. */
    private void row(GuiGraphics g, boolean mine, int y) {
        RankedPacket s = ClientRanked.state;
        int side = mine ? ClientRanked.me().side() : 1 - ClientRanked.me().side();
        Component label = side >= 0 && side < s.labels().size() ? s.labels().get(side) : Component.empty();
        center(g, Component.translatable(mine ? "screen.futebol.ranked.mine" : "screen.futebol.ranked.enemy", label), RankedLayout.W / 2, y + 1, mine ? 0x8FD0FF : 0xFF9A8F);
        List<Integer> bans = ClientRanked.bans(mine);
        int slots = Math.max(ClientRanked.slots(mine), bans.size());
        boolean picking = phase == Ranked.PICKS;
        int size = RankedLayout.slotSize(slots, picking ? 140 : RankedLayout.W - 40);
        int top = y + RankedLayout.LABEL_H;
        for (int i = 0; i < slots; i++) {
            FootballSkill banned = i < bans.size() ? FootballSkill.byId(bans.get(i)) : null;
            SkillIcon.ban(g, banned, picking ? RankedLayout.smallBanX(i, slots) : RankedLayout.banX(i, slots), top, size);
            if (banned == null && !mine && phase == Ranked.BANS) {
                g.drawCenteredString(this.font, "?", RankedLayout.banX(i, slots) + size / 2, top + size / 2 - 4, 0xFF5555);
            }
        }
        if (!picking) {
            return;
        }
        List<RankedPacket.Row> team = s.rows().stream().filter(r -> r.side() == side).toList();
        int box = RankedLayout.slotSize(team.size(), 160);
        for (int i = 0; i < team.size(); i++) {
            int x = RankedLayout.pickX(i, team.size());
            FootballSkill pick = FootballSkill.byId(team.get(i).pick());
            SkillIcon.draw(g, pick, x, top, box);
            if (s.turn() >= 0 && s.rows().get(s.turn()) == team.get(i)) {
                g.renderOutline(x - 1, top - 1, box + 2, box + 2, 0xFF000000 | GOLD);
            }
        }
    }

    private Component title() {
        RankedPacket s = ClientRanked.state;
        RankedPacket.Row me = ClientRanked.me();
        if (phase == Ranked.BANS) {
            return me.ready() ? Component.translatable("screen.futebol.ranked.wait_bans") : Component.translatable("screen.futebol.ranked.bans", me.bans().size(), s.bansEach());
        }
        if (phase == Ranked.REVEAL) {
            return Component.translatable("screen.futebol.ranked.reveal");
        }
        return myTurn() ? Component.translatable("screen.futebol.ranked.my_turn")
                : s.turn() >= 0 ? Component.translatable("screen.futebol.ranked.turn", s.rows().get(s.turn()).name()) : Component.translatable("screen.futebol.ranked.starting");
    }

    private void panel(GuiGraphics g, double mx, double my) {
        int left = RankedLayout.PANEL_X;
        int top = RankedLayout.PANEL_Y;
        center(g, title(), RankedLayout.W / 2, top + 7, myTurn() ? GOLD : 0xFFFFFF);
        List<FootballSkill> shown = shown();
        int pages = SkillMenu.pages(skills().size());
        g.drawString(this.font, (page + 1) + "/" + pages, left + SkillMenu.PANEL_W - 10 - this.font.width((page + 1) + "/" + pages), top + 7, GRAY, false);
        RankedPacket.Row me = ClientRanked.me();
        FootballSkill described = FootballSkill.byId(ClientRanked.selected);
        for (int i = 0; i < shown.size(); i++) {
            FootballSkill skill = shown.get(i);
            int x = left + SkillMenu.buttonX(i);
            int y = top + SkillMenu.buttonY(i);
            boolean hover = RankedLayout.inside(mx, my, x, y, SkillMenu.BUTTON_W, SkillMenu.BUTTON_H);
            boolean banned = ClientRanked.state.rows().stream().anyMatch(r -> r.bans().contains(skill.ordinal()));
            SkillScreen.drawIcon(g, skill, icons.computeIfAbsent(skill, SkillMenu::icon), x - SkillMenu.ICON, y + 2);
            Component name = Component.translatable(skill.key());
            button(g, x, y, SkillMenu.BUTTON_W, SkillMenu.BUTTON_H, banned ? name.copy().withStyle(net.minecraft.ChatFormatting.STRIKETHROUGH) : name, open(skill), hover);
            if (banned) {
                g.fill(x - SkillMenu.ICON, y + 2, x - SkillMenu.ICON + 18, y + 20, 0x90C01010);
                g.renderOutline(x, y, SkillMenu.BUTTON_W, SkillMenu.BUTTON_H, 0xFFE02020);
            } else if (skill.ordinal() == ClientRanked.selected || me.pick() == skill.ordinal()) {
                g.renderOutline(x - 2, y - 2, SkillMenu.BUTTON_W + 4, SkillMenu.BUTTON_H + 4, 0xFFFFAA00);
            }
            if (hover) {
                described = skill;
            }
        }
        for (int step = -1; step <= 1; step += 2) {
            button(g, arrowX(step), top + SkillMenu.ARROW_Y, SkillMenu.ARROW_W, SkillMenu.ARROW_H, Component.literal(step < 0 ? "<" : ">"),
                    page + step >= 0 && page + step < pages, overArrow(step, mx, my));
        }
        if (phase != Ranked.REVEAL) {
            confirm(g, me.ready() && phase == Ranked.BANS ? "screen.futebol.ranked.confirmed" : "screen.futebol.ranked.confirm", mx, my);
        }
        if (described != null) {
            SkillScreen.describe(g, this.font, Component.translatable(described.key() + ".desc"), left + 10, top + SkillMenu.DESC_Y);
        }
    }

    private static int arrowX(int step) {
        return RankedLayout.PANEL_X + (step < 0 ? 14 : SkillMenu.PANEL_W - 14 - SkillMenu.ARROW_W);
    }

    private static boolean overArrow(int step, double x, double y) {
        return RankedLayout.inside(x, y, arrowX(step), RankedLayout.PANEL_Y + SkillMenu.ARROW_Y, SkillMenu.ARROW_W, SkillMenu.ARROW_H);
    }

    // ------------------------------------------------------------- cliques

    @Nullable
    private FootballSkill at(double x, double y) {
        List<FootballSkill> shown = shown();
        for (int i = 0; i < shown.size(); i++) {
            int left = RankedLayout.PANEL_X + SkillMenu.buttonX(i) - SkillMenu.ICON; // o ícone também vale
            if (RankedLayout.inside(x, y, left, RankedLayout.PANEL_Y + SkillMenu.buttonY(i), SkillMenu.BUTTON_W + SkillMenu.ICON, SkillMenu.BUTTON_H)) {
                return shown.get(i);
            }
        }
        return null;
    }

    private void turn(int step) {
        page = SkillMenu.clampPage(page + step, skills().size());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !ClientRanked.showing()) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        double x = sheetX(mouseX);
        double y = sheetY(mouseY);
        int now = ClientRanked.state.phase();
        if (overConfirm(x, y) && canConfirm()) {
            send(now == Ranked.TEAMS ? Ranked.READY : now == Ranked.BANS ? Ranked.CONFIRM : Ranked.PICK, now == Ranked.PICKS ? ClientRanked.selected : -1);
            return true;
        }
        if (now == Ranked.TEAMS) {
            return true;
        }
        for (int step = -1; step <= 1; step += 2) {
            if (overArrow(step, x, y)) {
                turn(step);
                return true;
            }
        }
        FootballSkill skill = at(x, y);
        if (skill != null && open(skill)) {
            if (now == Ranked.BANS) {
                send(Ranked.BAN, skill.ordinal());
            } else {
                ClientRanked.selected = skill.ordinal();
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta != 0.0D) {
            turn(delta > 0.0D ? -1 : 1);
        }
        return true;
    }

    /** ESC. Enquanto esperam por ele, abre o menu de pausa e a tela volta depois; senão fecha, e o H abre de novo. */
    @Override
    public void onClose() {
        Minecraft mc = this.minecraft;
        boolean leave = ClientRanked.canClose();
        if (leave) {
            ClientRanked.hide();
        }
        mc.setScreen(null);
        if (!leave) {
            mc.pauseGame(false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}