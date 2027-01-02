package com.cybersicilian.exile_core.ledger.client;

/** A bounded row or column of choices. Keep the selection visible on resize, allow free paging otherwise. */
final class RecipeWindow {
    private int page, capacity = 1, size, selected = -1;

    void fit(int size, int capacity, int selected) {
        int fit = Math.max(1, capacity);
        if (selected >= 0 && (this.selected != selected || this.capacity != fit)) page = selected / fit;
        this.capacity = fit;
        this.selected = selected;
        this.size = size;
        page = Math.min(page, pages() - 1);
    }

    void reset() { page = 0; selected = -1; }

    void turn(int by) { page = Math.floorMod(page + by, pages()); }

    int first() { return page * capacity; }
    int end() { return Math.min(size, first() + capacity); }
    int pages() { return Math.max(1, (size + capacity - 1) / capacity); }
    String position() { return (page + 1) + " / " + pages(); }
}
