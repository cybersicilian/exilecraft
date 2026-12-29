package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.storage.StockpileDimensions;
import com.cybersicilian.exile_core.storage.StockpileSizeTable;
import com.cybersicilian.exile_core.ui.client.board.BoardPainter;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/** A second slate on the free side of the tally. Build the labels once per snapshot, outside the render loop. */
final class DimensionPanel {
    private static final int CHALK = 0xFFE6E2D6, GOLD = 0xFFFFDE81, WARNING = 0xFFFF9885;
    private static final int SIDE = WorldBoard.SIDE;
    private record Line(Component label, @Nullable Component value, int y, int ink) {}
    private final List<Line> lines = new ArrayList<>();

    DimensionPanel(StockpileDimensions d) {
        var sizes = StockpileSizeTable.INSTANCE;
        var limit = sizes.sizeFor(d.construction());
        row(label("inside", "X × Z × H"), dimensions(d.width(), d.depth(), d.height()), 5, CHALK);
        row(label("construction", "Construction"), Component.literal(String.valueOf(d.construction())), 15, CHALK);
        row(label("maximum", "Your Max"), maximum(limit), 22, GOLD);

        int y = 30;
        boolean next = true;
        for (var step : d.steps(sizes.sizes(), 4)) {
            boolean active = step.equals(limit);
            Component name;
            if (step.minLevel() == 0) name = active ? label("base_active", "> Base") : label("base", "Base");
            else if (active) name = label("current", "> Level %s", step.minLevel());
            else if (next && step.minLevel() > limit.minLevel()) {
                name = label("next", "Next %s", step.minLevel());
                next = false;
            } else name = label("level", "Level %s", step.minLevel());
            row(name, maximum(step), y, active ? GOLD : CHALK);
            y += 6;
        }

        if (d.lowCeiling()) note(label("ceiling", "! Ceiling limits height to %s", d.height()), 55, WARNING);
        switch (d.advice(limit)) {
            case ABOVE_LIMIT -> note(label("larger", "! Above your building limit"), 61, WARNING);
            case RAISE -> note(label("raise", "Re-rope for up to %s high", limit.maxHeight()), 61, GOLD);
            case EXPAND -> note(label("expand", "Expand by moving posts"), 61, CHALK);
            case NONE -> { }
        }
    }

    private static Component label(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("exile_core.stockpile.dimensions." + key, fallback, args);
    }

    private static Component dimensions(int x, int z, int height) {
        return Component.literal(x + "×" + z + "×" + height);
    }

    private static Component maximum(Stockpiles.Size size) {
        return dimensions(size.maxSide(), size.maxSide(), size.maxHeight());
    }

    private void row(Component name, @Nullable Component value, int y, int ink) {
        lines.add(new Line(name, value, y, ink));
    }

    private void note(Component name, int y, int ink) { row(name, null, y, ink); }

    void draw(BoardPainter p, float x) {
        p.piece(x, 0, 0, SIDE, SIDE, 0, 80);
        for (Line line : lines) {
            float h = line.y() < 30 ? 7 : 6;
            if (line.value() == null) {
                p.text(line.label(), x + 5, line.y(), 0.4f, 62, h, 0.5f, line.ink());
            } else {
                p.text(line.label(), x + 5, line.y(), 0.4f, 31, h, 0, line.ink());
                p.text(line.value(), x + 37, line.y(), 0.4f, 30, h, 1, line.ink());
            }
        }
    }
}
