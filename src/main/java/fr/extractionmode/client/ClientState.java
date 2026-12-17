package fr.extractionmode.client;

import fr.extractionmode.data.PlayerProfile;
import net.minecraft.nbt.CompoundTag;

/** Copie côté client du profil du joueur (synchronisée par le serveur). */
public final class ClientState {
    public static PlayerProfile profile = new PlayerProfile();
    public static int version;

    private ClientState() { }

    public static void apply(CompoundTag tag) {
        profile = PlayerProfile.load(tag);
        version++;
    }

    public static void clear() {
        profile = new PlayerProfile();
        version++;
    }

    /** Décompte local entre deux synchronisations (le serveur resynchronise chaque seconde). */
    public static void tick() {
        PlayerProfile p = profile;
        if (!p.inMode) return;
        switch (p.state) {
            case RUNNING -> { if (p.ticksLeft > 0) p.ticksLeft--; }
            case STARTING, EXTRACTING -> { if (p.countdown > 0) p.countdown--; }
            default -> { }
        }
    }
}
