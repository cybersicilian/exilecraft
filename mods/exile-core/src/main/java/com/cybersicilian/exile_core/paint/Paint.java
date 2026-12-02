package com.cybersicilian.exile_core.paint;

import net.minecraft.util.FastColor;
import net.minecraft.world.item.DyeColor;

/**
 * A block's paint packed in one int (docs/dyes.md § Paint): 0 is unpainted; bits 0-23 the tint's RGB, bit 24 set when
 * it has a colour, bit 25 the Glow Coat, bit 26 the Ghost Coat. A block holds one colour and either or both coats.
 * Plain data, shared by the server's store ({@link ChunkPaint}) and the client's drawing ({@code paint/client}).
 */
public final class Paint {
    public static final int NONE = 0;
    private static final int COLOUR = 1 << 24;
    private static final int GLOW = 1 << 25;
    private static final int GHOST = 1 << 26;
    /** Lightmap value for the Glow Coat: block and sky light at 15 ({@code LightTexture.FULL_BRIGHT}). */
    public static final int FULL_BRIGHT = 0xF000F0;

    private Paint() {}

    public static int colour(DyeColor dye) { return COLOUR | (dye.getTextureDiffuseColor() & 0xFFFFFF); }

    public static int withGlow(int paint, boolean on) { return on ? paint | GLOW : paint & ~GLOW; }

    public static int withGhost(int paint, boolean on) { return on ? paint | GHOST : paint & ~GHOST; }

    /** The paint's colour and the other's coats, for repainting a coated block. */
    public static int recolour(int paint, int colour) { return (paint & (GLOW | GHOST)) | (colour & (COLOUR | 0xFFFFFF)); }

    public static boolean hasColour(int paint) { return (paint & COLOUR) != 0; }

    public static boolean glow(int paint) { return (paint & GLOW) != 0; }

    public static boolean ghost(int paint) { return (paint & GHOST) != 0; }

    public static int rgb(int paint) { return paint & 0xFFFFFF; }

    /** Channel-wise multiply of an ARGB (or RGB) colour by the paint's tint; alpha kept. Unchanged without a colour. */
    public static int tint(int argb, int paint) {
        return hasColour(paint) ? FastColor.ARGB32.multiply(argb, 0xFF000000 | rgb(paint)) : argb;
    }
}
