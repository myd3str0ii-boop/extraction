package fr.extractionmode;

import com.mojang.logging.LogUtils;
import fr.extractionmode.config.ClientConfig;
import fr.extractionmode.config.ServerConfig;
import fr.extractionmode.network.Net;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ExtractionMod.MODID)
public class ExtractionMod {
    public static final String MODID = "extractionmode";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExtractionMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(Net::init);
    }
}
