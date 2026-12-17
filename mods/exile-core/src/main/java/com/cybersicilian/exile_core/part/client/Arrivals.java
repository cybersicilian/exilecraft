package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.Shows;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * When each thing a {@link Shows} block holds came into view, so a new one comes down into its place and settles instead
 * of being there at once. What was there when the block was first drawn has always been there. Render thread only.
 */
final class Arrivals {
    /** Ticks a thing takes to settle, and how far above its place it starts, in blocks. */
    private static final double TICKS = 6;
    private static final float ABOVE = 0.22f;
    /** The same item in the same block is told apart by how many of it come before. */
    private record Key(Item item, int nth) {}

    private static final Map<BlockEntity, Map<Key, Double>> SINCE = new WeakHashMap<>();

    private Arrivals() {}

    /** How settled each of {@code shown} is, 0 to 1, in order. */
    static float[] settled(BlockEntity be, List<Shows.Shown> shown, double now) {
        Map<Key, Double> was = SINCE.get(be), is = new HashMap<>();
        Map<Item, Integer> count = new HashMap<>();
        float[] out = new float[shown.size()];
        for (int i = 0; i < out.length; i++) {
            Item item = shown.get(i).stack().getItem();
            Key key = new Key(item, count.merge(item, 1, Integer::sum));
            double since = was == null ? now - TICKS : was.getOrDefault(key, now);
            is.put(key, since);
            out[i] = (float) Math.clamp((now - since) / TICKS, 0, 1);
        }
        SINCE.put(be, is);
        return out;
    }

    /** How far above its place it is. */
    static float above(float settled) { return ABOVE * (1 - settled) * (1 - settled); }

    /** Its size as it settles: up from two thirds, a little past full, and back. */
    static float size(float settled) {
        float t = settled - 1;
        return 0.65f + 0.35f * (1 + 2.7f * t * t * t + 1.7f * t * t);
    }
}
