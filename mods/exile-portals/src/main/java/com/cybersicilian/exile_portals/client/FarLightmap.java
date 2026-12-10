package com.cybersicilian.exile_portals.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;

/**
 * The far side's own lightmap. The near side's lightmap is the wrong one for the far box: the overworld's ambient
 * light is 0, the Undergarden's 0.1, so a cave seen through the window would be black. This is vanilla's
 * LightTexture formula for a dimension with no sky, a steady torch flicker and the default gamma.
 */
final class FarLightmap {
    private static DynamicTexture texture;
    private static float builtFor = Float.NaN;
    private static boolean builtSky;

    private FarLightmap() {}

    static int id(float ambient, boolean sky) {
        if (texture == null) {
            texture = new DynamicTexture(16, 16, false);
            texture.setFilter(true, false);
        }
        if (ambient != builtFor || sky != builtSky) {
            builtFor = ambient;
            builtSky = sky;
            NativeImage img = texture.getPixels();
            for (int s = 0; s < 16; s++) {
                for (int b = 0; b < 16; b++) {
                    float sk = sky ? brightness(ambient, s) : 0;
                    float bl = brightness(ambient, b) * 1.5F;
                    float r = bl + sk, g = bl * ((bl * 0.6F + 0.4F) * 0.6F + 0.4F) + sk, bb = bl * (bl * bl * 0.6F + 0.4F) + sk;
                    // An unlit block still shows the ambient light (vanilla: brightness(0) = ambient).
                    float floor = brightness(ambient, 0);
                    r = gamma(Mth.lerp(0.04F, Math.max(r, floor), 0.75F));
                    g = gamma(Mth.lerp(0.04F, Math.max(g, floor), 0.75F));
                    bb = gamma(Mth.lerp(0.04F, Math.max(bb, floor), 0.75F));
                    img.setPixelRGBA(b, s, 0xFF000000 | (int) (bb * 255) << 16 | (int) (g * 255) << 8 | (int) (r * 255));
                }
            }
            texture.upload();
        }
        return texture.getId();
    }

    private static float brightness(float ambient, int level) {
        float f = level / 15.0F;
        return Mth.lerp(ambient, f / (4.0F - 3.0F * f), 1.0F);
    }

    private static float gamma(float x) {
        x = Mth.clamp(x, 0, 1);
        float inv = 1 - x;
        return Mth.clamp(Mth.lerp(0.5F, x, 1 - inv * inv * inv * inv), 0, 1);
    }
}
