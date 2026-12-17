package fr.extractionmode.network;

import fr.extractionmode.game.ExtractionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> serveur : action du menu d'équipement. 0 = arme principale, 1 = accessoire, 2 = arme secondaire. */
public record ActionPacket(int action, String arg) {
    public static final int SELECT_PRIMARY = 0, BUY_ATTACHMENT = 1, BUY_SECONDARY = 2;

    public static void encode(ActionPacket p, FriendlyByteBuf b) {
        b.writeVarInt(p.action);
        b.writeUtf(p.arg, 128);
    }

    public static ActionPacket decode(FriendlyByteBuf b) { return new ActionPacket(b.readVarInt(), b.readUtf(128)); }

    public static void handle(ActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        ctx.get().enqueueWork(() -> ExtractionManager.handleAction(sender, p.action, p.arg));
        ctx.get().setPacketHandled(true);
    }
}
