package fr.extractionmode.client;

import fr.extractionmode.config.Anchor;
import fr.extractionmode.config.ClientConfig;
import fr.extractionmode.data.PlayerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** HUD : timer + jauge d'argent. Positions configurables dans extractionmode-client.toml. */
public final class HudOverlay {
    private HudOverlay() { }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        PlayerProfile pr = ClientState.profile;
        if (!pr.inMode) return;
        Font font = mc.font;

        renderTimer(g, font, pr, sw, sh);
        renderMoney(g, font, pr, sw, sh);
    }

    private static String mmss(int ticks) {
        int s = Math.max(0, (ticks + 19) / 20);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    private static void renderTimer(GuiGraphics g, Font font, PlayerProfile pr, int sw, int sh) {
        Component label;
        String value;
        int color = 0xFFFFFF;
        switch (pr.state) {
            case RUNNING -> {
                label = Component.translatable("hud.extractionmode.time_left");
                value = mmss(pr.ticksLeft);
                if (pr.ticksLeft < 60 * 20) color = (System.currentTimeMillis() / 400 % 2 == 0) ? 0xFF5555 : 0xFFFFFF;
                else if (pr.ticksLeft < 3 * 60 * 20) color = 0xFFD055;
            }
            case STARTING -> {
                label = Component.translatable("hud.extractionmode.starting");
                value = String.valueOf((pr.countdown + 19) / 20);
                color = 0x55FF55;
            }
            case EXTRACTING -> {
                label = Component.translatable("hud.extractionmode.extracting");
                value = String.valueOf((pr.countdown + 19) / 20);
                color = 0x55FFFF;
            }
            case EXPIRED -> {
                label = Component.translatable("hud.extractionmode.expired");
                value = "00:00";
                color = 0xFF3333;
            }
            default -> { return; }
        }
        float scale = 1.8f;
        int boxW = (int) (Math.max(font.width(value) * scale, font.width(label)));
        int boxH = (int) (9 * scale) + 11;
        int x = ClientConfig.TIMER_ANCHOR.get().x(sw, boxW) + ClientConfig.TIMER_X.get();
        int y = ClientConfig.TIMER_ANCHOR.get().y(sh, boxH) + ClientConfig.TIMER_Y.get();
        g.drawString(font, label, x + (boxW - font.width(label)) / 2, y, 0xCCCCCC, true);
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, value, (int) ((x + (boxW - font.width(value) * scale) / 2) / scale), (int) ((y + 11) / scale), color, true);
        g.pose().popPose();
    }

    private static void renderMoney(GuiGraphics g, Font font, PlayerProfile pr, int sw, int sh) {
        Anchor anchor = ClientConfig.MONEY_ANCHOR.get();
        int w = ClientConfig.GAUGE_WIDTH.get();
        if (!pr.inRun()) {
            if (pr.state == PlayerProfile.State.STARTING) {
                drawGauge(g, font, anchor, sw, sh, w, 0, Math.max(1, pr.quota),
                        Component.translatable("hud.extractionmode.money", 0, pr.quota), false);
            } else {
                Component bank = Component.translatable("hud.extractionmode.bank", pr.bank);
                int boxW = font.width(bank);
                int x = anchor.x(sw, boxW) + ClientConfig.MONEY_X.get();
                int y = anchor.y(sh, 10) + ClientConfig.MONEY_Y.get();
                g.drawString(font, bank, x, y, 0xFFD055, true);
            }
            return;
        }
        boolean reached = pr.earned >= pr.quota;
        Component text = Component.translatable("hud.extractionmode.money", pr.earned, pr.quota);
        drawGauge(g, font, anchor, sw, sh, w, pr.earned, Math.max(1, pr.quota), text, reached);
        if (reached && pr.state == PlayerProfile.State.RUNNING) {
            Component hint = Component.translatable("hud.extractionmode.ready");
            int x = anchor.x(sw, w) + ClientConfig.MONEY_X.get() + (w - font.width(hint)) / 2;
            int y = anchor.y(sh, 14) + ClientConfig.MONEY_Y.get() + 16;
            g.drawString(font, hint, x, y, 0xFFE070, true);
        }
        Component bank = Component.translatable("hud.extractionmode.bank", pr.bank);
        int bx = anchor.x(sw, w) + ClientConfig.MONEY_X.get() + (w - font.width(bank)) / 2;
        int by = anchor.y(sh, 14) + ClientConfig.MONEY_Y.get() + (reached && pr.state == PlayerProfile.State.RUNNING ? 27 : 16);
        g.drawString(font, bank, bx, by, 0x999999, true);
    }

    private static void drawGauge(GuiGraphics g, Font font, Anchor anchor, int sw, int sh, int w, int value, int max, Component text, boolean reached) {
        int h = 14;
        int x = anchor.x(sw, w) + ClientConfig.MONEY_X.get();
        int y = anchor.y(sh, h) + ClientConfig.MONEY_Y.get();
        g.fill(x, y, x + w, y + h, 0xAA000000);
        int fill = (int) ((w - 2) * Math.min(1.0, (double) value / max));
        g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, reached ? 0xFFE0B020 : 0xFF2EAD4B);
        g.renderOutline(x, y, w, h, 0xFFFFFFFF);
        g.drawCenteredString(font, text, x + w / 2, y + 3, 0xFFFFFF);
    }
}
