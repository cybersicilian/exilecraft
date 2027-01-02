package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Fan out committed machine motion without issuing extra production events.
 * Rotation is sampled by face, not by nominal speed. Electrical consumption is
 * reported only by the handlers which actually own a measured debit. */
final class DrivePulses {
    private record Pulse(long at,int first,int left) {}
    private final LinkedHashMap<BlockPos,Pulse> work=new LinkedHashMap<>();
    private final java.util.Map<BlockPos,Integer> offsets=new java.util.HashMap<>();

    void signal(BlockPos root,long now) {
        work.putIfAbsent(root.immutable(),new Pulse(now,offsets.getOrDefault(root,0),-1));
    }
    void forget(BlockPos root) {
        work.remove(root);
        offsets.remove(root);
    }

    void advance(ServerLevel level,int budget) {
        long now=level.getGameTime();
        int hosts=Math.min(8,work.size());
        for (int i=0;i<hosts && budget>0;i++) {
            var event=work.pollFirstEntry();
            if (event==null) break;
            var root=event.getKey();
            var pulse=event.getValue();
            if (!level.hasChunkAt(root) || !level.shouldTickBlocksAt(root)
                    || now<pulse.at || now-pulse.at>=16) continue;
            var view=RackGrid.view(level,root);
            int size=view.size();
            if (size==0) continue;
            int cursor=Math.floorMod(pulse.first,size);
            int left=pulse.left<0?size:Math.min(size,pulse.left);
            int share=Math.min(left,budget/(hosts-i));
            for (int j=0;j<share;j++) {
                var row=view.row(cursor);
                cursor=(cursor+1)%size;
                if (row==null || !row.online()) continue;
                var item=row.tool().value();
                // Feed heads have their own independent, successful stroke event.
                // A working neighbour must never lend motion to an idle program.
                if (!item.movable() || item.spec.kind().equals("processing") || item.spec.bay()) continue;
                var at=RackGrid.pos(row.face().at());
                var side=RackGrid.side(row.face());
                if (!level.hasChunkAt(at) || !level.shouldTickBlocksAt(at)
                        || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                        || !RackGrid.attached(level,root,part,row)
                        || RackFit.check(level,root,at,side,item)!=Fault.NONE) continue;
                RackGrid.report(level,row.face(),Status.READY);
                RackGrid.paid(level,row,Double.NaN);
            }
            budget-=share;
            offsets.put(root,cursor);
            if (left>share) work.put(root,new Pulse(pulse.at,cursor,left-share));
        }
    }
}
