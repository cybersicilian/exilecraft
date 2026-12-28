package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.character.DialogueTags;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The character sheet at the right of the creation sheet: who this sleeper is so far, filled in as each page is
 * chosen: the species with its racial verb and price, the home once one is known, the class and background, the
 * dialogue tags those give (a row of pictures, each tag's name on hover, #2116), and the traits: the trait points as coins, then every boon and flaw the sleeper will have (the background's marked with it),
 * and a dotted slot for each still free. Each is only its icon and name; hovering one writes it out (head start, kit,
 * keepsake, what a trait does) in a tooltip. Clicking a
 * boon or flaw taken drops it, and clicking a free slot turns to the Traits page. Scrolls when it runs long.
 */
final class SheetPanel {
    /**
     * A line of the sheet: an empty one (no text, no art) is a gap, one with a picture is as tall as it. {@code focus} is
     * what hovering it writes out ("boon:iron_stomach"), {@code click} what clicking it does; either may be null.
     */
    private record Row(FormattedCharSequence text, int colour, Icon icon, String focus, Runnable click, Art art) {
        int tall() { return icon != null ? Icon.SIZE + 2 : text != null || art != null ? 10 : 4; }
    }

    /** A line drawn whole, across the sheet's width. */
    @FunctionalInterface
    private interface Art {
        void draw(GuiGraphics g, Font font, int x, int y, int w);
    }

    /** One picture in a row of them (the dialogue tags), where it was drawn at the last render and what hovering it writes out. */
    private record Chip(int x, int y, String focus) {}

    private final Draft draft;
    private final Runnable openTraits;
    private final List<Chip> chips = new ArrayList<>();
    private int x, y, w, h, scroll, total;
    private List<Row> shown = List.of();
    /** What the row under the mouse writes out at the last render, or null. */
    String hovered;

    SheetPanel(Draft draft, Runnable openTraits) {
        this.draft = draft;
        this.openTraits = openTraits;
    }

    void place(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    void render(GuiGraphics g, Font font, int mx, int my) {
        shown = rows(font);
        total = shown.stream().mapToInt(Row::tall).sum();
        scroll = Math.max(0, Math.min(scroll, total - h));
        hovered = null;
        chips.clear();
        boolean inside = mx >= x && mx < x + w && my >= y && my < y + h;
        g.enableScissor(x - 2, y, x + w, y + h);
        int yy = y - scroll;
        for (Row r : shown) {
            int tall = r.tall();
            boolean over = inside && my >= yy && my < yy + tall && (r.focus() != null || r.click() != null);
            if (over) {
                hovered = r.focus();
                if (r.click() != null) g.fill(x - 2, yy, x + w, yy + tall, PAPER_SHADE);
            }
            if (r.art() != null) r.art().draw(g, font, x, yy, w);
            if (r.icon() != null && yy + tall > y && yy < y + h) r.icon().draw(g, x, yy + 1);
            if (r.text() != null) g.drawString(font, r.text(), x + (r.icon() == null ? 0 : Icon.SIZE + 3), yy + (tall - 8) / 2, r.colour(), false);
            if (over && r.click() != null && r.focus() != null) g.drawString(font, "×", x + w - 7, yy + (tall - 8) / 2, RED_INK, false);
            yy += tall;
        }
        g.disableScissor();
        if (inside && hovered == null) {
            for (Chip c : chips) if (mx >= c.x() && mx < c.x() + Icon.SIZE && my >= c.y() && my < c.y() + Icon.SIZE) hovered = c.focus();
        }
        if (total > h) {   // a thin rule shows where on the sheet the page is
            int barH = Math.max(6, h * h / total), barY = y + (h - barH) * scroll / Math.max(1, total - h);
            g.fill(x + w + 2, barY, x + w + 4, barY + barH, PAPER_EDGE);
        }
    }

    boolean mouseClicked(double mx, double my) {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
        int yy = y - scroll;
        for (Row r : shown) {
            if (my >= yy && my < yy + r.tall() && r.click() != null) {
                r.click().run();
                return true;
            }
            yy += r.tall();
        }
        return false;
    }

    /** A background's head start: its two skills, or that they are drawn. */
    static Component headStart(CharacterNet.BackgroundLine b) {
        return b.headStart().isEmpty() ? Component.translatable("exile_core.creation.head_start_drawn")
                : Component.translatable("exile_core.creation.head_start", b.headStart());
    }

    /** The boon a background starts with, or that its boons are drawn. */
    static Component boon(CharacterNet.BackgroundLine b) {
        return b.boonText().isEmpty() ? Component.translatable("exile_core.creation.boon_drawn")
                : Component.translatable("exile_core.creation.boon", b.boonText());
    }

    /** A home's picture: the head of the species most of its folk are. */
    static Icon homeIcon(CharacterNet.HomeLine h) {
        return Icon.species(h.folk().isEmpty() ? h.species() : h.folk().get(0).species());
    }

    /** How far and which way a home lies from the Wake Hall. */
    static Component where(CharacterNet.HomeLine h) {
        return h.distance() < 0 ? Component.translatable("exile_core.creation.home_away")
                : Component.translatable("exile_core.creation.home_where", String.format("%,d", h.distance()),
                        Component.translatable("exile_core.creation.dir." + h.bearing()));
    }

    /** Who lives at a home, by species and share. */
    static Component folk(Draft draft, CharacterNet.HomeLine h) {
        return Component.translatable("exile_core.creation.home_folk", String.join(", ",
                h.folk().stream().map(f -> draft.speciesName(f.species()) + " " + f.percent() + "%").toList()));
    }

    private List<Row> rows(Font font) {
        List<Row> out = new ArrayList<>();
        if (draft.species != null) {
            var s = draft.species;
            caption(out, font, "species");
            named(out, font, s.name(), GOLD, Icon.species(s.id()), "species:" + s.id(), null);
            named(out, font, s.verb(), INK, Icon.verb(s.id()), "verb:" + s.id(), null);
            if (!s.price().isEmpty()) named(out, font, s.price(), RED_INK, Icon.price(s.id()), "price:" + s.id(), null);
            for (String slot : s.bare()) named(out, font, Component.translatable("exile_core.creation.bare." + slot).getString(), RED_INK, Icon.bare(slot), null, null);
            Optional<CharacterNet.HomeLine> home = draft.homeLine();
            gap(out);
            if (home.isPresent()) {
                caption(out, font, "home");
                named(out, font, home.get().name(), GOLD, homeIcon(home.get()), "home:" + home.get().key(), null);
                gap(out);
            }
        }
        if (draft.background != null) {
            var b = draft.background;
            caption(out, font, "class");
            named(out, font, b.name(), GOLD, Icon.background(b.id()), "background:" + b.id(), null);
            gap(out);
        }
        if (draft.origin != null) {
            var o = draft.origin;
            caption(out, font, "background");
            named(out, font, o.name(), GOLD, Icon.origin(o.id()), "origin:" + o.id(), null);
            gap(out);
        }
        tags(out, font);
        traits(out, font);
        return out;
    }

    /**
     * The dialogue tags the picks give, as a row of pictures (each the picture of the pick that gives it), wrapping;
     * hovering one names the tag. Worked out from the draft, so they change as the species and background do.
     */
    private void tags(List<Row> out, Font font) {
        List<Map.Entry<String, DialogueTags.Given>> all = List.copyOf(draft.tags().entrySet());
        if (all.isEmpty()) return;
        caption(out, font, "tags");
        int per = Math.max(1, (w + 2) / (Icon.SIZE + 2));
        for (int i = 0; i < all.size(); i += per) {
            List<Map.Entry<String, DialogueTags.Given>> line = all.subList(i, Math.min(all.size(), i + per));
            Icon strip = (g, ix, iy) -> {
                for (int k = 0; k < line.size(); k++) {
                    int cx = ix + k * (Icon.SIZE + 2);
                    icon(line.get(k).getValue()).draw(g, cx, iy);
                    chips.add(new Chip(cx, iy, "tag:" + line.get(k).getKey()));
                }
            };
            out.add(new Row(null, 0, strip, null, null, null));
        }
        gap(out);
    }

    /** A tag's picture: that of the pick that gives it (a class group's is the background's). */
    private Icon icon(DialogueTags.Given given) {
        return switch (given.source()) {
            case SPECIES -> Icon.species(given.id());
            case GROUP -> draft.background == null ? Icon.SLOT : Icon.background(draft.background.id());
            case BACKGROUND -> Icon.background(given.id());
            case ORIGIN -> Icon.origin(given.id());
            case BOON -> Icon.boon(given.id());
            case FLAW -> Icon.flaw(given.id());
        };
    }

    /** The trait points, then the boons and flaws: the background's, those taken, and a slot for each still free. */
    private void traits(List<Row> out, Font font) {
        out.add(new Row(null, 0, null, null, null, (g, f, rx, ry, rw) -> {
            g.drawString(f, Component.translatable("exile_core.creation.traits"), rx, ry + 1, FADED, false);
            TraitTable.purse(g, f, draft, rx + rw - TraitTable.purseWidth(f, draft), ry + 1);
        }));
        var b = draft.background;
        caption(out, font, "boons");
        if (b != null && b.boon().isEmpty()) {
            named(out, font, Component.translatable("exile_core.creation.boons_drawn").getString(), FADED, Icon.background(b.id()), null, null);
        } else if (b != null) {
            named(out, font, name(draft.feat(b.boon()), b.boon()), INK, Icon.boon(b.boon()).badged(Icon.background(b.id())), "boon:" + b.boon(), null);
        }
        taken(out, font, true);
        caption(out, font, "flaws");
        String flaw = draft.classFlaw(b);
        if (!flaw.isEmpty()) {
            named(out, font, name(draft.flaw(flaw), b.flawText().split("\\.")[0]), RED_INK,
                    Icon.flaw(flaw).badged(Icon.background(b.id())), "flaw:" + flaw, null);
        }
        taken(out, font, false);
    }

    /** The boons or flaws taken (a click drops one), then a free slot for each left (a click turns to the Traits page). */
    private void taken(List<Row> out, Font font, boolean boon) {
        for (String id : List.copyOf(boon ? draft.boons : draft.flaws)) {
            named(out, font, name(boon ? draft.feat(id) : draft.flaw(id), id), boon ? INK : RED_INK,
                    boon ? Icon.boon(id) : Icon.flaw(id), (boon ? "boon:" : "flaw:") + id, () -> draft.toggle(boon, id));
        }
        int free = (boon ? draft.view.maxBoons() : draft.view.maxFlaws()) - (boon ? draft.boons : draft.flaws).size();
        String pick = Component.translatable(boon ? "exile_core.creation.pick_boon" : "exile_core.creation.pick_flaw").getString();
        for (int i = 0; i < free; i++) named(out, font, pick, FADED, Icon.SLOT, null, openTraits);
    }

    private static String name(Optional<Line> line, String otherwise) { return line.map(Line::name).orElse(otherwise); }

    private void caption(List<Row> out, Font font, String key) {
        add(out, font, Component.translatable("exile_core.creation." + key), FADED);
    }

    private static void gap(List<Row> out) { out.add(new Row(null, 0, null, null, null, null)); }

    private void named(List<Row> out, Font font, String name, int colour, Icon icon, String focus, Runnable click) {
        String fit = font.plainSubstrByWidth(name, w - Icon.SIZE - 3 - (click != null && focus != null ? 8 : 0));
        out.add(new Row(Component.literal(fit).getVisualOrderText(), colour, icon, focus, click, null));
    }

    private void add(List<Row> out, Font font, Component text, int colour) {
        for (FormattedCharSequence line : font.split(text, w)) out.add(new Row(line, colour, null, null, null, null));
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (mx < x || mx >= x + w + 4 || my < y || my >= y + h) return false;
        scroll = Math.max(0, Math.min(Math.max(0, total - h), scroll - (int) Math.signum(dy) * 10));
        return true;
    }
}
