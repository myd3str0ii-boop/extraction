package fr.extractionmode.game;

import fr.extractionmode.config.ServerConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

public final class OreValues {
    private OreValues() { }

    public static int value(BlockState s) {
        if (s.is(Tags.Blocks.ORES_DIAMOND)) return ServerConfig.V_DIAMOND.get();
        if (s.is(Tags.Blocks.ORES_GOLD)) return ServerConfig.V_GOLD.get();
        if (s.is(Tags.Blocks.ORES_IRON)) return ServerConfig.V_IRON.get();
        if (s.is(Tags.Blocks.ORES_COPPER)) return ServerConfig.V_COPPER.get();
        if (s.is(Tags.Blocks.ORES_COAL)) return ServerConfig.V_COAL.get();
        return 0;
    }
}
