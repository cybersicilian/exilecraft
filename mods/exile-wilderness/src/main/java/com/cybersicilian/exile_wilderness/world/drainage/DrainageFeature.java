package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Carves a chunk's share of the overworld's streams, lakes and underground runs. Placed once per chunk, last of the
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
        // One block past the chunk on each side, so the seals know where the neighbours' water will be.
        Channel.Columns cols = planned.channel().paint(chunk.getMinBlockX() - 1, chunk.getMinBlockZ() - 1, 18, 18);
        return cols.any() && Carve.chunk(ctx.level(), chunk, cols, planned.config()) > 0;
    }
}
