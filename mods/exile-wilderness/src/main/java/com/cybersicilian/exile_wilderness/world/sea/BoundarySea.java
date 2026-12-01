package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/**
 * The Boundary Seas round the south pole (Ian, 2026-12-01: "a 16 border radius of ocean around the edge of the world
 * that wraps around to the ocean on the other side so you can circumnavigate"; 16 chunks), on a world that is a
 * sphere of radius 3,189 (Ian, 2026-12-01). The overworld is that sphere's azimuthal-equidistant map round the
 * Foundry, the north pole, so the rim at {@link #pole()} (pi x 3,189, about 10,019) is the south pole. The land is a
 * disc of {@code radius}; past it is open sea, {@code width} wide, out to the pole. Sailing over the pole brings you
 * back in on the opposite bearing, heading on toward the Foundry (GlobeMap.overPole): straight out and you come home
 * from the far side after one great circle, 2 pi x 3,189, about 20,037 blocks. The land gives way to the sea over the
 * last {@code shore} blocks of the disc: the terrain's continentalness is eased toward {@code continentalness} (deep
 * ocean), so the coast falls naturally and no land stands past the circle.
 *
 * <p>Plain numbers, no Minecraft types, so it is tested without a game. Read from rings/overworld.json's
 * {@code boundary_sea} by RingInstaller; {@link #NONE} when the ring data has none.
 *
 * @param radius          the land's circle: the pole less the sea's width
 * @param width           the sea round the pole, from the land's circle to the rim
 * @param shore           the band inside the circle over which the land falls to the sea
 * @param continentalness the sea's continentalness: deep ocean, above Tectonic's island band so no islands rise
 * @param margin          how far past the pole vanilla's square border stands, so its wall is never seen
 * @param continents      the continentalness functions to ease, first registered wins (Tectonic's, then vanilla's)
 */
public record BoundarySea(int radius, int width, int shore, double continentalness, int margin, List<String> continents) {
    public static final BoundarySea NONE = new BoundarySea(0, 0, 0, 0, 0, List.of());

    /** True when the world has a Boundary Sea to sail over the pole. */
    public boolean on() {
        return radius > 0 && width > 0;
    }

    /** The south pole's distance from the Foundry: the rim, where a course crosses to the opposite bearing. */
    public double pole() {
        return radius + width;
    }

    /** The radius of the sphere the overworld maps: the pole's distance over pi. */
    public double sphere() {
        return pole() / Math.PI;
    }

    /** How far the world reaches each way from the Foundry: the pole, in whole blocks. */
    public int half() {
        return (int) Math.ceil(pole());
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

    /** The shift {dx, dz} that carries a point past the pole over it to the opposite bearing, else {0, 0}. */
    public double[] wrap(double x, double z) {
        if (!on() || x * x + z * z <= pole() * pole()) {
            return new double[] {0, 0};
        }
        double[] to = GlobeMap.overPole(x, z, pole());
        return new double[] {to[0] - x, to[1] - z};
    }

    /**
     * The water across the pole from a point within {@code near} of it, for loading ahead: as far short of the pole
     * on the opposite bearing, which is where a course straight on comes in. Null when not near.
     */
    public double[] across(double x, double z, double near) {
        if (!on() || x * x + z * z < (pole() - near) * (pole() - near)) {
            return null;
        }
        return new double[] {-x, -z};
    }

    /** Vanilla's border: the square round the pole plus the margin. */
    public double borderSize() {
        return 2.0 * (half() + margin);
    }

    /**
     * Reads rings/overworld.json's boundary_sea. With {@code sphere_radius} the pole is pi times it (rounded) and the
     * land's circle is the pole less the width; without it the land is {@code landRadius} (world_border).
     */
    public static BoundarySea parse(JsonObject o, int landRadius) {
        List<String> fns = new ArrayList<>();
        if (o.has("continents")) {
            for (JsonElement e : o.getAsJsonArray("continents")) {
                fns.add(e.getAsString());
            }
        }
        int width = intOr(o, "width", 256);
        int radius = o.has("sphere_radius")
                ? (int) Math.round(GlobeMap.poleDistance(o.get("sphere_radius").getAsDouble())) - width
                : landRadius;
        return new BoundarySea(radius, width, intOr(o, "shore", 512),
                o.has("continentalness") ? o.get("continentalness").getAsDouble() : -0.47, intOr(o, "margin", 1024),
                List.copyOf(fns));
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
