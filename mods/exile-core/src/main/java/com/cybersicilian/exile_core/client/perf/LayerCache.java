package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.function.Function;

/**
 * Decoded layer sources borrowed for one synchronous paint on the render thread. A borrow ends at
 * the next lookup. Background bakes own separate images. Keep a single oversized layer until the
 * next miss so the requesting paint can still read every pixel.
 */
public final class LayerCache implements AutoCloseable {
    private final LinkedHashMap<String,Optional<NativeImage>> images = new LinkedHashMap<>(64, .75f, true);
    private final long budget;
    private long bytes;

    public LayerCache(long budget) {
        if (budget < 0) throw new IllegalArgumentException("Negative layer budget");
        this.budget = budget;
    }

    public Optional<NativeImage> get(String name, Function<String,Optional<NativeImage>> read) {
        var hit = images.get(name);
        if (hit != null) return hit;
        var next = read.apply(name);
        long size = size(next);
        trim(size, budget, true);
        trimForPressure(size);
        images.put(name, next);
        bytes += size;
        return next;
    }

    /** Also run between paints, so idle caches can shrink without a subsequent miss. */
    public void trimForPressure(long incoming) {
        long limit = CompactPacing.cacheBudget(budget);
        if (limit >= budget) return;
        long before = bytes;
        trim(incoming, limit, false);
        if (bytes < before) CompactPacing.closedLayers(before - bytes);
    }

    private void trim(long size, long limit, boolean inserting) {
        while (!images.isEmpty() && (size > limit - bytes || (inserting && budget != Long.MAX_VALUE && images.size() >= 2048))) {
            var oldest = images.pollFirstEntry().getValue();
            bytes -= size(oldest);
            oldest.ifPresent(NativeImage::close);
        }
    }

    private static long size(Optional<NativeImage> image) {
        if (image.isEmpty()) return 0;
        var pixels = image.get();
        return (long) pixels.getWidth() * pixels.getHeight() * pixels.format().components();
    }

    @Override public void close() {
        images.values().forEach(image -> image.ifPresent(NativeImage::close));
        images.clear();
        bytes = 0;
    }
}
