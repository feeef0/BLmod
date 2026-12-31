package com.example.futebol.client;

import com.example.futebol.BallEntity;
import com.example.futebol.Match;
import com.example.futebol.MatchBlock;
import com.example.futebol.MatchData;
import com.example.futebol.TeamBlock;
import com.example.futebol.network.MatchActionPacket;
import com.example.futebol.network.MatchStatePacket;
import com.example.futebol.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Menu do Bloco de Partida. Só mostra o que o servidor manda e envia os cliques: quem decide é o servidor. */
public class MatchScreen extends Screen {
    private static final int PANEL_W = 220;
    private static final int PANEL_H = 150;
    private static final int[] STEPS = {-60, -10, 10, 60};

    private MatchStatePacket state;
    private int ticks; // relógio andando entre um aviso do servidor e outro
    private int left;
    private int top;

    private MatchScreen(MatchStatePacket state) {
        super(Component.translatable("screen.futebol.match"));
        this.state = state;
    }

    public static void receive(MatchStatePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MatchScreen screen && screen.state.pos().equals(packet.pos())) {
            screen.state = packet;
            screen.ticks = 0;
            screen.rebuildWidgets();
        } else if (packet.open() && mc.player != null) {
            mc.setScreen(new MatchScreen(packet));
        }
    }

    @Override
    protected void init() {
        left = (this.width - PANEL_W) / 2;
        top = (this.height - PANEL_H) / 2;
        if (state.running() || state.drawing()) {
            this.addRenderableWidget(Button.builder(Component.translatable("screen.futebol.match.stop"), b -> send(Match.STOP, 0))
                    .bounds(left + 40, top + 96, PANEL_W - 80, 20).build());
            return;
        }
        int[] x = {8, 50, 134, 176};
        String[] labels = {"-1m", "-10s", "+10s", "+1m"};
        for (int i = 0; i < 4; i++) {
            final int step = STEPS[i];
            Button button = Button.builder(Component.literal(labels[i]), b -> send(Match.ADJUST, step))
                    .bounds(left + x[i], top + 44, 36, 20).build();
            button.active = step < 0 ? state.seconds() > MatchData.MIN_SECONDS : state.seconds() < MatchData.MAX_SECONDS;
            this.addRenderableWidget(button);
        }
        startButton("screen.futebol.match.common", Match.START, left + 8, 96, PANEL_W / 2 - 10);
        startButton("screen.futebol.match.random", Match.START_RANDOM, left + PANEL_W / 2 + 2, 96, PANEL_W / 2 - 10);
        startButton("screen.futebol.match.ranked", Match.START_RANKED, left + 8, 120, PANEL_W - 16);
    }

    private void startButton(String key, int action, int x, int y, int w) {
        this.addRenderableWidget(Button.builder(Component.translatable(key), b -> {
            send(action, 0);
            this.onClose();
        }).bounds(x, top + y, w, 20).build());
    }

    private void send(int action, int delta) {
        ModNetwork.CHANNEL.sendToServer(new MatchActionPacket(state.pos(), action, delta));
    }

    @Override
    public void tick() {
        ticks++;
        LocalPlayer player = this.minecraft.player;
        if (player == null || !(player.level().getBlockState(state.pos()).getBlock() instanceof MatchBlock)
                || player.distanceToSqr(state.pos().getCenter()) > 100.0D) {
            this.onClose(); // quebraram o bloco, ou ele foi levado para longe
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int center = left + PANEL_W / 2;
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE0181820);
        g.renderOutline(left, top, PANEL_W, PANEL_H, 0xFFB0A080);
        g.drawCenteredString(this.font, this.title, center, top + 10, 0xFFFFFF);
        if (state.drawing()) {
            g.drawCenteredString(this.font, Component.translatable("screen.futebol.match.drawing"), center, top + 40, 0xFFD75E);
            g.drawCenteredString(this.font, Component.translatable("screen.futebol.match.ready", state.ready(), state.total()), center, top + 58, 0xFFFFFF);
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }
        g.drawCenteredString(this.font, Component.translatable(state.running() ? "screen.futebol.match.left" : "screen.futebol.match.time"),
                center, top + 28, 0xBBBBBB);
        int seconds = state.running() ? Math.max(0, state.left() - ticks / 20) : state.seconds();
        g.drawCenteredString(this.font, Match.clock(seconds), center, top + 50, 0xFFD75E);
        g.drawCenteredString(this.font, Component.translatable("message.futebol.score", state.red(), state.blue()), center, top + 76, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** De chuteiras o botão de usar é o passe: mirando num bloco de partida ou de times, sem bola por perto, ele clica no bloco. */
    static boolean aimsAtBlock(Minecraft mc, LocalPlayer player) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        Block block = player.level().getBlockState(hit.getBlockPos()).getBlock();
        return (block instanceof MatchBlock || block instanceof TeamBlock)
                && player.level().getEntitiesOfClass(BallEntity.class, player.getBoundingBox().inflate(1.5D), b -> !b.isDead()).isEmpty();
    }
}
