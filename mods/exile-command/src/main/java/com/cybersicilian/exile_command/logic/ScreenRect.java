package com.cybersicilian.exile_command.logic;

/** A rectangle dragged on screen, normalised so min is top-left whatever way the mouse went. */
public record ScreenRect(double minX, double minY, double maxX, double maxY) {
    public static ScreenRect of(double x0, double y0, double x1, double y1) {
        return new ScreenRect(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1));
    }

    public boolean contains(double x, double y) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY;
    }

    /** A drag shorter than {@code slop} on both axes is a click, not a box. */
    public boolean isClick(double slop) {
        return maxX - minX < slop && maxY - minY < slop;
    }
}
