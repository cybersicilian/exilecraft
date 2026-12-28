package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.client.perf.GeneratedTexture;
import com.cybersicilian.exile_frontier.boss.parts.Cracks;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * A model's damage drawn without {@link BossCracks}' own shader: under an Iris shader pack, which replaces core shaders
 * and does not test a texel's alpha against its vertex alpha (#2098: the Keeper was all cracks by phase 2 under Exile
 * Lantern), so the damage map is cut on demand into up to {@link #LEVELS} cutout sheets, one per step of damage, and
 * each bone draws through the sheet its own damage has reached. Any pack's ordinary alpha cut draws those right, with
 * no rule of its own. The steps lose the growing edge's glint and the molten glow, which only the shader draws.
 */
@EventBusSubscriber(modid = "exile_frontier", value = Dist.CLIENT)
public final class CrackSteps {
    private CrackSteps() {}

    /** Steps of damage: each one an eighth of the way to cracked through. */
    static final int LEVELS = 8;
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final Map<ResourceLocation, Levels> SHEETS = new HashMap<>();

    /** The step damage {@code level} (0..1) draws as: the nearest, 0 none. */
    static int step(float level) {
        return Mth.clamp(Math.round(level * LEVELS), 0, LEVELS);
    }

    /** Each bone's step: its own zone's, else its parent's (the body's at the top), as BossCracks hands it down. */
    static Map<GeoBone, Integer> steps(BakedGeoModel model, Cracks cracks, float partial) {
        Map<GeoBone, Integer> out = new IdentityHashMap<>();
        walk(model.topLevelBones(), step(cracks.body(partial)), cracks, partial, out);
        return out;
    }

    private static void walk(List<GeoBone> bones, int inherited, Cracks cracks, float partial,
            Map<GeoBone, Integer> out) {
        for (GeoBone bone : bones) {
            float zone = cracks.zone(bone.getName(), partial);
            int step = zone < 0 ? inherited : step(zone);
            out.put(bone, step);
            walk(bone.getChildBones(), step, cracks, partial, out);
        }
    }

    /** One owned texture per requested level. Never replace a pack asset or release another owner's registration. */
    private static final boolean LAZY = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.damageSheets", "true"));
    private record Sheet(ResourceLocation id, AbstractTexture texture) {}
    private static final long SWEEP_NANOS = 30_000_000_000L;
    private static long lastSweep;
    private static boolean armed;
    private static final class Levels {
        final Sheet[] sheets = new Sheet[LEVELS + 1];
        boolean unreadable, prepared;
        int used;
    }

    static @Nullable RenderType type(ResourceLocation map, int k) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation at = sheet(map, k, mc.getResourceManager(), mc.getTextureManager());
        return at == null ? null : RenderType.entityCutoutNoCull(at);
    }

    /** Decode only on first use of a step. The private RGBA decode becomes the sheet, so
     * even a one-step boss needs neither a retained source image nor seven unused textures. */
    static @Nullable ResourceLocation sheet(ResourceLocation map, int k, ResourceProvider resources, TextureManager textures) {
        Levels levels = SHEETS.computeIfAbsent(map, ignored -> new Levels());
        if (!LAZY && !levels.prepared) {
            levels.prepared = true;
            for (int step = 1; step <= LEVELS; step++)
                if (step != k) load(map, step, resources, textures, levels);
        }
        var result = load(map, k, resources, textures, levels);
        if (result != null) levels.used |= 1 << k;
        return result;
    }

    private static @Nullable ResourceLocation load(ResourceLocation map, int k, ResourceProvider resources,
            TextureManager textures, Levels levels) {
        Sheet cached = levels.sheets[k];
        if (cached != null) return textures.getTexture(cached.id, null) == cached.texture ? cached.id : null;
        if (levels.unreadable) return null;

        var id = ResourceLocation.fromNamespaceAndPath("exile_frontier",
                "dynamic/cracks/" + map.getNamespace() + "/" + map.getPath() + "/" + k);
        if (textures.getTexture(id, null) != null) return null;
        NativeImage image;
        try {
            // NativeImage.read owns and closes the supplied stream.
            image = NativeImage.read(resources.open(map));
        } catch (IOException | RuntimeException failure) {
            levels.unreadable = true;
            LOGGER.warn("Could not read the damage map {}: {}", map, failure.getMessage());
            return null;
        }
        AbstractTexture texture = null;
        try {
            int threshold = Math.round(255.0F * (1.0F - (float) k / LEVELS));
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int pixel = image.getPixelRGBA(x, y);
                    int alpha = pixel >>> 24;
                    image.setPixelRGBA(x, y, alpha > 0 && alpha >= threshold ? pixel | 0xFF000000 : 0);
                }
            }
            texture = LAZY ? GeneratedTexture.create(image) : new DynamicTexture(image);
            textures.register(id, texture);
            levels.sheets[k] = new Sheet(id, texture);
            return id;
        } finally {
            if (texture == null) image.close();
            else if (levels.sheets[k] == null) texture.close();
        }
    }

    // Only retire textures after the frame has flushed. A sheet has to miss an entire
    // sweep interval. Active bones thus keep their sheets even on very slow frames.
    @SubscribeEvent
    public static void afterFrame(RenderFrameEvent.Post event) {
        if (!LAZY || SHEETS.isEmpty()) return;
        long now = System.nanoTime();
        if (armed && now - lastSweep < SWEEP_NANOS) return;
        armed = true;
        lastSweep = now;
        sweep(Minecraft.getInstance().getTextureManager());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (LAZY && !SHEETS.isEmpty()) clear();
    }

    static void sweep(TextureManager textures) {
        if (!LAZY) return;
        var iterator = SHEETS.values().iterator();
        while (iterator.hasNext()) {
            Levels levels = iterator.next();
            for (int k = 1; k <= LEVELS; k++) {
                if ((levels.used & (1 << k)) != 0) continue;
                release(textures, levels.sheets[k]);
                levels.sheets[k] = null;
            }
            // Failed reads stay negative until reload, avoiding retries every frame.
            if (levels.used == 0 && !levels.unreadable) iterator.remove();
            levels.used = 0;
        }
    }

    private static void release(TextureManager textures, @Nullable Sheet sheet) {
        if (sheet != null && textures.getTexture(sheet.id, null) == sheet.texture) textures.release(sheet.id);
    }

    static void clear() {
        clear(Minecraft.getInstance().getTextureManager());
    }

    static void clear(TextureManager textures) {
        for (Levels levels : SHEETS.values()) {
            for (Sheet sheet : levels.sheets) release(textures, sheet);
        }
        SHEETS.clear();
        armed = false;
    }
}
