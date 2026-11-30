package com.cybersicilian.exile_command.logic;

/**
 * The ground a post may act on: a town's land, a circle of {@code radius} blocks round its centre column, or
 * everywhere when no settlement mod draws one. A post reaches only units, targets and points inside it, and the view
 * draws its edge. Columns, not spheres: a hill over the town is still the town's.
 */
public record Territory(int cx, int cz, int radius) {
    public static final Territory EVERYWHERE = new Territory(0, 0, Integer.MAX_VALUE);

    public boolean bounded() {
        return radius != Integer.MAX_VALUE;
    }

    public boolean contains(double x, double z) {
        if (!bounded()) return true;
        double dx = x - (cx + 0.5), dz = z - (cz + 0.5);
        return dx * dx + dz * dz <= (double) radius * radius;
    }
}
