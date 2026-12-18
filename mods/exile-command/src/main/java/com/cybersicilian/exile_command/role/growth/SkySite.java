package com.cybersicilian.exile_command.role.growth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Where in the sky a sky settlement stands (#3589, docs/sky-cities.md § The site). It has no ground to score: it
 * raises its own isles ({@link SkyCluster}, a {@link SkyIsle} per building). So the site is only a clear piece of sky:
 *
 * <ul>
 *   <li><b>Clear of the wild islands.</b> The spots round the placement point (every 16 blocks out to {@code reach})
 *   are measured against where the island sets in {@code clear_of} may start (read from their random spreads by the
 *   seed alone, as {@link SiteScore#near} reads them, so it errs toward keeping away), and the spot furthest from
 *   all of them is taken when it is at least {@code clear_blocks} off; ties go to the nearer ({@link #spot}).</li>
 *   <li><b>Clear of the ground.</b> The isle's level is drawn between {@code min_level} and {@code max_level}, then
 *   raised until its underside is {@code clearance} over the highest ground under it; past {@code max_level} (a peak
 *   in the way) the start gives up ({@link #floor}).</li>
 * </ul>
 */
public final class SkySite {
    /** The spots tried are this far apart. */
    static final int STEP = 16;

    /** The dock's and the bridges' timber: the deck, its half steps, the rails and the mooring mast. */
    public record Dock(BlockState planks, BlockState slab, BlockState fence, BlockState post) {
        public static final Dock DEFAULT = new Dock(Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.SPRUCE_SLAB.defaultBlockState(),
                Blocks.SPRUCE_FENCE.defaultBlockState(), Blocks.SPRUCE_LOG.defaultBlockState());
        public static final Codec<Dock> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.optionalFieldOf("planks", DEFAULT.planks).forGetter(Dock::planks),
                BlockState.CODEC.optionalFieldOf("slab", DEFAULT.slab).forGetter(Dock::slab),
                BlockState.CODEC.optionalFieldOf("fence", DEFAULT.fence).forGetter(Dock::fence),
                BlockState.CODEC.optionalFieldOf("post", DEFAULT.post).forGetter(Dock::post)
        ).apply(i, Dock::new));
    }

    /** What the isle is made of: its top block, the soil under it, and the rock's bands from the top down, repeating. */
    public record Palette(BlockState top, BlockState filler, List<BlockState> strata) {
        public static final Palette DEFAULT = new Palette(Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
                List.of(Blocks.STONE.defaultBlockState()));
        public static final Codec<Palette> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.optionalFieldOf("top", DEFAULT.top).forGetter(Palette::top),
                BlockState.CODEC.optionalFieldOf("filler", DEFAULT.filler).forGetter(Palette::filler),
                BlockState.CODEC.listOf(1, 16).optionalFieldOf("strata", DEFAULT.strata).forGetter(Palette::strata)
        ).apply(i, Palette::new));
    }

    /**
     * A sky structure's site settings. {@code radius} is the least the hall's isle reaches each way (room to grow) and
     * {@code margin} the open ground every isle keeps round its building; {@code depth} is the most an isle's
     * underside hangs under its middle. {@code biome} is painted over it where the dimension paints (the Welkin: a Sky Isle, so
     * it is not the snow of the peaks). {@code styles} are the building styles its people build in, one drawn per town
     * ({@link #styles}); {@code gardens} is how many isles without a building a town gets.
     */
    public record Settings(int minLevel, int maxLevel, int clearance, int radius, int margin, int depth, int reach,
                           List<ResourceLocation> clearOf, int clearBlocks, Optional<Holder<Biome>> biome, List<String> styles,
                           int gardens, Palette palette, Dock dock) {
        public static final Settings DEFAULT = new Settings(380, 520, 16, 40, 12, 18, 64, List.of(), 128, Optional.empty(),
                List.of(), 0, Palette.DEFAULT, Dock.DEFAULT);
        public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("min_level", DEFAULT.minLevel).forGetter(Settings::minLevel),
                Codec.INT.optionalFieldOf("max_level", DEFAULT.maxLevel).forGetter(Settings::maxLevel),
                Codec.intRange(0, 256).optionalFieldOf("clearance", DEFAULT.clearance).forGetter(Settings::clearance),
                Codec.intRange(8, 160).optionalFieldOf("radius", DEFAULT.radius).forGetter(Settings::radius),
                Codec.intRange(0, 64).optionalFieldOf("margin", DEFAULT.margin).forGetter(Settings::margin),
                Codec.intRange(1, 96).optionalFieldOf("depth", DEFAULT.depth).forGetter(Settings::depth),
                Codec.intRange(0, 256).optionalFieldOf("reach", DEFAULT.reach).forGetter(Settings::reach),
                ResourceLocation.CODEC.listOf().optionalFieldOf("clear_of", List.of()).forGetter(Settings::clearOf),
                Codec.intRange(0, 1024).optionalFieldOf("clear_blocks", DEFAULT.clearBlocks).forGetter(Settings::clearBlocks),
                Biome.CODEC.optionalFieldOf("biome").forGetter(Settings::biome),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Settings::styles),
                Codec.intRange(0, 8).optionalFieldOf("gardens", 0).forGetter(Settings::gardens),
                Palette.CODEC.optionalFieldOf("palette", Palette.DEFAULT).forGetter(Settings::palette),
                Dock.CODEC.optionalFieldOf("dock", Dock.DEFAULT).forGetter(Settings::dock)
        ).apply(i, Settings::new));
    }

    private SkySite() {
    }

    /**
     * A town's own order of the building styles: the list turned to start at the style its seed draws, so the sky's
     * towns are not all of the first style ({@link Blueprints#layoutFor} keeps to the first the pack has).
     */
    static List<String> styles(List<String> styles, long seed) {
        if (styles.size() < 2) return styles;
        int first = (int) Math.floorMod(seed * 0x9E3779B97F4A7C15L >>> 40, (long) styles.size());
        List<String> out = new java.util.ArrayList<>(styles.subList(first, styles.size()));
        out.addAll(styles.subList(0, first));
        return out;
    }

    /**
     * The spot within {@code reach} of ({@code x}, {@code z}) furthest from every one of {@code islands} ({x, z}
     * each), when that is at least {@code clear} blocks; ties go to the spot nearer the middle. With no islands near,
     * the middle itself.
     */
    static Optional<int[]> spot(int x, int z, int reach, int clear, List<int[]> islands) {
        int[] best = null;
        long bestFar = -1, bestNear = Long.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx += STEP) {
            for (int dz = -reach; dz <= reach; dz += STEP) {
                long far = Long.MAX_VALUE;
                for (int[] i : islands) {
                    long ix = i[0] - (x + dx), iz = i[1] - (z + dz);
                    far = Math.min(far, ix * ix + iz * iz);
                }
                long near = (long) dx * dx + (long) dz * dz;
                if (far > bestFar || far == bestFar && near < bestNear) {
                    best = new int[] {x + dx, z + dz};
                    bestFar = far;
                    bestNear = near;
                }
            }
        }
        return best != null && bestFar >= (long) clear * clear ? Optional.of(best) : Optional.empty();
    }

    /**
     * Where these structure sets may start a structure within {@code blocks} of the start's chunk, each the middle
     * of its chunk: read from the sets' random spreads by the seed alone (no chunk is generated), so a start that the
     * structure's own ground checks would refuse is still kept away from. Sets that are not random spreads, or not
     * installed, are passed over.
     */
    static List<int[]> starts(Structure.GenerationContext ctx, List<ResourceLocation> sets, int blocks) {
        List<int[]> out = new ArrayList<>();
        if (sets.isEmpty()) return out;
        var registry = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        ChunkPos c = ctx.chunkPos();
        int chunks = (blocks + 15) / 16 + 1;
        for (ResourceLocation id : sets) {
            StructureSet set = registry.get(id);
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement p) || p.spacing() <= 0) continue;
            int s = p.spacing();
            for (int rx = Math.floorDiv(c.x - chunks, s); rx <= Math.floorDiv(c.x + chunks, s); rx++) {
                for (int rz = Math.floorDiv(c.z - chunks, s); rz <= Math.floorDiv(c.z + chunks, s); rz++) {
                    ChunkPos at = p.getPotentialStructureChunk(ctx.seed(), rx * s, rz * s);
                    if (p.applyAdditionalChunkRestrictions(at.x, at.z, ctx.seed())) out.add(new int[] {at.getMiddleBlockX(), at.getMiddleBlockZ()});
                }
            }
        }
        return out;
    }

    /**
     * The isle's floor (the first open block over its top) at ({@code x}, {@code z}): a level drawn from the seed in
     * the settings' band, raised until the underside ({@code deepest} under the top) clears the highest ground under
     * the isle by {@code clearance}; empty when that passes {@code max_level}. {@code ground} gives a column's highest
     * block; it is read at the middle and on a ring three fifths of the way out to the reach.
     */
    static OptionalInt floor(Settings s, long seed, int x, int z, int reachBlocks, int deepest, IntBinaryOperator ground) {
        return floor(s.minLevel(), s.maxLevel(), s.clearance(), seed, x, z, reachBlocks, deepest, ground);
    }

    /** {@link #floor(Settings, long, int, int, int, int, IntBinaryOperator)} by its three settings (no game class: its test's way in). */
    static OptionalInt floor(int minLevel, int maxLevel, int clearance, long seed, int x, int z, int reachBlocks, int deepest,
                             IntBinaryOperator ground) {
        int high = ground.applyAsInt(x, z);
        for (int i = 0; i < 8; i++) {   // one ring: a column's height is a whole noise column, and a search reads many starts
            double a = Math.PI * i / 4;
            int r = reachBlocks * 3 / 5;
            high = Math.max(high, ground.applyAsInt(x + (int) Math.round(Math.cos(a) * r), z + (int) Math.round(Math.sin(a) * r)));
        }
        int span = Math.max(1, maxLevel - minLevel + 1);
        int level = minLevel + new SplittableRandom(seed ^ 0x3589L).nextInt(span);
        level = Math.max(level, high + 1 + deepest + clearance);
        return level > maxLevel ? OptionalInt.empty() : OptionalInt.of(level);
    }
}
