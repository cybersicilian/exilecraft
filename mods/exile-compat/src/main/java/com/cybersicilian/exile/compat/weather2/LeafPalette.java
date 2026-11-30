package com.cybersicilian.exile.compat.weather2;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The main colours of a block's particle texture, as RGB ints, for Weather2's windblown leaf particles (#1096). Weather2
 * 2.8.7 asks CoroUtil's {@code CoroUtilColor.getColors(BlockState)} for this, but CoroUtil 1.21.0-1.3.8 (the last
 * release for 1.21.1) ships that class empty, so every leaf particle threw {@code NoSuchMethodError}.
 *
 * <p>Weather2 picks palette entries with a bias toward the end of the array (the last is chosen about half the time) and
 * multiplies the pick by the block's tint, so the palette is ordered from the rarest colour to the most common one, and a
 * grey tinted leaf texture comes out in its biome's green. An empty array (no texture, all transparent, image already
 * freed by a reload) sends Weather2 to its own fallback: a plain leaf green.
 */
public final class LeafPalette {
    private static final int MAX_COLOURS = 4;
    private static final int OPAQUE = 128;

    private LeafPalette() {
    }

    public static int[] of(BlockState state) {
        try {
            TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModel(state).getParticleIcon();
            if (sprite == null || sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                return new int[0];
            }
            return of(sprite);
        } catch (RuntimeException freedOrMissing) {
            return new int[0];
        }
    }

    /** Opaque pixels of the first frame, bucketed at 4 bits a channel; each bucket's mean colour, rarest first. */
    static int[] of(TextureAtlasSprite sprite) {
        Map<Integer, long[]> buckets = new HashMap<>();
        int width = sprite.contents().width();
        int height = sprite.contents().height();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int abgr = sprite.getPixelRGBA(0, x, y);
                if ((abgr >>> 24) < OPAQUE) {
                    continue;
                }
                int r = abgr & 0xFF;
                int g = (abgr >> 8) & 0xFF;
                int b = (abgr >> 16) & 0xFF;
                long[] sum = buckets.computeIfAbsent((r >> 4) << 8 | (g >> 4) << 4 | b >> 4, k -> new long[4]);
                sum[0] += r;
                sum[1] += g;
                sum[2] += b;
                sum[3]++;
            }
        }
        return buckets.values().stream()
                .sorted(Comparator.comparingLong((long[] sum) -> sum[3]).reversed())
                .limit(MAX_COLOURS)
                .sorted(Comparator.comparingLong(sum -> sum[3]))
                .mapToInt(sum -> (int) (sum[0] / sum[3]) << 16 | (int) (sum[1] / sum[3]) << 8 | (int) (sum[2] / sum[3]))
                .toArray();
    }
}
