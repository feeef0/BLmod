package com.example.futebol.client;

import com.example.futebol.ClientFootballData;
import com.example.futebol.FootballBootsItem;
import com.example.futebol.FootballSkill;
import com.example.futebol.FutebolConfig;
import com.example.futebol.Keeper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Barra de carga do chute (embaixo da mira), barra de ULT e aviso de goleiro (canto inferior esquerdo). */
public final class FootballHud {

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        DyeColor gloves = Keeper.color(mc.player);
        if (gloves != null) { // luva nas duas mãos: modo goleiro
            int color = gloves == DyeColor.RED ? 0xFFFF5555 : 0xFF66A3FF;
            g.drawString(mc.font, Component.translatable("hud.futebol.keeper"), 12, height - 11, color, true); // embaixo da barra da ULT, longe do chat
        }
        boolean guardian = gloves != null && (ClientFootballData.skill == FootballSkill.GUARDIAN.ordinal()
                || ClientFootballData.skill == FootballSkill.UMBER.ordinal()); // valem sem chuteiras
        if (!guardian && !(mc.player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem)) {
            return;
        }

        // carga do chute
        if (FootballClient.charge > 0) {
            int w = 80;
            int x = width / 2 - w / 2;
            int y = height / 2 + 16;
            float t = FootballClient.charge / (float) FutebolConfig.CHARGE_FULL_TICKS.get();
            g.fill(x - 1, y - 1, x + w + 1, y + 5, 0xFF101018);
            g.fill(x, y, x + w, y + 4, 0xFF303040);
            int color = t >= 1.0F ? 0xFFFF5A2A : 0xFFFFC83D;
            g.fill(x, y, x + (int) (w * Math.min(1.0F, t)), y + 4, color);
        }

        // ULT
        FootballSkill skill = FootballSkill.byId(ClientFootballData.skill);
        int x = 12;
        int y = height - 22;
        int barW = 100;
        if (skill == null) {
            g.drawString(mc.font, Component.translatable("hud.futebol.no_skill"), x, y - 4, 0xFFAAAAAA, true);
            return;
        }
        int percent = Math.max(0, Math.min(100, ClientFootballData.ult));
        boolean full = percent >= 100;
        boolean pulse = full && (System.currentTimeMillis() / 300L) % 2L == 0L;
        int fill = ClientFootballData.active ? 0xFF3DDC6B : (full ? (pulse ? 0xFFFFE066 : 0xFFFFB020) : 0xFFB04BFF);

        g.fill(x - 1, y - 1, x + barW + 1, y + 9, 0xFF0C0C18);
        g.fill(x, y, x + barW, y + 8, 0xFF2A2440);
        g.fill(x, y, x + barW * percent / 100, y + 8, fill);
        Component label = ClientFootballData.active
                ? Component.translatable("hud.futebol.ult_active", Component.translatable(skill.key()))
                : full
                ? Component.translatable("hud.futebol.ult_ready", Component.translatable(skill.key()))
                : Component.translatable("hud.futebol.ult", Component.translatable(skill.key()), percent);
        g.drawString(mc.font, label, x, y - 11, 0xFFFFFFFF, true);
    }

    /** Fluxo do Destruidor: a tela inteira azulada e escura, por baixo da barra de itens e dos outros avisos. */
    public static void renderFlow(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientFootballData.destroyer && mc.player != null && mc.player.isAlive()) {
            g.fill(0, 0, width, height, 0x66051446);
        }
    }

    private FootballHud() {}
}
