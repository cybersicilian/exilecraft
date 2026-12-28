package com.cybersicilian.exile_core.client.perf;

import net.minecraft.util.CubicSampler;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Computes the 6 x 6 x 6 sky blend in the original order without cumulative vector temporaries. */
public final class SkySample {
    private static final double[] CURVE = {0, 1, 4, 6, 4, 1, 0};

    private SkySample() {}

    private static double weight(int offset, double fraction) {
        return Mth.lerp(fraction, CURVE[offset + 1], CURVE[offset]);
    }

    public static Vec3 blend(Vec3 point, CubicSampler.Vec3Fetcher colors) {
        int x = Mth.floor(point.x()), y = Mth.floor(point.y()), z = Mth.floor(point.z());
        double fx = point.x() - x, fy = point.y() - y, fz = point.z() - z;
        double red = 0, green = 0, blue = 0, total = 0;
        for (int i = 0; i < 6; i++) {
            double wx = weight(i, fx);
            for (int j = 0; j < 6; j++) {
                double wxy = wx * weight(j, fy);
                for (int k = 0; k < 6; k++) {
                    double w = wxy * weight(k, fz);
                    total += w;
                    // Preserve the biome lookup even at zero weight and the dispatch for any custom vector type.
                    Vec3 color = colors.fetch(x + i - 2, y + j - 2, z + k - 2);
                    if (color.getClass() == Vec3.class) {
                        red += color.x * w;
                        green += color.y * w;
                        blue += color.z * w;
                    } else {
                        Vec3 scaled = color.scale(w);
                        red += scaled.x;
                        green += scaled.y;
                        blue += scaled.z;
                    }
                }
            }
        }
        double reciprocal = 1 / total;
        return new Vec3(red * reciprocal, green * reciprocal, blue * reciprocal);
    }
}
