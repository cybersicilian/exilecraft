package com.cybersicilian.exile_core.compat.jade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import org.joml.Matrix4f;
import snownee.jade.api.Accessor;
import snownee.jade.api.callback.JadeBeforeRenderCallback;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.TooltipRect;

/**
 * Keeps the look-at panel whole on screen. Jade draws its box at {@link TooltipRect#rect} under whatever transform the
 * GUI carries when it draws, and the panel (pinned 1% from the top-left, pack/config/jade/jade.json) was seen cut off
 * past the screen's top-left edge while the player was hurt. This measures where the box will land under that
 * transform and moves the rect back inside the screen, {@link #MARGIN} from each edge, whatever pushed it out.
 */
enum LookAtFit implements JadeBeforeRenderCallback {
    INSTANCE;

    static final int MARGIN = 2;

    @Override
    public boolean beforeRender(IBoxElement box, TooltipRect at, GuiGraphics g, Accessor<?> accessor) {
        Rect2i r = at.rect;
        Matrix4f m = g.pose().last().pose();
        float sx = m.m00(), sy = m.m11();
        if (sx <= 0 || sy <= 0) return false;
        float left = m.m30() + r.getX() * sx, top = m.m31() + r.getY() * sy;
        float w = r.getWidth() * at.scale * sx, h = r.getHeight() * at.scale * sy;
        float fitLeft = fit(left, w, g.guiWidth()), fitTop = fit(top, h, g.guiHeight());
        if (fitLeft != left || fitTop != top) {
            r.setPosition(Math.round((fitLeft - m.m30()) / sx), Math.round((fitTop - m.m31()) / sy));
        }
        return false;
    }

    /** {@code at} moved so a span of {@code size} lies inside {@code 0..screen}, margins kept; the near edge wins. */
    static float fit(float at, float size, float screen) {
        return Math.max(MARGIN, Math.min(at, screen - MARGIN - size));
    }
}
