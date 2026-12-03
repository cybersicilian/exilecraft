package com.cybersicilian.exile_wilderness.world.noise;

import java.util.List;
import java.util.Optional;

/**
 * The geometry of a {@link Hollow}, free of Minecraft so plain tests and planners can use it: a cavern carved into a
 * terrain's density, with an optional flat-topped rock plinth standing in it.
 *
 * <p>The cavern is a superellipsoid round (x, centreY, z): as round as {@code squareness} says (2 a dome, 3 and up
 * flatter-crowned and steeper-walled), straight down from centreY to the floor, and its last {@code edge} blocks blend
 * into the terrain, so its walls keep the terrain's own crags. The plinth is a rectangle of solid rock up to
 * {@code top}, its sides spreading by {@code talus} a block per block down and roughened by the terrain, with
 * rectangular wells left open through it.
 */
public final class HollowShape {
    private HollowShape() {
    }

    /** What the plinth returns where it adds nothing: below anything the cavern makes, so the max keeps the cavern. */
    static final double NONE = -64.0;

    /** A rectangle in x and z, both ends inclusive. */
    public record Rect(int minX, int maxX, int minZ, int maxZ) {
        public boolean holds(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }
    }

    /** Solid rock up to top inside the area (spread by talus below it), open in the wells. */
    public record Plinth(Rect area, int top, double talus, double edge, List<Rect> wells) {
        /** Positive where the plinth is rock, {@link #NONE} where it leaves the terrain alone. */
        double value(int x, int y, int z, double terrain) {
            if (y > top) {
                return NONE;
            }
            for (Rect w : wells) {
                if (w.holds(x, z)) {
                    return NONE;
                }
            }
            double grow = (top - y) * talus;
            double inside = Math.min(Math.min(x - (area.minX() - grow), area.maxX() + grow - x),
                    Math.min(z - (area.minZ() - grow), area.maxZ() + grow - z));
            if (inside < -2 * edge) {
                return NONE;
            }
            return Math.clamp(inside / edge + 2 * terrain, -1.0, 1.0);
        }
    }

    /** The cavern and its plinth. */
    public record Shape(int x, int z, double radius, int centreY, double height, int floor, double squareness, double edge,
                        Optional<Plinth> plinth) {
        /** The density at a block, given the terrain's own there. */
        public double apply(int bx, int by, int bz, double terrain) {
            double v = terrain;
            if (by >= floor && Math.abs(bx - x) <= radius && Math.abs(bz - z) <= radius) {
                double h = Math.hypot(bx - x, bz - z) / radius;
                double t = by > centreY ? (by - centreY) / height : 0.0;
                double d = Math.pow(Math.pow(h, squareness) + Math.pow(t, squareness), 1.0 / squareness);
                double carve = (d - 1.0) * Math.min(radius, height) / edge;
                if (carve < 0) {
                    v = Math.min(terrain, carve + terrain); // inside: air, blending back to the terrain at the wall
                }
            }
            if (plinth.isPresent()) {
                v = Math.max(v, plinth.get().value(bx, by, bz, terrain));
            }
            return v;
        }

        /** The lowest density this shape can make from a terrain whose lowest is terrainMin. */
        public double minValue(double terrainMin) {
            return Math.min(terrainMin - radius / edge, NONE);
        }
    }
}
