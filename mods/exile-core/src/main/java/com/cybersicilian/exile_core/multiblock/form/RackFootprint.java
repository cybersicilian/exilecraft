package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Address;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Point;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import com.cybersicilian.exile_core.multiblock.service.ServiceYards;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Reverse index for machinery beyond a rack's immediate neighbours. Track the
 * authored cells, including holes in a partly built extension, without reading
 * their chunks. A repaired course can therefore become useful again. */
final class RackFootprint {
    private final Map<Address,Set<BlockPos>> tracked=new HashMap<>();
    private final Map<Long,Map<BlockPos,Set<Address>>> chunks=new HashMap<>();

    void survey(ServerLevel level,BlockPos host,Address face,FrameTool item) {
        if (!item.spec.yard() && !item.spec.bay()) return;
        var family=RackFit.extensionFamily(level,host);
        if (family==null || !item.spec.matches(family)) {
            remove(face);
            return;
        }
        var cells=new HashSet<BlockPos>();
        if (item.spec.yard()) {
            var side=RackGrid.side(face);
            ServiceYards.footprint(new ServiceLink(RackGrid.pos(face.at()).relative(side),host,side,family),
                    item.spec.rule(),cells::add);
        } else {
            var machine=level.getBlockEntity(host) instanceof FormedMachine m?m:null;
            var front=machine!=null?Direction.from2DDataValue(machine.rotation())
                    :level.getBlockState(host).getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.SOUTH);
            Bays.footprint(host,front,machine!=null?machine.definition():family,item.spec.rule(),cells::add);
        }
        replace(face,cells);
    }

    void replace(Address face,Set<BlockPos> cells) {
        if (cells.equals(tracked.get(face))) return;
        remove(face);
        if (cells.isEmpty()) return;
        tracked.put(face,Set.copyOf(cells));
        for (var cell:cells) chunks.computeIfAbsent(ChunkPos.asLong(cell),k->new HashMap<>())
                .computeIfAbsent(cell.immutable(),k->new HashSet<>()).add(face);
    }

    void remove(Address face) {
        var cells=tracked.remove(face);
        if (cells==null) return;
        for (var cell:cells) {
            long key=ChunkPos.asLong(cell);
            var chunk=chunks.get(key);
            var faces=chunk.get(cell);
            faces.remove(face);
            if (faces.isEmpty()) chunk.remove(cell);
            if (chunk.isEmpty()) chunks.remove(key);
        }
    }

    void touched(BlockPos cell,Consumer<Point> invalidate) {
        var chunk=chunks.get(ChunkPos.asLong(cell));
        if (chunk==null) return;
        var faces=chunk.get(cell);
        if (faces!=null) for (var face:faces) invalidate.accept(face.at());
    }

    void boundary(ChunkPos edge,Consumer<Point> invalidate) {
        var chunk=chunks.get(edge.toLong());
        if (chunk==null) return;
        var nodes=new HashSet<Point>();
        for (var faces:chunk.values()) for (var face:faces) nodes.add(face.at());
        nodes.forEach(invalidate);
    }
}
