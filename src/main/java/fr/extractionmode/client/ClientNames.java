package fr.extractionmode.client;

import fr.extractionmode.data.Names;
import net.minecraft.client.resources.language.I18n;

import java.util.Locale;

final class ClientNames {
    private ClientNames() { }

    static String gun(String id) {
        String k = "tacz.gun." + id + ".name";
        return I18n.exists(k) ? I18n.get(k) : Names.pretty(id);
    }

    static String att(String id) {
        String k = "tacz.attachment." + id + ".name";
        return I18n.exists(k) ? I18n.get(k) : Names.pretty(id);
    }

    static String type(String t) {
        return I18n.get("gui.extractionmode.type." + t.toLowerCase(Locale.ROOT));
    }
}
