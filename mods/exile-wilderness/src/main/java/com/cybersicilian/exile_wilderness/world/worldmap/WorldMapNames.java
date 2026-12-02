package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * The named geography on the map (#485, #1602): every land and island, river and lake, as Geography names them. The
 * disc is swept in tiles on the map's pool (Geography's own sweeps are one thread), each body kept once. The open sea
 * is never named and is left out; seas, bays and straits are regions already.
 */
public final class WorldMapNames {
    /** Tile side: small enough to spread over the pool, large enough that most bodies are traced once. */
    private static final int TILE = 2048;

    public record Result(List<Landmass> lands, List<WaterBody> waters) {
    }

    private WorldMapNames() {
    }

    public static Result run(Geography geography, int radius, ExecutorService pool, Consumer<String> progress)
            throws Exception {
        progress.accept("World map: naming lands and waters");
        int reach = (int) Math.ceil(TILE / Math.sqrt(2)) + 1;
        List<Future<List<Landmass>>> lands = new ArrayList<>();
        List<Future<List<WaterBody>>> waters = new ArrayList<>();
        for (int cz = -radius + TILE / 2; cz - TILE / 2 <= radius; cz += TILE) {
            for (int cx = -radius + TILE / 2; cx - TILE / 2 <= radius; cx += TILE) {
                int x = cx;
                int z = cz;
                lands.add(pool.submit(() -> geography.landWithin(x, z, reach)));
                waters.add(pool.submit(() -> geography.waterWithin(x, z, reach)));
            }
        }
        Map<String, Landmass> land = new LinkedHashMap<>();
        int tiles = lands.size();
        int done = 0;
        for (Future<List<Landmass>> f : lands) {
            for (Landmass l : f.get()) {
                if (l.name() != null && !l.name().isBlank() && inside(l.x(), l.z(), radius)) {
                    land.putIfAbsent(l.key(), l);
                }
            }
            if (++done % Math.max(1, tiles / 5) == 0) {
                progress.accept("World map: lands " + 100 * done / tiles + "%");
            }
        }
        Map<Long, WaterBody> water = new LinkedHashMap<>();
        done = 0;
        for (Future<List<WaterBody>> f : waters) {
            for (WaterBody w : f.get()) {
                if (w.kind() != WaterBody.Kind.SEA && w.name() != null && !w.name().isBlank()
                        && inside(w.x(), w.z(), radius)) {
                    water.putIfAbsent(w.id(), w);
                }
            }
            if (++done % Math.max(1, tiles / 5) == 0) {
                progress.accept("World map: waters " + 100 * done / tiles + "%");
            }
        }
        List<Landmass> l = new ArrayList<>(land.values());
        l.sort(Comparator.comparingInt((Landmass m) -> -m.samples().length * m.step() * m.step()));
        List<WaterBody> w = new ArrayList<>(water.values());
        w.sort(Comparator.comparingInt((WaterBody b) -> -b.samples().length * b.step() * b.step()));
        progress.accept("World map: " + l.size() + " lands and " + w.size() + " waters named");
        return new Result(l, w);
    }

    private static boolean inside(int x, int z, int radius) {
        return Math.abs(x) <= radius && Math.abs(z) <= radius;
    }
}
