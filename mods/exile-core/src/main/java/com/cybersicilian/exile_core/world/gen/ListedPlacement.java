package com.cybersicilian.exile_core.world.gen;

import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;

/**
 * A structure placement that can name its start chunks outright (a landmark's guaranteed spots), so a chart of where
 * structures stand can read them without a locate, which plans each candidate start in full.
 */
public interface ListedPlacement {
    List<ChunkPos> listed(ChunkGeneratorStructureState state);
}
