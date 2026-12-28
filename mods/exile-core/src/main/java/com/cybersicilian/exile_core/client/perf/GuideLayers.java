package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Only Modonomicon's background draw calls use these aliases. Never share or release a native texture. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class GuideLayers implements PreparableReloadListener {
    private static final String[] CHAPTERS = {
            "alchemy_array", "altar", "dungeons", "rituals", "spiritus", "tabula_vitae", "utility"
    };
    private static final int MAX_BYTES = 256 * 1024;
    private record Snapshot(Map<ResourceLocation, ResourceLocation> paths) {}
    private static final AtomicReference<Snapshot> CURRENT = new AtomicReference<>(new Snapshot(Map.of()));

    @SubscribeEvent
    static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new GuideLayers());
    }

    public static ResourceLocation resolve(ResourceLocation original) {
        if (original == null || !original.getNamespace().equals("neovitae")) return original;
        return CURRENT.get().paths.getOrDefault(original, original);
    }

    @Override
    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager resources,
            ProfilerFiller preparation, ProfilerFiller apply, Executor worker, Executor client) {
        // Invalidate before scheduling any I/O. A failed barrier stays unaliased. An older
        // reload finishing late cannot publish names from a pack that has already closed.
        var pending = new Snapshot(Map.of());
        CURRENT.set(pending);
        return CompletableFuture.supplyAsync(() -> inspect(resources), worker)
                .thenCompose(barrier::wait)
                .thenAcceptAsync(next -> CURRENT.compareAndSet(pending, next), client);
    }

    private static Snapshot inspect(ResourceManager resources) {
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.guideLayers", "true")))
            return new Snapshot(Map.of());
        var aliases = new HashMap<ResourceLocation, ResourceLocation>();
        for (String suffix : new String[]{"_base.png", "_layer_1.png", "_layer_2.png"}) {
            byte[] reference = null;
            ResourceLocation first = null;
            for (String chapter : CHAPTERS) {
                var id = ResourceLocation.fromNamespaceAndPath("neovitae", "textures/gui/parallax/" + chapter + suffix);
                try {
                    var file = resources.getResource(id).orElse(null);
                    // Metadata can be supplied by a higher-priority pack independently of the PNG.
                    if (file == null || !"mod/neovitae".equals(file.sourcePackId())
                            || file.metadata() != ResourceMetadata.EMPTY) continue;
                    byte[] bytes;
                    try (var in = file.open()) {
                        bytes = in.readNBytes(MAX_BYTES + 1);
                    }
                    if (bytes.length == 0 || bytes.length > MAX_BYTES) continue;
                    if (reference == null) {
                        first = id;
                        reference = bytes;
                    } else if (Arrays.equals(reference, bytes)) {
                        aliases.put(id, first);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Optional optimization. Let the normal renderer resolve this path.
                }
            }
        }
        return new Snapshot(Map.copyOf(aliases));
    }
}
