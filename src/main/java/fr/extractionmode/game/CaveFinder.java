package fr.extractionmode.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Cherche un point d'apparition en surface près d'une entrée de grotte.
 * La recherche avance d'un chunk à chaque appel de step() pour ne pas figer le serveur.
 */
public final class CaveFinder {
    /** spawn = où apparaître, entrance = entrée de la grotte. */
    public record Result(BlockPos spawn, BlockPos entrance) { }

    private static final int MAX_CHUNKS = 300;
    private static final int MIN_VOLUME = 150; // blocs d'air couverts : ignore les petits trous
    private static final int MIN_DEPTH = 8;    // la grotte doit descendre sous son entrée
    private static final int MAX_CELLS = 2000;
    private static final int[][] AROUND = {{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, 1}, {-1, -1}, {1, -1}};

    private final ServerLevel level;
    private final RandomSource random = RandomSource.create();
    private final int min, max;
    private int centerX, centerZ;
    private int index = AROUND.length;
    private int checked;
    private Result result;

    public CaveFinder(ServerLevel level, int min, int max) {
        this.level = level;
        this.min = min;
        this.max = Math.max(min, max);
    }

    public Result result() { return result; }

    public boolean exhausted() { return result == null && checked >= MAX_CHUNKS; }

    public void step() {
        if (result != null || exhausted()) return;
        checked++;
        if (index >= AROUND.length) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = min + random.nextDouble() * (max - min);
            centerX = (int) Math.round(Math.cos(angle) * dist) >> 4;
            centerZ = (int) Math.round(Math.sin(angle) * dist) >> 4;
            index = 0;
        }
        int cx = centerX + AROUND[index][0];
        int cz = centerZ + AROUND[index][1];
        index++;
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(cx << 4, 64, cz << 4))) return;
        result = scan(cx, cz);
    }

    /** Premier bloc au-dessus du terrain (charge le chunk si besoin). */
    private int surface(int x, int z) {
        return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
    }

    private Result scan(int cx, int cz) {
        Set<Long> visited = new HashSet<>();
        for (int x = cx << 4; x < (cx << 4) + 16; x += 2) {
            for (int z = cz << 4; z < (cz << 4) + 16; z += 2) {
                int top = surface(x, z);
                int bottom = Math.max(level.getMinBuildHeight() + 1, top - 30);
                for (int y = top - 2; y >= bottom; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir() || visited.contains(pos.asLong())) continue;
                    BlockPos entrance = explore(pos, visited);
                    if (entrance == null) continue;
                    BlockPos spawn = spawnNear(entrance);
                    if (spawn != null) return new Result(spawn, entrance);
                }
            }
        }
        return null;
    }

    /** Parcourt l'air couvert depuis seed ; renvoie l'entrée si c'est une vraie grotte ouverte sur le ciel. */
    private BlockPos explore(BlockPos seed, Set<Long> visited) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(seed);
        visited.add(seed.asLong());
        BlockPos entrance = null;
        int count = 0;
        int lowest = seed.getY();
        while (!queue.isEmpty() && count < MAX_CELLS) {
            BlockPos pos = queue.poll();
            count++;
            lowest = Math.min(lowest, pos.getY());
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (Math.abs(next.getX() - seed.getX()) > 24 || Math.abs(next.getZ() - seed.getZ()) > 24
                        || next.getY() < seed.getY() - 40 || next.getY() <= level.getMinBuildHeight()) continue;
                if (!level.getBlockState(next).isAir()) continue;
                if (next.getY() >= surface(next.getX(), next.getZ())) { // à ciel ouvert
                    if (entrance == null || pos.getY() > entrance.getY()) entrance = pos;
                    continue;
                }
                if (visited.add(next.asLong())) queue.add(next);
            }
            if (entrance != null && count >= MIN_VOLUME && entrance.getY() - lowest >= MIN_DEPTH) return entrance;
        }
        return null;
    }

    /** Sol sûr à quelques blocs de l'entrée. */
    private BlockPos spawnNear(BlockPos entrance) {
        for (int radius = 4; radius <= 16; radius += 2) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8;
                int x = entrance.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = entrance.getZ() + (int) Math.round(Math.sin(angle) * radius);
                int y = surface(x, z);
                if (Math.abs(y - entrance.getY()) <= 20 && SpawnFinder.isSafeGround(level, new BlockPos(x, y - 1, z)))
                    return new BlockPos(x, y, z);
            }
        }
        return null;
    }
}
