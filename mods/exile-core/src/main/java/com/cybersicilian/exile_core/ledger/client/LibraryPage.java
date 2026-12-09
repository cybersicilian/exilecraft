package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.LibraryPage.Book;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** An index of the books read, searched and filtered. Selecting a title exposes its provenance and reread action. */
final class LibraryPage {
    private static final Map<String, ItemLike> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put("journal", Items.BOOK);
        KINDS.put("letter", Items.PAPER);
        KINDS.put("field_notes", Items.WRITABLE_BOOK);
        KINDS.put("treatise", Items.ENCHANTED_BOOK);
        KINDS.put("written", Items.WRITTEN_BOOK);   // books kept by Reading's Photographic Memory (#2140)
    }

    private String selected;
    final ListSearch<Book> search = new ListSearch<>(b -> b.title() + " " + b.author() + " " + kind(b.kind()).getString() + " " + GeoText.dimension(b.dimension()).getString());

    void draw(GuiGraphics g, Font font, List<Book> books,
              int lx, int rx, int top, int bottom, Hot hot, Consumer<String> read) {
        line(g, font, Component.translatable("exile_core.ledger.tab.library"), lx, top, INK);
        if (books.isEmpty()) {
            for (var line : font.split(Component.translatable("exile_core.ledger.library.empty"), pageW() - 6)) {
                g.drawString(font, line, lx, top += 10, FADED, false);
            }
            return;
        }
        var filters = KINDS.entrySet().stream().map(k -> new Filter<Book>("kind", k.getKey(), k.getValue(), kind(k.getKey()),
                b -> b.kind().equals(k.getKey()))).toList();
        int y = search.draw(g, font, lx, top + 16, pageW() - 6, books, filters, hot);
        var kept = search.kept();
        var open = kept.stream().filter(b -> b.id().equals(selected)).findFirst()
                .orElseGet(() -> books.stream().filter(b -> b.id().equals(selected)).findFirst().orElse(kept.isEmpty() ? books.get(0) : kept.get(0)));
        int rows = Math.max(1, (bottom - 11 - y) / 11), from = search.scroll().from(kept.size(), rows, lx, y, pageW() - 6, bottom - y);
        for (int i = from; i < Math.min(kept.size(), from + rows); i++) {
            var b = kept.get(i);
            String title = font.plainSubstrByWidth((b == open ? "> " : "  ") + b.title(), pageW() - 6);
            line(g, font, Component.literal(title), lx, y, b == open ? GOLD : INK);
            hot.add(lx, y - 1, pageW() - 6, 10, () -> selected = b.id(), List.of(Component.literal(b.title())));
            y += 11;
        }
        search.scroll().arrows(g, font, lx, bottom - 9, rows, hot);
        y = top;
        for (var text : font.split(Component.literal(open.title()), pageW() - 6)) {
            g.drawString(font, text, rx, y, INK, false); y += 10;
        }
        y += 6;
        line(g, font, Component.translatable("exile_core.ledger.library.by", open.author()), rx, y, FADED);
        y += 14;
        Component location = Component.translatable("exile_core.ledger.library.found", GeoText.dimension(open.dimension()),
                GeoText.clientPlace(open.dimension(), open.x(), open.y(), open.z()));
        for (var text : font.split(location, pageW() - 6)) {
            g.drawString(font, text, rx, y, FADED, false); y += 10;
        }
        y += 8;
        line(g, font, Component.translatable("exile_core.ledger.library.read"), rx, y, GOLD);
        hot.add(rx, y - 1, pageW() - 6, 10, () -> read.accept(open.id()), null);
    }

    private static Component kind(String id) { return Component.translatable("exile_core.ledger.library.kind." + id); }

    private static void line(GuiGraphics g, Font font, Component text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }
}
