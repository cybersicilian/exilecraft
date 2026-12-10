package com.cybersicilian.exile_earlywindow;

import net.neoforged.fml.earlydisplay.ElementShader;
import net.neoforged.fml.earlydisplay.QuadHelper;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;

/** Flat and textured rectangles through the stock window's shader, with its colour packing (alpha, blue, green, red). */
final class Quads {
    private Quads() {}

    /** An opaque colour, 0xRRGGBB, as the shader's packed vertex colour at the given alpha. */
    static int rgb(int rgb, int alpha) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        return (alpha & 0xFF) << 24 | b << 16 | g << 8 | r;
    }

    static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    /** Starts a batch of flat rectangles. */
    static void flat(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx) {
        ctx.elementShader().updateTextureUniform(0);
        ctx.elementShader().updateRenderTypeUniform(ElementShader.RenderType.BAR);
        bb.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
    }

    static void rect(SimpleBufferBuilder bb, float x0, float y0, float x1, float y1, int packed) {
        if (x1 > x0 && y1 > y0) {
            QuadHelper.loadQuad(bb, x0, x1, y0, y1, 0f, 0f, 0f, 0f, packed);
        }
    }

    /** Starts a batch of quads sampling the texture bound to a texture unit. */
    static void textured(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, int unit) {
        ctx.elementShader().updateTextureUniform(unit);
        ctx.elementShader().updateRenderTypeUniform(ElementShader.RenderType.TEXTURE);
        bb.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
    }

    static void image(SimpleBufferBuilder bb, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int alpha) {
        QuadHelper.loadQuad(bb, x0, x1, y0, y1, u0, u1, v0, v1, rgb(0xFFFFFF, alpha));
    }
}
