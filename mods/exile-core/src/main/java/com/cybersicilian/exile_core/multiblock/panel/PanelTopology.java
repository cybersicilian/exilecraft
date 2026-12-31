package com.cybersicilian.exile_core.multiblock.panel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class PanelTopology {
    private PanelTopology() {}
    static List<List<BlockPos>> groups(Map<BlockPos,Direction> cells) {
        var remaining=new HashMap<>(cells);
        var groups=new ArrayList<List<BlockPos>>();
        var queue=new ArrayDeque<BlockPos>();
        for (var start:cells.keySet().stream().sorted().toList()) {
            Direction face=remaining.remove(start);
            if (face==null) continue;
            var group=new ArrayList<BlockPos>();
            queue.add(start);
            while (!queue.isEmpty()) {
                var p=queue.remove();
                group.add(p);
                for (var d:List.of(Direction.UP,Direction.DOWN,face.getClockWise(),face.getCounterClockWise())) {
                    var q=p.relative(d);
                    if (remaining.remove(q,face)) queue.add(q);
                }
            }
            group.sort(order(face));
            groups.add(List.copyOf(group));
        }
        return List.copyOf(groups);
    }

    static Comparator<BlockPos> order(Direction face) {
        return Comparator.comparingInt((BlockPos p) -> p.getY()).reversed().thenComparingInt(p ->
                    p.getX()*face.getCounterClockWise().getStepX()+p.getZ()*face.getCounterClockWise().getStepZ());
    }
}
