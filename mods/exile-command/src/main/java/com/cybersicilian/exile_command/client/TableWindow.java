package com.cybersicilian.exile_command.client;

/** Vertical viewport shared by the tactical tables. Row indices are in the full, unscrolled list. */
record TableWindow(int size, int capacity) {
    // Leave both the command strip and its click area clear, including at 320 by 180.
    static final int STRIP = 28;

    static int step(int key, int visible) {
        return switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN -> 1;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_UP -> -1;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP -> -visible;
            default -> 0;
        };
    }

    /** Keep the entire row of planning tools, including its border, above the persistent command strip. */
    static int trayTop(int screen, int cell, int pad) {
        return screen - STRIP - 8 - cell - 2 * pad;
    }

    static TableWindow aboveTray(int size, int tray, int top, int row) {
        // Header and two border pixels, fourteen-pixel hint above the palette and breathing room.
        return fit(size, tray - 20 - top - row, row, Integer.MAX_VALUE);
    }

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
