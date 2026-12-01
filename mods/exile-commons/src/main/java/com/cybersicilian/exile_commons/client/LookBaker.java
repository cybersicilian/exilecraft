package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.look.Looks;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Bakes a layered {@link Looks.Look} into one texture: the body, then the outfit, the hair (tinted by its colour) and
 * the village accent painted over it texel by texel, exactly as the cutout layers would be drawn over each other on
 * the same model. One texture is one draw on one geometry, so nothing depends on draw order: a renderer that reorders
 * draws (ImmediatelyFast's batching draws translucent types last, so the bare body was painted over its own clothes)
 * draws a baked look the same as vanilla does. Each distinct look is baked once, kept while someone wears it and
 * released a minute after the last wearer was drawn; a resource reload drops them all.
 */
@EventBusSubscriber(modid = ExileCommons.MOD_ID, value = Dist.CLIENT)
public final class LookBaker {
    /** The cutout shader's alpha test (0.1): fainter texels of a layer are discarded, the rest drawn opaque. */
    private static final int CUTOUT_ALPHA = 26;
    /** Ticks a baked look stays loaded after its last wearer was drawn. */
    private static final long KEEP_TICKS = 1200;
    private static final int SWEEP_EVERY = 200;

    private static final class Baked {
        final ResourceLocation id;
        long lastUsed;

        Baked(ResourceLocation id, long lastUsed) {
            this.id = id;
            this.lastUsed = lastUsed;
        }
    }

    private static final Map<Looks.Look, Baked> BAKED = new HashMap<>();
    /** Each layer texture as read once from the resources (empty when it is missing or unreadable). */
    private static final Map<String, Optional<NativeImage>> PARTS = new HashMap<>();
    private static long ticks;
    private static int serial;

    private LookBaker() {
    }

    /** The baked texture of {@code look}, over {@code fallback} when the look has no body; render thread only. */
    public static ResourceLocation texture(Looks.Look look, ResourceLocation fallback) {
        Baked baked = BAKED.get(look);
        if (baked == null) {
            baked = bake(look, fallback);
            BAKED.put(look, baked);
        }
        baked.lastUsed = ticks;
        return baked.id;
    }

    private static Baked bake(Looks.Look look, ResourceLocation fallback) {
        Optional<NativeImage> base = look.body().flatMap(LookBaker::part).or(() -> part(fallback.toString()));
        if (base.isEmpty()) return new Baked(fallback, ticks); // nothing to paint on: the renderer's fallback
        NativeImage canvas = new NativeImage(base.get().getWidth(), base.get().getHeight(), true);
        canvas.copyFrom(base.get());
        look.outfit().flatMap(LookBaker::part).ifPresent(layer -> paint(canvas, layer, 0xFFFFFF));
        look.hair().flatMap(LookBaker::part).ifPresent(layer -> paint(canvas, layer, look.hairColour()));
        look.accent().flatMap(LookBaker::part).ifPresent(layer -> paint(canvas, layer, 0xFFFFFF));
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCommons.MOD_ID, "folk_look/" + serial++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(canvas));
        return new Baked(id, ticks);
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

    private static Optional<NativeImage> part(String texture) {
        return PARTS.computeIfAbsent(texture, t -> {
            ResourceLocation id = LooksLoader.id(t);
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
                return Optional.of(NativeImage.read(in));
            } catch (Exception e) {
                ExileCommons.LOG.warn("Look layer {} could not be read: {}", id, e.toString());
                return Optional.empty();
            }
        });
    }

    /** Drops every baked look and cached layer; the looks tables or their textures changed. */
    static void clear() {
        BAKED.values().forEach(LookBaker::release);
        BAKED.clear();
        PARTS.values().forEach(image -> image.ifPresent(NativeImage::close));
        PARTS.clear();
    }

    private static void release(Baked baked) {
        if (baked.id.getNamespace().equals(ExileCommons.MOD_ID)) Minecraft.getInstance().getTextureManager().release(baked.id);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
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
