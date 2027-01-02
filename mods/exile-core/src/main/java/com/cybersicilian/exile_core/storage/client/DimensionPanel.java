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
        var limit = sizes.limit();
        row(label("inside", "X × Z × H"), dimensions(d.width(), d.depth(), d.height()), 5, CHALK);
        row(label("maximum", "Maximum"), maximum(limit), 15, GOLD);
        row(label("density", "Blocks per Cell"), Component.literal(String.valueOf(sizes.perCell())), 27, CHALK);
        row(label("cordage", "Rope per Cord"), Component.literal(sizes.ropeBlocksPerCordage() + " m"), 37, CHALK);

        if (d.lowCeiling()) note(label("ceiling", "! Ceiling limits height to %s", d.height()), 55, WARNING);
        switch (d.advice(limit)) {
            case ABOVE_LIMIT -> note(label("larger", "! Above the current limit"), 61, WARNING);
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
