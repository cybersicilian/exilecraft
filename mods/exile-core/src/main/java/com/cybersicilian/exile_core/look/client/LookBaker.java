package com.cybersicilian.exile_core.look.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import com.cybersicilian.exile_core.client.perf.LayerCache;
import com.cybersicilian.exile_core.client.perf.CompactPacing;
import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Bakes a layered look ({@link Layers}) into one player-model texture: the body, then each layer painted over it texel
 * by texel and multiplied by its tint, exactly as cutout layers would be drawn over each other on the same model. One
 * texture is one draw on one geometry, so nothing depends on draw order: a renderer that reorders draws
 * (ImmediatelyFast's batching draws translucent types last, so a bare body was once painted over its own clothes)
 * draws a baked look the same as vanilla does. Townsfolk (Exile Commons) and sleepers' built looks
 * (docs/characters.md) share it. Each distinct look is baked once, kept while someone wears it and released five
 * minutes after it was last drawn; a resource reload drops them all ({@link #clear}). A look out of sight isn't drawn,
 * so a minute was short enough that turning round in a town re-baked everyone behind you in one frame (Exilecraft FPS
 * pass, 2 Dec). Released ids are given to the next looks baked, so vanilla's render-type caches, which keep one type
 * per texture id for good, stop growing with every bake.
 *
 * <p>A caller that can wait (the creation sheet's figure and its cells, #3075) asks {@link #prepare} instead: the layer
 * PNGs are read, decoded and painted on a preparer thread into images the job owns (never the shared {@link #PARTS},
 * which {@link #clear} closes), and only the texture's registration and upload happen on the render thread, when the
 * job lands. A job from before a reload ({@link #generation}) is dropped and its image closed.
 */
public final class LookBaker {
    /** The cutout shader's alpha test (0.1): fainter texels of a layer are discarded, the rest drawn opaque. */
    private static final int CUTOUT_ALPHA = 26;
    /** Ticks a baked look stays loaded after it was last drawn: five minutes. */
    private static final long KEEP_TICKS = 6000;
    private static final int SWEEP_EVERY = 200;
    private static final String PREFIX = "look/";
    /** A player-model texture's side. */
    private static final int SIZE = 64;

    private static final class Baked {
        final ResourceLocation id;
        /** What was baked, or null when the fallback stood in. */
        final @Nullable NativeImage image;
        long lastUsed;

        Baked(ResourceLocation id, @Nullable NativeImage image, long lastUsed) {
            this.id = id;
            this.image = image;
            this.lastUsed = lastUsed;
        }
    }

    private static final Map<Layers, Baked> BAKED = new HashMap<>();
    /** Decoded source layers only. Finished skins remain readable for mesh extraction. */
    private static final LayerCache PARTS = new LayerCache(
            PerfProfiles.launchOption("layers", PerfProfiles.compact()) ? 8L << 20 : Long.MAX_VALUE);
    private static final Map<String, ResourceLocation> IDS = new HashMap<>();
    /** Ids of released looks, for the next bakes. */
    private static final ArrayDeque<ResourceLocation> FREE = new ArrayDeque<>();
    /** A look being painted off the render thread: its fallback, the generation it began in, and its canvas to come. */
    private record Job(@Nullable ResourceLocation fallback, int generation, CompletableFuture<NativeImage> canvas) {}

    private static final Map<Layers, Job> PENDING = new HashMap<>();
    /** Jobs that may wait at once for the background preparer (a page of cells); urgent ones are not counted. */
    private static final int MOST_PENDING = 16;
    /** Synchronous render-thread bakes and GL uploads allowed per frame before queuing off-thread (#1880). */
    private static final int MAX_BAKES_PER_FRAME = 4, MAX_UPLOADS_PER_FRAME = 8;
    /** One thread for a page of cells, one for the figure in front, so the figure never queues behind the page. */
    private static final ExecutorService PREPARER = preparer("Exile look preparer"), URGENT = preparer("Exile look preparer (figure)");
    /** Bumped by every {@link #clear}: what a job began under, so one from before a reload never lands. */
    private static volatile int generation;
    private static long ticks;
    private static int serial, bakesThisFrame;

    private LookBaker() {}

    /** Sweeps out looks nobody has drawn for five minutes and lands prepared ones each frame; call once on the client. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(LookBaker::onTick);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> drain());
    }

    private static ExecutorService preparer(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        });
    }

    /** The resource generation: changes when a reload drops every baked look, so a mesh cut from one can key on it. */
    public static int generation() { return generation; }

    /**
     * The baked texture of {@code look}, over {@code fallback} when it has no readable base; with no fallback it is
     * painted on nothing (a garment, a shape). Render thread only.
     */
    public static ResourceLocation texture(Layers look, @Nullable ResourceLocation fallback) {
        return baked(look, fallback).id;
    }

    /**
     * Budgeted variant of {@link #texture} for town crowds (#1880): returns cached textures immediately, allows at most
     * {@value #MAX_BAKES_PER_FRAME} synchronous bakes per frame, and queues further cold looks via {@link #prepare}
     * while returning {@code fallback} (which may be null for optional garment layers) until ready.
     */
    public static @Nullable ResourceLocation textureBudgeted(Layers look, @Nullable ResourceLocation fallback) {
        Baked existing = BAKED.get(look);
        if (existing != null) {
            existing.lastUsed = ticks;
            return existing.id;
        }
        // Do not duplicate a queued job on the next frame or bypass the per-frame upload limit.
        if (PENDING.containsKey(look)) return fallback;
        if (bakesThisFrame < MAX_BAKES_PER_FRAME) {
            bakesThisFrame++;
            return baked(look, fallback).id;
        }
        if (prepare(look, fallback, false)) {
            Baked landed = BAKED.get(look);
            if (landed != null) {
                landed.lastUsed = ticks;
                return landed.id;
            }
        }
        return fallback;
    }

    /**
     * Whether {@code look} is baked; if not, starts painting it off the render thread (or lands the painting if it is
     * done) and says no, so the caller draws what it had, or a placeholder, until a later frame. {@code urgent} is for the
     * figure in front, which goes on its own thread and is never turned away; the rest wait while
     * {@value #MOST_PENDING} jobs do. Render thread only.
     */
    public static boolean prepare(Layers look, @Nullable ResourceLocation fallback, boolean urgent) {
        Baked baked = BAKED.get(look);
        if (baked != null) {
            baked.lastUsed = ticks;
            return true;
        }
        Job job = PENDING.get(look);
        if (job == null) {
            if (!urgent && PENDING.size() >= CompactPacing.lookQueue(MOST_PENDING)) return false;
            int gen = generation;
            PENDING.put(look, new Job(fallback, gen,
                    CompletableFuture.supplyAsync(() -> paintOff(look, fallback, gen), urgent ? URGENT : PREPARER)));
            return false;
        }
        if (!job.canvas().isDone()) return false;
        land(look, PENDING.remove(look));
        return BAKED.containsKey(look);
    }

    /** The baked image itself, for a mesh cut to it. */
    public static Optional<NativeImage> image(Layers look, @Nullable ResourceLocation fallback) {
        return Optional.ofNullable(baked(look, fallback).image);
    }

    private static Baked baked(Layers look, @Nullable ResourceLocation fallback) {
        Baked baked = BAKED.get(look);
        if (baked == null) {
            baked = bake(look, fallback);
            BAKED.put(look, baked);
        }
        baked.lastUsed = ticks;
        return baked;
    }

    private static Baked bake(Layers look, @Nullable ResourceLocation fallback) {
        return publish(composite(look, fallback, LookBaker::part), fallback);
    }

    /**
     * Paints {@code look} on a new canvas: its base, then each layer over it. Null when it has no base to paint on and
     * {@code fallback} stands in. Reads layers through {@code part} and touches no shared state, so it may run anywhere.
     */
    private static @Nullable NativeImage composite(Layers look, @Nullable ResourceLocation fallback,
                                                   Function<String, Optional<NativeImage>> part) {
        Optional<NativeImage> base = (look.base().isEmpty() ? Optional.<NativeImage>empty() : part.apply(look.base()))
                .or(() -> fallback == null ? Optional.empty() : part.apply(fallback.toString()));
        if (base.isEmpty() && fallback != null) return null; // nothing to paint on: the renderer's fallback
        NativeImage canvas = base.map(b -> new NativeImage(b.getWidth(), b.getHeight(), true))
                .orElseGet(() -> new NativeImage(SIZE, SIZE, true));
        base.ifPresent(canvas::copyFrom);
        for (Layers.Layer layer : look.over()) part.apply(layer.texture()).ifPresent(image -> paint(canvas, image, layer.tint()));
        return canvas;
    }

    /** Registers a painted canvas as a texture (its upload); render thread only. A null canvas keeps the fallback. */
    private static Baked publish(@Nullable NativeImage canvas, @Nullable ResourceLocation fallback) {
        if (canvas == null) return new Baked(fallback, null, ticks);   // composite returns null only with a fallback
        ResourceLocation id = FREE.isEmpty() ? ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, PREFIX + serial++)
                : FREE.poll();
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(canvas));
        return new Baked(id, canvas, ticks);
    }

    /**
     * On a preparer thread: the look painted from layer images read for this job alone and closed after, so a reload's
     * {@link #clear} can't free one under it. Skips the work when a reload already made it stale.
     */
    private static @Nullable NativeImage paintOff(Layers look, @Nullable ResourceLocation fallback, int gen) {
        if (gen != generation) return null;
        List<NativeImage> owned = new ArrayList<>();
        try {
            return composite(look, fallback, t -> {
                Optional<NativeImage> image = read(t);
                image.ifPresent(owned::add);
                return image;
            });
        } finally {
            owned.forEach(NativeImage::close);
        }
    }

    /** On the render thread: a finished job's canvas becomes a texture, unless a reload or an eager bake overtook it. */
    private static void land(Layers look, Job job) {
        NativeImage canvas;
        try {
            canvas = job.canvas().join();
        } catch (RuntimeException e) {   // the painting failed: bake it here, as before preparing existed
            ExileCore.LOGGER.warn("Look could not be prepared off the render thread: {}", e.toString());
            if (job.generation() == generation && !BAKED.containsKey(look)) BAKED.put(look, bake(look, job.fallback()));
            return;
        }
        if (job.generation() != generation || BAKED.containsKey(look)) {
            if (canvas != null) canvas.close();
            return;
        }
        BAKED.put(look, publish(canvas, job.fallback()));
    }

    /** Resets the per-frame synchronous bake budget and lands up to {@value #MAX_UPLOADS_PER_FRAME} finished jobs (#1880). */
    private static void drain() {
        bakesThisFrame = 0;
        if (PENDING.isEmpty()) return;
        int uploaded = 0;
        for (Iterator<Map.Entry<Layers, Job>> it = PENDING.entrySet().iterator(); it.hasNext() && uploaded < MAX_UPLOADS_PER_FRAME; ) {
            Map.Entry<Layers, Job> e = it.next();
            if (!e.getValue().canvas().isDone()) continue;
            it.remove();
            land(e.getKey(), e.getValue());
            uploaded++;
        }
    }

    /** Paints every texel of {@code layer} that the cutout test keeps over {@code canvas}, multiplied by {@code rgb}. */
    static void paint(NativeImage canvas, NativeImage layer, int rgb) {
        if (layer.getWidth() != canvas.getWidth() || layer.getHeight() != canvas.getHeight()) return;
        int tr = rgb >> 16 & 0xFF, tg = rgb >> 8 & 0xFF, tb = rgb & 0xFF;
        for (int y = 0; y < canvas.getHeight(); y++) {
            for (int x = 0; x < canvas.getWidth(); x++) {
                int abgr = layer.getPixelRGBA(x, y); // NativeImage packs texels as ABGR
                if ((abgr >>> 24) < CUTOUT_ALPHA) continue;
                int r = (abgr & 0xFF) * tr / 255, g = (abgr >> 8 & 0xFF) * tg / 255, b = (abgr >> 16 & 0xFF) * tb / 255;
                canvas.setPixelRGBA(x, y, 0xFF000000 | b << 16 | g << 8 | r);
            }
        }
    }

    /** A texture id string as a ResourceLocation, parsed once. */
    public static ResourceLocation id(String texture) {
        return IDS.computeIfAbsent(texture, ResourceLocation::parse);
    }

    private static Optional<NativeImage> part(String texture) {
        return PARTS.get(texture, LookBaker::read);
    }

    /** A layer texture read and decoded afresh; the caller owns it. Safe off the render thread (no shared caches). */
    private static Optional<NativeImage> read(String texture) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.parse(texture))) {
            return Optional.of(NativeImage.read(in));
        } catch (Exception e) {
            ExileCore.LOGGER.warn("Look layer {} could not be read: {}", texture, e.toString());
            return Optional.empty();
        }
    }

    /**
     * Drops every baked look and cached layer; a looks table or its textures changed. Jobs still painting are disowned:
     * each frees its canvas when it finishes, and the next {@link #prepare} starts over under the new generation.
     */
    public static void clear() {
        generation++;
        PENDING.values().forEach(job -> job.canvas().thenAccept(canvas -> { if (canvas != null) canvas.close(); }));
        PENDING.clear();
        BAKED.values().forEach(LookBaker::release);
        BAKED.clear();
        PARTS.close();
    }

    /** Dynamically painted skins have recyclable texture names. */
    public static boolean isPainted(ResourceLocation id) {
        return id.getNamespace().equals(ExileCore.MODID) && id.getPath().startsWith(PREFIX);
    }

    private static void release(Baked baked) {
        if (isPainted(baked.id)) {
            Minecraft.getInstance().getTextureManager().release(baked.id);
            FREE.add(baked.id);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (++ticks % 20 == 0) PARTS.trimForPressure(0);
        if (ticks % SWEEP_EVERY != 0) return;
        for (Iterator<Baked> it = BAKED.values().iterator(); it.hasNext(); ) {
            Baked baked = it.next();
            if (ticks - baked.lastUsed > KEEP_TICKS) {
                release(baked);
                it.remove();
            }
        }
    }
}
