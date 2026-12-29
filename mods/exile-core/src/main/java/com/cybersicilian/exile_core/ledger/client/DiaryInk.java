package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Entry;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Tab;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** One wrapped leaf. Keep line positions, links and the painted margins on the same grid. */
final class DiaryInk {
    static final int LINE = 12, MUTED = 0xFF705238, GREEN = 0xFF305447;
    private record Row(FormattedCharSequence words, int indent, int colour, String glyph, Entry link) {}
    private final List<Row> rows = new ArrayList<>();
    private final Entry entry;
    private final int width;
    private final String query;
    private final Search search;
    private final Entry portrait;
    private final boolean large;
    private int match = -1;

    DiaryInk(LedgerCtx c, Entry e, String typed) {
        entry = e;
        width = w();
        query = typed;
        search = Search.of(typed);
        portrait = e.tab == Tab.PEOPLE ? e : e.contact;
        int indent = portrait == null ? 24 : 44;
        large = c.font().width(e.title) * 1.25 <= width - indent - 4;
        if (large) blank();
        else add(c, e.title, indent, RED_INK, null, null);
        if (e.contact != null) {
            var who = e.details.stream().filter(p -> p.link() == e.contact).findFirst().orElseThrow();
            add(c, who.heading().copy().append("  › ").append(who.text()), indent, RED_INK, null, e.contact);
            if (!e.contact.subtitle.equals(e.contact.details.getFirst().text()))
                add(c, e.contact.subtitle, indent, MUTED, null, null);
        } else if (e.tab != Tab.QUESTS) add(c, e.subtitle, indent, MUTED, null, null);
        if (!e.tongues.isEmpty()) add(c, Component.literal(String.join(" · ", e.tongues)), indent + 15, GREEN, "language", null);
        while (rows.size() < (portrait == null ? 2 : 3)) blank();
        rows.add(new Row(FormattedCharSequence.EMPTY, 0, 0, "rule", null));

        for (var part : e.details) {
            if (part.link() == e.contact && e.contact != null) continue;
            boolean location = portrait != null && part == portrait.details.getFirst();
            if (location) {
                add(c, part.heading(), 19, MUTED, "pin", null);
                add(c, part.text(), 19, INK, null, null);
            } else if (part.link() != null) {
                var link = part.link();
                add(c, part.heading().copy().append("  › ").append(part.text()), 19, RED_INK, mark(link), link);
            } else {
                String symbol = part == e.details.getFirst() ? mark(e) : part.text().getString().isBlank() ? "date" : "pin";
                add(c, part.heading(), 19, GREEN, symbol, null);
                add(c, part.text(), 19, INK, null, null);
            }
            blank();
        }
        if (e.context != null) {
            add(c, tr("diary.heard"), 19, GREEN, "voice", null);
            add(c, e.context.reply(), 19, INK, null, null);
        }
        for (var day : e.days.entrySet()) {
            add(c, DiaryPage.when(day.getKey()), 19, GREEN, "date", null);
            for (var speech : day.getValue()) {
                add(c, speech.question(), 19, 0xFF604422, "quill", null);
                add(c, speech.reply(), 19, INK, "voice", null);
                blank();
            }
        }
        while (!rows.isEmpty() && rows.getLast().glyph == null && rows.getLast().words == FormattedCharSequence.EMPTY)
            rows.removeLast();
        if (!search.empty() && search.finds(e.title.getString())) match = -1;
    }

    boolean matches(Entry e, String typed) { return e == entry && w() == width && typed.equals(query); }
    int size() { return rows.size(); }
    int match() { return match; }

    private void blank() { rows.add(new Row(FormattedCharSequence.EMPTY, 0, 0, null, null)); }

    private void add(LedgerCtx c, Component words, int indent, int colour, String glyph, Entry link) {
        if (words.getString().isBlank()) return;
        if (match == -1 && !search.empty() && search.finds(words.getString())) match = rows.size();
        for (var line : c.font().split(words, width - indent - 3)) {
            rows.add(new Row(line, indent, colour, glyph, link));
            glyph = null;
        }
    }

    static String mark(Entry e) {
        return switch (e.mark) {
            case "?" -> "ready";
            case "!" -> "next";
            case "↩" -> "reply";
            case "✓" -> "done";
            case "⌖" -> "pin";
            case "✦" -> "hint";
            default -> "quill";
        };
    }

    static void icon(LedgerCtx c, String key, int x, int y, int size) {
        c.g().blitSprite(sprite("diary/" + key), x, y, size, size);
    }

    static void face(LedgerCtx c, Entry person, int x, int y, int size) {
        if (!person.decoded) {
            person.skin = DiaryPortrait.read(person.face);
            person.decoded = true;
        }
        var texture = person.skin == null ? null : person.skin.get();
        c.g().fill(x - 1, y - 1, x + size + 1, y + size + 1, MUTED);
        c.g().fill(x, y, x + size, y + size, PAPER_SHADE);
        if (texture == null) icon(c, "person", x, y, size);
        else PlayerFaceRenderer.draw(c.g(), texture, x, y, size);
    }

    static void sketch(LedgerCtx c, int x, int freeTop, int foot, boolean town) {
        int sw = town ? 220 : 110, sh = town ? 60 : 44;
        if (w() >= sw && foot - freeTop >= sh + 6)
            c.g().blitSprite(sprite(town ? "diary/village" : "diary/sprig"), x + (w() - sw) / 2,
                    foot - sh - 3, sw, sh);
    }

    void draw(LedgerCtx c, int from, int depth, int foot, java.util.function.Consumer<Entry> follow) {
        int x = c.rx(), top = c.top();
        if (from == 0) {
            if (portrait != null) face(c, portrait, x + 3, top + 1, 32);
            else icon(c, mark(entry), x + 2, top, 16);
            if (large) {
                c.g().pose().pushPose();
                c.g().pose().translate(x + (portrait == null ? 24 : 44), top, 0);
                c.g().pose().scale(1.25f, 1.25f, 1);
                c.g().drawString(c.font(), entry.title, 0, 0, RED_INK, false);
                c.g().pose().popPose();
            }
        }
        for (int i = from; i < Math.min(rows.size(), from + depth); i++) {
            Row r = rows.get(i);
            int y = top + (i - from) * LINE;
            if ("rule".equals(r.glyph)) {
                c.g().blitSprite(sprite("flourish"), x, y + 2, width, 5);
                continue;
            }
            if (r.glyph != null) {
                icon(c, r.glyph, x + r.indent - 15, y - 2, 12);
                if ("language".equals(r.glyph)) c.hot().add(x + r.indent - 16, y - 2, 13, LINE,
                        null, List.of(tr("diary.tongues")));
            }
            if (r.link != null) {
                c.hot().add(x + r.indent, y - 1, width - r.indent, LINE, () -> follow.accept(r.link), List.of(r.link.title));
            }
            c.g().drawString(c.font(), r.words, x + r.indent, y, r.colour, false);
        }
        if (from == 0 && entry.contact != null)
            c.hot().add(x, top, 38, 35, () -> follow.accept(entry.contact), List.of(entry.contact.title));
        if (from == 0 && portrait != null && entry.tab != Tab.PEOPLE)
            sketch(c, x, top + size() * LINE, foot, true);
    }
}
