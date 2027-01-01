package com.cybersicilian.exile_core.viewer;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Hands the pack's data tables to joining clients, so the Ledger's recipes can show every hands-on process to
 * everyone, not only the host. The tables ({@code exile/clay_forming}, {@code exile/kiln_firing}, {@code exile/fuel},
 * {@code exile/stations}, {@code exile/knapping} and the rest) are server data, read by reload listeners; on a
 * datapack sync (joining, {@code /reload}) the server sends the same JSON files, gzipped, and a remote client feeds
 * them to the same loaders. An integrated server (singleplayer, or the host of an e4mc game) already filled those
 * tables in this JVM, so the host skips the copy.
 *
 * <p>The tables are packed only when some player needs them, and the packed bytes are kept for the server's current
 * resource manager (one per reload), so later joins reuse them instead of reading and gzipping every file again
 * (#3086). A reload gives the server a new manager, which packs afresh; {@link #share} drops the kept bytes too.
 *
 * <p>A mod shares a folder with {@link #share}, naming the loader its listener uses ({@code KnapTable::load}).
 */
public final class ViewerTables {
    private ViewerTables() {}

    private static final Map<String, Consumer<Map<ResourceLocation, JsonElement>>> SHARED = new LinkedHashMap<>();
    /** The manager the kept payload was packed from; weak, so a stopped server's manager is not held. */
    private static WeakReference<ResourceManager> packedFrom = new WeakReference<>(null);
    private static Tables packed;
    private static final Map<String, java.util.Set<ResourceLocation>> SELECTED = new HashMap<>();

    /** Project selected rows when most of a server table is unrelated to the viewer. */
    public static synchronized void shareOnly(String folder, java.util.Set<ResourceLocation> ids,
                                             Consumer<Map<ResourceLocation, JsonElement>> loader) {
        if (SHARED.containsKey(folder)) throw new IllegalArgumentException("Already shared " + folder);
        share(folder, loader);
        SELECTED.put(folder, java.util.Set.copyOf(ids));
    }

    /** Shares a {@code data/<ns>/<folder>/*.json} table with clients, loaded there by {@code loader}. */
    public static synchronized void share(String folder, Consumer<Map<ResourceLocation, JsonElement>> loader) {
        SELECTED.remove(folder);
        SHARED.put(folder, loader);
        packed = null;
    }

    /** Exile Core's own tables: every one a recipe viewer page reads. */
    public static void shareCore() {
        share("exile/stations", com.cybersicilian.exile_core.crafting.StationAssignments.INSTANCE::load);
        share("exile/clay_forming", com.cybersicilian.exile_core.pottery.PotteryTables.FORMS_LISTENER::load);
        share("exile/kiln_firing", com.cybersicilian.exile_core.pottery.PotteryTables.FIRING_LISTENER::load);
        share("exile/crucible_melting", com.cybersicilian.exile_core.pottery.PotteryTables.MELTING_LISTENER::load);
        share("exile/mould_casting", com.cybersicilian.exile_core.pottery.PotteryTables.CASTING_LISTENER::load);
        share("exile/fuel", com.cybersicilian.exile_core.fire.FuelTable.LISTENER::load);
        share("exile/furniture", com.cybersicilian.exile_core.data.FurnitureTable.INSTANCE::load);
        share("exile/stockpiles", com.cybersicilian.exile_core.storage.StockpileSizeTable.INSTANCE::load);
        share("exile/foods", com.cybersicilian.exile_core.data.FoodTable.INSTANCE::load);
        share("exile/kitchen_recipes", com.cybersicilian.exile_core.food.kitchen.KitchenRecipes.INSTANCE::load);
        share("exile/workshops", com.cybersicilian.exile_core.workshop.WorkshopDomains.INSTANCE::load);
        share("exile/workshop_recipes", com.cybersicilian.exile_core.workshop.WorkshopRecipes.WORKSHOPS::load);
        share("exile/alchemy_maps", com.cybersicilian.exile_core.alchemy.AlchemyTables.MAPS_LISTENER::load);
        share("exile/alchemy_ingredients", com.cybersicilian.exile_core.alchemy.AlchemyTables.INGREDIENTS_LISTENER::load);
        share("exile/alchemy_effects", com.cybersicilian.exile_core.alchemy.AlchemyTables.EFFECTS_LISTENER::load);
        share("exile/alchemy_finishes", com.cybersicilian.exile_core.alchemy.AlchemyTables.FINISHES_LISTENER::load);
    }

    /** Server to client: every shared folder's files, gzipped. */
    public record Tables(byte[] gz) implements CustomPacketPayload {
        public static final Type<Tables> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "viewer_tables"));
        public static final StreamCodec<FriendlyByteBuf, Tables> CODEC = StreamCodec.of(
                (buf, t) -> buf.writeByteArray(t.gz), buf -> new Tables(buf.readByteArray(1 << 24)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Tables.TYPE, Tables.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> receive(msg))));
        NeoForge.EVENT_BUS.addListener(ViewerTables::onSync);
    }

    private static void onSync(OnDatapackSyncEvent event) {
        MinecraftServer server = event.getPlayerList().getServer();
        // The host's own client shares this JVM's tables; sending them is harmless but wasted.
        List<ServerPlayer> remote = event.getRelevantPlayers()
                .filter(p -> server.isDedicatedServer() || !server.isSingleplayerOwner(p.getGameProfile()))
                .toList();
        if (remote.isEmpty()) return;
        Tables tables;
        try {
            tables = tablesFor(server.getResourceManager());
        } catch (RuntimeException e) {
            ExileCore.LOGGER.error("Could not pack the viewer tables: {}", e.getMessage());
            return;
        }
        for (ServerPlayer p : remote) ToClient.send(p, tables);
    }

    /** The payload for this resource manager: packed once, then reused until a reload swaps the manager. */
    private static synchronized Tables tablesFor(ResourceManager rm) {
        if (packed != null && packedFrom.get() == rm) return packed;
        Tables tables = new Tables(pack(rm));
        packed = tables;
        packedFrom = new WeakReference<>(rm);
        return tables;
    }

    private static synchronized byte[] pack(ResourceManager rm) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
                out.writeInt(SHARED.size());
                for (String folder : SHARED.keySet()) {
                    FileToIdConverter files = FileToIdConverter.json(folder);
                    Map<ResourceLocation, Resource> found = files.listMatchingResources(rm);
                    List<Map.Entry<ResourceLocation, String>> rows = new ArrayList<>();
                    for (Map.Entry<ResourceLocation, Resource> e : found.entrySet()) {
                        var selected = SELECTED.get(folder);
                        if (selected != null && !selected.contains(files.fileToId(e.getKey()))) continue;
                        try (Reader r = e.getValue().openAsReader()) {
                            StringBuilder sb = new StringBuilder();
                            char[] buf = new char[4096];
                            for (int n; (n = r.read(buf)) > 0; ) sb.append(buf, 0, n);
                            rows.add(Map.entry(files.fileToId(e.getKey()), sb.toString()));
                        } catch (IOException ex) {
                            ExileCore.LOGGER.warn("Viewer tables: skipping {}: {}", e.getKey(), ex.getMessage());
                        }
                    }
                    out.writeUTF(folder);
                    out.writeInt(rows.size());
                    for (Map.Entry<ResourceLocation, String> row : rows) {
                        out.writeUTF(row.getKey().toString());
                        byte[] text = row.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        out.writeInt(text.length);
                        out.write(text);
                    }
                }
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void receive(Tables msg) {
        if (FMLEnvironment.dist.isClient() && ClientSide.hostsWorld()) return;   // the integrated server filled them
        Map<String, Map<ResourceLocation, JsonElement>> folders = new HashMap<>();
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(msg.gz)))) {
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                String folder = in.readUTF();
                int rows = in.readInt();
                Map<ResourceLocation, JsonElement> files = new HashMap<>();
                for (int k = 0; k < rows; k++) {
                    ResourceLocation id = ResourceLocation.parse(in.readUTF());
                    byte[] text = new byte[in.readInt()];
                    in.readFully(text);
                    try {
                        files.put(id, JsonParser.parseString(new String(text, java.nio.charset.StandardCharsets.UTF_8)));
                    } catch (RuntimeException ex) {
                        ExileCore.LOGGER.warn("Viewer tables: bad JSON {} in {}", id, folder);
                    }
                }
                folders.put(folder, files);
            }
        } catch (IOException e) {
            ExileCore.LOGGER.error("Could not read the viewer tables: {}", e.getMessage());
            return;
        }
        Map<String, Consumer<Map<ResourceLocation, JsonElement>>> shared;
        synchronized (ViewerTables.class) { shared = new LinkedHashMap<>(SHARED); }
        shared.forEach((folder, loader) -> {
            Map<ResourceLocation, JsonElement> files = folders.get(folder);
            if (files == null) return;
            try {
                loader.accept(files);
            } catch (RuntimeException e) {
                ExileCore.LOGGER.error("Viewer tables: could not load {}: {}", folder, e.getMessage());
            }
        });
        ExileCore.LOGGER.info("Viewer tables: loaded {} shared tables from the server", folders.size());
        ClientSide.reload();
    }

    /** Client-only calls, kept apart so a dedicated server never loads client classes. */
    private static final class ClientSide {
        static boolean hostsWorld() {
            return net.minecraft.client.Minecraft.getInstance().getSingleplayerServer() != null;
        }

        static void reload() { com.cybersicilian.exile_core.recipes.RecipeBook.reload(); }
    }
}
