package com.cybersicilian.exile_core.ledger.client;

/** Remember an item offset, not a page number. A cold index can still be catching up on return. */
final class CatalogueCursor {
    private int first, selected = -1;

    int start(CatalogueLayout layout, int count, boolean complete) {
        int aligned = first / layout.columns() * layout.columns();
        int visible = Math.min(aligned, last(layout, count));
        if (complete) first = visible;
        if (selected >= count || selected < visible || selected >= visible + layout.capacity()) selected = -1;
        return visible;
    }

    int last(CatalogueLayout layout, int count) {
        int rows = (count + layout.columns() - 1) / layout.columns();
        return Math.max(0, rows - layout.rows()) * layout.columns();
    }

    void scroll(CatalogueLayout layout, int count, int rows) {
        first = Math.clamp(start(layout, count, true) + rows * layout.columns(), 0, last(layout, count));
        selected = -1;
    }

    void move(CatalogueLayout layout, int count, int by) {
        if (count == 0) return;
        int at = start(layout, count, true);
        selected = selected < 0 ? at : Math.clamp(selected + by, 0, count - 1);
        int row = selected / layout.columns() * layout.columns();
        first = Math.clamp(at, row + layout.columns() - layout.capacity(), row);
    }

    int selected() { return selected; }
    void deselect() { selected = -1; }
    void reset() { first = 0; deselect(); }
}
