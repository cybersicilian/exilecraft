package com.cybersicilian.exile_frontier.eldritch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The End restyled (#2380; docs/progression/eldritch-end.md § By act, Act 8): once per chunk, last in generation, it
 * lays the outside palette ({@link OutsideStone}) over the outer islands and hangs the wrong shapes from them. It
 * reads whatever terrain is there (Nullscape's, or vanilla's without it) and changes End stone only, so no noise
 * setting or biome file of another mod is overridden.
 *
 * <ul>
 *   <li><b>Skin.</b> End stone under open air becomes bone stone, with slick-stone pools, bare bruises and thin cyan
 *   veins chosen by slow noise ({@link #skin}). The {@value #FLESH} blocks under the skin become bruised stone. Deeper
 *   End stone is left, and so is any column with something standing on it (chorus needs End stone under it).</li>
 *   <li><b>Undersides.</b> End stone over open air becomes bruised stone or a vein, and hanging roots trail from it.</li>
 *   <li><b>Hanging terrain</b> ({@link #hangingBell}): from an island's underside, a spire that narrows and then
 *   flares at its tip, the overhang upside down.</li>
 *   <li><b>The repeat</b> ({@link #repeatStack}): one plate of repeat tile on a bone-brick post, again and again,
 *   too many times, with an eye stone on top.</li>
 * </ul>
 *
 * It writes within {@value #REACH} blocks of its own chunk, inside what a feature may touch. The central island
 * ({@code minecraft:the_end}) is not in {@link #OUTER_END} and keeps its look for the Dragon rework (#2295).
 */
public final class OutsideEndFeature extends Feature<NoneFeatureConfiguration> {
    /** The biomes it restyles: the outer End's, vanilla's and Nullscape's. */
    public static final TagKey<Biome> OUTER_END = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "outer_end"));
    /** Blocks of bruised stone under the skin; the farthest a shape reaches outside the chunk. */
    static final int FLESH = 3, REACH = 4;
    /** One chunk in this many gets a hanging bell, a repeat stack, a lone eye. */
    static final int BELL_IN = 3, STACK_IN = 10, EYE_IN = 6;
    private static final long SALT = 0x2380_E1D5L;

    /** What the skin is at one column. */
    public enum Skin { BONE, SLICK, BRUISE, VEIN }

    public OutsideEndFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /**
     * The skin from three noise readings in -1..1: {@code vein} near zero draws a thin cyan line; else a high
     * {@code pool} is slick stone; else a low {@code pool} with a positive {@code fleck} is a bare bruise; else bone.
     */
    public static Skin skin(double pool, double fleck, double vein) {
        if (Math.abs(vein) < 0.045) return Skin.VEIN;
        if (pool > 0.35) return Skin.SLICK;
        if (pool < -0.45 && fleck > 0.0) return Skin.BRUISE;
        return Skin.BONE;
    }

    static Skin skinAt(SimplexNoise field, int x, int z) {
        return skin(field.getValue(x / 48.0, z / 48.0), field.getValue(x / 11.0 + 100.0, z / 11.0 - 100.0),
                field.getValue(x / 23.0 - 300.0, z / 23.0 + 300.0));
    }

    static BlockState state(Skin skin) {
        return switch (skin) {
            case BONE -> OutsideStone.BONE_STONE.get().defaultBlockState();
            case SLICK -> OutsideStone.SLICK_STONE.get().defaultBlockState();
            case BRUISE -> OutsideStone.BRUISED_STONE.get().defaultBlockState();
            case VEIN -> OutsideStone.CYAN_VEIN.get().defaultBlockState();
        };
    }

    static SimplexNoise field(long seed) {
        return new SimplexNoise(RandomSource.create(seed ^ SALT));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        int x0 = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(ctx.origin().getX()));
        int z0 = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(ctx.origin().getZ()));
        SimplexNoise field = field(level.getSeed());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                if (top <= level.getMinBuildHeight() || !level.getBiome(p.set(x, top, z)).is(OUTER_END)) continue;
                any |= restyleColumn(level, x, z, top, skinAt(field, x, z), random);
            }
        }
        if (!any) return false;
        if (random.nextInt(BELL_IN) == 0) hangingBell(level, x0 + random.nextInt(16), z0 + random.nextInt(16), random);
        if (random.nextInt(STACK_IN) == 0) repeatStack(level, x0 + random.nextInt(16), z0 + random.nextInt(16), random);
        if (random.nextInt(EYE_IN) == 0) loneEye(level, x0 + random.nextInt(16), z0 + random.nextInt(16));
        return true;
    }

    /**
     * Restyles one column from {@code top} (the first free block above it) down: skin, flesh, undersides and roots.
     * Returns whether anything changed.
     */
    static boolean restyleColumn(WorldGenLevel level, int x, int z, int top, Skin skin, RandomSource random) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState bruised = OutsideStone.BRUISED_STONE.get().defaultBlockState();
        BlockState vein = OutsideStone.CYAN_VEIN.get().defaultBlockState();
        BlockState root = OutsideStone.HANGING_ROOT.get().defaultBlockState();
        int min = level.getMinBuildHeight();
        boolean changed = false, airAbove = true;
        int depth = -1; // blocks under a restyled skin; -1 when the run above was not restyled
        for (int y = Math.min(top, level.getMaxBuildHeight() - 1); y >= min; y--) {
            BlockState here = level.getBlockState(p.set(x, y, z));
            if (here.isAir()) {
                airAbove = true;
                depth = -1;
                continue;
            }
            if (!here.is(Blocks.END_STONE)) {
                // Something else: a plant, an ore, a building. Nothing under it is skin.
                airAbove = false;
                depth = -1;
                continue;
            }
            boolean airBelow = y > min && level.getBlockState(p.set(x, y - 1, z)).isAir();
            p.set(x, y, z);
            if (airAbove) {
                level.setBlock(p, state(skin), 2);
                depth = 0;
                changed = true;
            } else if (airBelow) {
                level.setBlock(p, skin == Skin.VEIN ? vein : bruised, 2);
                changed = true;
            } else if (depth >= 0 && depth < FLESH) {
                level.setBlock(p, bruised, 2);
                depth++;
                changed = true;
            } else {
                depth = -1;
            }
            if (airBelow && random.nextInt(5) == 0) {
                int strands = 1 + random.nextInt(HangingRootBlock.LONGEST - 1);
                for (int i = 1; i <= strands && y - i > min; i++) {
                    if (!level.getBlockState(p.set(x, y - i, z)).isAir()) break;
                    level.setBlock(p, root, 2);
                }
            }
            airAbove = false;
        }
        return changed;
    }

    /** The lowest block of the palette (or End stone) in the column with open air under it, or min - 1 when none. */
    static int underside(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int min = level.getMinBuildHeight(), top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        for (int y = min + 1; y < top; y++) {
            BlockState here = level.getBlockState(p.set(x, y, z));
            if (here.isAir()) continue;
            boolean ours = here.is(Blocks.END_STONE) || here.is(OutsideStone.BRUISED_STONE.get())
                    || here.is(OutsideStone.CYAN_VEIN.get());
            return ours && level.getBlockState(p.set(x, y - 1, z)).isAir() ? y : min - 1;
        }
        return min - 1;
    }

    /** The radius of a hanging bell {@code t} of the way down it (0 at the root, 1 at the tip): a taper, then a flare. */
    public static double bellRadius(double base, double t) {
        return t < 0.7 ? base * (1.0 - t / 0.7 * 0.85) : base * (0.15 + (t - 0.7) / 0.3 * 0.75);
    }

    /** Hangs a bell of bruised stone from the island's underside at the column, its flared tip veined with cyan. */
    static boolean hangingBell(WorldGenLevel level, int x, int z, RandomSource random) {
        int from = underside(level, x, z);
        int min = level.getMinBuildHeight();
        if (from <= min) return false;
        int length = Math.min(Mth.nextInt(random, 8, 24), from - min - 2);
        if (length < 6) return false;
        double base = 2.0 + random.nextDouble() * (REACH - 2.0);
        BlockState bruised = OutsideStone.BRUISED_STONE.get().defaultBlockState();
        BlockState vein = OutsideStone.CYAN_VEIN.get().defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 1; i <= length; i++) {
            double t = (double) i / length, r = bellRadius(base, t);
            int reach = Math.min(REACH, (int) Math.ceil(r));
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz > r * r + 0.3) continue;
                    if (!level.getBlockState(p.set(x + dx, from - i, z + dz)).isAir()) continue;
                    level.setBlock(p, t > 0.85 && (dx == 0 || dz == 0) ? vein : bruised, 2);
                }
            }
        }
        return true;
    }

    /** Stands the repeat on the island's skin at the column: a plate every third block of a post, 7 to 12 times. */
    static boolean repeatStack(WorldGenLevel level, int x, int z, RandomSource random) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (!isSkin(level.getBlockState(p.set(x, top - 1, z)))) return false;
        int plates = Mth.nextInt(random, 7, 12);
        if (top + plates * 3 + 1 >= level.getMaxBuildHeight()) return false;
        BlockState post = OutsideStone.BONE_BRICKS.get().defaultBlockState();
        BlockState tile = OutsideStone.REPEAT_TILE.get().defaultBlockState();
        for (int i = 0; i < plates * 3; i++) {
            int y = top + i;
            if (i % 3 == 2) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (level.getBlockState(p.set(x + dx, y, z + dz)).isAir()) level.setBlock(p, tile, 2);
                    }
                }
            } else if (level.getBlockState(p.set(x, y, z)).isAir()) {
                level.setBlock(p, post, 2);
            }
        }
        level.setBlock(p.set(x, top + plates * 3, z), OutsideStone.EYE_STONE.get().defaultBlockState(), 2);
        return true;
    }

    /** Sets one eye stone into the island's skin at the column. */
    static boolean loneEye(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (!isSkin(level.getBlockState(p.set(x, top - 1, z)))) return false;
        level.setBlock(p, OutsideStone.EYE_STONE.get().defaultBlockState(), 2);
        return true;
    }

    private static boolean isSkin(BlockState state) {
        return state.is(OutsideStone.BONE_STONE.get()) || state.is(OutsideStone.SLICK_STONE.get())
                || state.is(OutsideStone.BRUISED_STONE.get()) || state.is(OutsideStone.CYAN_VEIN.get());
    }
}
