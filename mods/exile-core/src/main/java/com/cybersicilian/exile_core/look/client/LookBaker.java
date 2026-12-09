package com.cybersicilian.exile_core.look.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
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
    /** Each layer texture as read once from the resources (empty when it is missing or unreadable). */
    private static final Map<String, Optional<NativeImage>> PARTS = new HashMap<>();
    private static final Map<String, ResourceLocation> IDS = new HashMap<>();
    /** Ids of released looks, for the next bakes. */
    private static final ArrayDeque<ResourceLocation> FREE = new ArrayDeque<>();
    /** New looks a frame may bake for {@link #ready}: a page of cells bakes over a few frames, not in one stall (#2478). */
    private static final int BAKES_PER_FRAME = 3;
    private static int bakesLeft = BAKES_PER_FRAME;
    private static long ticks;
    private static int serial;

    private LookBaker() {}

    /** Sweeps out looks nobody has drawn for five minutes; call once on the client. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(LookBaker::onTick);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> bakesLeft = BAKES_PER_FRAME);
    }

    /**
     * The baked texture of {@code look}, over {@code fallback} when it has no readable base; with no fallback it is
     * painted on nothing (a garment, a shape). Render thread only.
     */
    public static ResourceLocation texture(Layers look, @Nullable ResourceLocation fallback) {
        return baked(look, fallback).id;
    }

    /**
     * Whether {@code look} is baked, or may be baked this frame within its budget (and takes one bake of it). Callers that
     * can wait a frame (a strip of small cells) ask first and draw a placeholder when it says no; the rest bake at once.
     */
    public static boolean ready(Layers look) {
        if (BAKED.containsKey(look)) return true;
        if (bakesLeft <= 0) return false;
        bakesLeft--;
        return true;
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
        Optional<NativeImage> base = (look.base().isEmpty() ? Optional.<NativeImage>empty() : part(look.base()))
                .or(() -> fallback == null ? Optional.empty() : part(fallback.toString()));
        if (base.isEmpty() && fallback != null) return new Baked(fallback, null, ticks); // nothing to paint on: the renderer's fallback
        NativeImage canvas = base.map(b -> new NativeImage(b.getWidth(), b.getHeight(), true))
                .orElseGet(() -> new NativeImage(SIZE, SIZE, true));
        base.ifPresent(canvas::copyFrom);
        for (Layers.Layer layer : look.over()) part(layer.texture()).ifPresent(image -> paint(canvas, image, layer.tint()));
        ResourceLocation id = FREE.isEmpty() ? ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, PREFIX + serial++)
                : FREE.poll();
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(canvas));
        return new Baked(id, canvas, ticks);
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
        return PARTS.computeIfAbsent(texture, t -> {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(id(t))) {
                return Optional.of(NativeImage.read(in));
            } catch (Exception e) {
                ExileCore.LOGGER.warn("Look layer {} could not be read: {}", t, e.toString());
                return Optional.empty();
            }
        });
    }

    /** Drops every baked look and cached layer; a looks table or its textures changed. */
    public static void clear() {
        BAKED.values().forEach(LookBaker::release);
        BAKED.clear();
        PARTS.values().forEach(image -> image.ifPresent(NativeImage::close));
        PARTS.clear();
    }

    private static void release(Baked baked) {
        if (baked.id.getNamespace().equals(ExileCore.MODID) && baked.id.getPath().startsWith(PREFIX)) {
            Minecraft.getInstance().getTextureManager().release(baked.id);
            FREE.add(baked.id);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (++ticks % SWEEP_EVERY != 0) return;
        for (Iterator<Baked> it = BAKED.values().iterator(); it.hasNext(); ) {
            Baked baked = it.next();
            if (ticks - baked.lastUsed > KEEP_TICKS) {
                release(baked);
                it.remove();
            }
        }
    }
}
