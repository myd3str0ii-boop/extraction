package fr.extractionmode.game;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class SpawnFinder {
    private SpawnFinder() { }

    /** Cherche un point d'apparition aléatoire en surface (ni eau, ni lave, ni océan). */
    public static BlockPos find(ServerLevel level, RandomSource rnd, int min, int max) {
        if (max < min) max = min;
        for (int i = 0; i < 80; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = min + rnd.nextDouble() * (max - min);
            int x = (int) Math.round(Math.cos(ang) * dist);
            int z = (int) Math.round(Math.sin(ang) * dist);
            if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, 64, z))) continue;
            level.getChunk(x >> 4, z >> 4); // charge / génère le chunk
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinBuildHeight() + 1) continue;
            BlockPos ground = new BlockPos(x, y - 1, z);
            if (!isSafeGround(level, ground)) continue;
            return new BlockPos(x, y, z);
        }
        BlockPos spawn = level.getSharedSpawnPos();
        return new BlockPos(spawn.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()), spawn.getZ());
    }

    /** Sol où l'on peut apparaître sans danger (ni liquide, ni feuillage, ni bloc blessant, ni océan/rivière). */
    static boolean isSafeGround(ServerLevel level, BlockPos ground) {
        BlockState gs = level.getBlockState(ground);
        if (!level.getFluidState(ground).isEmpty() || !level.getFluidState(ground.above()).isEmpty()) return false;
        if (gs.isAir() || gs.is(BlockTags.LEAVES) || gs.is(Blocks.CACTUS) || gs.is(Blocks.MAGMA_BLOCK)
                || gs.is(Blocks.FIRE) || gs.is(Blocks.POWDER_SNOW)) return false;
        return !level.getBiome(ground).is(BiomeTags.IS_OCEAN) && !level.getBiome(ground).is(BiomeTags.IS_RIVER);
    }
}
