package fr.extractionmode.client;

import fr.extractionmode.ExtractionMod;
import fr.extractionmode.data.PlayerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ExtractionMod.MODID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() { }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!mc.isPaused()) ClientState.tick();
        while (ClientModEvents.LOADOUT_KEY.consumeClick()) {
            PlayerProfile pr = ClientState.profile;
            if (!pr.inMode || mc.screen != null) continue;
            if (pr.state == PlayerProfile.State.LOBBY) {
                mc.setScreen(new LoadoutScreen());
            } else {
                mc.player.displayClientMessage(Component.translatable("msg.extractionmode.need_lobby"), true);
            }
        }
    }

    /** En mode extraction, TAB ouvre le menu d'équipement : on masque la liste des joueurs. */
    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre e) {
        if (e.getOverlay() == VanillaGuiOverlay.PLAYER_LIST.type() && ClientState.profile.inMode) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientState.clear();
    }
}
