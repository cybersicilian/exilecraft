package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.chemistry.ElementChart.Square;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.chemistry.client.MakeupTooltips;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile.rules.matter.SpectralSeries;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Ledger's Chart spread (#1122; #34 hook 1): the Chemist's Chart on the left, every element of the makeup table
 * as a square, the real ones in rows of {@value #COLS} by atomic number and the Starfall six on their own row below
 * (row 8 for the pack's 40 real elements, Resonium first). A square fills in the element's chart colour once it is
 * isolated; a Starfall element glimpsed by flame shows a question mark. A square's tooltip names the colour its
 * element's flame burns (a Starfall one's once isolated), which is how a flame test at the hearth is read (#1300). The right page lists how the Chart is filled, a line each, the how-to on hover.
 * Reads {@link ChartPage#latest}.
 */
final class ChartSpread {
    static final int COLS = 6, CELL_W = 22, CELL_H = 19, GAP = 1;
    /** The ways a square fills, one line each on the right page with the full how-to in its tooltip (#1412). */
    private static final List<String> WAYS = List.of("flame", "firsts", "starfall");

    private int seriesPage;

    void draw(GuiGraphics g, Font font, int lx, int rx, int top, int bottom, Hot hot) {
        ChartPage page = ChartPage.latest;
        Map<String, MakeupTooltips.Element> all = new java.util.LinkedHashMap<>(MakeupTooltips.chart());
        if (page.square("Ve")==Square.FILLED) all.putIfAbsent("Ve",new MakeupTooltips.Element("Veil Trace",0x94EBDA,-1));
        List<String> real = new ArrayList<>(), fantasy = new ArrayList<>(page.fantasy());
        for (String y : all.keySet()) if (!fantasy.contains(y)) real.add(y);
        int filled = 0;
        for (String y : all.keySet()) if (page.square(y) == Square.FILLED) filled++;
        g.drawString(font, tr("title", filled, all.size()), lx, top, INK, false);
        if (all.isEmpty()) {
            wrap(g, font, tr("none"), lx, top + 14, FADED);
            return;
        }
        int rows = (real.size() + COLS - 1) / COLS + (fantasy.size() + COLS - 1) / COLS;
        int h = Math.max(9, Math.min(CELL_H, (bottom - top - 14) / Math.max(1, rows) - GAP));
        int y0 = top + 13;
        for (int i = 0; i < real.size(); i++) square(g, font, hot, real.get(i), all.get(real.get(i)), page.square(real.get(i)), false,
                lx + (i % COLS) * (CELL_W + GAP), y0 + (i / COLS) * (h + GAP), h);
        int fy = y0 + ((real.size() + COLS - 1) / COLS) * (h + GAP);
        for (int i = 0; i < fantasy.size(); i++) square(g, font, hot, fantasy.get(i), all.get(fantasy.get(i)), page.square(fantasy.get(i)), true,
                lx + (i % COLS) * (CELL_W + GAP), fy + (i / COLS) * (h + GAP), h);

        g.drawString(font, tr("how"), rx, top, INK, false);
        int y = top + 14;
        for (String way : WAYS) {
            String line = font.plainSubstrByWidth("· " + tr(way + "_short").getString(), pageW() - 6);
            g.drawString(font, line, rx, y, way.equals("starfall") ? FADED : INK, false);
            hot.add(rx, y - 1, pageW() - 6, 10, null, List.of(tr(way)));
            y += 11;
        }
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) return;
        var lines=page.squares().keySet().stream().filter(s->s.startsWith("Q") && page.square(s)==Square.FILLED)
                .map(SpectralSeries::decode).flatMap(java.util.Optional::stream)
                .sorted(java.util.Comparator.comparing(SpectralSeries.Line::seed).thenComparingInt(SpectralSeries.Line::band)).toList();
        if (lines.isEmpty()) return;
        int size=Math.max(1,(bottom-y-18)/12), pages=(lines.size()+size-1)/size;
        seriesPage=Math.min(seriesPage,pages-1);
        g.drawString(font,"Veil Series  "+(seriesPage+1)+"/"+pages,rx,y+3,INK,false);
        if (pages>1) {
            for (int dir:new int[]{-1,1}) {
                int x=rx+pageW()-(dir<0?32:16);
                g.drawString(font,dir<0?"◀":"▶",x,y+3,INK,false);
                hot.add(x-2,y,14,13,()->seriesPage=Math.floorMod(seriesPage+dir,pages),
                        List.of(Component.literal(dir<0?"Previous Lines":"Next Lines")));
            }
        }
        y+=17;
        for (int i=seriesPage*size;i<Math.min(lines.size(),(seriesPage+1)*size);i++,y+=12) {
            var line=lines.get(i);
            String row=line.symbol()+" · "+line.seed()+" · Band "+line.band();
            g.drawString(font,font.plainSubstrByWidth(row,pageW()-6),rx,y,INK,false);
            var f=line.family();
            hot.add(rx,y-1,pageW()-6,11,null,List.of(Component.literal(f.name()+" · bonds "+f.bonds()),
                    Component.literal("Reactivity "+f.reaction()+" · stability "+f.stability()),
                    Component.literal("Conduction "+f.conduction()+" · affinity "+f.affinity())));
        }
    }

    private static void square(GuiGraphics g, Font font, Hot hot, String symbol, MakeupTooltips.Element el, Square state,
                               boolean fantasy, int x, int y, int h) {
        int colour = el == null ? 0x8A6CFF : el.color();
        g.fill(x, y, x + CELL_W, y + h, PAPER_EDGE);
        g.fill(x + 1, y + 1, x + CELL_W - 1, y + h - 1, state == Square.FILLED ? 0xFF000000 | colour : PAPER_SHADE);
        String text = state == Square.GLIMPSED ? "?" : symbol;
        int ink = switch (state) {
            case FILLED -> luminance(colour) < 120 ? 0xFFF4E8C8 : INK;
            case GLIMPSED -> RESONANT;
            case EMPTY -> PAPER_EDGE;
        };
        g.drawString(font, text, x + (CELL_W - font.width(text)) / 2, y + (h - 8) / 2, ink, false);
        List<Component> tip = new ArrayList<>();
        tip.add(state == Square.GLIMPSED ? tr("glimpsed_name")
                : Component.literal(el == null ? symbol : el.name() + " (" + symbol + ")"));
        tip.add(tr("state." + state.name().toLowerCase(java.util.Locale.ROOT)));
        if (state==Square.FILLED && com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED)
            com.cybersicilian.exile.rules.matter.Periodic.of(symbol).ifPresent(f->{
                tip.add(Component.literal(f.name()+" · bonds "+f.bonds()));
                tip.add(Component.literal("Reactivity "+f.reaction()+" · stability "+f.stability()));
                tip.add(Component.literal("Conduction "+f.conduction()+" · affinity "+f.affinity()));
            });
        if (el != null && el.act() >= 0 && state != Square.GLIMPSED) tip.add(tr("act", el.act()));
        // the colour its flame burns, so a flame test at the hearth reads against the Chart (a Starfall one once isolated)
        String flame = "exile_core.chemistry.flame." + symbol.toLowerCase(java.util.Locale.ROOT);
        if ((state == Square.FILLED || !fantasy) && I18n.exists(flame)) tip.add(Component.translatable(flame).withStyle(ChatFormatting.GRAY));
        hot.add(x, y, CELL_W, h, null, tip);
    }

    private static int luminance(int rgb) {
        return ((rgb >> 16 & 0xFF) * 299 + (rgb >> 8 & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("exile_core.ledger.chart." + key, args);
    }

    private static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int colour) {
        for (FormattedCharSequence line : font.split(c, pageW() - 6)) {
            g.drawString(font, line, x, y, colour, false);
            y += 10;
        }
        return y;
    }
}
