package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_wilderness.world.globe.GlobeDensity;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.cybersicilian.exile_wilderness.world.globe.Globes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Where a landmark type stands: a few guaranteed copies inside its ring (between inner_radius and outer_radius, each
 * nudged up to steer_radius blocks toward a preferred biome, searched at steer_y), then, past guaranteed_within (the
 * dimension's border), sparse copies on widening circles. Copies of one type are never closer than min_spacing, and
 * that spacing grows by spacing_growth on each outer circle, so the far world thins out instead of repeating.
 *
 * <p>spread "ring" (the default) stands the guaranteed copies round one circle halfway across the annulus; "even"
 * spreads them over the whole annulus by area (a golden-angle sunflower), which suits structures that may stand
 * anywhere in a wide span, such as other mods' sets fitted to a finite world (tools/worldgen/structure_spread.py).
 *
 * <p>{@code "bearing"} (degrees clockwise from the map's north, -z) stands the guaranteed copies on fixed bearings at the
 * ring's middle radius, with no jitter: copy i at bearing + i x 360 / count. For a landmark the world's geometry fixes,
 * such as the Stellar Cannon due south of the Foundry on the south pole's meridian (docs/stellar-cannon.md).
 *
 * <p>{@code "globe": "minecraft:overworld"} lays the spread on that dimension's sphere (#1617, docs/globe.md § Generated
 * on the sphere): "even" shares out the ground of the ball, not of the map, and the outer circles hold as many slots
 * as fit round them on the ball, so copies stand min_spacing apart by great circle. A set without it is flat.
 *
 * <p>{@code "seat": "<people>"} stands the first guaranteed copy at that people's seat in the world's history
 * (HistorySeats, #1685) when one lies inside the ring, steered toward the preferred biome like any copy: the faction
 * capitals on their realms' seats. A world without a history, or whose seat lies outside the ring, keeps the spread.
 *
 * <p>{@code "dry": true} is for a land structure every world must have (the Act 9 hangars, #3595): a copy with no
 * preferred biome in reach moves to the nearest biome that is not sea, river or shore, at least 2,000 blocks out.
 *
 * <p>Every position is a pure function of the world seed and the salt, so it is the same on every run and needs no
 * saved state. /locate, explorer maps and eyes of ender find these through LandmarkLocate (a mixin on vanilla's
 * search, which only knows rings and random spread); /exile_wilderness landmarks lists the positions.
 */
public final class LandmarkPlacement extends StructurePlacement implements com.cybersicilian.exile_core.world.gen.ListedPlacement {
    /** This placement's own fields, as one map codec: vanilla's placement codec already takes five, and DFU's
     * products can't add ten more in one step. */
    record Params(int innerRadius, int outerRadius, int count, int guaranteedWithin, int minSpacing, float spacingGrowth,
                  Optional<HolderSet<Biome>> preferred, String spread, int steerRadius, int steerY,
                  Optional<ResourceKey<Level>> globe, Optional<Float> bearing, Optional<String> seat,
                  Optional<String> stands, boolean dry) {
        static final MapCodec<Params> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.fieldOf("inner_radius").forGetter(Params::innerRadius),
                Codec.INT.fieldOf("outer_radius").forGetter(Params::outerRadius),
                Codec.INT.optionalFieldOf("count", 2).forGetter(Params::count),
                Codec.INT.optionalFieldOf("guaranteed_within", 10000).forGetter(Params::guaranteedWithin),
                Codec.INT.optionalFieldOf("min_spacing", 3500).forGetter(Params::minSpacing),
                Codec.FLOAT.optionalFieldOf("spacing_growth", 0.2f).forGetter(Params::spacingGrowth),
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("preferred_biomes").forGetter(Params::preferred),
                Codec.STRING.optionalFieldOf("spread", "ring").forGetter(Params::spread),
                Codec.INT.optionalFieldOf("steer_radius", 160).forGetter(Params::steerRadius),
                Codec.INT.optionalFieldOf("steer_y", 64).forGetter(Params::steerY),
                Level.RESOURCE_KEY_CODEC.optionalFieldOf("globe").forGetter(Params::globe),
                Codec.FLOAT.optionalFieldOf("bearing").forGetter(Params::bearing),
                Codec.STRING.optionalFieldOf("seat").forGetter(Params::seat),
                Codec.STRING.optionalFieldOf("stands").forGetter(Params::stands),
                Codec.BOOL.optionalFieldOf("dry", false).forGetter(Params::dry)
        ).apply(i, Params::new));
    }

    public static final MapCodec<LandmarkPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i)
            .and(Params.CODEC.forGetter(p -> p.params))
            .apply(i, LandmarkPlacement::new));

    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    private final Params params;
    private final int innerRadius;
    private final int outerRadius;
    private final int count;
    private final int guaranteedWithin;
    private final int minSpacing;
    private final float spacingGrowth;
    private final Optional<HolderSet<Biome>> preferred;
    private final boolean even;
    private final Map<ChunkGeneratorStructureState, List<ChunkPos>> inner = new WeakHashMap<>();
    /** The inner copies with the seat's in place, and the history they were read from (it is installed at each start). */
    private final Map<ChunkGeneratorStructureState, Seated> seated = new WeakHashMap<>();
    private final Map<Long, ChunkPos> outerSlots = new ConcurrentHashMap<>();

    private record Seated(RealmSites by, List<ChunkPos> at) {
    }

    @SuppressWarnings("deprecation")
    public LandmarkPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt,
                             Optional<ExclusionZone> exclusion, Params params) {
        super(locateOffset, method, frequency, salt, exclusion);
        this.params = params;
        this.innerRadius = params.innerRadius();
        this.outerRadius = params.outerRadius();
        this.count = params.count();
        this.guaranteedWithin = params.guaranteedWithin();
        this.minSpacing = params.minSpacing();
        this.spacingGrowth = params.spacingGrowth();
        this.preferred = params.preferred();
        this.even = "even".equals(params.spread());
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int cx, int cz) {
        for (ChunkPos p : innerPositions(state)) {
            if (p.x == cx && p.z == cz) {
                return true;
            }
        }
        double d = Math.sqrt((cx * 16.0 + 8) * (cx * 16.0 + 8) + (cz * 16.0 + 8) * (cz * 16.0 + 8));
        if (d < guaranteedWithin + minSpacing * 0.5) {
            return false;
        }
        // Which outer circle is nearest, then which slot on it.
        int k = 0;
        while (circleRadius(k + 1) < d && k < 4096) {
            k++;
        }
        if (k + 1 < 4096 && Math.abs(circleRadius(k + 1) - d) < Math.abs(circleRadius(k) - d)) {
            k++;
        }
        int slots = slots(k);
        double angle = Math.atan2(cz * 16.0 + 8, cx * 16.0 + 8);
        double phase = unit(state.getLevelSeed(), k, -1);
        int j = Math.floorMod((int) Math.round(angle / (2 * Math.PI) * slots - phase - 0.5), slots);
        for (int dj = -1; dj <= 1; dj++) {
            ChunkPos p = outerSlot(state, k, Math.floorMod(j + dj, slots));
            if (p.x == cx && p.z == cz) {
                return true;
            }
        }
        return false;
    }

    /** All positions within radius blocks of the origin, inner copies first: for the landmarks command and tours. */
    public List<ChunkPos> positionsWithin(ChunkGeneratorStructureState state, int radius) {
        List<ChunkPos> out = new ArrayList<>(innerPositions(state));
        for (int k = 0; circleRadius(k) - spacing(k) < radius && k < 64; k++) {
            for (int j = 0; j < slots(k); j++) {
                ChunkPos p = outerSlot(state, k, j);
                if (Math.hypot(p.getMiddleBlockX(), p.getMiddleBlockZ()) <= radius) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    private List<ChunkPos> innerPositions(ChunkGeneratorStructureState state) {
        List<ChunkPos> ring = ringPositions(state);
        if ((params.seat().isEmpty() && params.stands().isEmpty()) || ring.isEmpty()) {
            return ring;
        }
        RealmSites sites = ExileServices.realmSites();
        synchronized (seated) {
            Seated s = seated.get(state);
            if (s == null || s.by() != sites) {
                List<ChunkPos> at = new ArrayList<>(ring);
                if (params.seat().isPresent()) {
                    HistorySeats.seat(sites, params.seat().get(), innerRadius, outerRadius).ifPresent(p ->
                            at.set(0, steer(state, p.at().x(), p.at().z(), state.getLevelSeed())));
                } else if (params.stands().isPresent()) {
                    LandmarkKind kind = LandmarkKind.byId(params.stands().get());
                    if (kind != null && !kind.stands().isEmpty()) {
                        List<RealmSites.Placed> matched = HistorySeats.sites(sites, kind.culture.id(), kind.stands(),
                                innerRadius, outerRadius, at.size());
                        for (int i = 0; i < matched.size(); i++) {
                            RealmSites.Placed p = matched.get(i);
                            at.set(i, steer(state, p.at().x(), p.at().z(), state.getLevelSeed() ^ i));
                        }
                    }
                }
                s = new Seated(sites, List.copyOf(at));
                seated.put(state, s);
            }
            return s.at();
        }
    }

    /** The guaranteed copies as the spread lays them, before any stands on a seat. */
    private List<ChunkPos> ringPositions(ChunkGeneratorStructureState state) {
        synchronized (inner) {
            return inner.computeIfAbsent(state, s -> {
                List<ChunkPos> out = new ArrayList<>();
                long seed = s.getLevelSeed();
                int i = 0;
                for (int[] at : laid(seed)) {
                    out.add(steer(s, at[0], at[1], seed ^ i++));
                }
                return out;
            });
        }
    }

    /**
     * The guaranteed copies' chunks from the world seed and nothing else: the spread as laid, with no steering toward
     * a preferred biome and no seat or site. A set that names none of those stands exactly here, so a generator that
     * holds no structure state (a structure start asking what stands near it: the islands round the Fortress of
     * Solitude, {@code world/island/Malignance}) can still know where its copies are.
     */
    public List<ChunkPos> spread(long seed) {
        List<ChunkPos> out = new ArrayList<>();
        for (int[] at : laid(seed)) {
            out.add(new ChunkPos(at[0] >> 4, at[1] >> 4));
        }
        return out;
    }

    /** Whether {@link #spread} is where the copies really stand: nothing steers or seats them. */
    public boolean unsteered() {
        return preferred.isEmpty() && params.seat().isEmpty() && params.stands().isEmpty() && !params.dry();
    }

    /** Each guaranteed copy's block (x, z) as the spread lays it, before steering. */
    private List<int[]> laid(long seed) {
        List<int[]> out = new ArrayList<>();
        double turn = unit(seed, -7, 0);
        double sphere = sphere();
        for (int i = 0; i < count; i++) {
            double a;
            double rr;
            if (params.bearing().isPresent()) {
                // Fixed bearings: x = r sin(bearing), z = -r cos(bearing), so a = bearing - 90 degrees here.
                a = Math.toRadians(params.bearing().get() + i * 360.0 / count - 90);
                rr = (innerRadius + outerRadius) / 2.0;
            } else if (even) {
                // Equal areas: copy i stands at the radius that encloses (i + 1/2)/count of the annulus
                // (of its ground, on a globe), turned by the golden angle, so no two crowd and no stretch is
                // left bare.
                double share = (i + 0.5 + 0.3 * (unit(seed, -8, i) - 0.5)) / count;
                rr = GlobeDensity.equalAreaRadius(innerRadius, outerRadius, share, sphere);
                a = 2 * Math.PI * turn + i * GOLDEN_ANGLE + 0.2 * (unit(seed, -7, i + 1) - 0.5);
            } else {
                a = 2 * Math.PI * (i + turn + 0.25 * (unit(seed, -7, i + 1) - 0.5)) / count;
                rr = innerRadius + (outerRadius - innerRadius) * (0.25 + 0.5 * unit(seed, -8, i));
            }
            out.add(new int[] {(int) (rr * Math.cos(a)), (int) (rr * Math.sin(a))});
        }
        return out;
    }

    private ChunkPos outerSlot(ChunkGeneratorStructureState state, int k, int j) {
        long key = ((long) k << 32) | j;
        return outerSlots.computeIfAbsent(key, x -> {
            long seed = state.getLevelSeed();
            int slots = slots(k);
            // Small jitter only, so two copies on one circle (or neighbouring circles) never come within min_spacing.
            double a = 2 * Math.PI * (j + 0.5 + unit(seed, k, -1) + 0.2 * (unit(seed, k, j) - 0.5)) / slots;
            double r = circleRadius(k) + 0.2 * spacing(k) * (unit(seed, k + 9000, j) - 0.5);
            return steer(state, (int) (r * Math.cos(a)), (int) (r * Math.sin(a)), seed ^ key);
        });
    }

    /** How far a "dry" copy looks for land at least, in blocks. */
    private static final int DRY_REACH = 2000;

    /** A biome a land structure can start in: not sea, river or shore (the Boundary Seas are their own biome). */
    private static boolean dryGround(Holder<Biome> b) {
        return !b.is(net.minecraft.tags.BiomeTags.IS_OCEAN) && !b.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN)
                && !b.is(net.minecraft.tags.BiomeTags.IS_RIVER) && !b.is(net.minecraft.tags.BiomeTags.IS_BEACH)
                && b.unwrapKey().map(k -> !k.location().getPath().endsWith("_sea")).orElse(true);
    }

    /**
     * Moves a point up to steer_radius blocks toward a preferred biome (searched at steer_y), when one is near. With
     * {@code "dry": true} a point that found none moves to the nearest land instead, so a land structure built
     * "wherever it stands" is never left on the sea (#3595).
     */
    private ChunkPos steer(ChunkGeneratorStructureState state, int x, int z, long seed) {
        if (preferred.isPresent()) {
            HolderSet<Biome> set = preferred.get();
            Pair<BlockPos, Holder<Biome>> found = state.randomState() == null ? null
                    : state.biomeSource.findBiomeHorizontal(x, params.steerY(), z, params.steerRadius(), 16, set::contains,
                    RandomSource.create(seed ^ salt()), true, state.randomState().sampler());
            if (found != null) {
                return new ChunkPos(found.getFirst());
            }
        }
        if (params.dry() && state.randomState() != null) {
            // No preferred biome in reach: a land structure left on the sea would be refused (places/DryLand), and
            // the world would have no copy. Stand it on the nearest ground that is not sea, river or shore.
            Pair<BlockPos, Holder<Biome>> land = state.biomeSource.findBiomeHorizontal(x, params.steerY(), z,
                    Math.max(params.steerRadius(), DRY_REACH), 16, LandmarkPlacement::dryGround,
                    RandomSource.create(seed ^ salt() ^ 0x5EAL), true, state.randomState().sampler());
            if (land != null) {
                return new ChunkPos(land.getFirst());
            }
        }
        return new ChunkPos(x >> 4, z >> 4);
    }

    /** The guaranteed copies' chunks (the copies inside guaranteed_within), for LandmarkLocate. */
    public List<ChunkPos> guaranteed(ChunkGeneratorStructureState state) {
        return innerPositions(state);
    }

    /**
     * Where /locate looks for this set's guaranteed starts: the copies as they stand now, then any spot the spread alone
     * lays that a seat or a site moved. A world saved before its history was installed (or before #1685) holds its
     * start at the spread's spot, and the lookup must still find it (#3449); a spot with no start there costs one
     * check and is passed over.
     */
    public List<ChunkPos> lookup(ChunkGeneratorStructureState state) {
        List<ChunkPos> now = innerPositions(state);
        List<ChunkPos> out = new ArrayList<>(now);
        for (ChunkPos p : ringPositions(state)) {
            if (!now.contains(p)) {
                out.add(p);
            }
        }
        return out;
    }

    /** The guaranteed spots, the starts a chart can count on. */
    @Override
    public List<ChunkPos> listed(ChunkGeneratorStructureState state) {
        return guaranteed(state);
    }

    private double spacing(int k) {
        return minSpacing * (1 + spacingGrowth * k);
    }

    private double circleRadius(int k) {
        double r = guaranteedWithin + spacing(0);
        for (int i = 1; i <= k; i++) {
            r += spacing(i) * 1.3;
        }
        return r;
    }

    /** How many copies fit round outer circle k, spacing(k) x 1.3 apart along it (on the ball, on a globe). */
    private int slots(int k) {
        double r = circleRadius(k);
        double sphere = sphere();
        double round = sphere > 0 && r < Math.PI * sphere ? r * GlobeMap.areaScale(r, sphere) : r;
        return Math.max(1, (int) Math.floor(2 * Math.PI * round / (spacing(k) * 1.3)));
    }

    /** The radius of the sphere this spread is laid on, 0 for flat (no globe, or its sphere not loaded). */
    private double sphere() {
        return params.globe().map(Globes::radius).orElse(0.0);
    }

    private double unit(long seed, int a, int b) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL) ^ ((long) salt() * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    @Override
    public StructurePlacementType<?> type() {
        return Landmarks.PLACEMENT.get();
    }
}
