package com.cybersicilian.exile_command.client;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Bind a click to what was drawn. An incoming sort or removal must never redirect a stationary pointer. */
final class TableIntent<Row, Id> {
    private final Function<Row, Id> identity;
    private List<Row> painted = List.of();
    private int first = -1, end, x, y, hover = -1;
    private Id anchored;

    TableIntent(Function<Row, Id> identity) { this.identity = identity; }

    void reset() {
        painted = List.of();
        first = hover = -1;
        anchored = null;
    }

    void paint(List<Row> rows, int start, int visible, int over, int mx, int my) {
        boolean moved = mx != x || my != y || start != first || hover < 0;
        painted = rows;
        first = start;
        end = Math.min(start + visible, rows.size());
        x = mx;
        y = my;
        hover = over >= first && over < end ? over : -1;
        if (moved || hover < 0) anchored = hover < 0 ? null : identity.apply(rows.get(hover));
    }

    /** The first deliberate click after a replacement only re-anchors. Keyboard uses the selected identity. */
    boolean accept(int index, Row row) {
        if (index < first || index >= end || index < 0 || index >= painted.size()) return false;
        var target = identity.apply(row);
        if (!Objects.equals(identity.apply(painted.get(index)), target)) return false;
        if (index == hover && !Objects.equals(anchored, target)) {
            anchored = target;
            return false;
        }
        return true;
    }

    static int at(int first, int visible, int rowHeight, int dy) {
        return dy < 0 || dy >= rowHeight * visible ? -1 : first + dy / rowHeight;
    }

    static boolean selected(int index, int first, int visible, int count) {
        return index >= first && index < first + visible && index >= 0 && index < count;
    }
}
