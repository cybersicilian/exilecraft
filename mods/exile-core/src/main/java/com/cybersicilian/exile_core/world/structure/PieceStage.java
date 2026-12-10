package com.cybersicilian.exile_core.world.structure;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * One pass over each structure piece placed into a world ({@link PieceStages}): Exile Core's structure rewrites, Exile
 * Wilderness's decor motifs. A stage keeps no state between calls (world generation places pieces from many threads).
 */
public interface PieceStage {
    /**
     * Whether the stage has anything to do in the piece as the stages before it left it (template facing). Cheap: it
     * is asked of every piece, and a piece no stage wants is placed without building a {@link PieceView}.
     */
    boolean wants(List<StructureBlockInfo> infos);

    /**
     * Reads and rewrites the piece. A stage that fails catches its own error, logs it and calls
     * {@link PieceView#discard()}: its writes are dropped and the piece goes on as the stages before left it.
     */
    void apply(PieceView view);
}
