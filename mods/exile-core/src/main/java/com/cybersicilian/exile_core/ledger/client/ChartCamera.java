package com.cybersicilian.exile_core.ledger.client;

/** A detail view and a fit-to-paper view of a tree. All input is in Ledger canvas units. */
final class ChartCamera {
    private static final int DRAG = 3;
    private final Axis across = new Axis(38), down = new Axis(32);
    private boolean overview, held, moved;
    private double startX, startY, lastX, lastY;

    private static final class Axis {
        final int pitch;
        int start, size;
        double low, high, center, scale;

        Axis(int pitch) { this.pitch = pitch; }

        void layout(int start, int size, double low, double high, double focus, boolean reset, boolean overview) {
            this.start = start;
            this.size = size;
            this.low = low;
            this.high = high;
            scale = overview ? Math.min(pitch, (size - 18) / Math.max(1, high - low)) : pitch;
            if (reset) center = focus;
            pan(0);
        }

        void pan(double delta) {
            double half = (size / 2.0 - 18) / pitch;
            center = high - low <= half * 2 ? (high + low) / 2
                    : Math.clamp(center - delta / pitch, low + half, high - half);
        }

        int pixel(double value, boolean overview) {
            double mid = overview ? (low + high) / 2 : center;
            return start + (int) Math.round(size / 2.0 + (value - mid) * scale);
        }

        boolean contains(double value) { return value >= start && value < start + size; }
    }

    void layout(int x, int y, int width, int height, float minX, float minY, float maxX, float maxY,
                float focusX, float focusY, boolean reset) {
        across.layout(x, width, minX, maxX, focusX, reset, overview);
        down.layout(y, height, minY, maxY, focusY, reset, overview);
    }

    int x(float value) { return across.pixel(value, overview); }
    int y(float value) { return down.pixel(value, overview); }
    boolean contains(double x, double y) { return across.contains(x) && down.contains(y); }
    boolean overview() { return overview; }
    void overview(boolean show) { cancel(); overview = show; }
    boolean dragging() { return moved && held; }
    void cancel() { held = moved = false; }

    boolean press(double x, double y) {
        cancel();
        if (!contains(x, y)) return false;
        startX = lastX = x;
        startY = lastY = y;
        return held = true;
    }

    boolean move(double x, double y) {
        if (!held) return false;
        if (!moved && Math.hypot(x - startX, y - startY) < DRAG) return true;
        moved = true;
        if (!overview) {
            across.pan(x - lastX);
            down.pan(y - lastY);
        }
        lastX = x;
        lastY = y;
        return true;
    }

    /** A press on a marker stays provisional until the pen lifts without a drag. */
    boolean release(double x, double y, Runnable pick) {
        if (!move(x, y)) return false;
        boolean click = !moved && contains(x, y);
        cancel();
        if (click) pick.run();
        return true;
    }
}
