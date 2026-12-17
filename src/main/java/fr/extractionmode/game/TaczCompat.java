package fr.extractionmode.game;

import fr.extractionmode.ExtractionMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Accès à TACZ par réflexion (aucune dépendance de compilation).
 * Toutes les méthodes sont tolérantes aux erreurs.
 */
public final class TaczCompat {
    private static final String P = "com.tacz.guns.";

    private TaczCompat() { }

    public static ResourceLocation tacz(String path) {
        return path.contains(":") ? new ResourceLocation(path) : new ResourceLocation("tacz", path);
    }

    public static boolean isGun(ItemStack s) {
        if (s.isEmpty() || !s.hasTag() || !s.getTag().contains("GunId")) return false;
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.getNamespace().equals("tacz");
    }

    /** Construit une arme TACZ chargée, avec accessoires (type -> id). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ItemStack buildGun(String gunPath, Map<String, String> attachments, int ammo) {
        try {
            ResourceLocation rl = tacz(gunPath);
            Class<?> bc = Class.forName(P + "api.item.builder.GunItemBuilder");
            Object b = bc.getMethod("create").invoke(null);
            bc.getMethod("setId", ResourceLocation.class).invoke(b, rl);
            bc.getMethod("setAmmoCount", int.class).invoke(b, ammo);
            bc.getMethod("setAmmoInBarrel", boolean.class).invoke(b, true);

            Object fireMode = firstFireMode(rl);
            if (fireMode != null) {
                Class<?> fmClass = Class.forName(P + "api.item.gun.FireMode");
                bc.getMethod("setFireMode", fmClass).invoke(b, fireMode);
            }
            Class<?> typeClass = Class.forName(P + "api.item.attachment.AttachmentType");
            for (Map.Entry<String, String> e : attachments.entrySet()) {
                try {
                    Object type = Enum.valueOf((Class<Enum>) typeClass, e.getKey());
                    bc.getMethod("putAttachment", typeClass, ResourceLocation.class).invoke(b, type, tacz(e.getValue()));
                } catch (IllegalArgumentException ignored) { }
            }
            return (ItemStack) bc.getMethod("build").invoke(b);
        } catch (Throwable t) {
            ExtractionMod.LOGGER.error("Impossible de créer l'arme TACZ {}: {}", gunPath, t.toString());
            return ItemStack.EMPTY;
        }
    }

    private static Object firstFireMode(ResourceLocation gunId) {
        try {
            Class<?> api = Class.forName(P + "api.TimelessAPI");
            Optional<?> idx = (Optional<?>) api.getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, gunId);
            if (idx.isEmpty()) return null;
            Object data = idx.get().getClass().getMethod("getGunData").invoke(idx.get());
            List<?> modes = (List<?>) data.getClass().getMethod("getFireModeSet").invoke(data);
            return modes.isEmpty() ? null : modes.get(0);
        } catch (Throwable t) {
            return null;
        }
    }

    public static ItemStack buildAmmo(String ammoId, int count) {
        try {
            Class<?> ac = Class.forName(P + "api.item.builder.AmmoItemBuilder");
            Object b = ac.getMethod("create").invoke(null);
            ac.getMethod("setCount", int.class).invoke(b, count);
            ac.getMethod("setId", ResourceLocation.class).invoke(b, tacz(ammoId));
            return (ItemStack) ac.getMethod("build").invoke(b);
        } catch (Throwable t) {
            ExtractionMod.LOGGER.error("Impossible de créer les munitions {}: {}", ammoId, t.toString());
            return ItemStack.EMPTY;
        }
    }

    /** Vrai si l'accessoire est compatible avec l'arme (vrai par défaut si TACZ ne répond pas). */
    public static boolean allowAttachment(ItemStack gun, String attachmentPath) {
        try {
            if (gun.isEmpty()) return true;
            Class<?> abc = Class.forName(P + "api.item.builder.AttachmentItemBuilder");
            Object b = abc.getMethod("create").invoke(null);
            abc.getMethod("setId", ResourceLocation.class).invoke(b, tacz(attachmentPath));
            ItemStack att = (ItemStack) abc.getMethod("build").invoke(b);
            Class<?> igun = Class.forName(P + "api.item.IGun");
            Object ig = igun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, gun);
            if (ig == null) return true;
            return (boolean) igun.getMethod("allowAttachment", ItemStack.class, ItemStack.class).invoke(ig, gun, att);
        } catch (Throwable t) {
            return true;
        }
    }
}
