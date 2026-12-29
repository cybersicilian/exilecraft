package com.cybersicilian.exile_core.client.perf;

import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Keep the packer's exact layout. Exclude only empty rows above the last occupied mip tile. */
public final class AtlasRows {
    static final ResourceLocation BLOCKS = ResourceLocation.withDefaultNamespace("textures/atlas/blocks.png");

    // A 15-bit terrain coordinate needs room for the encoder's extra inward step.
    public static final int MAX_HEIGHT = 16384;

    private AtlasRows() {}

    public static final boolean ENABLED = !Boolean.getBoolean("exilecraft.fullAtlas")
            && Boolean.getBoolean("exilecraft.optimize.atlasRows");

    public static <T extends Stitcher.Entry> int height(Stitcher<T> packed, int original, int mip) {
        if (!ENABLED || original < 4096 || original > MAX_HEIGHT
                || mip < 0 || mip > 8 || Integer.bitCount(original) != 1)
            return original;
        // Both vanilla and ModernFix's STB stitcher allow a second, read-only traversal.
        // The loader still applies the current minimum dimensions after this calculation.
        var bounds = new Bounds<T>(original, mip);
        packed.gatherSprites(bounds);
        return bounds.height();
    }

    static final class Bounds<T extends Stitcher.Entry> implements Stitcher.SpriteLoader<T> {
        private final int limit;
        private final int mask;
        private int used;
        Bounds(int limit, int mip) {
            this.limit = limit;
            this.mask = (1 << mip) - 1;
        }

        @Override public void load(T entry, int x, int y) {
            int h = entry.height();
            if (h <= 0 || y < 0 || y > limit - h || (y & mask) != 0) used = limit;
            else used = Math.max(used, y + h);
        }

        int height() {
            return used == 0 ? limit : (used + 255) & ~255;
        }
    }

    // A normalized-UV quadtree splits at powers of two. Non-dyadic edges make a
    // rectangle branch recursively into both children. Map only the lookup tree
    // and its queries back to the padded grid. Rendering uses the real UVs.
    public static float indexScale(TextureAtlasSprite sprite) {
        if (!ENABLED || !BLOCKS.equals(sprite.atlasLocation())) return 1;
        float end = sprite.getV1();
        if (!(end > 0 && end <= 1)) return 1;
        int height = Math.round((sprite.getY() + sprite.contents().height()) / end);
        if (height < 256 || height > MAX_HEIGHT || (height & 255) != 0 || Integer.bitCount(height) == 1)
            return 1;
        return (float)height / (Integer.highestOneBit(height) << 1);
    }
}
