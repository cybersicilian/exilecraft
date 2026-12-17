package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.house.client.RoomPanel;
import com.cybersicilian.exile_core.ui.client.LookAtArea;
import javax.annotation.Nullable;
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
 * <p>The room card ({@link RoomPanel}) holds the same corner while you stand in a room, so the panel steps down under
 * it rather than being drawn beneath it ({@link #clear}). Where it ends up is kept in {@link LookAtArea}, so the hint
 * journal steps down under it in turn.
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
        float fitLeft = fit(left, w, g.guiWidth());
        float fitTop = clear(fitLeft, fit(top, h, g.guiHeight()), w, h, RoomPanel.area());
        if (fitLeft != left || fitTop != top) {
            r.setPosition(Math.round((fitLeft - m.m30()) / sx), Math.round((fitTop - m.m31()) / sy));
        }
        LookAtArea.drawn(new Rect2i(Math.round(fitLeft), Math.round(fitTop), Math.round(w), Math.round(h)));
        return false;
    }

    /** {@code top} moved down to stand {@link #MARGIN} under {@code card} if the box would overlap it, else as it is. */
    static float clear(float left, float top, float w, float h, @Nullable Rect2i card) {
        if (card == null) return top;
        boolean across = left < card.getX() + card.getWidth() && left + w > card.getX();
        boolean down = top < card.getY() + card.getHeight() && top + h > card.getY();
        return across && down ? card.getY() + card.getHeight() + MARGIN : top;
    }

    /** {@code at} moved so a span of {@code size} lies inside {@code 0..screen}, margins kept; the near edge wins. */
    static float fit(float at, float size, float screen) {
        return Math.max(MARGIN, Math.min(at, screen - MARGIN - size));
    }
}
