package fr.extractionmode.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ExtractionData extends SavedData {
    private static final String NAME = "extractionmode";
    public final Map<UUID, PlayerProfile> profiles = new HashMap<>();
    public boolean lobbyBuilt;

    public static ExtractionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ExtractionData::load, ExtractionData::new, NAME);
    }

    public PlayerProfile profile(UUID id) {
        return profiles.computeIfAbsent(id, k -> new PlayerProfile());
    }

    public static ExtractionData load(CompoundTag tag) {
        ExtractionData d = new ExtractionData();
        d.lobbyBuilt = tag.getBoolean("lobbyBuilt");
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            d.profiles.put(c.getUUID("uuid"), PlayerProfile.load(c));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("lobbyBuilt", lobbyBuilt);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, PlayerProfile> e : profiles.entrySet()) {
            CompoundTag c = e.getValue().save();
            c.putUUID("uuid", e.getKey());
            list.add(c);
        }
        tag.put("players", list);
        return tag;
    }
}
