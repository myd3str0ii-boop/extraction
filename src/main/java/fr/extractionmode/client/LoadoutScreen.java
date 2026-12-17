package fr.extractionmode.client;

import fr.extractionmode.data.Catalog;
import fr.extractionmode.data.PlayerProfile;
import fr.extractionmode.game.TaczCompat;
import fr.extractionmode.network.ActionPacket;
import fr.extractionmode.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Menu d'équipement (touche TAB dans le lobby) : arme principale, équipements, arme secondaire. */
public class LoadoutScreen extends Screen {
    private static final int W = 340, H = 236, ROW_H = 20, VISIBLE = 8;

    private record Row(ItemStack icon, String label, String right, int color, Runnable action) { }

    private final List<Row> rows = new ArrayList<>();
    private int left, top, tab, scroll, lastVersion = -1;
    private List<Catalog.Att> compat;
    private String compatFor = "";
    private final Map<String, ItemStack> icons = new HashMap<>();

    /** Arme TACZ servant d'icône (TACZ dessine son image 2D dans les menus). */
    private ItemStack icon(String gunId) {
        return icons.computeIfAbsent(gunId, id -> TaczCompat.buildGun(id, Map.of(), 1));
    }

    public LoadoutScreen() {
        super(Component.translatable("gui.extractionmode.title"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        String[] keys = {"gui.extractionmode.tab.primary", "gui.extractionmode.tab.equipment", "gui.extractionmode.tab.secondary"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.translatable(keys[i]), b -> {
                tab = idx;
                scroll = 0;
                rebuild();
            }).bounds(left + 8 + i * 108, top + 24, 104, 18).build());
        }
        rebuild();
    }

    private void send(int action, String arg) {
        Net.CHANNEL.sendToServer(new ActionPacket(action, arg));
    }

    private void rebuild() {
        lastVersion = ClientState.version;
        rows.clear();
        PlayerProfile pr = ClientState.profile;
        switch (tab) {
            case 0 -> {
                for (Catalog.Gun g : Catalog.GUNS) {
                    boolean sel = g.id().equals(pr.primary);
                    rows.add(new Row(icon(g.id()), ClientNames.gun(g.id()),
                            ClientNames.type(g.type()) + (sel ? "  " + Component.translatable("gui.extractionmode.equipped").getString() : ""),
                            sel ? 0x55FF55 : 0xFFFFFF, () -> send(ActionPacket.SELECT_PRIMARY, g.id())));
                }
            }
            case 1 -> {
                if (compat == null || !compatFor.equals(pr.primary)) {
                    ItemStack plain = TaczCompat.buildGun(pr.primary, Map.of(), 1);
                    compat = new ArrayList<>();
                    for (Catalog.Att a : Catalog.ATTACHMENTS) if (TaczCompat.allowAttachment(plain, a.id())) compat.add(a);
                    compat.sort(Comparator.comparing(Catalog.Att::type).thenComparingInt(Catalog.Att::price));
                    compatFor = pr.primary;
                }
                for (Catalog.Att a : compat) {
                    PlayerProfile.Equip eq = pr.equipment.get(a.type());
                    boolean has = eq != null && eq.id.equals(a.id());
                    String right = (has ? Component.translatable("gui.extractionmode.lives", eq.lives).getString() + "  " : "") + "$" + a.price();
                    int color = has ? 0x55FF55 : (pr.bank >= a.price() ? 0xFFFFFF : 0x888888);
                    rows.add(new Row(ItemStack.EMPTY, "[" + ClientNames.type(a.type()) + "] " + ClientNames.att(a.id()), right, color,
                            () -> send(ActionPacket.BUY_ATTACHMENT, a.id())));
                }
            }
            default -> {
                List<Catalog.Gun> guns = new ArrayList<>(Catalog.GUNS);
                guns.sort(Comparator.comparingInt(Catalog.Gun::price));
                for (Catalog.Gun g : guns) {
                    rows.add(new Row(icon(g.id()), ClientNames.gun(g.id()) + "  (" + ClientNames.type(g.type()) + ")", "$" + g.price(),
                            pr.bank >= g.price() ? 0xFFFFFF : 0x888888, () -> send(ActionPacket.BUY_SECONDARY, g.id())));
                }
            }
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - VISIBLE)));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (lastVersion != ClientState.version) rebuild();
        renderBackground(g);
        g.fill(left, top, left + W, top + H, 0xE0101018);
        g.renderOutline(left, top, W, H, 0xFF808080);
        g.drawString(font, title, left + 8, top + 8, 0xFFFFFF, true);
        String bank = "$" + ClientState.profile.bank;
        g.drawString(font, Component.translatable("hud.extractionmode.bank_label").getString() + " " + bank,
                left + W - 8 - font.width(Component.translatable("hud.extractionmode.bank_label").getString() + " " + bank), top + 8, 0xFFD055, true);
        g.fill(left + 8 + tab * 108, top + 43, left + 8 + tab * 108 + 104, top + 45, 0xFFE0B020);

        int y0 = top + 50;
        for (int i = 0; i < VISIBLE; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            Row r = rows.get(idx);
            int y = y0 + i * ROW_H;
            boolean hover = mx >= left + 8 && mx < left + W - 14 && my >= y && my < y + ROW_H - 1;
            g.fill(left + 8, y, left + W - 14, y + ROW_H - 1, hover ? 0xFF3A3A55 : 0xFF22222E);
            int textX = left + 12;
            if (!r.icon().isEmpty()) {
                g.renderItem(r.icon(), left + 11, y + 1);
                textX = left + 32;
            }
            g.drawString(font, r.label(), textX, y + 6, r.color(), false);
            g.drawString(font, r.right(), left + W - 18 - font.width(r.right()), y + 6, r.color(), false);
        }
        if (rows.size() > VISIBLE) {
            int trackH = VISIBLE * ROW_H;
            int barH = Math.max(12, trackH * VISIBLE / rows.size());
            int barY = y0 + (trackH - barH) * scroll / (rows.size() - VISIBLE);
            g.fill(left + W - 10, y0, left + W - 6, y0 + trackH, 0xFF111118);
            g.fill(left + W - 10, barY, left + W - 6, barY + barH, 0xFF9090A0);
        }
        String[] hints = {"gui.extractionmode.hint.primary", "gui.extractionmode.hint.equipment", "gui.extractionmode.hint.secondary"};
        g.drawString(font, Component.translatable(hints[tab]), left + 8, top + H - 16, 0xAAAAAA, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int y0 = top + 50;
        if (button == 0 && mx >= left + 8 && mx < left + W - 14 && my >= y0 && my < y0 + VISIBLE * ROW_H) {
            int idx = scroll + (int) ((my - y0) / ROW_H);
            if (idx < rows.size()) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                rows.get(idx).action().run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(delta), Math.max(0, rows.size() - VISIBLE)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
