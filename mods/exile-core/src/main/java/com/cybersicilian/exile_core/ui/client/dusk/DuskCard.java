package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/** A Dusk frame for ordinary tooltips. Item cards carry their own measured {@link CardRule} below the name. */
public final class DuskCard {
    private static final int VANILLA_GROUND = 0xF0100010, VANILLA_TOP = 0x505000FF, VANILLA_BOTTOM = 0x5028007F;
    private static final int Z = 400;
    /** The frame reaches this far out from a card's text. */
    static final int FRAME = 4;

    private static CardRule pending;

    private DuskCard() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderTooltipEvent.Color e) -> mark(e.getComponents()));
    }

    /** A tooltip with a place of its own: its lines, the item they tell of (or none), and its text's rectangle. */
    record Card(List<ClientTooltipComponent> lines, ItemStack stack, int x, int y, int w, int h) {
        static Card of(Font font, List<ClientTooltipComponent> lines, ItemStack stack) {
            int w = 0, h = lines.size() == 1 ? -2 : 0;
            for (ClientTooltipComponent c : lines) {
                w = Math.max(w, c.getWidth(font));
                h += c.getHeight();
            }
            return new Card(List.copyOf(lines), stack, 0, 0, w, h);
        }

        Card at(int px, int py) { return new Card(lines, stack, px, py, w, h); }

        /** At the point, or as near as fits the screen. */
        Card within(int px, int py, int screenW, int screenH) {
            return at(Math.max(FRAME + 1, Math.min(px, screenW - w - FRAME - 1)), Math.max(FRAME + 1, Math.min(py, screenH - h - FRAME - 1)));
        }

        boolean over(double mx, double my) {
            return mx >= x - FRAME && mx < x + w + FRAME && my >= y - FRAME && my < y + h + FRAME;
        }

        void draw(GuiGraphics g, Font font) {
            g.pose().pushPose();
            mark(lines);
            TooltipRenderUtil.renderTooltipBackground(g, x, y, w, h, Z, VANILLA_GROUND, VANILLA_GROUND, VANILLA_TOP, VANILLA_BOTTOM);
            g.pose().translate(0, 0, Z);
            int ty = y;
            for (int i = 0; i < lines.size(); i++) {
                ClientTooltipComponent c = lines.get(i);
                c.renderText(font, x, ty, g.pose().last().pose(), g.bufferSource());
                c.renderImage(font, x, ty, g);
                ty += c.getHeight() + (i == 0 ? 2 : 0);
            }
            g.pose().popPose();
            g.flush();
        }
    }

    /** The colour event immediately precedes the frame, which alone knows the width of the widest row. */
    private static void mark(List<ClientTooltipComponent> lines) {
        pending = null;
        for (ClientTooltipComponent line : lines) {
            if (line instanceof CardRule rule) {
                pending = rule;
                break;
            }
        }
    }

    /** Leave custom backgrounds to their owner. The divider still needs its actual width. */
    public static boolean frame(GuiGraphics g, int x, int y, int w, int h, int z, int top, int bottom, int lineTop, int lineBottom) {
        CardRule rule = pending;
        pending = null;
        if (rule != null) rule.span(w);
        if (top != VANILLA_GROUND || bottom != VANILLA_GROUND || lineTop != VANILLA_TOP || lineBottom != VANILLA_BOTTOM) return false;
        int rank = rule == null ? 0 : rule.rank;
        int edge = DuskArt.opaque(Dusk.EDGE), accent = ItemRank.colour(rank);
        int line = rank == 0 ? DuskArt.opaque(Dusk.LINE) : DuskArt.shade(accent, 0.72f, 0);
        int corner = DuskArt.opaque(rank == 0 ? Dusk.GILT : accent);
        int l = x - FRAME, t = y - FRAME, r = x + w + FRAME, b = y + h + FRAME;
        g.pose().pushPose();
        g.pose().translate(0, 0, z);
        g.fill(l + 1, t, r - 1, b, edge);
        g.fill(l, t + 1, r, b - 1, edge);
        g.fill(l + 1, t + 1, r - 1, b - 1, DuskArt.opaque(Dusk.PANEL));
        // The same open corners as the inventory panel, fitted to vanilla's four-pixel margin.
        g.fill(l + 4, t + 1, r - 4, t + 2, line);
        g.fill(l + 4, b - 2, r - 4, b - 1, line);
        g.fill(l + 1, t + 4, l + 2, b - 4, line);
        g.fill(r - 2, t + 4, r - 1, b - 4, line);
        DuskArt.diamond(g, l + 2, t + 2, 1, corner);
        DuskArt.diamond(g, r - 3, t + 2, 1, corner);
        DuskArt.diamond(g, l + 2, b - 3, 1, corner);
        DuskArt.diamond(g, r - 3, b - 3, 1, corner);
        g.pose().popPose();
        return true;
    }
}
