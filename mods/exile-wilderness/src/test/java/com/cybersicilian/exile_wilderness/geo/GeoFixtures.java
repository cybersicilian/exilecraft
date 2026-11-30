package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.ToIntBiFunction;

/** Shared test doubles: a square-celled map with rings by distance, terrain from functions, the shipped tables. */
final class GeoFixtures {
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
        try {
            return JsonParser.parseString(Files.readString(DATA.resolve(file))).getAsJsonObject();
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
