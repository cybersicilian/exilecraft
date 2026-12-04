package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Carves a chunk's share of the overworld's streams, lakes and underground runs, and sets its rivers running. Placed once per chunk, last of the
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
        // Past the chunk on each side, so the seals know where the neighbours' water will be, the banks can slope down
        // to a stream just over the edge and the shores rise to a lake there.
        int r = Math.max(Banks.reach(planned.config()), Shores.REACH);
        Channel.Columns cols = planned.channel().paint(chunk.getMinBlockX() - r, chunk.getMinBlockZ() - r, 16 + 2 * r, 16 + 2 * r);
        int carved = cols.any() ? Carve.chunk(ctx.level(), chunk, cols, planned.config()) : 0;
        return carved + Rivers.chunk(ctx.level(), chunk, planned.channel(), cols) > 0;
    }
}
