package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * Structure builders tie down woodpiles and log bundles with a plain rail. Any structure piece, from any mod, that
 * lays a flat straight rail on a log (#minecraft:logs: logs, wood and their stripped forms) gets a log strap there
 * instead, so rails turn up where a track runs and not on every woodpile. Rails on anything else stay rails.
 */
public final class LogStraps {
    private LogStraps() {
    }

    /** The piece's processed blocks with rails-on-logs swapped for straps; the same list when it has none. */
    public static List<StructureBlockInfo> strap(List<StructureBlockInfo> infos) {
        if (infos.stream().noneMatch(i -> i.state().is(Blocks.RAIL))) {
            return infos;
        }
        Map<BlockPos, BlockState> at = new HashMap<>(infos.size() * 2);
        for (StructureBlockInfo i : infos) {
            at.put(i.pos(), i.state());
        }
        List<StructureBlockInfo> out = new ArrayList<>(infos.size());
        boolean changed = false;
        for (StructureBlockInfo i : infos) {
            BlockState strap = strapFor(i, at);
            out.add(strap == null ? i : new StructureBlockInfo(i.pos(), strap, null));
            changed |= strap != null;
        }
        return changed ? out : infos;
    }

    private static BlockState strapFor(StructureBlockInfo info, Map<BlockPos, BlockState> at) {
        if (!info.state().is(Blocks.RAIL)) {
            return null;
        }
        BlockState below = at.get(info.pos().below());
        if (below == null || !below.is(BlockTags.LOGS)) {
            return null;
        }
        return WildBlocks.LOG_STRAP.get().fromRail(info.state().getValue(RailBlock.SHAPE));
    }
}
