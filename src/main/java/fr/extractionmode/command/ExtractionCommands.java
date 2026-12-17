package fr.extractionmode.command;

import fr.extractionmode.ExtractionMod;
import fr.extractionmode.game.ExtractionManager;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ExtractionMod.MODID)
public final class ExtractionCommands {
    private ExtractionCommands() { }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        // /start extraction
        e.getDispatcher().register(Commands.literal("start")
                .then(Commands.literal("extraction").executes(ctx -> {
                    ExtractionManager.startRun(ctx.getSource().getPlayerOrException());
                    return 1;
                })));

        // /extraction            -> s'extraire (quota atteint)
        // /extraction join|leave|abandon, /extraction lobby rebuild (op)
        e.getDispatcher().register(Commands.literal("extraction")
                .executes(ctx -> {
                    ExtractionManager.requestExtraction(ctx.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("join").executes(ctx -> {
                    ExtractionManager.enterMode(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("leave").executes(ctx -> {
                    ExtractionManager.leaveMode(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("abandon").executes(ctx -> {
                    ExtractionManager.abandon(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("lobby").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("rebuild").executes(ctx -> {
                            ExtractionManager.rebuildLobby(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal("Reconstruction du lobby..."), true);
                            return 1;
                        }))));
    }
}
