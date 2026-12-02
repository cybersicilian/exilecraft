package com.cybersicilian.exile_core.recipes.found;

import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.BestiaryDrops;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Where a thing is found: the blocks and creatures that drop it, the chests and the like that hold it, and where its ore
 * lies. Read from the server's loot tables and placed features once a data load, off the server's thread, and told to a
 * client about the thing it asks of. Chances are {@link BestiaryDrops}'s.
 */
public final class Found {
    /** What kind of place: a block broken, a creature killed, a chest opened, anything else done, ore in the ground. */
    public enum Kind { BLOCK, CREATURE, CHEST, DEED, ORE }

    private static final int MOST = 400;

    private Found() {}

    /** One place: its block, creature, table or feature; how many at a time, or an ore's heights; how likely; an ore's biomes. */
    public record Place(Kind kind, ResourceLocation at, int min, int max, float chance, List<ResourceLocation> biomes) {
        static final StreamCodec<FriendlyByteBuf, Place> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.<FriendlyByteBuf>cast().map(i -> Kind.values()[i], Kind::ordinal), Place::kind, ResourceLocation.STREAM_CODEC, Place::at,
                ByteBufCodecs.VAR_INT, Place::min, ByteBufCodecs.VAR_INT, Place::max, ByteBufCodecs.FLOAT, Place::chance,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Place::biomes, Place::new);
    }

    /** Client to server: where is the item found, or ({@code gives}) what does breaking the block give? */
    public record Ask(ResourceLocation item, boolean gives) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "found_ask"));
        static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Ask::item, ByteBufCodecs.BOOL, Ask::gives, Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the answer. */
    public record Told(Ask ask, List<Place> places) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "found_told"));
        static final StreamCodec<FriendlyByteBuf, Told> CODEC = StreamCodec.composite(Ask.CODEC, Told::ask, Place.CODEC.apply(ByteBufCodecs.list()), Told::places, Told::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToServer(Ask.TYPE, Ask.CODEC, Found::asked)
                .playToClient(Told.TYPE, Told.CODEC, (m, ctx) -> ctx.enqueueWork(() -> FoundSource.told(m))));
        if (FMLEnvironment.dist.isClient()) FoundSource.init();
    }

    // ---- the server --------------------------------------------------------------------------------------------

    private static Object loadedFrom;
    private static CompletableFuture<Map<ResourceLocation, List<Place>>> index;

    private static void asked(Ask ask, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            MinecraftServer server = p.server;
            if (loadedFrom != server.reloadableRegistries()) {
                loadedFrom = server.reloadableRegistries();
                index = CompletableFuture.supplyAsync(() -> read(server), Util.backgroundExecutor());
            }
            index.thenApplyAsync(all -> ask.gives() ? gives(server, ask.item()) : all.getOrDefault(ask.item(), List.of()), Util.backgroundExecutor())
                    .thenAcceptAsync(places -> ToClient.send(p, new Told(ask, places.subList(0, Math.min(MOST, places.size())))), server);
        });
    }

    private static Map<ResourceLocation, List<Place>> read(MinecraftServer server) {
        Map<ResourceLocation, List<Place>> out = new HashMap<>();
        for (ResourceLocation table : server.reloadableRegistries().getKeys(Registries.LOOT_TABLE)) {
            Kind kind = kind(table);
            ResourceLocation at = at(kind, table);
            for (Drop d : BestiaryDrops.read(server, table.toString())) {
                ResourceLocation item = ResourceLocation.tryParse(d.item());
                if (item == null || kind == Kind.BLOCK && item.equals(BuiltInRegistries.ITEM.getKey(BuiltInRegistries.BLOCK.get(at).asItem()))) continue;   // a block gives itself
                out.computeIfAbsent(item, k -> new ArrayList<>()).add(new Place(kind, at, d.min(), d.max(), (float) d.chance(), List.of()));
            }
        }
        Ores.read(server, (item, place) -> out.computeIfAbsent(item, k -> new ArrayList<>()).add(place));
        return out;
    }

    private static List<Place> gives(MinecraftServer server, ResourceLocation block) {
        List<Place> out = new ArrayList<>();
        for (Drop d : BestiaryDrops.read(server, block.withPrefix("blocks/").toString())) {
            ResourceLocation item = ResourceLocation.tryParse(d.item());
            if (item != null && !item.equals(block)) out.add(new Place(Kind.BLOCK, item, d.min(), d.max(), (float) d.chance(), List.of()));
        }
        return out;
    }

    private static Kind kind(ResourceLocation table) {
        String path = table.getPath();
        if (path.startsWith("blocks/")) return Kind.BLOCK;
        if (path.startsWith("entities/")) return Kind.CREATURE;
        return path.startsWith("chests/") || path.startsWith("archaeology/") || path.startsWith("pots/") ? Kind.CHEST : Kind.DEED;
    }

    private static ResourceLocation at(Kind kind, ResourceLocation table) {
        if (kind != Kind.BLOCK && kind != Kind.CREATURE) return table;
        return table.withPath(p -> p.substring(p.indexOf('/') + 1));
    }
}
