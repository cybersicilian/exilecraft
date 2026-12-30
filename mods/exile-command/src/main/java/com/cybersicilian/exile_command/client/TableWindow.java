package com.cybersicilian.exile_command.client;

/** Vertical viewport shared by the tactical tables. Row indices are in the full, unscrolled list. */
record TableWindow(int size, int capacity) {
    // Leave both the command strip and its click area clear, including at 320 by 180.
    static final int STRIP = 28;

    static TableWindow aboveTools(int size, int screen, int fixed, int row, int limit) {
        return fit(size, screen - fixed - STRIP - 2, row, limit);
    }

    static TableWindow fit(int size, int available, int row, int limit) {
        return new TableWindow(size, Math.max(1, Math.min(limit, available / row)));
    }

    int rows() { return Math.min(capacity, Math.max(1, size)); }

    int clamp(int first) { return Math.clamp(first, 0, Math.max(0, size - capacity)); }

    int reveal(int first, int index) {
        if (index < 0 || index >= size) return clamp(first);
        return clamp(Math.clamp(first, index - capacity + 1, index));
    }

    int hit(int first, double y, int top, int height) {
        if (y < top || y >= top + rows() * height) return -1;
        int at = clamp(first) + (int) ((y - top) / height);
        return at < size ? at : -1;
    }
}
