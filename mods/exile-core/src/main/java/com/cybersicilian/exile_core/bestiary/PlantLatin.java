package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Grass, ferns, vines, moss and shrubs go unlabelled until studied (Ian, 2026-12-04): their scientific name shows on
 * Jade's look-at panel and the item's tooltip only once the player's Herbarium page shows it, at its lineage stage
 * ({@link Specimen.Kind#namedByStudy}). The server sends each player the names they have yet to learn, on joining, on a
 * datapack reload and when a study of such a plant reaches a new stage; the client's {@code TaxonTooltips} leaves those
 * out. Trees, flowers, crops and the rest wear their names from the start.
 */
public final class PlantLatin {
    /** Client: the scientific names the local player has yet to learn, as last sent. */
    private static volatile Set<String> unlearned = Set.of();

    private PlantLatin() {}

    /** Server to client: the scientific names the player has yet to learn. */
    public record Unlearned(List<String> taxa) implements CustomPacketPayload {
        public static final Type<Unlearned> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "plant_latin"));
        public static final StreamCodec<FriendlyByteBuf, Unlearned> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Unlearned::taxa, Unlearned::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Unlearned.TYPE, Unlearned.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> unlearned = Set.copyOf(msg.taxa()))));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> e.getRelevantPlayers().forEach(PlantLatin::sync));
    }

    /** Sends the player the names they have yet to learn. */
    static void sync(ServerPlayer p) {
        ToClient.send(p, new Unlearned(List.copyOf(Specimen.unlearned(SpecimenBook.all(), s -> Specimens.track(p, s)))));
    }

    /** Client: the scientific name, or {@code null} when it is one the local player has yet to learn. */
    public static @Nullable String shown(@Nullable String taxon) {
        return taxon == null || unlearned.contains(taxon) ? null : taxon;
    }
}
