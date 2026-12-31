package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.client.TownPage.Tab;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.DuskTab;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The town's figures double as direct destinations. A spare bed is a vacancy, never a denominator. */
final class TownBar {
    private static final Tab[] TABS = Tab.values();
    enum Figure {
        PEOPLE(CivicGlyph.WORKERS, "population", Tab.WORKERS),
        BED_SPACE(CivicGlyph.BEDS, "spare", Tab.ROOMS),
        MOOD(CivicGlyph.MOOD, "mood", Tab.CAMP),
        WATCH(CivicGlyph.SHIELD, "safe", Tab.JOBS),
        TREASURY(CivicGlyph.BEADS, "treasury", Tab.GOODS),
        RANK(CivicGlyph.TOWNS, "tier", Tab.CAMP);

        final CivicGlyph glyph;
        final String id;
        final Tab destination;

        Figure(CivicGlyph glyph, String id, Tab destination) {
            this.glyph = glyph;
            this.id = id;
            this.destination = destination;
        }

        String value(TownView.Figures f) {
            return switch (this) {
                case PEOPLE -> count(f.people());
                case BED_SPACE -> f.freeBeds() > 0 ? "+" + f.freeBeds() : count(f.freeBeds());
                case MOOD -> count(f.mood());
                case WATCH -> count(f.safety());
                case TREASURY -> TownPage.formatBeads(f.treasury());
                case RANK -> rank(f).getString();
            };
        }

        private String count(int n) { return n < 0 ? "?" : Integer.toString(n); }

        int color(TownView.Figures f) {
            return switch (this) {
                case PEOPLE -> INK;
                case BED_SPACE -> f.freeBeds() == 0 ? WARN : INK;
                case MOOD -> tone(f.mood());
                case WATCH -> tone(f.safety());
                case TREASURY, RANK -> GOLD;
            };
        }

        private Component rank(TownView.Figures f) {
            return Component.translatable(f.tier().isEmpty() ? "town_page.exile_command.no_town"
                    : "layers.exile_command.tier_name." + f.tier());
        }

        List<Component> describe(TownView.Figures f) {
            List<Component> tip = new ArrayList<>();
            if (this == RANK) {
                tip.add(rank(f));
                if (!f.next().isEmpty()) {
                    tip.add(Component.translatable("layers.exile_command.next_tier",
                            Component.translatable("layers.exile_command.tier_name." + f.next())));
                    if (f.lacksPeople() > 0) tip.add(Component.translatable("layers.exile_command.lacks_people", f.lacksPeople()));
                    for (String lack : f.lacks()) tip.add(Component.translatable("layers.exile_command.lacks_feature",
                            Component.translatable("layers.exile_command.feature." + lack)));
                }
            } else if (this == TREASURY) tip.add(word(id, f.treasury()));
            else if (this == BED_SPACE) tip.add(word(id, count(f.freeBeds())));
            else tip.add(word(id, value(f)));
            tip.add(word("open", title(destination)));
            return tip;
        }
    }

    private static final Figure[] FIGURES = Figure.values();
    private TownBar() {}

    static Figure figure(TownGrid grid, int dx) {
        int i = grid.metricAt(dx);
        return i < 0 ? null : FIGURES[i];
    }

    static void header(GuiGraphics g, Font font, TownGrid grid, TownView.Figures f, int cx, int cy, int mx, int my, Tab back) {
        header(g, font, grid, f, cx, cy, mx, my, back, false);
    }

    static void header(GuiGraphics g, Font font, TownGrid grid, TownView.Figures f, int cx, int cy,
                       int mx, int my, Tab back, boolean units) {
        if (back != null || units) {
            int size = TownGrid.HEAD;
            boolean on = mx >= cx && mx < cx + size && my >= cy && my < cy + size;
            g.fill(cx, cy, cx + size - 1, cy + size - 1, on ? SELECT : BED);
            CivicGlyph.BACK.draw(g, cx + 3, cy + 3);
            if (on) g.renderComponentTooltip(font, List.of(word("back_to", back == null ? Component.translatable("roster.exile_command.tab_units") : title(back))), mx, my);
            cx += size;
            grid = new TownGrid(grid.width() - size);
        }
        var hovered = my >= cy && my < cy + TownGrid.HEAD ? figure(grid, mx - cx) : null;
        for (var field : FIGURES) {
            int start = cx + grid.metric(field.ordinal()), end = cx + grid.metric(field.ordinal() + 1);
            g.fill(start, cy, end, cy + TownGrid.HEAD - 1, field == hovered ? SELECT : HEAD);
            if (start > cx) g.fill(start, cy + 4, start + 1, cy + 13, SEAM);
            String value = field.value(f);
            int space = end - start - 19;
            int px = start + 3 + Math.max(0, space - font.width(value)) / 2;
            field.glyph.draw(g, px, cy + 3);
            label(g, font, value, px + 14, cy + 4, space, field.color(f));
        }
        if (hovered != null) g.renderComponentTooltip(font, hovered.describe(f), mx, my);
    }

    static Component title(Tab tab) { return Component.translatable("town_page.exile_command.tab." + tab.id); }

    static List<Component> describe(Tab tab) {
        return List.of(word("shortcut", title(tab), tab.ordinal() + 1), word("tab." + tab.id));
    }

    static void tabs(GuiGraphics g, Font font, TownGrid grid, Tab active, int cx, int y, int height, int mx, int my) {
        int n = TABS.length;
        int hover = my >= y && my < y + height ? grid.tabAt(mx - cx, n) : -1;
        for (var tab : TABS) {
            int i = tab.ordinal(), x = cx + grid.tab(i, n), w = grid.tab(i + 1, n) - grid.tab(i, n);
            DuskTab.draw(g, font, x, y, w, height, tab.glyph, title(tab).getString(), word("short." + tab.id).getString(),
                    tab == active, i == hover);
        }
        if (hover >= 0) g.renderComponentTooltip(font, describe(TABS[hover]), mx, my);
    }
}
