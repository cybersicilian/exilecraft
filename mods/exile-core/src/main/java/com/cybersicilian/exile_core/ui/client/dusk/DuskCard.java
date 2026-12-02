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

/**
 * The card an item's tooltip is drawn on: a dark ground framed by one line in the colour of the item's rank, a rule
 * under its name, and the rank as gems beside the name, on the rule when it is too long ({@link ItemRank}). A tooltip
 * that isn't an item's has the gilt frame; one whose colours another mod chose keeps them.
 */
public final class DuskCard {
    private static final int VANILLA_GROUND = 0xF0100010, VANILLA_TOP = 0x505000FF, VANILLA_BOTTOM = 0x5028007F;
    private static final int GROUND = 0xF4130E0A, NAME_H = 10, GEM_W = 7, Z = 400;
    /** The frame reaches this far out from a card's text. */
    static final int FRAME = 4;

    private static int rank, nameW;

    private DuskCard() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderTooltipEvent.Color e) -> mark(e.getFont(), e.getComponents(), e.getItemStack()));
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
            mark(font, lines, stack);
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

    /** The frame is drawn right after this, which alone knows whose tooltip it is. */
    private static void mark(Font font, List<ClientTooltipComponent> lines, ItemStack stack) {
        rank = ItemRank.of(stack);
        nameW = !stack.isEmpty() && lines.size() > 1 && lines.getFirst().getHeight() == NAME_H ? lines.getFirst().getWidth(font) : 0;
    }

    /** Draws a vanilla-coloured tooltip frame as a card, or returns false to leave the colours another mod gave it. */
    public static boolean frame(GuiGraphics g, int x, int y, int w, int h, int z, int top, int bottom, int lineTop, int lineBottom) {
        int r = rank, name = nameW;
        rank = 0;
        nameW = 0;
        if (top != VANILLA_GROUND || bottom != VANILLA_GROUND || lineTop != VANILLA_TOP || lineBottom != VANILLA_BOTTOM) return false;
        int x0 = x - FRAME, y0 = y - FRAME, x1 = x + w + FRAME, y1 = y + h + FRAME, line = DuskArt.opaque(ItemRank.colour(r));
        g.pose().pushPose();
        g.pose().translate(0, 0, z);
        g.fill(x0 + 1, y0, x1 - 1, y1, GROUND);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, GROUND);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, GROUND);
        DuskArt.box(g, x0 + 1, y0 + 1, x1 - x0 - 2, y1 - y0 - 2, line);
        for (int cx : new int[]{x0 + 1, x1 - 2}) for (int cy : new int[]{y0 + 1, y1 - 2}) DuskArt.diamond(g, cx, cy, 1, line);
        if (name > 0) DuskArt.rule(g, x, y + NAME_H, w);
        if (name > 0 && name + GEM_W * r + 2 <= w) gems(g, x + w - GEM_W * r + GEM_W / 2, y + 3, r, line);
        else gems(g, x + w / 2 - GEM_W * (r - 1) / 2, name > 0 ? y + NAME_H : y1 - 2, r, line);
        g.pose().popPose();
        return true;
    }

    /** The rank as a row of cut gems, the first's centre at {@code cx, cy}. */
    private static void gems(GuiGraphics g, int cx, int cy, int n, int argb) {
        for (int i = 0; i < n; i++) {
            DuskArt.diamond(g, cx + i * GEM_W, cy, 3, GROUND | 0xFF000000);
            DuskArt.diamond(g, cx + i * GEM_W, cy, 2, argb);
        }
    }
}
