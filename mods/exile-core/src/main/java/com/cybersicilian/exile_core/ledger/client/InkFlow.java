package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.client.perf.PerfClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Writes {@link InkLine}s down a Ledger page: a heading at the top of a page is the page's title and further down a faded
 * subheading; options are {@link OptionInk}'s; a link is pencilled in red; a choice has an inked ring before it, filled
 * and circled when it is the one in force. A list that runs past one page goes on at the top of the next
 * ({@link #write} returns where it stopped).
 */
final class InkFlow {
    private final OptionInk ink;
    /** Runs after the graphics profile changes (the options it touched are read afresh). */
    private final Runnable profiled;

    InkFlow(OptionInk ink, Runnable profiled) {
        this.ink = ink;
        this.profiled = profiled;
    }

    private int height(InkLine l, boolean top) {
        return switch (l) {
            case InkLine.Opt(var o, var on) -> ink.height(o);
            case InkLine.Profile() -> 22;
            case InkLine.Head(var t) -> top ? 21 : 13;
            case InkLine.Link(var t, var tip, var act) -> 11;
            case InkLine.Pick(var t, var tip, var on, var act) -> 11;
        };
    }

    /** Writes {@code lines} from index {@code from} at ({@code x}, {@code y}) down to the page's foot; returns the index of the first line left over. */
    int write(LedgerCtx c, int x, int y, List<InkLine> lines, int from) { return write(c, x, y, lines, from, c.bottom()); }

    /** As {@link #write(LedgerCtx, int, int, List, int)}, stopping above {@code bottom}. */
    int write(LedgerCtx c, int x, int y, List<InkLine> lines, int from, int bottom) {
        int w = LedgerCtx.w();
        for (int i = from; i < lines.size(); i++) {
            InkLine l = lines.get(i);
            boolean top = y == c.top();
            if (y + height(l, top) > bottom + 2) return i;
            switch (l) {
                case InkLine.Head(Component text) -> {
                    if (top) {
                        c.header(text, x);
                        y += 21;
                    } else {
                        c.text(text, x, y + 2, FADED);
                        y += 13;
                    }
                }
                case InkLine.Opt(var o, var enabled) -> y = ink.draw(c, o, x, y, w, enabled.getAsBoolean());
                case InkLine.Profile() -> y = profile(c, x, y);
                case InkLine.Link(Component text, Component tip, Runnable act) -> {
                    String s = c.font().plainSubstrByWidth(text.getString(), w);
                    int tw = c.font().width(s);
                    c.text(Component.literal(s), x, y, over(c, x, y - 1, tw, 10) ? GOLD : RED_INK);
                    c.hot().add(x, y - 1, tw, 10, act, tip == null ? null : List.of(tip));
                    y += 11;
                }
                case InkLine.Pick(Component text, Component tip, boolean on, Runnable act) -> {
                    String s = c.font().plainSubstrByWidth(text.getString(), w - 10);
                    int tw = c.font().width(s);
                    boolean hover = over(c, x, y - 1, tw + 10, 10);
                    bullet(c.g(), x, y + 1, on, hover);
                    c.text(Component.literal(s), x + 9, y, on ? RED_INK : hover ? GOLD : INK);
                    if (on) ring(c.g(), x + 7, y, tw + 4, RED_INK);
                    c.hot().add(x, y - 1, tw + 10, 10, on ? null : act, tip == null ? null : List.of(tip));
                    y += 11;
                }
            }
        }
        return lines.size();
    }

    private static boolean over(LedgerCtx c, int x, int y, int w, int h) {
        return c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y && c.mouseY() < y + h;
    }

    /** An inked ring, filled when chosen. */
    static void bullet(GuiGraphics g, int x, int y, boolean on, boolean hover) {
        int col = on ? RED_INK : hover ? GOLD : INK;
        g.fill(x + 1, y, x + 5, y + 1, col);
        g.fill(x + 1, y + 5, x + 5, y + 6, col);
        g.fill(x, y + 1, x + 1, y + 5, col);
        g.fill(x + 5, y + 1, x + 6, y + 5, col);
        if (on) g.fill(x + 2, y + 2, x + 4, y + 4, col);
    }

    /** A word circled in ink: a box with its corners left open, as a pen draws it. */
    static void ring(GuiGraphics g, int x, int y, int w, int colour) {
        g.fill(x - 1, y - 2, x + w, y - 1, colour);
        g.fill(x - 1, y + 8, x + w, y + 9, colour);
        g.fill(x - 2, y - 1, x - 1, y + 8, colour);
        g.fill(x + w, y - 1, x + w + 1, y + 8, colour);
    }

    /** Exile's graphics profile: one word circled in ink among Auto, Low, Medium, High and Ultra. */
    private int profile(LedgerCtx c, int x, int y) {
        c.text(Component.translatable("exile_core.graphics.option"), x, y, INK);
        int wx = x;
        y += 11;
        if (PerfClient.compact()) {
            Component label = Component.translatable("exile_core.graphics.compact");
            c.text(label, x, y, RED_INK);
            c.hot().add(x, y - 2, c.font().width(label), 11, null, List.of(PerfClient.compactHelp()));
            return y + 11;
        }
        for (PerfClient.Choice ch : PerfClient.Choice.values()) {
            String id = ch.name().toLowerCase(Locale.ROOT);
            Component word = Component.translatable(ch == PerfClient.Choice.AUTO ? "exile_core.graphics.choice.auto" : "exile_core.graphics.tier." + id);
            int w = c.font().width(word);
            boolean on = PerfClient.choice() == ch;
            boolean hover = over(c, wx - 1, y - 2, w + 2, 11);
            if (on) ring(c.g(), wx - 1, y, w + 1, RED_INK);
            c.text(word, wx, y, on ? RED_INK : hover ? GOLD : FADED);
            List<Component> tip = new ArrayList<>(List.of(tr("settings.profile_tip." + (ch == PerfClient.Choice.AUTO ? "auto" : "tier"),
                    Component.translatable("exile_core.graphics.tier." + PerfClient.tier().id()))));
            tip.add(Component.translatable("exile_core.graphics.tooltip." + id).copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(wx - 1, y - 2, w + 2, 11, () -> {
                PerfClient.choose(ch);
                profiled.run();
            }, tip);
            wx += w + 4;
        }
        return y + 11;
    }
}
