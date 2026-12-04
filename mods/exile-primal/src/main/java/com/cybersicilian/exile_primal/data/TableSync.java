package com.cybersicilian.exile_primal.data;

import com.cybersicilian.exile_primal.ExilePrimal;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Loads {@link PrimalTables} on the server and sends the same files to every client, on joining and after a
 * {@code /reload}, so the client loads them with the same code (renderers and the recipe viewer read them).
 */
public final class TableSync {
    private TableSync() {
    }

    /** The raw files of each folder, as last loaded on the server. */
    private static final Map<String, Map<ResourceLocation, String>> RAW = new LinkedHashMap<>();

    public record Tables(Map<String, Map<ResourceLocation, String>> folders) implements CustomPacketPayload {
        public static final Type<Tables> TYPE = new Type<>(ExilePrimal.id("tables"));
        public static final StreamCodec<FriendlyByteBuf, Tables> CODEC = StreamCodec.of(
                (buf, t) -> {
                    buf.writeVarInt(t.folders.size());
                    t.folders.forEach((folder, files) -> {
                        buf.writeUtf(folder);
                        buf.writeVarInt(files.size());
                        files.forEach((id, json) -> {
                            buf.writeResourceLocation(id);
                            buf.writeUtf(json, 1 << 20);
                        });
                    });
                },
                buf -> {
                    int n = buf.readVarInt();
                    Map<String, Map<ResourceLocation, String>> folders = new LinkedHashMap<>();
                    for (int i = 0; i < n; i++) {
                        String folder = buf.readUtf();
                        int m = buf.readVarInt();
                        Map<ResourceLocation, String> files = new HashMap<>();
                        for (int j = 0; j < m; j++) {
                            files.put(buf.readResourceLocation(), buf.readUtf(1 << 20));
                        }
                        folders.put(folder, files);
                    }
                    return new Tables(folders);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final class Listener extends SimpleJsonResourceReloadListener {
        private final String folder;

        Listener(String folder) {
            super(new Gson(), "primal/" + folder);
            this.folder = folder;
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, String> raw = new HashMap<>();
            files.forEach((id, json) -> raw.put(id, json.toString()));
            synchronized (RAW) {
                RAW.put(folder, raw);
            }
            PrimalTables.load(folder, files);
        }
    }

    public static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Tables.TYPE, Tables.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> apply(msg))));
        gameBus.addListener((AddReloadListenerEvent e) -> {
            // Surfaces and stock before patterns: a pattern names its surface.
            for (String folder : PrimalTables.FOLDERS) {
                e.addListener(new Listener(folder));
            }
        });
        gameBus.addListener((OnDatapackSyncEvent e) -> {
            Tables msg;
            synchronized (RAW) {
                msg = new Tables(new LinkedHashMap<>(RAW));
            }
            if (e.getPlayer() != null) {
                PacketDistributor.sendToPlayer(e.getPlayer(), msg);
            } else {
                PacketDistributor.sendToAllPlayers(msg);
            }
        });
    }

    /** On the client (an integrated server already loaded them: the same rows load again, harmlessly). */
    private static void apply(Tables msg) {
        for (String folder : PrimalTables.FOLDERS) {
            Map<ResourceLocation, String> raw = msg.folders().get(folder);
            if (raw == null) {
                continue;
            }
            Map<ResourceLocation, JsonElement> files = new HashMap<>();
            raw.forEach((id, json) -> files.put(id, JsonParser.parseString(json)));
            PrimalTables.load(folder, files);
        }
    }
}
