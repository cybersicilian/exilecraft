package com.cybersicilian.exile_wilderness.geo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A named piece of land: one connected run of dry ground (rivers and shores count as land, only the sea parts it),
 * from a rock in the sea to the great lands, named by its size in the voice of the ring it lies in: "Ashby Skerry",
 * "the Isle of Caerion", "Kettlemossland", "Terra Velix" (Ian, 2026-12-01: "landmasses as well need their distinct
 * names"). Traced on a coarse grid (LandIndex), or on a fine one for an islet the coarse grid misses. Its key is its
 * grid step and the block position of its smallest sample, so its name doesn't depend on where it was found.
 * samples are its sorted packed grid keys; closed is false when the trace hit its cap, where the key can depend on
 * where it started. (x, z) is the sample nearest the middle of its land, so a label always stands on it.
 */
public record Landmass(String key, Size size, String voice, String stem, String name, int step, long[] samples,
                       boolean closed, int x, int z) {
    /** A size class: the voice form it is named by ("isle"), its label ("Isle"), and the area it stays under. */
    public record Size(String form, String label, double underKm2) {
    }

    /**
     * Tracing and sizing, from overworld.json's landmass: step and cap (the coarse trace), islet_step and islet_cap
     * (the fine one), discover_km2 (the least land that is a discovery of its own) and sizes (smallest first; the last
     * one's under_km2 may be left out).
     */
    public record Config(int step, int cap, int isletStep, int isletCap, double discoverKm2, List<Size> sizes) {
        public static final Config DEFAULT = new Config(64, 120_000, 8, 1024, 0.05,
                List.of(new Size("skerry", "Skerry", 0.05), new Size("islet", "Islet", 0.5),
                        new Size("isle", "Isle", 3), new Size("island", "Island", 15),
                        new Size("land", "Land", Double.POSITIVE_INFINITY)));

        public static Config parse(JsonObject o) {
            if (o == null) {
                return DEFAULT;
            }
            List<Size> sizes = new ArrayList<>();
            if (o.has("sizes")) {
                for (JsonElement e : o.getAsJsonArray("sizes")) {
                    JsonObject s = e.getAsJsonObject();
                    sizes.add(new Size(s.get("form").getAsString(), s.get("label").getAsString(),
                            s.has("under_km2") ? s.get("under_km2").getAsDouble() : Double.POSITIVE_INFINITY));
                }
            }
            return new Config(intOr(o, "step", DEFAULT.step), intOr(o, "cap", DEFAULT.cap),
                    intOr(o, "islet_step", DEFAULT.isletStep), intOr(o, "islet_cap", DEFAULT.isletCap),
                    o.has("discover_km2") ? o.get("discover_km2").getAsDouble() : DEFAULT.discoverKm2,
                    sizes.isEmpty() ? DEFAULT.sizes : List.copyOf(sizes));
        }

        /** The size class of land this many square kilometres across: the first it stays under, else the largest. */
        public Size sizeOf(double km2) {
            for (Size s : sizes) {
                if (km2 < s.underKm2()) {
                    return s;
                }
            }
            return sizes.get(sizes.size() - 1);
        }

        private static int intOr(JsonObject o, String k, int d) {
            return o.has(k) ? o.get(k).getAsInt() : d;
        }
    }

    /** Its area in square kilometres, from its samples. */
    public double km2() {
        return samples.length * (double) step * step / 1e6;
    }

    /** Whether the grid sample nearest (bx, bz) is part of this land. */
    public boolean contains(int bx, int bz) {
        return Arrays.binarySearch(samples, Seeded.pack(Math.floorDiv(bx + step / 2, step), Math.floorDiv(bz + step / 2, step))) >= 0;
    }

    public String title() {
        return Voice.capitalise(name);
    }
}
