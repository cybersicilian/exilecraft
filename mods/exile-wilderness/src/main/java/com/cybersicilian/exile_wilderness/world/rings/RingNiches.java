package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.cybersicilian.exile_wilderness.world.rings.ClimateMatch.Niche;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * Learns each biome's {@link Niche} from the climate map itself: where Tectonic's terrain, Terralith's biomes and
 * TerraBlender's regions actually put it, as the mean noise parameters over a grid of samples. Nothing is assumed
 * about any mod's parameter lists, so a biome added by any mod gets a niche the same way.
 */
final class RingNiches {
    /** Heights sampled per column (blocks): low ground, hills, peaks. Underground biomes are skipped. */
    private static final int[] HEIGHTS = {64, 110, 170};

    private RingNiches() {
    }

    /**
     * Niches of every biome seen on a square grid of {@code spacing} blocks out to {@code radius} round (0, 0). Rows
     * are sampled in parallel: the climate map is safe to read from many threads, as chunk generation does. With a
     * sphere (radius above nought) each column weighs the ball area it stands for ({@link #weight}, #1639), so the
     * rim's crowded columns count no more than the ball they cover; past the pole, none.
     */
    static Map<Holder<Biome>, Niche> sample(BiomeSource source, Climate.Sampler sampler, int radius, int spacing,
                                            double sphereRadius, Predicate<Holder<Biome>> counted) {
        int n = radius * 2 / spacing + 1;
        Map<Holder<Biome>, double[]> sums = IntStream.range(0, n).parallel().mapToObj(i -> {
            Map<Holder<Biome>, double[]> row = new HashMap<>();
            int x = -radius + i * spacing;
            for (int z = -radius; z <= radius; z += spacing) {
                double w = weight(x, z, sphereRadius);
                if (w <= 0) {
                    continue;
                }
                for (int y : HEIGHTS) {
                    Holder<Biome> b = source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler);
                    if (counted.test(b)) {
                        add(row.computeIfAbsent(b, k -> new double[ClimateMatch.DIMS + 1]),
                                sampler.sample(x >> 2, y >> 2, z >> 2), w);
                    }
                }
            }
            return row;
        }).reduce(new HashMap<>(), RingNiches::merge);
        Map<Holder<Biome>, Niche> out = new HashMap<>();
        sums.forEach((b, s) -> {
            double[] mean = new double[ClimateMatch.DIMS];
            for (int d = 0; d < ClimateMatch.DIMS; d++) {
                mean[d] = s[d] / s[ClimateMatch.DIMS];
            }
            out.put(b, withMap(b, mean));
        });
        return out;
    }

    /**
     * The climate map's biomes at five points of each cell (its centre and four points a quarter-cell out), at
     * surface height, sampled in parallel. RingLayout scores anchor sites from them.
     */
    static Map<Long, List<Holder<Biome>>> cells(RingLayout layout, List<Long> cells, BiomeSource source,
                                                Climate.Sampler sampler) {
        int q = layout.cellSize / 4;
        int[][] offsets = {{0, 0}, {q, 0}, {-q, 0}, {0, q}, {0, -q}};
        return cells.parallelStream().collect(Collectors.toConcurrentMap(c -> c, c -> {
            double[] centre = layout.centre(c);
            List<Holder<Biome>> out = new ArrayList<>(offsets.length);
            for (int[] o : offsets) {
                int x = (int) centre[0] + o[0], z = (int) centre[1] + o[1];
                out.add(source.getNoiseBiome(x >> 2, 20, z >> 2, sampler));
            }
            return out;
        }));
    }

    /**
     * How much ball a map column stands for, against one at the centre: k = sin(r/R)/(r/R) (GlobeMap.areaScale), so
     * a grid even on the map gives shares by ball area; nought past the pole, where the map folds back over it. 1 on a
     * flat map (no sphere).
     */
    static double weight(double x, double z, double sphereRadius) {
        return sphereRadius > 0 ? GlobeMap.areaScale(Math.hypot(x, z), sphereRadius) : 1;
    }

    private static void add(double[] s, Climate.TargetPoint p, double w) {
        s[ClimateMatch.TEMPERATURE] += w * Climate.unquantizeCoord(p.temperature());
        s[ClimateMatch.HUMIDITY] += w * Climate.unquantizeCoord(p.humidity());
        s[ClimateMatch.CONTINENTALNESS] += w * Climate.unquantizeCoord(p.continentalness());
        s[ClimateMatch.EROSION] += w * Climate.unquantizeCoord(p.erosion());
        s[ClimateMatch.WEIRDNESS] += w * Climate.unquantizeCoord(p.weirdness());
        s[ClimateMatch.DIMS] += w;
    }

    private static Map<Holder<Biome>, double[]> merge(Map<Holder<Biome>, double[]> a, Map<Holder<Biome>, double[]> b) {
        Map<Holder<Biome>, double[]> out = new HashMap<>(a);
        b.forEach((k, v) -> out.merge(k, v, (x, y) -> {
            double[] sum = x.clone();
            for (int d = 0; d < sum.length; d++) {
                sum[d] += y[d];
            }
            return sum;
        }));
        return out;
    }

    /** A biome's niche from its own climate only, for one the grid never met. */
    static Niche own(Holder<Biome> b) {
        return withMap(b, null);
    }

    static Niche withMap(Holder<Biome> b, double[] map) {
        Biome biome = b.value();
        Biome.ClimateSettings c = biome.getModifiedClimateSettings();
        float t = biome.getBaseTemperature();
        return new Niche(map, t, c.downfall(), c.hasPrecipitation() && t < 0.15f);
    }
}
