package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.world.sky.SkyWiring;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * A landmark sited on a mountain's summit instead of on its chunk's best ground (a landmark structure's "summit"
 * field). The chunk that owns a summit of the land's broad shape ({@link SummitSearch} over the lifted offset,
 * {@link SkyWiring#ground}) takes it, and the landmark stands on the real top block near it, crags and all.
 *
 * <p>min_height: the real top must reach it (320 puts it above the cloud sea). prominence: nothing on the broad shape
 * stands higher within this many blocks, so a ridge's bump is no peak. min_breadth: the share of columns within 12
 * blocks whose top is no more than 3 below the summit's (the Gale Orrery's test for a peak that can hold it, with a
 * plinth's height to spare); 0 takes any summit.
 */
public record SummitSite(int minHeight, int prominence, float minBreadth) {
    public static final Codec<SummitSite> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("min_height").forGetter(SummitSite::minHeight),
            Codec.intRange(0, 256).optionalFieldOf("prominence", 96).forGetter(SummitSite::prominence),
            Codec.floatRange(0, 1).optionalFieldOf("min_breadth", 0f).forGetter(SummitSite::minBreadth)
    ).apply(i, SummitSite::new));

    /** How far under min_height the broad shape may stay: crags stand over it ({@link SkyWiring#CRAGS} at most). */
    static final int CRAG_ALLOWANCE = 64;
    /** How far from the broad summit the real top may stand. */
    static final int REACH = 12;
    /** The Gale Orrery's summit test: columns within this radius ... */
    public static final int BREADTH_RADIUS = 12;
    /** ... standing no more than this far below the top. */
    public static final int BREADTH_DROP = 3;

    /** A summit found: the broad summit (it names the peak) and the real top block (the landmark stands on it). */
    public record Found(SummitSearch.Summit broad, SummitSearch.Top top) {
    }

    /** The summit this chunk owns, or null. Reads the generator's heights only once the broad shape has one. */
    public Found find(ChunkPos chunk, ChunkGenerator generator, LevelHeightAccessor height, RandomState noise) {
        SummitSearch.Summit broad = SummitSearch.in(chunk.getMinBlockX(), chunk.getMinBlockZ(), SkyWiring::ground,
                minHeight - CRAG_ALLOWANCE, prominence);
        if (broad == null) {
            return null;
        }
        SummitSearch.Heights heights = (x, z) -> generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, noise);
        SummitSearch.Top top = SummitSearch.highest(broad.x(), broad.z(), REACH, heights);
        if (top.y() < minHeight) {
            return null;
        }
        if (minBreadth > 0
                && SummitSearch.breadth(top.x(), top.z(), top.y(), BREADTH_RADIUS, BREADTH_DROP, heights) < minBreadth) {
            return null;
        }
        return new Found(broad, top);
    }

    /**
     * The summit's own name from the geography under it: the region's named peak when a climb from that peak's spot
     * ends on this summit, else a peak name of its own in the region's voice. Null when the voices have no peak form.
     */
    public static String name(Geography g, SummitSearch.Summit broad) {
        Region region = g.regionAt(broad.x(), broad.z());
        Region.Peak peak = region.peak();
        if (peak != null) {
            SummitSearch.Summit from = SummitSearch.climb(peak.x(), peak.z(), SkyWiring::ground);
            if (from.x() >> 4 == broad.x() >> 4 && from.z() >> 4 == broad.z() >> 4) {
                return peak.name();
            }
        }
        return g.siteName("peak", broad.x(), broad.z(), region);
    }
}
