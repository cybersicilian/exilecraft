package com.cybersicilian.exile_earlywindow;

import java.lang.reflect.Method;
import net.neoforged.fml.earlydisplay.ElementShader;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.earlydisplay.SimpleFont;

/**
 * Lines of text in the stock window's font (Monocraft, already rasterised at the window's scale). Its line height and
 * texture unit are package-private, so they are read once here.
 */
final class Text {
    private final SimpleFont font;
    private final int lineHeight;
    private final int unit;

    Text(SimpleFont font) {
        this.font = font;
        this.lineHeight = Hidden.callInt(Hidden.method(SimpleFont.class, "lineSpacing"), font)
                - Hidden.callInt(Hidden.method(SimpleFont.class, "descent"), font);
        this.unit = Hidden.callInt(Hidden.method(SimpleFont.class, "textureNumber"), font);
    }

    int width(String text) {
        return font.stringWidth(text);
    }

    int height() {
        return lineHeight;
    }

    /** One line with its top-left at (x, y); colour is 0xRRGGBB. */
    void draw(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, int x, int y, String text, int rgb, int alpha) {
        if (text.isEmpty() || alpha <= 0) {
            return;
        }
        ctx.elementShader().updateTextureUniform(unit);
        ctx.elementShader().updateRenderTypeUniform(ElementShader.RenderType.FONT);
        bb.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
        font.generateVerticesForTexts(x, y, bb, new SimpleFont.DisplayText(text, Quads.rgb(rgb, alpha)));
        bb.draw();
    }

    /** A line centred on x, shortened with an ellipsis to fit maxWidth. */
    void centred(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, int x, int y, String text, int maxWidth, int rgb, int alpha) {
        String fitted = fit(text, maxWidth);
        draw(bb, ctx, x - width(fitted) / 2, y, fitted, rgb, alpha);
    }

    String fit(String text, int maxWidth) {
        if (width(text) <= maxWidth) {
            return text;
        }
        int end = text.length();
        while (end > 0 && width(text.substring(0, end) + "...") > maxWidth) {
            end--;
        }
        return text.substring(0, end) + "...";
    }
}
