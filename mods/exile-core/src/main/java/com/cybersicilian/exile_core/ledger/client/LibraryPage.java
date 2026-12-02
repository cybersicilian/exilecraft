package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** A paged index of discoveries. Selecting a title exposes its provenance and reread action. */
final class LibraryPage {
    private String selected;
    private int offset;

    void draw(GuiGraphics g, Font font, List<com.cybersicilian.exile_core.ledger.LibraryPage.Book> books,
              int lx, int rx, int top, int bottom, Hot hot, Consumer<String> read) {
        line(g, font, Component.translatable("exile_core.ledger.tab.library"), lx, top, INK);
        if (books.isEmpty()) {
            for (var line : font.split(Component.translatable("exile_core.ledger.library.empty"), pageW() - 6)) {
                g.drawString(font, line, lx, top += 10, FADED, false);
            }
            return;
        }
        var open = books.stream().filter(b -> b.id().equals(selected)).findFirst().orElse(books.get(0));
        int y = top + 20, rows = Math.max(1, (bottom - y) / 11 - 1);
        offset = Math.max(0, Math.min(offset, Math.max(0, books.size() - rows)));
        for (int i = offset; i < Math.min(books.size(), offset + rows); i++) {
            var b = books.get(i);
            String title = font.plainSubstrByWidth((b == open ? "> " : "  ") + b.title(), pageW() - 6);
            line(g, font, Component.literal(title), lx, y, b == open ? GOLD : INK);
            hot.add(lx, y - 1, pageW() - 6, 10, () -> selected = b.id(), List.of(Component.literal(b.title())));
            y += 11;
        }
        if (offset > 0) {
            line(g, font, Component.literal("▲"), lx, bottom - 10, FADED);
            hot.add(lx, bottom - 10, 40, 10, () -> offset = Math.max(0, offset - rows), null);
        }
        if (offset + rows < books.size()) {
            line(g, font, Component.literal("▼"), lx + 50, bottom - 10, FADED);
            hot.add(lx + 50, bottom - 10, 40, 10, () -> offset += rows, null);
        }
        y = top;
        for (var text : font.split(Component.literal(open.title()), pageW() - 6)) {
            g.drawString(font, text, rx, y, INK, false); y += 10;
        }
        y += 6;
        line(g, font, Component.translatable("exile_core.ledger.library.by", open.author()), rx, y, FADED);
        y += 14;
        Component location = Component.translatable("exile_core.ledger.library.found", open.dimension(),
                com.cybersicilian.exile_core.geo.GeoText.clientPlace(open.dimension(), open.x(), open.y(), open.z()));
        for (var text : font.split(location, pageW() - 6)) {
            g.drawString(font, text, rx, y, FADED, false); y += 10;
        }
        y += 8;
        line(g, font, Component.translatable("exile_core.ledger.library.read"), rx, y, GOLD);
        hot.add(rx, y - 1, pageW() - 6, 10, () -> read.accept(open.id()), null);
    }

    private static void line(GuiGraphics g, Font font, Component text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }
}
