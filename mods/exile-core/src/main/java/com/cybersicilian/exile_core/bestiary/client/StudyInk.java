package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import com.cybersicilian.exile.rules.bestiary.StudyTrack.Unlock;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * How a studied page draws its progress: the bar with one segment for each unlock, a plate's frame, the bar that stands
 * in a frame still to fill, and the lineage. Shared by the Bestiary, the Herbarium and the Lapidary.
 *
 * @param labels where the book's field names are: {@code exile_core.ledger.<labels>.field.<id>}
 */
record StudyInk(String labels) {
    /** Another page, one click away; {@code by} is the rank that joins the two, shown on hover. */
    record Kin(Component name, Runnable open, String by) {
        Kin(Component name, Runnable open) { this(name, open, ""); }
    }

    MutableComponent field(Field f) { return Component.translatable("exile_core.ledger." + labels + ".field." + f.id()); }

    /** One segment for each unlock, filling towards it, with what it shows and its study count under it. */
    void track(GuiGraphics g, Font font, StudyTrack t, int x, int y, int w, Hot hot) {
        int n = t.unlocks().size();
        if (n == 0) return;
        int gap = 5, seg = (w - (n - 1) * gap) / n, reached = t.reached();
        for (int i = 0; i < n; i++) {
            Unlock u = t.unlocks().get(i);
            int sx = x + i * (seg + gap);
            LedgerInk.bar(g, sx, y, seg, 6, (float) t.filled(i), i < reached ? GOLD : RESONANT);
            String count = i < reached ? "" : i == reached ? t.studies() + "/" + u.at() : Integer.toString(u.at());
            int room = seg - (count.isEmpty() ? 0 : font.width(count) + 2), colour = i < reached ? GOLD : i == reached ? INK : FADED;
            LedgerInk.text(g, font, Component.literal(font.plainSubstrByWidth(field(lead(u)).getString(), room)), sx, y + 8, colour);
            LedgerInk.right(g, font, count, sx + seg, y + 8, colour);
            hot.add(sx, y - 1, seg, 18, null, tip(t, u));
        }
    }

    /** The field an unlock goes by on the bar: the first of these it shows. */
    private static Field lead(Unlock u) {
        for (Field f : List.of(Field.LORE, Field.WEAKNESSES, Field.RESISTANCES, Field.BEHAVIOUR, Field.DROPS, Field.POSES, Field.HABITAT, Field.SKETCH)) {
            if (u.reveals().contains(f)) return f;
        }
        return u.reveals().stream().findFirst().orElse(Field.NAME);
    }

    List<Component> tip(StudyTrack t, Unlock u) {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.translatable("exile_core.ledger.bestiary.at", Math.min(t.studies(), u.at()), u.at()));
        for (Field f : Field.values()) if (u.reveals().contains(f)) tip.add(field(f).withStyle(ChatFormatting.GRAY));
        // how a study is made, on a bar still to fill, in the books that count one pickup a day
        String how = "exile_core.ledger." + labels + ".how";
        if (t.studies() < u.at() && Language.getInstance().has(how)) tip.add(Component.translatable(how));
        return tip;
    }

    /**
     * A plate's frame. Returns whether the page shows {@code f}; when it is still to learn, the frame holds its name and
     * the bar that fills it instead, and when the page has no such field there is no frame at all.
     */
    boolean frame(GuiGraphics g, Font font, StudyTrack t, boolean shown, Field f, int x, int y, int w, int h, Hot hot, boolean always) {
        Optional<Unlock> unlock = t.unlock(f);
        if (!shown && unlock.isEmpty()) return false;
        if (!shown) g.fill(x, y, x + w, y + h, PAPER_SHADE);
        if (!shown || always) {
            g.hLine(x, x + w - 1, y, PAPER_EDGE);
            g.hLine(x, x + w - 1, y + h - 1, PAPER_EDGE);
            g.vLine(x, y, y + h - 1, PAPER_EDGE);
            g.vLine(x + w - 1, y, y + h - 1, PAPER_EDGE);
        }
        if (!shown) locked(g, font, t, f, unlock.get(), x, y + h / 2 - 10, w, hot);
        return shown;
    }

    /** A field still to learn: its name, and the bar to the study count that shows it, centred in {@code w}. */
    void locked(GuiGraphics g, Font font, StudyTrack t, Field f, Unlock u, int x, int y, int w, Hot hot) {
        Component name = field(f);
        LedgerInk.text(g, font, name, x + (w - font.width(name)) / 2, y, FADED);
        String count = Math.min(t.studies(), u.at()) + "/" + u.at();
        int bw = Math.min(70, w - 12), by = y + 10, all = bw + 4 + font.width(count), bx = x + (w - all) / 2;
        LedgerInk.bar(g, bx, by + 1, bw, 6, t.studies() / (float) u.at(), RESONANT);
        LedgerInk.text(g, font, Component.literal(count), bx + bw + 4, by, FADED);
        hot.add(x, y, w, 20, null, tip(t, u));
    }

    /** The ranks over a page, each a step in, the last {@code italics} of them slanted; then its kin, one click away. */
    static void lineage(GuiGraphics g, Font font, List<String> ranks, int italics, List<Kin> kin, int x, int y, int w, int h, Hot hot) {
        int ly = y + 4, indent = 0;
        for (int i = 0; i < ranks.size(); i++) {
            boolean own = i == ranks.size() - 1;
            int ix = x + 5 + indent;
            if (i > 0) branch(g, ix, ly);
            Component rank = Component.literal(font.plainSubstrByWidth(ranks.get(i), x + w - ix - 10));
            LedgerInk.text(g, font, i >= ranks.size() - italics ? rank.copy().withStyle(ChatFormatting.ITALIC) : rank, ix + (i > 0 ? 6 : 0), ly, own ? INK : FADED);
            ly += 10;
            if (!own) indent += 4;
        }
        for (int i = 0; i < kin.size() && ly + 9 < y + h; i++, ly += 10) {
            int ix = x + 5 + indent;
            branch(g, ix, ly);
            if (ly + 19 >= y + h && i < kin.size() - 1) {
                LedgerInk.text(g, font, Component.literal("+" + (kin.size() - i)), ix + 6, ly, FADED);
                return;
            }
            Kin k = kin.get(i);
            LedgerInk.text(g, font, Component.literal(font.plainSubstrByWidth(k.name().getString(), x + w - ix - 10)), ix + 6, ly, RESONANT);
            hot.add(ix, ly - 1, x + w - ix - 4, 10, k.open(), k.by().isEmpty() ? null : List.of(Component.literal(k.by())));
        }
    }

    /** Other pages by name after {@code lead}, as many as fit, each one click away. */
    static void beside(GuiGraphics g, Font font, Component lead, List<Kin> near, int x, int y, int x1, Hot hot) {
        if (near.isEmpty()) return;
        LedgerInk.text(g, font, lead, x, y, FADED);
        int at = x + font.width(lead) + 4;
        for (Kin k : near) {
            int w = font.width(k.name());
            if (at + w > x1) return;
            LedgerInk.text(g, font, k.name(), at, y, RESONANT);
            hot.add(at, y - 1, w, 10, k.open(), null);
            at += w + 6;
        }
    }

    static void branch(GuiGraphics g, int x, int y) {
        g.vLine(x, y - 3, y + 4, PAPER_EDGE);
        g.hLine(x, x + 3, y + 4, PAPER_EDGE);
    }
}
