package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import com.cybersicilian.exile_core.multiblock.service.ServiceYards;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Count each physical work position once, even when two installations overlap.
 * A survey is owned by the loaded host, never by an inventory or a saved order.
 * Once complete, normal batch sizing reads the set size without walking an annex.
 * A retired route withdraws that survey before a new batch can borrow its places. */
final class RackSeats {
    private final List<RackTree.Circuit<FrameTool>> circuits;
    private final Set<BlockPos> local;
    private final String assembly, key;
    private final ResourceLocation family;
    private final Set<BlockPos> seats;
    private int branch, cursor;

    RackSeats(RackGrid.View view,Set<BlockPos> local,ResourceLocation family,String assembly,String key) {
        circuits=List.copyOf(view.circuits);
        this.family=family;
        this.assembly=assembly;
        this.key=key;
        this.local=Set.copyOf(local);
        seats=new LinkedHashSet<>(local);
    }

    static void add(Set<BlockPos> seats,ServerLevel level,BlockPos owner,ResourceLocation family,String assembly,
                    String key,RackTree.Row<FrameTool> row) {
        var tool=row.tool().value();
        if (!row.online() || !tool.spec.yard() || !assembly.equals(tool.spec.rule())) return;
        var at=RackGrid.pos(row.face().at());
        var side=RackGrid.side(row.face());
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || !RackGrid.attached(level,owner,part,row)
                || RackFit.check(level,owner,at,side,tool)!=RackTree.Fault.NONE) return;
        var link=new ServiceLink(at.relative(side),owner,side,family);
        for (var cell:ServiceYards.completeAtFace(level,owner,family,at,side,assembly))
            if (cell.key().equals(key)) seats.add(cell.at(link));
    }

    boolean matches(RackGrid.View view,Set<BlockPos> direct,ResourceLocation host,String rule,String part) {
        return host.equals(family) && assembly.equals(rule) && key.equals(part) && local.equals(direct)
                && circuits.size()==view.circuits.size() && view.circuits.containsAll(circuits);
    }

    boolean pending() { return branch<circuits.size(); }

    /** Each step visits one already indexed address or advances past an empty branch. */
    boolean advance(ServerLevel level,BlockPos owner,int budget) {
        while (budget-->0 && pending()) {
            var connected=circuits.get(branch);
            if (!connected.live()) return false;
            var rows=connected.active();
            if (cursor<rows.size()) add(seats,level,owner,family,assembly,key,rows.get(cursor++));
            if (cursor>=rows.size()) {
                cursor=0;
                branch++;
            }
        }
        return pending();
    }

    Set<BlockPos> current() {
        if (pending() || circuits.stream().anyMatch(c->!c.live())) return local;
        return Collections.unmodifiableSet(seats);
    }
}
