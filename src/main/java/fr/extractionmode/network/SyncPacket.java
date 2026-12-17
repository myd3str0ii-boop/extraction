package fr.extractionmode.network;

import fr.extractionmode.client.ClientState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Serveur -> client : profil complet du joueur. */
public record SyncPacket(CompoundTag tag) {
    public static void encode(SyncPacket p, FriendlyByteBuf b) { b.writeNbt(p.tag); }

    public static SyncPacket decode(FriendlyByteBuf b) { return new SyncPacket(b.readNbt()); }

    public static void handle(SyncPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.apply(p.tag)));
        ctx.get().setPacketHandled(true);
    }
}
