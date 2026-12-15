package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaChannel;
import com.cybersicilian.exile_wilderness.geo.drainage.Reach;
import com.cybersicilian.exile_wilderness.geo.drainage.SpillPlan;
import com.cybersicilian.exile_wilderness.world.landform.StreamWorks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Carves a chunk's share of the overworld's streams, lakes and underground runs, sets its rivers running, and lays
 * its lava streams. Placed once per chunk, last of the
 * top-layer step in every overworld biome (data/exile_wilderness/neoforge/biome_modifier/drainage.json), so the land
 * it cuts is the land as everything else left it.
 */
public final class DrainageFeature extends Feature<NoneFeatureConfiguration> {
    public DrainageFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        ServerLevel server = ctx.level().getLevel();
        if (server.dimension() != Level.OVERWORLD) {
            return false;
        }
        Drainage.Planned planned = Drainage.plan(server);
        if (planned == null) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(ctx.origin());
        // Past the chunk on each side, so the seals know where the neighbours' water will be, a spill or a shore over
        // the edge is worked out the same on both sides, the valley's sides see water just over the edge, and the rims
        // rise to a lake there.
        int r = Math.max(Math.max(SpillPlan.REACH, Reach.BANK + 1), LakeShores.REACH);
        Channel.Columns cols = planned.channel().paint(chunk.getMinBlockX() - r, chunk.getMinBlockZ() - r, 16 + 2 * r, 16 + 2 * r);
        int carved = cols.any() ? Carve.chunk(ctx.level(), chunk, cols, planned.channel().plan()) : 0;
        carved += Rivers.chunk(ctx.level(), chunk, planned.channel(), cols);
        // Lava after the water, over the same box, so it keeps clear of every stream the water laid (LavaCarve).
        LavaChannel.Painted lava = planned.lava() == null ? null
                : planned.lava().paint(cols.x0, cols.z0, cols.w, cols.h);
        if (lava != null) {
            carved += LavaCarve.chunk(ctx.level(), chunk, lava, cols, planned.config(), planned.lava().plan().config());
        }
        // The stream works (#1671: beaver dams, cut banks) last, on the water just carved, so nothing carves over them.
        carved += StreamWorks.chunk(ctx.level(), chunk, planned.channel(), planned.courses());
        if (ctx.chunkGenerator() instanceof com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator generator
                && com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator.living(generator)) {
            carved += generator.finish(ctx.level(), chunk, cols);
        }
        return carved > 0;
    }
}
