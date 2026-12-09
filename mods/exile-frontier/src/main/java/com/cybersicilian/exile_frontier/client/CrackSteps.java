package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Cracks;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * A model's damage drawn without {@link BossCracks}' own shader: under an Iris shader pack, which replaces core shaders
 * and does not test a texel's alpha against its vertex alpha (#2098: the Keeper was all cracks by phase 2 under Exile
 * Lantern), so the damage map is cut on the CPU into {@link #LEVELS} plain cutout sheets, one per step of damage, and
 * each bone draws through the sheet its own damage has reached. Any pack's ordinary alpha cut draws those right, with
 * no rule of its own. The steps lose the growing edge's glint and the molten glow, which only the shader draws.
 */
final class CrackSteps {
    private CrackSteps() {}

    /** Steps of damage: each one an eighth of the way to cracked through. */
    static final int LEVELS = 8;
    /** Each damage map's sheets, index k showing what damage k / LEVELS shows; empty when the map could not be read. */
    private static final Map<ResourceLocation, ResourceLocation[]> SHEETS = new HashMap<>();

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

    /** The cutout type for step {@code k} (1..LEVELS) of {@code map}, or null when the map cannot be read. */
    static @Nullable RenderType type(ResourceLocation map, int k) {
        ResourceLocation[] sheets = SHEETS.computeIfAbsent(map, CrackSteps::cut);
        return sheets.length == 0 ? null : RenderType.entityCutoutNoCull(sheets[k]);
    }

    /**
     * Cuts {@code map} into its steps: a texel is solid in step k once k / LEVELS of damage shows it (its alpha at
     * least {@code 255 x (1 - k / LEVELS)}, as the shader tests), clear otherwise; its colour as the map paints it.
     */
    private static ResourceLocation[] cut(ResourceLocation map) {
        NativeImage source;
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(map)) {
            source = NativeImage.read(in);
        } catch (IOException e) {
            ExileFrontier.LOG.warn("Could not read the damage map {}: {}", map, e.getMessage());
            return new ResourceLocation[0];
        }
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        ResourceLocation[] sheets = new ResourceLocation[LEVELS + 1];
        try {
            for (int k = 1; k <= LEVELS; k++) {
                int threshold = Math.round(255.0F * (1.0F - (float) k / LEVELS));
                NativeImage sheet = new NativeImage(source.getWidth(), source.getHeight(), true);
                for (int y = 0; y < source.getHeight(); y++) {
                    for (int x = 0; x < source.getWidth(); x++) {
                        int pixel = source.getPixelRGBA(x, y); // ABGR: the alpha is the top byte either way
                        int alpha = pixel >>> 24;
                        boolean shows = alpha > 0 && alpha >= threshold;
                        sheet.setPixelRGBA(x, y, shows ? pixel | 0xFF000000 : 0);
                    }
                }
                int step = k;
                ResourceLocation at = map.withPath(p -> p.replace(".png", "_step" + step + ".png"));
                textures.register(at, new DynamicTexture(sheet));
                sheets[k] = at;
            }
        } finally {
            source.close();
        }
        return sheets;
    }

    /** Lets go of every sheet, on a resource reload, so a map re-baked while the game runs is cut afresh. */
    static void clear() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation[] sheets : SHEETS.values()) {
            for (int k = 1; k < sheets.length; k++) textures.release(sheets[k]);
        }
        SHEETS.clear();
    }
}
