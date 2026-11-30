package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The UI kit's brass bezel, drawn in code until the pack resource pack's art lands (#32). Design bible: "every surface
 * sits in a brass bezel, which is the one frame that marks something as an interface in any act". Any screen or HUD
 * piece draws its frame here, so the art swaps in one place: {@link #frame} uses the {@code exile_core:hud/plate}
 * GUI sprite (nine-sliced through its {@code .mcmeta}, with a clear centre) as soon as a resource pack provides it.
 *
 * <p>Drawn for GUI scale 3: every edge is a whole GUI pixel. A plate's content starts {@link #INSET} in from its edge.
 */
public final class Bezel {
    public static final int OUTLINE = 0xFF1E120A, BRASS = 0xFFB8913E, BRASS_DARK = 0xFF7A5A22, BRASS_HI = 0xFFE8CC80;
    /** Outline, two pixels of brass, one of shadow. */
    public static final int INSET = 4;
    static final ResourceLocation PLATE_SPRITE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hud/plate");

    private Bezel() {}

    /**
     * The brass frame, {@code w} by {@code h} GUI pixels, rivets in the corners; it draws only the border, so the
     * face inside ({@link HudFace}) shows through. Drawn after the face.
     */
    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        if (hasSprite(PLATE_SPRITE)) {
            g.blitSprite(PLATE_SPRITE, x, y, w, h);
            return;
        }
        border(g, x, y, w, h, 1, OUTLINE);
        border(g, x + 1, y + 1, w - 2, h - 2, 2, BRASS_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, BRASS);          // light from the top left
        g.fill(x + 1, y + 1, x + 2, y + h - 1, BRASS);
        border(g, x + 3, y + 3, w - 6, h - 6, 1, OUTLINE);       // the shadow inside the frame
        rivet(g, x + 1, y + 1);
        rivet(g, x + w - 3, y + 1);
        rivet(g, x + 1, y + h - 3);
        rivet(g, x + w - 3, y + h - 3);
    }

    /** A ring {@code t} pixels thick just inside x, y, w, h. */
    static void border(GuiGraphics g, int x, int y, int w, int h, int t, int c) {
        g.fill(x, y, x + w, y + t, c);
        g.fill(x, y + h - t, x + w, y + h, c);
        g.fill(x, y + t, x + t, y + h - t, c);
        g.fill(x + w - t, y + t, x + w, y + h - t, c);
    }

    /** A brass rule across a plate, dividing its sections. */
    public static void rule(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, BRASS_DARK);
        g.fill(x, y + 1, x + w, y + 2, OUTLINE);
    }

    static void rivet(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 2, y + 2, OUTLINE);
        g.fill(x, y, x + 1, y + 1, BRASS_HI);
    }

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
