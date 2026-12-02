package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.world.rings.RingCells;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToIntBiFunction;

/**
 * Shared test doubles: a square-celled map with rings by distance, the overworld's ring cells on its sphere, terrain
 * from functions, the shipped tables, and measures of area and shape on the ball.
 */
public final class GeoFixtures {
    static final Path DATA = Path.of("src/main/resources/data/exile_wilderness/geography");

    private GeoFixtures() {
    }

    /** Square cells of 320 blocks; ring 0 to 1,200, ring 1 to 3,000, then beyond. */
    static Cells grid() {
        return new Cells() {
            @Override
            public long cellAt(int x, int z) {
                return Seeded.pack(Math.floorDiv(x, 320), Math.floorDiv(z, 320));
            }

            @Override
            public double[] centre(long cell) {
                return new double[] {(Seeded.unpackX(cell) + 0.5) * 320, (Seeded.unpackZ(cell) + 0.5) * 320};
            }

            @Override
            public int ringOf(long cell) {
                double[] c = centre(cell);
                double d = Math.hypot(c[0], c[1]);
                return d < 1200 ? 0 : d < 3000 ? 1 : 2;
            }

            @Override
            public int ringCount() {
                return 2;
            }

            @Override
            public String ringName(int ring) {
                return ring == 0 ? "wake" : ring == 1 ? "settling" : "beyond";
            }
        };
    }

    /** The shipped ring data (rings/overworld.json). */
    public static final Path RINGS = Path.of("src/main/resources/data/exile_wilderness/rings/overworld.json");

    /** The overworld's ring cells for a seed, laid on its sphere with the Boundary Seas, as RingInstaller lays them. */
    public static RingCells globe(long seed) {
        JsonObject json = read(RINGS);
        List<String> names = new ArrayList<>();
        List<Integer> outers = new ArrayList<>();
        json.getAsJsonArray("rings").forEach(e -> {
            names.add(e.getAsJsonObject().get("name").getAsString());
            outers.add(e.getAsJsonObject().get("outer").getAsInt());
        });
        BoundarySea sea = BoundarySea.parse(json.getAsJsonObject("boundary_sea"), json.get("world_border").getAsInt());
        RingCells cells = new RingCells(seed, json.get("cell_size").getAsInt(), json.get("warp").getAsInt(),
                RingCells.sphereFor(sea, outers.get(outers.size() - 1)), names,
                outers.stream().mapToInt(Integer::intValue).toArray());
        cells.setSea(sea);
        return cells;
    }

    /** Evenly spread points over a sphere of radius r (a Fibonacci lattice): each stands for the same area of ball. */
    public static double[][] even(int n, double r) {
        double[][] out = new double[n][];
        double turn = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n;
            double s = Math.sqrt(1 - y * y);
            out[i] = new double[] {Math.cos(i * turn) * s * r, y * r, Math.sin(i * turn) * s * r};
        }
        return out;
    }

    /**
     * How far a cloud of points on a sphere is from round: the square root of its spread's long axis over its short
     * one, in the plane touching the sphere at the cloud's middle. 1 for a round patch.
     */
    public static double aspectOnBall(List<double[]> points) {
        double[] m = new double[3];
        points.forEach(p -> {
            for (int a = 0; a < 3; a++) {
                m[a] += p[a] / points.size();
            }
        });
        double[] n = unitOf(m);
        double[] e1 = unitOf(Math.abs(n[1]) < 0.9 ? cross(n, new double[] {0, 1, 0}) : cross(n, new double[] {1, 0, 0}));
        double[] e2 = cross(n, e1);
        List<double[]> flat = new ArrayList<>();
        for (double[] p : points) {
            double[] d = {p[0] - m[0], p[1] - m[1], p[2] - m[2]};
            flat.add(new double[] {dot(d, e1), dot(d, e2)});
        }
        return aspect(flat);
    }

    /** The same for points on a plane (map positions). */
    public static double aspect(List<double[]> points) {
        double mx = points.stream().mapToDouble(p -> p[0]).average().orElse(0);
        double mz = points.stream().mapToDouble(p -> p[1]).average().orElse(0);
        double xx = 0;
        double zz = 0;
        double xz = 0;
        for (double[] p : points) {
            xx += (p[0] - mx) * (p[0] - mx);
            zz += (p[1] - mz) * (p[1] - mz);
            xz += (p[0] - mx) * (p[1] - mz);
        }
        double tr = xx + zz;
        double det = xx * zz - xz * xz;
        double disc = Math.sqrt(Math.max(0, tr * tr / 4 - det));
        return Math.sqrt((tr / 2 + disc) / Math.max(1e-9, tr / 2 - disc));
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] unitOf(double[] v) {
        double m = Math.sqrt(dot(v, v));
        return new double[] {v[0] / m, v[1] / m, v[2] / m};
    }

    static Terrain terrain(BiFunction<Integer, Integer, Ground> ground, ToIntBiFunction<Integer, Integer> height) {
        return new Terrain() {
            @Override
            public Ground ground(int x, int z) {
                return ground.apply(x, z);
            }

            @Override
            public int height(int x, int z) {
                return height.applyAsInt(x, z);
            }

            @Override
            public int seaLevel() {
                return 63;
            }
        };
    }

    /** A winding river along z = 40 sin(x / 150), 12 blocks wide, through open land at height 70. */
    static Terrain riverland() {
        return terrain((x, z) -> Math.abs(z - 40 * Math.sin(x / 150.0)) < 6 ? Ground.RIVER : Ground.OPEN, (x, z) -> 70);
    }

    static JsonObject json(String file) {
        return read(DATA.resolve(file));
    }

    public static JsonObject read(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Voices voices() {
        return Voices.parse(json("voices.json"), json("overworld.json").getAsJsonObject("ring_voices"));
    }

    static Geography geography(Terrain terrain) {
        return new Geography(1234L, grid(), terrain, voices(), Geography.Config.parse(json("overworld.json")), Runnable::run);
    }
}
