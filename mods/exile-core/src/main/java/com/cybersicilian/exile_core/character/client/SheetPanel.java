package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The character sheet at the right of the creation sheet: who this sleeper is so far, filled in as each page is
 * chosen. The species' verb and price, the background's head start, kit, boon and flaw, the boons and flaws taken, and the
 * points left. Scrolls when it runs long.
 */
final class SheetPanel {
    private record Row(FormattedCharSequence text, int colour) {}

    private final Draft draft;
    private int x, y, w, h, scroll, total;

    SheetPanel(Draft draft) { this.draft = draft; }

    void place(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    void render(GuiGraphics g, Font font) {
        List<Row> rows = rows(font);
        total = rows.stream().mapToInt(r -> r.text() == null ? 4 : 10).sum();
        scroll = Math.max(0, Math.min(scroll, total - h));
        g.enableScissor(x, y, x + w, y + h);
        int yy = y - scroll;
        for (Row r : rows) {
            if (r.text() != null) g.drawString(font, r.text(), x, yy, r.colour(), false);
            yy += r.text() == null ? 4 : 10;
        }
        g.disableScissor();
        if (total > h) {   // a thin rule shows where on the sheet the page is
            int barH = Math.max(6, h * h / total), barY = y + (h - barH) * scroll / Math.max(1, total - h);
            g.fill(x + w + 2, barY, x + w + 4, barY + barH, PAPER_EDGE);
        }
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

    private List<Row> rows(Font font) {
        List<Row> out = new ArrayList<>();
        if (draft.species != null) {
            var s = draft.species;
            caption(out, font, "species");
            add(out, font, Component.literal(s.name()), GOLD);
            add(out, font, Component.translatable("exile_core.creation.verb", s.verb(), s.verbText()), INK);
            if (!s.price().isEmpty()) add(out, font, Component.translatable("exile_core.creation.price", s.price(), s.priceText()), RED_INK);
            if (s.points() > 0) add(out, font, Component.translatable("exile_core.creation.species_points", s.points()), INK);
            out.add(new Row(null, 0));
        }
        if (draft.background != null) {
            var b = draft.background;
            caption(out, font, "background");
            add(out, font, Component.literal(b.name()), GOLD);
            add(out, font, headStart(b), INK);
            add(out, font, Component.translatable("exile_core.creation.kit", b.kit()), INK);
            add(out, font, boon(b), INK);
            add(out, font, Component.translatable("exile_core.creation.flaw", b.flawText()), RED_INK);
            out.add(new Row(null, 0));
        }
        caption(out, font, "boons");
        names(out, font, draft.boons, draft::feat);
        caption(out, font, "flaws");
        names(out, font, draft.flaws, draft::flaw);
        out.add(new Row(null, 0));
        add(out, font, Component.translatable("exile_core.creation.points", draft.pointsLeft(), draft.boons.size(),
                draft.view.maxBoons(), draft.flaws.size(), draft.view.maxFlaws()), draft.pointsLeft() < 0 ? RED_INK : INK);
        return out;
    }

    private void caption(List<Row> out, Font font, String key) {
        add(out, font, Component.translatable("exile_core.creation." + key), FADED);
    }

    private void names(List<Row> out, Font font, Iterable<String> ids, Function<String, Optional<Line>> find) {
        List<String> names = new ArrayList<>();
        for (String id : ids) names.add(find.apply(id).map(Line::name).orElse(id));
        add(out, font, names.isEmpty() ? Component.translatable("exile_core.creation.sheet_none")
                : Component.literal(String.join(", ", names)), names.isEmpty() ? FADED : INK);
    }

    private void add(List<Row> out, Font font, Component text, int colour) {
        for (FormattedCharSequence line : font.split(text, w)) out.add(new Row(line, colour));
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (mx < x || mx >= x + w + 4 || my < y || my >= y + h) return false;
        scroll = Math.max(0, Math.min(Math.max(0, total - h), scroll - (int) Math.signum(dy) * 10));
        return true;
    }
}
