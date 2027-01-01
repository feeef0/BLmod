package com.example.futebol.client;

import com.example.futebol.ClientRankedTable;
import com.example.futebol.FutebolMod;
import com.example.futebol.RankedScore;
import com.example.futebol.network.RankedTablePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Durante o ranqueado, a tecla da lista de jogadores (TAB) mostra a tabela no lugar da lista normal do jogo. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RankedTable {
    private static final String[] COLUMNS = {"goals", "passes", "steals", "saves", "points"};
    private static final int NAME_W = 116;
    private static final int COLUMN_W = 47;
    private static final int LAST_W = 60;
    private static final int W = NAME_W + COLUMN_W * 4 + LAST_W;
    private static final int ROW = 12;
    private static final int HEAD = 30;
    private static final int TOP = 24; // embaixo da barra com o placar

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        RankedTablePacket table = event.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_LIST.id()) ? ClientRankedTable.get() : null;
        if (table == null) {
            return;
        }
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.keyPlayerList.isDown()) {
            draw(event.getGuiGraphics(), mc.font, table, event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight());
        }
    }

    public static void draw(GuiGraphics g, Font font, RankedTablePacket table, int width, int height) {
        int h = HEAD + table.rows().size() * ROW + 4;
        float scale = Math.min(1.0F, Math.min((width - 8.0F) / W, (height - TOP - 4.0F) / h));
        g.pose().pushPose();
        g.pose().translate((width - W * scale) / 2.0F, TOP, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.fill(0, 0, W, h, 0xE0181820);
        g.renderOutline(0, 0, W, h, 0xFFB0A080);
        g.drawCenteredString(font, Component.translatable("screen.futebol.ranked"), W / 2, 5, 0xFFD75E);
        g.drawString(font, Component.translatable("screen.futebol.table.player"), 8, 18, 0xBBBBBB, false);
        for (int i = 0; i < COLUMNS.length; i++) {
            g.drawCenteredString(font, Component.translatable("screen.futebol.table." + COLUMNS[i]), middle(i), 18, 0xBBBBBB);
        }
        int mine = table.me() >= 0 && table.me() < table.rows().size() ? table.rows().get(table.me()).side() : 0;
        for (int i = 0; i < table.rows().size(); i++) {
            RankedTablePacket.Row row = table.rows().get(i);
            int y = HEAD + i * ROW;
            g.fill(2, y, W - 2, y + ROW - 1, i == table.me() ? 0x60FFD75E : i % 2 == 0 ? 0x30FFFFFF : 0x18FFFFFF);
            g.drawString(font, font.plainSubstrByWidth(row.name(), NAME_W - 12), 8, y + 2, row.side() == mine ? 0x8FD0FF : 0xFF9A8F, true); // azul = time dele, como nas telas de ban
            int[] values = {row.goals(), row.passes(), row.steals(), row.saves(), RankedScore.points(row.goals(), row.passes(), row.steals(), row.saves())};
            for (int c = 0; c < values.length; c++) {
                g.drawCenteredString(font, Integer.toString(values[c]), middle(c), y + 2, c == values.length - 1 ? 0xFFD75E : 0xFFFFFF);
            }
        }
        g.pose().popPose();
    }

    private static int middle(int column) {
        return NAME_W + column * COLUMN_W + (column == COLUMNS.length - 1 ? LAST_W : COLUMN_W) / 2;
    }

    private RankedTable() {}
}