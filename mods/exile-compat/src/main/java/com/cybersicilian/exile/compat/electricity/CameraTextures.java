package com.cybersicilian.exile.compat.electricity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/**
 * Create: Advanced Electricity's camera, with block textures sampled lazily (#1265). The mod's client sampled every
 * block's texture after each join and uploaded the whole table (a render-thread freeze and every block model pinned,
 * #1047). Now the server notes each block the camera looks up and finds no texture for ({@link #miss}), asks a client
 * for up to {@link #BATCH} of them at a time ({@link TextureRequest}), and the client samples just those
 * ({@code CameraTextureSampler}) and uploads them through the mod's own {@code BlockTexturesPacket}, merged into its
 * table ({@link #merge}). Until a block's colours arrive the camera draws it in its map colour, its own fallback. At
 * most {@link #CAP} blocks are ever sampled per server run (about 2 KB each), so the table stays bounded.
 */
public final class CameraTextures {
    static final int CAP = 4096;
    static final int BATCH = 128;
    private static final int ASK_TICKS = 10;
    private static final long ANSWER_TICKS = 600;
    /** Every block id the camera has missed and we've queued, asked for or passed over; bounded by {@link #CAP}. */
    private static final Set<Integer> SEEN = ConcurrentHashMap.newKeySet();
    private static final Set<Integer> WANTED = ConcurrentHashMap.newKeySet();
    /** Ids asked for, by the server tick they were asked at. */
    private static final Map<Integer, Long> ASKED = new ConcurrentHashMap<>();

    private CameraTextures() {
    }

    public static void install(IEventBus modBus) {
        modBus.addListener(CameraTextures::registerPayloads);
        NeoForge.EVENT_BUS.addListener(CameraTextures::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> clear());
        if (FMLEnvironment.dist == Dist.CLIENT) CameraTextureSampler.install();
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        IPayloadHandler<TextureRequest> handler = FMLEnvironment.dist == Dist.CLIENT
                ? CameraTextureSampler::onRequest : (request, context) -> { };
        event.registrar("1").optional().playToClient(TextureRequest.TYPE, TextureRequest.CODEC, handler);
    }

    /** The camera found no texture for this block id (camera worker threads; must stay cheap). */
    public static void miss(Integer blockId) {
        if (SEEN.contains(blockId) || SEEN.size() >= CAP || !SEEN.add(blockId)) return;
        BlockState state = BuiltInRegistries.BLOCK.byId(blockId).defaultBlockState();
        // The mod's sampler only ever sampled plain model blocks; others keep their map colour.
        if (!state.isAir() && state.getRenderShape() == RenderShape.MODEL) WANTED.add(blockId);
    }

    /**
     * The mod's table with an upload merged in: only the blocks asked for and not yet held, so a client can neither
     * grow the table past {@link #CAP} nor overwrite it. Copy on write, since camera threads read the table.
     */
    public static Map<Integer, int[]> merge(Map<Integer, int[]> table, Map<Integer, int[]> upload) {
        Map<Integer, int[]> merged = null;
        for (Map.Entry<Integer, int[]> e : upload.entrySet()) {
            if (ASKED.remove(e.getKey()) == null || table.containsKey(e.getKey())) continue;
            if (merged == null) merged = new HashMap<>(table);
            merged.put(e.getKey(), e.getValue());
        }
        return merged == null ? table : Map.copyOf(merged);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        if (now % ASK_TICKS != 0) return;
        // Unanswered asks are forgotten, so the next miss asks again (maybe another player).
        ASKED.entrySet().removeIf(e -> {
            boolean stale = now - e.getValue() > ANSWER_TICKS;
            if (stale) SEEN.remove(e.getKey());
            return stale;
        });
        if (WANTED.isEmpty()) return;
        ServerPlayer to = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.connection.hasChannel(TextureRequest.TYPE)).findFirst().orElse(null);
        if (to == null) return;
        int[] ids = new int[Math.min(BATCH, WANTED.size())];
        int n = 0;
        for (Iterator<Integer> it = WANTED.iterator(); it.hasNext() && n < ids.length; ) {
            Integer id = it.next();
            it.remove();
            ASKED.put(id, now);
            ids[n++] = id;
        }
        PacketDistributor.sendToPlayer(to, new TextureRequest(n == ids.length ? ids : java.util.Arrays.copyOf(ids, n)));
    }

    private static void clear() {
        SEEN.clear();
        WANTED.clear();
        ASKED.clear();
    }
}
