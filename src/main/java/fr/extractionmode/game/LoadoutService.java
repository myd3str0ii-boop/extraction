package fr.extractionmode.game;

import fr.extractionmode.ExtractionMod;
import fr.extractionmode.config.ServerConfig;
import fr.extractionmode.data.Catalog;
import fr.extractionmode.data.PlayerProfile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

public final class LoadoutService {
    public static final String PRIMARY_TAG = "ExtractionPrimary";

    private LoadoutService() { }

    public static Catalog.Gun primaryGun(PlayerProfile pr) {
        Catalog.Gun g = Catalog.gun(pr.primary);
        return g != null ? g : Catalog.gun(Catalog.DEFAULT_PRIMARY);
    }

    public static ItemStack buildPrimary(PlayerProfile pr) {
        Catalog.Gun g = primaryGun(pr);
        if (g == null) return ItemStack.EMPTY;
        Map<String, String> att = new LinkedHashMap<>();
        // Un accessoire acheté pour une autre arme reste en réserve s'il n'est pas compatible.
        ItemStack plain = TaczCompat.buildGun(g.id(), Map.of(), 1);
        pr.equipment.forEach((type, eq) -> {
            if (TaczCompat.allowAttachment(plain, eq.id)) att.put(type, eq.id);
        });
        ItemStack s = TaczCompat.buildGun(g.id(), att, g.mag());
        if (!s.isEmpty()) s.getOrCreateTag().putBoolean(PRIMARY_TAG, true);
        return s;
    }

    /** Remplace l'arme principale marquée dans l'inventaire (ou en donne une nouvelle). */
    public static void refreshPrimary(ServerPlayer p, PlayerProfile pr) {
        Inventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.hasTag() && st.getTag().getBoolean(PRIMARY_TAG)) {
                inv.setItem(i, ItemStack.EMPTY);
                if (slot < 0) slot = i;
            }
        }
        ItemStack gun = buildPrimary(pr);
        if (gun.isEmpty()) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("msg.extractionmode.no_gun"));
            return;
        }
        if (slot < 0 && inv.getItem(0).isEmpty()) slot = 0;
        if (slot >= 0 && inv.getItem(slot).isEmpty()) inv.setItem(slot, gun);
        else give(p, gun);
        p.containerMenu.broadcastChanges();
    }

    public static void removePrimary(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.hasTag() && st.getTag().getBoolean(PRIMARY_TAG)) inv.setItem(i, ItemStack.EMPTY);
        }
    }

    public static void giveStartAmmo(ServerPlayer p, PlayerProfile pr) {
        Catalog.Gun g = primaryGun(pr);
        int mags = ServerConfig.START_MAGS.get();
        if (g == null || mags <= 0) return;
        give(p, TaczCompat.buildAmmo(g.ammo(), g.mag() * mags));
    }

    public static void giveKit(ServerPlayer p) {
        for (String entry : ServerConfig.STARTER_KIT.get()) {
            String id = entry;
            int count = 1;
            int i = entry.lastIndexOf(':');
            if (i > 0) {
                try {
                    count = Integer.parseInt(entry.substring(i + 1));
                    id = entry.substring(0, i);
                } catch (NumberFormatException ignored) { }
            }
            ResourceLocation rl = ResourceLocation.tryParse(id);
            var item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                ExtractionMod.LOGGER.warn("Item de kit inconnu: {}", entry);
                continue;
            }
            give(p, new ItemStack(item, count));
        }
    }

    /** Donne un stack en le découpant selon la taille max de pile. */
    public static void give(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty()) return;
        int remaining = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        while (remaining > 0) {
            ItemStack part = stack.copy();
            part.setCount(Math.min(max, remaining));
            remaining -= part.getCount();
            if (!p.getInventory().add(part)) p.drop(part, false);
        }
    }
}
