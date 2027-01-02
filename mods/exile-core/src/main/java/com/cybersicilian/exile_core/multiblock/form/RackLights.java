package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Circuit;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Point;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** These contacts display connectivity. Only a committed stroke drives a mechanism.
 * No block ticker or saved permission. Edits retire a pending walk along with its circuit. */
final class RackLights {
    private record Walk(Circuit<FrameTool> circuit, Iterator<Point> cursor) {}
    private final ArrayDeque<Walk> routes=new ArrayDeque<>();
    private final LinkedHashSet<BlockPos> local=new LinkedHashSet<>();

    void mapped(Circuit<FrameTool> circuit,Iterator<Point> cursor) {
        if (cursor.hasNext()) routes.addLast(new Walk(circuit,cursor));
    }
    void local(BlockPos at) { local.add(at.immutable()); }
    void forget(BlockPos at) { local.remove(at); }

    void advance(ServerLevel level,int budget) {
        int direct=Math.min(local.size(),budget/2);
        for (int i=0;i<direct;i++) mark(level,local.removeFirst(),null);
        for (int i=direct;i<budget && !routes.isEmpty();i++) {
            var job=routes.removeFirst();
            if (!job.circuit.live()) continue;
            mark(level,RackGrid.pos(job.cursor.next()),job.circuit);
            if (job.cursor.hasNext()) routes.addLast(job);
        }
    }

    private static void mark(ServerLevel level,BlockPos at,Circuit<FrameTool> circuit) {
        if (!level.hasChunkAt(at)) return;
        var be=level.getBlockEntity(at);
        var point=RackGrid.point(at);
        boolean connected=circuit!=null && circuit.owner()!=null && circuit.path(point)!=null;
        if (be instanceof UpgradeLine.LineEntity line) {
            if (circuit!=null) line.signal(connected?1:0);
            return;
        }
        if (!(be instanceof FormedPartBlockEntity part) || part.isRemoved() || !part.fitted()) return;
        var rack=part.rack();
        for (var side:rack.faces()) {
            if (!(rack.module(side) instanceof FrameTool tool) || tool.grade().ordinal()<4) continue;
            boolean external=rack.annex() || tool.connector();
            if (external!=(circuit!=null)) continue;
            boolean on;
            if (tool.connector() && !rack.annex()) {
                on=connected && circuit.connected(point,side.get3DDataValue()) && RackFit.attached(level,part,side);
            } else if (tool.rack() || tool.connector()) {
                on=connected && rack.bracket()!=null && tool.grade().ordinal()<=rack.bracket().grade().ordinal();
            } else if (external) {
                var row=circuit.row(RackGrid.address(at,side));
                on=connected && row!=null && row.online() && row.tool().value()==tool;
            } else {
                on=RackFit.attached(level,part,side)
                        && RackFit.check(level,part.masterPos(),at,side,tool)==Fault.NONE;
            }
            rack.dial(side,!rack.enabled(side)?-1:on?1:0);
        }
    }
}
