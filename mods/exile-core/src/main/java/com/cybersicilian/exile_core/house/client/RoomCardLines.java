package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.house.RoomCard;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The room card's rows (docs/mockups/room-card.html), each measured and drawn by the same row so the card's size is
 * always what it draws. Open: the title (emblem, name, grade), whose it is, a rule, then what it also reads as, the
 * facts as an icon table (icon, line, figure on the right), and for a room that is nothing yet, what it could become
 * with its checklist (+ has, x lacks). Folded: the title, then the facts as icons with their figures.
 */
final class RoomCardLines {
    static final int ICON = 10, ROW = 12, GAP = 6, EMBLEM = 12, MAX_W = 230;
    private static final int GOOD = Dusk.UNCOMMON, LACK = 0xD86A5A;

    /** One row of the card. */
    interface Row {
        int width(Font font);

        int height();

        /** Its width when the card may be at most {@code max} wide inside; a row that wraps narrows to fit. */
        default int width(Font font, int max) { return Math.min(width(font), max); }

        /** Its height when drawn {@code w} wide; a row that wraps grows a line for each it needs. */
        default int height(Font font, int w) { return height(); }

        void draw(GuiGraphics g, Font font, int x, int y, int w);
    }

    private RoomCardLines() {}

    static List<Row> open(RoomCard card) {
        List<Row> rows = new ArrayList<>();
        rows.add(title(card));
        rows.add(text(card.owner(), Dusk.MUTED, 10));
        rows.add(rule());
        RoomCard.Near mixed = card.more().mixed();
        if (mixed != null && !untyped(card)) {
            rows.add(text(Component.translatable("exile_core.room_card.also_reads", name(mixed.type())), Dusk.MUTED, ROW));
        }
        for (RoomCard.Fact f : card.facts()) rows.add(fact(f));
        if (untyped(card)) becoming(card, rows);
        else for (var option : card.more().near()) {
            if (option.type().equals(card.room()) || option.done() == 0) continue;
            var missing = option.needs().stream().filter(n -> !n.done()).toList();
            if (missing.isEmpty() || missing.size() > 2) continue;
            rows.add(text(Component.translatable("exile_core.room_card.becoming", name(option.type()),
                    option.done(), option.needs().size()), Dusk.HEADING, ROW));
            missing.forEach(n -> rows.add(need(n)));
            break;
        }
        return rows;
    }

    static List<Row> folded(RoomCard card) {
        return List.of(title(card), new RoomIconFlow(card.facts()));
    }

    /** Whether the room is no type yet, so the card shows what it could become. */
    static boolean untyped(RoomCard card) { return card.room().isEmpty() || card.room().equals("unknown"); }

    /** The nearest type in full with its checklist, the next one in a muted line. */
    private static void becoming(RoomCard card, List<Row> rows) {
        List<RoomCard.Near> near = card.more().near();
        for (int i = 0; i < near.size(); i++) {
            RoomCard.Near n = near.get(i);
            Component head = Component.translatable(i == 0 ? "exile_core.room_card.becoming" : "exile_core.room_card.becoming_or",
                    name(n.type()), n.done(), n.needs().size());
            rows.add(text(head, i == 0 ? Dusk.HEADING : Dusk.MUTED, ROW));
            if (i > 0) continue;
            for (RoomCard.Need need : n.needs()) rows.add(need(need));
        }
    }

    private static Row title(RoomCard card) {
        Component name = name(card.room());
        String grade = card.more().grade();
        Component g = grade.isEmpty() ? Component.empty() : Component.translatable("exile_core.ledger.grade." + grade);
        return new Row() {
            public int width(Font font) { return EMBLEM + 4 + font.width(name) + (grade.isEmpty() ? 0 : 8 + font.width(g)); }

            public int height() { return 13; }

            public void draw(GuiGraphics gr, Font font, int x, int y, int w) {
                gr.fill(x, y, x + EMBLEM, y + EMBLEM, DuskArt.opaque(Dusk.SLOT));
                gr.renderOutline(x - 1, y - 1, EMBLEM + 2, EMBLEM + 2, DuskArt.opaque(Dusk.SLOT_EDGE));
                RoomGlyphs.emblem(gr, card.room(), x + 1, y + 1, EMBLEM - 2);
                gr.drawString(font, name, x + EMBLEM + 4, y + 2, DuskArt.opaque(Dusk.HEADING), false);
                if (!grade.isEmpty()) gr.drawString(font, g, x + w - font.width(g), y + 2, DuskArt.opaque(gradeColour(grade)), false);
            }
        };
    }

    private static Row text(Component line, int colour, int height) {
        return new Row() {
            public int width(Font font) { return font.width(line); }

            public int height() { return height; }

            public void draw(GuiGraphics g, Font font, int x, int y, int w) {
                g.drawString(font, font.substrByWidth(line, w).getString(), x, y + 1, DuskArt.opaque(colour), false);
            }
        };
    }

    private static Row rule() {
        return new Row() {
            public int width(Font font) { return 0; }

            public int height() { return 5; }

            public void draw(GuiGraphics g, Font font, int x, int y, int w) { g.fill(x, y + 1, x + w, y + 2, DuskArt.opaque(Dusk.MARK)); }
        };
    }

    /**
     * A fact as a table row: icon, its line, its figure on the right. A line too long for the card wraps under itself
     * rather than being cut off, so a reason at its end is never lost.
     */
    private static Row fact(RoomCard.Fact f) {
        int colour = colour(f.tone());
        return new Row() {
            public int width(Font font) { return ICON + 3 + font.width(f.line()) + figure(font); }

            public int height() { return ROW; }

            @Override
            public int height(Font font, int w) { return ROW * Math.max(1, lines(font, w).size()); }

            public void draw(GuiGraphics g, Font font, int x, int y, int w) {
                RoomGlyphs.draw(g, f.icon(), x, y, ICON);
                int ty = y;
                for (FormattedCharSequence line : lines(font, w)) {
                    g.drawString(font, line, x + ICON + 3, ty + 1, DuskArt.opaque(colour), false);
                    ty += ROW;
                }
                if (!f.figure().isEmpty()) g.drawString(font, f.figure(), x + w - font.width(f.figure()), y + 1, DuskArt.opaque(colour), false);
            }

            private int figure(Font font) { return f.figure().isEmpty() ? 0 : GAP + font.width(f.figure()); }

            private List<FormattedCharSequence> lines(Font font, int w) {
                return font.split(f.line(), Math.max(20, w - ICON - 3 - figure(font)));
            }
        };
    }

    /** One checklist line: + what it has, x what it lacks. */
    private static Row need(RoomCard.Need need) {
        Component line = Component.translatable(need.key());
        return new Row() {
            public int width(Font font) { return 10 + font.width(line); }

            public int height() { return 11; }

            public void draw(GuiGraphics g, Font font, int x, int y, int w) {
                g.drawString(font, need.done() ? "+" : "x", x + 2, y + 1, DuskArt.opaque(need.done() ? GOOD : LACK), false);
                g.drawString(font, font.substrByWidth(line, w - 10).getString(), x + 10, y + 1,
                        DuskArt.opaque(need.done() ? Dusk.TEXT : Dusk.MUTED), false);
            }
        };
    }

    static int colour(RoomCard.Tone tone) {
        return switch (tone) {
            case GOOD -> GOOD;
            case LACK -> LACK;
            case PLAIN -> Dusk.TEXT;
        };
    }

    /** The grade in the rarity colours: bare and plain muted, up to splendid's epic. */
    private static int gradeColour(String grade) {
        return switch (grade) {
            case "pleasant" -> Dusk.TEXT;
            case "handsome" -> Dusk.UNCOMMON;
            case "beautiful" -> Dusk.RARE;
            case "splendid" -> Dusk.EPIC;
            default -> Dusk.MUTED;
        };
    }

    /** The room typer's name for the type, as the Ledger's Home page writes it. */
    static Component name(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }
}
