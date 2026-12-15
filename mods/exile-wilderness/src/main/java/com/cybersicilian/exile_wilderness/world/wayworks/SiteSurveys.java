package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.world.gen.BaseHeights;
import com.cybersicilian.exile_wilderness.world.landmark.SiteSearch;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

/** Map, locate and placement use the same answer. Cache the ground only.
 * Titles, history, pieces and biome acceptance belong to the actual start. */
public final class SiteSurveys {
    private record Key(BaseHeights terrain, long range, long chunk, int reach, int wet, int slope, boolean city) {}
    private final ConcurrentHashMap<Key,Optional<SiteSearch.Site>> results = new ConcurrentHashMap<>();

    public static SiteSearch.Site landmark(GenerationContext ctx, int reach, int wet, int slope) {
        return lookup(ctx,reach,wet,slope,false,() -> SiteSearch.find(ctx.chunkPos().getMiddleBlockX(),
                ctx.chunkPos().getMiddleBlockZ(),wet,slope,reach,new SiteSearch.Ground() {
                    public int floor(int x,int z) { return height(ctx,x,z,Heightmap.Types.OCEAN_FLOOR_WG); }
                    public int surface(int x,int z) { return height(ctx,x,z,Heightmap.Types.WORLD_SURFACE_WG); }
                }));
    }

    public static SiteSearch.Site capital(GenerationContext ctx, int reach, Supplier<SiteSearch.Site> survey) {
        return lookup(ctx,reach,0,0,true,survey);
    }

    private static int height(GenerationContext ctx, int x, int z, Heightmap.Types map) {
        return ctx.chunkGenerator().getFirstOccupiedHeight(x,z,map,ctx.heightAccessor(),ctx.randomState());
    }

    private static SiteSearch.Site lookup(GenerationContext ctx,int reach,int wet,int slope,boolean city,
                                           Supplier<SiteSearch.Site> survey) {
        SitePads pads = WayworksGenerator.pads(ctx.chunkGenerator());
        if (pads==null) return survey.get();
        var cache = pads.surveys.results;
        var key = new Key(BaseHeights.of(ctx.randomState()),BaseHeights.range(ctx.heightAccessor()),
                ctx.chunkPos().toLong(),reach,wet,slope,city);
        var known = cache.get(key);
        if (known!=null) return known.orElse(null);
        // Do noisy work outside the map lock. Concurrent misses are safe.
        var chosen = survey.get();
        if (cache.size()>=8192) cache.clear();
        cache.putIfAbsent(key,Optional.ofNullable(chosen));
        return chosen;
    }
}
