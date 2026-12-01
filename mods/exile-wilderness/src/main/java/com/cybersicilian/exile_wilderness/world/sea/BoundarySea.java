package com.cybersicilian.exile_wilderness.world.sea;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/**
 * The Boundary Seas (Ian, 2026-12-01: "a 16 border radius of ocean around the edge of the world that wraps around to
 * the ocean on the other side so you can circumnavigate"; 16 chunks). The land is a disc of {@code radius} round the
 * Foundry; past it is open sea out to a square of half-side {@code radius + width}. Crossing the square's edge brings
 * you in from the opposite edge on the same line, so sailing east along any line comes back from the west. The land
 * gives way to the sea over the last {@code shore} blocks of the disc: the terrain's continentalness is eased toward
 * {@code continentalness} (deep ocean), so the coast falls naturally and no land stands past the circle.
 *
 * <p>Plain numbers, no Minecraft types, so it is tested without a game. Read from rings/overworld.json's
 * {@code boundary_sea} by RingInstaller; {@link #NONE} when the ring data has none.
 *
 * @param radius          the land's radius (world_border)
 * @param width           the sea at its narrowest, due north, south, east and west of the Foundry
 * @param shore           the band inside the circle over which the land falls to the sea
 * @param continentalness the sea's continentalness: deep ocean, above Tectonic's island band so no islands rise
 * @param margin          how far past the square vanilla's border stands, so its wall is never seen before a wrap
 * @param continents      the continentalness functions to ease, first registered wins (Tectonic's, then vanilla's)
 */
public record BoundarySea(int radius, int width, int shore, double continentalness, int margin, List<String> continents) {
    public static final BoundarySea NONE = new BoundarySea(0, 0, 0, 0, 0, List.of());

    /** True when the world has a Boundary Sea to sail and wrap. */
    public boolean on() {
        return radius > 0 && width > 0;
    }

    /** Half the square's side: crossing x or z = plus or minus this wraps to the opposite edge. */
    public int half() {
        return radius + width;
    }

    /** True for a point past the land's circle: the Boundary Seas. */
    public boolean sea(double x, double z) {
        return on() && x * x + z * z > (double) radius * radius;
    }

    /** How far the land has given way to the sea at (x, z): 0 inland, easing through the shore band to 1 at the circle. */
    public double toward(double x, double z) {
        if (radius <= 0) {
            return 0;
        }
        double t = (Math.sqrt(x * x + z * z) - (radius - shore)) / Math.max(1, shore);
        if (t <= 0) {
            return 0;
        }
        return t >= 1 ? 1 : t * t * (3 - 2 * t);
    }

    /** The continentalness at (x, z), given the terrain's own there. */
    public double continents(double own, double x, double z) {
        double t = toward(x, z);
        return t == 0 ? own : own + (continentalness - own) * t;
    }

    /** The shift that carries a coordinate past the square in from the opposite edge on the same line, else 0. */
    public double wrap(double v) {
        if (!on()) {
            return 0;
        }
        int h = half();
        return v > h ? -2.0 * h : v < -h ? 2.0 * h : 0;
    }

    /** Where a coordinate near the square's edge comes out once across it (itself when not near), for loading ahead. */
    public double across(double v, double near) {
        int h = half();
        return v > h - near ? v - 2.0 * h : v < -h + near ? v + 2.0 * h : v;
    }

    /** Vanilla's border: the square plus the margin. */
    public double borderSize() {
        return 2.0 * (half() + margin);
    }

    /** Reads rings/overworld.json's boundary_sea; radius is its world_border. */
    public static BoundarySea parse(JsonObject o, int radius) {
        List<String> fns = new ArrayList<>();
        if (o.has("continents")) {
            for (JsonElement e : o.getAsJsonArray("continents")) {
                fns.add(e.getAsString());
            }
        }
        return new BoundarySea(radius, intOr(o, "width", 256), intOr(o, "shore", 512),
                o.has("continentalness") ? o.get("continentalness").getAsDouble() : -0.47, intOr(o, "margin", 1024),
                List.copyOf(fns));
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
