package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CatalogueLayout.*;
import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;
import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

import com.cybersicilian.exile_core.recipes.Catalogue.Entry;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The same wells and lettering as Nearby. The native search widget renders above this background. */
final class CatalogueInk {
    private static final ResourceLocation SHEET = dusk("sheet"), SLOT = dusk("slot"), HOVER = dusk("slot_hover");
    private static final ResourceLocation BOOK = LedgerScreen.sprite("book");
    private static final int TEXT = opaque(Dusk.TEXT), GOLD = opaque(Dusk.GILT_HI), MUTED = opaque(Dusk.MUTED);

    private static final List<ItemStack> ICONS = CataloguePage.FILTERS.stream().map(f -> new ItemStack(f.icon())).toList();

    private CatalogueInk() {}

    private static ResourceLocation dusk(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/" + name);
    }

    static void tab(GuiGraphics g, CatalogueLayout b, int mx, int my) {
        g.blitSprite(dusk(b.hit(mx, my) == Part.BOOK ? "button_hover" : "button"), b.x(), b.y(), b.width(), b.height());
        g.blitSprite(BOOK, b.x() + 3, b.y() + 3, 16, 16);
    }

    static void draw(GuiGraphics g, CatalogueLayout b, List<Entry> items, int first, CatalogueCursor cursor,
            boolean marked, boolean complete, EditBox field, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        int x = b.x(), y = b.y(), w = b.width(), h = b.height();
        Part over = b.hit(mx, my);
        g.blitSprite(SHEET, x, y, w, h);
        Component title = tr(marked ? "marked" : "recipes");
        int label = x + PAD;
        if (font.width(title) + 43 <= w) {
            g.blitSprite(BOOK, label, y + 2, 16, 16);
            label += 18;
        }
        String heading = font.plainSubstrByWidth(title.getString(), x + w - 19 - label);
        g.drawString(font, heading, label, y + 6, over == Part.BOOK ? GOLD : opaque(Dusk.HEADING), false);
        centered(g, font, marked ? "★" : "☆", x + w - 12, y + 6, marked || over == Part.MARKS ? GOLD : TEXT);
        g.fill(x + 5, y + 18, x + w - 5, y + 32, opaque(Dusk.SLOT));
        g.fill(x + 5, y + 31, x + w - 5, y + 32, field.isFocused() ? GOLD : opaque(Dusk.SLOT_EDGE));
        if (CataloguePage.search().active()) centered(g, font, "×", x + w - 11, y + 21, over == Part.CLEAR ? GOLD : TEXT);

        int hover = b.filter(mx, my);
        for (int i = 0; i < ICONS.size(); i++) {
            int left = b.filterX(i), top = b.filterY(i);
            boolean on = CataloguePage.search().selected(CataloguePage.FILTERS.get(i));
            if (on || hover == i) g.blitSprite(HOVER, left, top, CELL, CELL);
            g.renderItem(ICONS.get(i), left + 1, top + 1);
            if (on) {
                g.renderOutline(left, top, CELL, CELL, GOLD);
                g.fill(left + 5, top + CELL - 2, left + CELL - 5, top + CELL, GOLD);
            }
        }

        for (int i = 0; i < b.capacity() && first + i < items.size(); i++) {
            Thing t = items.get(first + i).thing;
            int cx = b.cellX(i), cy = b.cellY(i);
            boolean selected = field.isFocused() && cursor.selected() == first + i;
            boolean lit = selected || b.cell(mx, my) == i;
            g.blitSprite(lit ? HOVER : SLOT, cx, cy, CELL, CELL);
            t.draw(g, cx + 1, cy + 1);
            if (selected) g.renderOutline(cx, cy, CELL, CELL, GOLD);
            if (!marked && Jotter.marked(t)) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                DuskArt.diamond(g, cx + 3, cy + 3, 2, GOLD);
                g.pose().popPose();
            }
        }
        if (items.isEmpty()) {
            Component message = !complete ? tr("sidebar.loading")
                    : marked && !CataloguePage.search().active() ? tr("marked.none", RecipeKeys.MARK.getTranslatedKeyMessage()) : tr("none");
            int lineY = b.gridY() + 3;
            for (var line : font.split(message, w - 2 * PAD)) {
                if (lineY + font.lineHeight > y + h - FOOT) break;
                g.drawString(font, line, x + PAD, lineY, TEXT, false);
                lineY += font.lineHeight;
            }
        }
        int base = y + h - 14;
        if (first > 0) centered(g, font, "▲", x + 12, base, over == Part.PREVIOUS ? GOLD : TEXT);
        if (first < cursor.last(b, items.size())) centered(g, font, "▼", x + w - 12, base, over == Part.NEXT ? GOLD : TEXT);
        String count = items.size() + (complete ? "" : "…");
        String range = (first + 1) + "–" + Math.min(items.size(), first + b.capacity()) + " / " + count;
        centered(g, font, !items.isEmpty() && font.width(range) <= w - 36 ? range : count, x + w / 2, base, MUTED);
    }

    private static void centered(GuiGraphics g, Font f, String text, int x, int y, int color) {
        g.drawString(f, text, x - f.width(text) / 2, y, color, false);
    }

    static void tooltip(GuiGraphics g, CatalogueLayout b, int x, int y, @Nullable Thing t, boolean marked) {
        Font font = Minecraft.getInstance().font;
        if (t != null) {
            var lines = new java.util.ArrayList<Component>();
            if (!Known.knows(t)) lines.add(tr("filter.unseen").withStyle(ChatFormatting.GOLD));
            lines.add(tr("sidebar.lookup", RecipeKeys.MAKING.getTranslatedKeyMessage(),
                    RecipeKeys.USING.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
            lines.add(tr(Jotter.marked(t) ? "sidebar.unmark" : "sidebar.mark",
                            RecipeKeys.MARK.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW));
            t.tip(g, font, lines, x, y);
            return;
        }
        Part part = b.hit(x, y);
        if (part == Part.SEARCH) {
            g.renderComponentTooltip(font, List.of(tr("sidebar.help", tr("sidebar.search")),
                    tr("sidebar.scope"), tr("sidebar.syntax"), tr("sidebar.example")), x, y);
            return;
        }
        Component hint = switch (part) {
            case BOOK -> tr("sidebar.open", LedgerClient.OPEN.getTranslatedKeyMessage());
            case MARKS -> tr(marked ? "sidebar.all" : "sidebar.marked");
            case FILTER -> {
                var filter = CataloguePage.FILTERS.get(b.filter(x, y));
                yield CataloguePage.search().selected(filter) ? tr("sidebar.remove", filter.name()) : filter.name();
            }
            case CLEAR -> tr("sidebar.clear");
            case PREVIOUS -> tr("sidebar.previous");
            case NEXT -> tr("sidebar.next");
            default -> null;
        };
        if (hint != null) g.renderTooltip(font, hint, x, y);
    }
}
