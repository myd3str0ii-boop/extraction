package fr.extractionmode.game;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.extractionmode.ExtractionMod;
import fr.extractionmode.config.ServerConfig;
import fr.extractionmode.data.ExtractionData;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Colle le lobby (schematic Sponge v2 embarqué) couche par couche, sur plusieurs ticks. */
public final class LobbyBuilder {
    /** Position (relative au schematic) du point d'apparition : air au-dessus du sol. */
    public static final int SPAWN_X = 55, SPAWN_Y = 20, SPAWN_Z = 57;
    private static final int BLOCKS_PER_TICK = 6000;

    private static final class Schem {
        int w, h, l;
        BlockState[] palette;
        int[] ids;
        List<CompoundTag> blockEntities = new ArrayList<>();
    }

    private static Schem schem;
    private static boolean building;
    private static int layer;
    private static ServerLevel level;
    private static BlockPos origin;
    private static final List<Runnable> CALLBACKS = new ArrayList<>();

    private LobbyBuilder() { }

    public static boolean isBuilding() { return building; }

    /** Oublie toute construction en cours (fermeture du monde). */
    public static void reset() {
        building = false;
        level = null;
        CALLBACKS.clear();
    }

    public static void ensureBuilt(MinecraftServer server, Runnable onReady) {
        if (ExtractionData.get(server).lobbyBuilt) {
            onReady.run();
            return;
        }
        CALLBACKS.add(onReady);
        if (!building) start(server);
    }

    public static void rebuild(MinecraftServer server) {
        ExtractionData.get(server).lobbyBuilt = false;
        if (!building) start(server);
    }

    private static void start(MinecraftServer server) {
        try {
            if (schem == null) schem = load();
        } catch (Exception ex) {
            ExtractionMod.LOGGER.error("Impossible de charger lobby.schem", ex);
            CALLBACKS.clear();
            return;
        }
        level = server.overworld();
        origin = new BlockPos(ServerConfig.LOBBY_X.get() - SPAWN_X, ServerConfig.LOBBY_Y.get() - SPAWN_Y, ServerConfig.LOBBY_Z.get() - SPAWN_Z);
        for (int cx = origin.getX() >> 4; cx <= (origin.getX() + schem.w) >> 4; cx++)
            for (int cz = origin.getZ() >> 4; cz <= (origin.getZ() + schem.l) >> 4; cz++)
                level.setChunkForced(cx, cz, true);
        layer = 0;
        building = true;
        ExtractionMod.LOGGER.info("Construction du lobby en {}", origin);
    }

    public static void tick(MinecraftServer server) {
        if (!building) return;
        int budget = BLOCKS_PER_TICK;
        while (layer < schem.h && budget > 0) {
            budget -= placeLayer(layer);
            layer++;
        }
        if (layer >= schem.h) finish(server);
    }

    private static int placeLayer(int y) {
        int placed = 0;
        for (int z = 0; z < schem.l; z++) {
            for (int x = 0; x < schem.w; x++) {
                BlockState st = schem.palette[schem.ids[x + z * schem.w + y * schem.w * schem.l]];
                if (st == null || st.isAir()) continue;
                // 2 = envoyer aux clients, 16 = pas de mise à jour de forme des voisins
                level.setBlock(origin.offset(x, y, z), st, 2 | 16);
                placed++;
            }
        }
        return placed;
    }

    private static void finish(MinecraftServer server) {
        for (CompoundTag src : schem.blockEntities) {
            String id = src.getString("Id");
            if (id.equals("minecraft:command_block")) continue;
            int[] p = src.getIntArray("Pos");
            if (p.length < 3) continue;
            BlockPos pos = origin.offset(p[0], p[1], p[2]);
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            CompoundTag tag = src.copy();
            tag.remove("Id");
            tag.remove("Pos");
            try {
                be.load(tag);
                be.setChanged();
            } catch (Exception ex) {
                ExtractionMod.LOGGER.warn("BlockEntity {} ignoré: {}", id, ex.toString());
            }
        }
        for (int cx = origin.getX() >> 4; cx <= (origin.getX() + schem.w) >> 4; cx++)
            for (int cz = origin.getZ() >> 4; cz <= (origin.getZ() + schem.l) >> 4; cz++)
                level.setChunkForced(cx, cz, false);
        ExtractionData d = ExtractionData.get(server);
        d.lobbyBuilt = true;
        d.setDirty();
        building = false;
        List<Runnable> run = new ArrayList<>(CALLBACKS);
        CALLBACKS.clear();
        run.forEach(Runnable::run);
        ExtractionMod.LOGGER.info("Lobby construit.");
    }

    private static Schem load() throws Exception {
        try (InputStream in = LobbyBuilder.class.getResourceAsStream("/data/" + ExtractionMod.MODID + "/lobby.schem")) {
            if (in == null) throw new IllegalStateException("lobby.schem introuvable dans le jar");
            CompoundTag root = NbtIo.readCompressed(in);
            if (root.contains("Schematic", Tag.TAG_COMPOUND)) root = root.getCompound("Schematic");
            Schem s = new Schem();
            s.w = root.getShort("Width") & 0xFFFF;
            s.h = root.getShort("Height") & 0xFFFF;
            s.l = root.getShort("Length") & 0xFFFF;
            CompoundTag pal = root.getCompound("Palette");
            int max = 0;
            for (String k : pal.getAllKeys()) max = Math.max(max, pal.getInt(k));
            s.palette = new BlockState[max + 1];
            for (String k : pal.getAllKeys()) s.palette[pal.getInt(k)] = parse(k);
            byte[] data = root.getByteArray("BlockData");
            s.ids = new int[s.w * s.h * s.l];
            int i = 0, n = 0;
            while (i < data.length && n < s.ids.length) {
                int v = 0, shift = 0;
                while (true) {
                    int b = data[i++];
                    v |= (b & 0x7F) << shift;
                    shift += 7;
                    if ((b & 0x80) == 0) break;
                }
                s.ids[n++] = v;
            }
            ListTag bes = root.getList("BlockEntities", Tag.TAG_COMPOUND);
            for (int k = 0; k < bes.size(); k++) s.blockEntities.add(bes.getCompound(k));
            return s;
        }
    }

    private static BlockState parse(String key) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), key, false).blockState();
        } catch (CommandSyntaxException | RuntimeException ex) {
            return Blocks.AIR.defaultBlockState(); // bloc d'un mod absent (ex: refurbished_furniture)
        }
    }
}
