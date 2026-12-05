package com.cybersicilian.exile_core.hud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Colour and sprite helpers the HUD and the screens share; the look itself is {@code ui/client/dusk}. */
public final class Bezel {
    private Bezel() {}

    /** Scales an ARGB colour's alpha by {@code alpha}/255. */
    public static int fade(int argb, int alpha) {
        int a = (argb >>> 24) * Mth.clamp(alpha, 0, 255) / 255;
        return a << 24 | (argb & 0xFFFFFF);
    }

    /** Mixes two RGB colours, {@code t} of the way from {@code a} to {@code b}; the result is opaque. */
    public static int mix(int a, int b, float t) {
        t = Mth.clamp(t, 0f, 1f);
        int r = Math.round(Mth.lerp(t, a >> 16 & 0xFF, b >> 16 & 0xFF));
        int gr = Math.round(Mth.lerp(t, a >> 8 & 0xFF, b >> 8 & 0xFF));
        int bl = Math.round(Mth.lerp(t, a & 0xFF, b & 0xFF));
        return 0xFF000000 | r << 16 | gr << 8 | bl;
    }

    /** Whether the GUI atlas has this sprite (a resource pack may add art the code draws a stand-in for). */
    public static boolean hasSprite(ResourceLocation id) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
                .equals(MissingTextureAtlasSprite.getLocation());
    }
}
