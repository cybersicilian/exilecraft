package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_core.world.WaterPlan;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Where on the ground a surface settlement stands (#2752, docs/worldgen.md § Settlement pattern, "Sited for a reason").
 * The cavern site's three needs ({@link CavernSite}) read on open ground, scored and picked the same way, with the
 * same {@link CavernSite.Score}, {@link CavernSite.Pick}, spots and needs: <b>water</b> (a stream, river, lake or the
 * sea's shore within {@link #RING} blocks), a <b>crossing</b> (a stream to ford, a river narrow enough to bridge, or a
 * pass: level ground two ways through and high ground on two sides) and <b>shelter</b> (a ruin nearby: any structure
 * set in {@link Settings#shelterFrom}, read by {@link CavernSite#near}). A steading needs one, a hamlet two, a hub all
 * three and always the ruin. The spot itself must be dry land. The scoring reads a {@link Land}, so it runs on
 * generation noise (with the drainage plan's water, {@link WaterPlan}) or on a test's own ground.
 */
public final class SurfaceSite {
    /** Water this far from the spot counts, and the crossing is read on a ring this far out. */
    static final int RING = 20, SPOKES = 12;
    /** Ring ground within this many blocks of the spot's is a way through; this many higher is a height. */
    static final int STEP = 3, RISE = 8;
    /** Two ways through between two heights make a pass. */
    static final int PASS = 2;

    /** What stands on a column: nothing, a dry shore (a beach, a river or sea biome's dry edge), or water. */
    enum Water {
        NONE, SHORE, STREAM, RIVER, LAKE, SEA;

        boolean dry() {
            return this == NONE || this == SHORE;
        }
    }

    /** A column as the site reads it: the top of its ground (under any water) and what stands there. */
    record Column(int top, Water water) {
    }

    /** The ground as the site reads it. */
    @FunctionalInterface
    public interface Land {
        Column at(int x, int z);
    }

    /** A surface structure's site settings: the ruin sets that shelter it and how near one must be, in chunks. */
    public record Settings(List<ResourceLocation> shelterFrom, int shelterChunks) {
        public static final Settings DEFAULT = new Settings(List.of(), CavernSite.SHELTER_CHUNKS);
        public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.listOf().optionalFieldOf("shelter_from", List.of()).forGetter(Settings::shelterFrom),
                Codec.INT.optionalFieldOf("shelter_chunks", CavernSite.SHELTER_CHUNKS).forGetter(Settings::shelterChunks)
        ).apply(i, Settings::new));
    }

    private SurfaceSite() {
    }

    /** The best dry spot round ({@code x}, {@code z}) meeting enough needs, or empty; ties go to the nearer, as in caverns. */
    static Optional<CavernSite.Pick> choose(Land land, int x, int z, Settlements.Size size, boolean shelter) {
        CavernSite.Pick best = null;
        for (int[] d : CavernSite.SPOTS) {
            int sx = x + d[0], sz = z + d[1];
            Column here = land.at(sx, sz);
            if (here.water() != Water.NONE) continue;
            CavernSite.Score s = score(land, sx, sz, shelter);
            if (s.enough(size) && (best == null || s.count() > best.score().count())) best = new CavernSite.Pick(sx, sz, here.top() + 1, s);
        }
        return Optional.ofNullable(best);
    }

    static CavernSite.Score score(Land land, int x, int z, boolean shelter) {
        int top = land.at(x, z).top();
        int[] level = new int[SPOKES], high = new int[SPOKES];
        boolean water = false, ford = false;
        for (int[] d : new int[][]{{RING / 2, 0}, {-RING / 2, 0}, {0, RING / 2}, {0, -RING / 2}}) {
            Water w = land.at(x + d[0], z + d[1]).water();
            water |= w != Water.NONE;
            ford |= w == Water.STREAM;
        }
        for (int i = 0; i < SPOKES; i++) {
            double a = 2 * Math.PI * i / SPOKES, cos = Math.cos(a), sin = Math.sin(a);
            Column c = land.at(x + (int) Math.round(cos * RING), z + (int) Math.round(sin * RING));
            water |= c.water() != Water.NONE;
            if (c.water() == Water.STREAM) ford = true;
            // A river is narrows where dry ground comes back as far again beyond it: a bridge's span.
            if (c.water() == Water.RIVER) ford |= land.at(x + (int) Math.round(cos * RING * 2), z + (int) Math.round(sin * RING * 2)).water().dry();
            if (!c.water().dry()) continue;
            level[i] = Math.abs(c.top() - top) <= STEP ? 1 : 0;
            high[i] = c.top() - top >= RISE ? 1 : 0;
        }
        return new CavernSite.Score(water, ford || pass(level, high), shelter);
    }

    /** Level ground at least two ways out and high ground on at least two sides between them: a pass or a defile. */
    static boolean pass(int[] level, int[] high) {
        return CavernSite.passages(level) >= PASS && CavernSite.passages(high) >= PASS;
    }

    /**
     * The ground as generation noise lays it (before the drainage plan paints its water, and before features), one
     * column read per spot and kept; a dry column the plan holds water on reads as that water.
     */
    static Land noise(ChunkGenerator gen, LevelHeightAccessor height, RandomState noise, BiomeSource biomes) {
        Map<Long, Column> columns = new HashMap<>();
        return (x, z) -> columns.computeIfAbsent(ChunkPos.asLong(x, z), k -> read(gen, height, noise, biomes, x, z));
    }

    private static Column read(ChunkGenerator gen, LevelHeightAccessor height, RandomState noise, BiomeSource biomes, int x, int z) {
        NoiseColumn col = gen.getBaseColumn(x, z, height, noise);
        boolean wet = false;
        int top = height.getMinBuildHeight();
        for (int y = height.getMaxBuildHeight() - 1; y >= height.getMinBuildHeight(); y--) {
            BlockState s = col.getBlock(y);
            if (s.isAir()) continue;
            if (s.getFluidState().is(FluidTags.WATER)) {
                wet = true;
                continue;
            }
            top = y;
            break;
        }
        Holder<Biome> b = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(top), QuartPos.fromBlock(z), noise.sampler());
        boolean sea = b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_BEACH), river = b.is(BiomeTags.IS_RIVER);
        if (wet) return new Column(top, sea ? Water.SEA : river ? Water.RIVER : Water.LAKE);
        if (sea || river) return new Column(top, Water.SHORE);
        return new Column(top, switch (WaterPlan.at(x, z)) {
            case STREAM -> Water.STREAM;
            case RIVER -> Water.RIVER;
            case LAKE -> Water.LAKE;
            default -> Water.NONE;
        });
    }
}
