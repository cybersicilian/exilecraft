package com.cybersicilian.exile_wilderness.client.sky;

/** Each column is contiguous. The inner loop is pure arithmetic suitable for HotSpot SuperWord. */
final class CloudGrid {
    final float[] height, red, green, blue, alpha;
    private final float[] edge;
    private float cachedRadius = Float.NaN;
    private final int cells;

    CloudGrid(int cells) {
        this.cells = cells;
        int count = (cells + 1) * (cells + 1);
        height = new float[count];
        red = new float[count];
        green = new float[count];
        blue = new float[count];
        alpha = new float[count];
        edge = new float[count];
    }

    void shade(float radius, float base, float r, float g, float b, float opacity) {
        if (cachedRadius != radius) {
            float step = radius * 2 / cells;
            for (int i = 0; i <= cells; i++) for (int j = 0; j <= cells; j++)
                edge[i * (cells + 1) + j] = DeckMesh.rim(i * step - radius, j * step - radius, radius);
            cachedRadius = radius;
        }
        shadeRows(height, red, green, blue, alpha, edge, base, r, g, b, opacity);
    }

    // Coverage is consumed exactly once. Reuse its storage for opacity, including the odd last point.
    private static void shadeRows(float[] height, float[] red, float[] green, float[] blue,
                                  float[] alpha, float[] edge, float base, float r, float g, float b, float opacity) {
        for (int i = 0; i < alpha.length; i++) {
            float k = alpha[i];
            float shade = DeckMesh.THIN + (DeckMesh.THICK - DeckMesh.THIN) * k;
            height[i] = base + DeckMesh.CURL * (1 - k);
            red[i] = r * shade;
            green[i] = g * shade;
            blue[i] = b * shade;
            alpha[i] = k * opacity * edge[i];
        }
    }
}
