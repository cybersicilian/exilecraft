package com.cybersicilian.exile.rules.perf;

/**
 * Number of whole mip steps safe for a single static sprite. Retain the aspect ratio
 * and the minimum texel grid in both directions. Never split a frame or round dimensions.
 */
public record SpriteBudget(int maxEdge, int minEdge, int detailSteps) {
    public SpriteBudget {
        if (minEdge <= 0 || maxEdge < minEdge || detailSteps < 0) throw new IllegalArgumentException("Invalid sprite limits");
    }

    public int reductions(int width, int height, int frameWidth, int frameHeight) {
        if (width != frameWidth || height != frameHeight) return 0;
        int levels = 0;
        while ((levels < detailSteps || Math.max(width, height) > maxEdge)
                && Math.min(width, height) / 2 >= minEdge
                && ((width | height) & 1) == 0) {
            width /= 2;
            height /= 2;
            levels++;
        }
        return levels;
    }

    /** Visible pixels at the alpha thresholds used for item silhouettes, cutouts and overlays. */
    public record Coverage(int area, int visible, int cutout, int solid) {
        public Coverage {
            if (area <= 0 || visible > area || cutout > visible || solid > cutout || solid < 0)
                throw new IllegalArgumentException("Invalid sprite coverage");
        }

        /** Reject mips erasing thin detail. Within the edge budget, avoid swelling it beyond twice its area. */
        public boolean preserves(Coverage base, boolean withinBudget) {
            double ratio = (double) base.area / area;
            return preserves(visible * ratio, base.visible, withinBudget)
                    && preserves(cutout * ratio, base.cutout, withinBudget)
                    && preserves(solid * ratio, base.solid, withinBudget);
        }

        private static boolean preserves(double scaled, int initial, boolean withinBudget) {
            return scaled >= initial * 0.70 && (!withinBudget || initial == 0 || scaled <= initial * 2.0);
        }
    }
}
