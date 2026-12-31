package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import static com.cybersicilian.exile_command.client.CommandStrip.Tool.*;

/** One ruler for both pointer hits and painting. A Charter never exposes military or trade orders. */
record CommandStrip(List<Tool> tools, int cell, int figure, int caption) {
    static final int LEFT = 6, PAD = 3, HEIGHT = 23;
    enum Tool {
        CAMP(CivicGlyph.CAMP), BUILD(CivicGlyph.BUILD), PAINT(CivicGlyph.PAINT), ZONES(CivicGlyph.ZONES),
        WORKS(CivicGlyph.WORKS), WORKERS(CivicGlyph.WORKERS), JOBS(CivicGlyph.JOBS), GOODS(CivicGlyph.GOODS),
        TRADE(CivicGlyph.TRADE), PAGE(CivicGlyph.PAGE), TOWN(CivicGlyph.TOWNS), TERRITORY(CivicGlyph.TERRITORY),
        WALLS(CivicGlyph.WALLS), WEAK(CivicGlyph.WEAK), WATCH(CivicGlyph.WATCH), TOOL(CivicGlyph.POSTS),
        GUARDS(CivicGlyph.HELM), POSTS(CivicGlyph.POSTS), SAFETY(CivicGlyph.SHIELD),
        PEOPLE(CivicGlyph.WORKERS), BEDS(CivicGlyph.BEDS), MOOD(CivicGlyph.MOOD), TIER(CivicGlyph.CROWN);

        final CivicGlyph glyph;
        Tool(CivicGlyph glyph) { this.glyph = glyph; }
        boolean metric() { return switch (this) {
            case GUARDS, POSTS, SAFETY, PEOPLE, BEDS, MOOD, TIER -> true;
            default -> false;
        }; }
    }

    private static final List<Tool> CAMP_TOOLS = List.of(CAMP, BUILD, PAINT, ZONES, WORKS, WORKERS, JOBS,
            GOODS, PAGE, TOWN, TERRITORY);
    private static final List<Tool> FIELD_TOOLS = List.of(BUILD, PAINT, ZONES, WORKS, WORKERS, JOBS, TRADE, PAGE,
            TOWN, TERRITORY, WALLS, WEAK, WATCH, TOOL, GUARDS, POSTS, SAFETY, PEOPLE, BEDS, MOOD, TIER);

    static CommandStrip fit(int screen, boolean planning) {
        int space = screen - 2 * (LEFT + PAD);
        if (planning) {
            int size = Math.clamp(space / CAMP_TOOLS.size(), 15, 23);
            int caption = Math.min(45, Math.max(0, space - CAMP_TOOLS.size() * size) / 8);
            return new CommandStrip(CAMP_TOOLS, size, 0, caption >= 37 ? caption : 0);
        }
        int size = Math.clamp(space / FIELD_TOOLS.size(), 14, 20);
        int columns = (int) FIELD_TOOLS.stream().filter(Tool::metric).count();
        int figure = Math.min(46, (space - size * (FIELD_TOOLS.size() - columns)) / columns);
        return new CommandStrip(FIELD_TOOLS, size, figure, 0);
    }

    int span(Tool tool) {
        if (tool.metric()) return figure;
        return cell + (tool.ordinal() <= GOODS.ordinal() ? caption : 0);
    }

    int width() {
        int width = 2 * PAD;
        for (var tool : tools) width += span(tool);
        return width;
    }

    Tool at(double x) {
        x -= LEFT + PAD;
        if (x < 0) return null;
        for (var tool : tools) {
            x -= span(tool);
            if (x < 0) return tool;
        }
        return null;
    }
}
