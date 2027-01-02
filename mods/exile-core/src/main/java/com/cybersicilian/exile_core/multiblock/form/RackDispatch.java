package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * Additional physical stations can subscribe to an existing production program.
 * A panel controls its own number of distinct programs. A station has exactly
 * one live address, one stroke per cycle, an optional pinned program and its own
 * priority. Carry the cursor across deadlines so a deep annex never hits a hard
 * count limit. Only completed strokes debit an order, stock, gas or energy.
 */
final class RackDispatch {
    private RackDispatch() {}
    static final String KEY="rack_dispatch";

    static int heads(RackGrid.View view) {
        int total=0;
        for (int p=0;p<=3;p++) total+=view.count(p+1);
        return total;
    }

    static int start(FormedMasterBlockEntity master,StockLine line,int controllerLimit) {
        return start(master,line,controllerLimit,false);
    }

    static int start(FormedMasterBlockEntity master,StockLine line,int controllerLimit,boolean freeRun) {
        if (!(master.level() instanceof ServerLevel level)) return controllerLimit;
        var view=RackGrid.view(level,master.controllerPos());
        int heads=heads(view);
        if (heads==0) return SawStations.mill(master)?1:controllerLimit;
        int fixed=Math.max(1,com.cybersicilian.exile_core.multiblock.panel.MachinePanels.legacy(master).stats().jobs());
        int ordinary=SawStations.mill(master)?1:Math.min(fixed,controllerLimit);
        // The panel may select fewer channels than are actually fitted. A
        // one-channel hold must not silently engage spare equipment.
        if (controllerLimit<=1) return ordinary;
        long now=level.getGameTime();
        var job=master.data().getCompound(KEY);
        int period=Math.max(1,line.period());
        job.putBoolean("free_run",freeRun);
        job.putInt("paid_heads",SawStations.stone(master)?Math.max(0,controllerLimit-1):Integer.MAX_VALUE);
        job.putLong("start",now);
        job.putLong("until",now+period);
        for (int p=0;p<=3;p++) job.putInt("left"+p,view.count(p+1));
        master.data().put(KEY,job);
        master.setChanged();
        RackGrid.schedule(master);
        return ordinary;
    }

    static void restore(FormedMasterBlockEntity master) {
        if (master.data().contains(KEY) && master.level() instanceof ServerLevel level
                && master.data().getCompound(KEY).getLong("until")>level.getGameTime()) RackGrid.schedule(master);
    }

    interface Stroke {
        QueuedProcessor.Pass run(int channel,RackTree.Row<FrameTool> head);
    }

    /** Stops on an old or disconnected route. The order and inventory remain in
     * the original controller and will be read afresh at the next deadline. */
    static boolean work(FormedMasterBlockEntity master,Stroke stroke,int budget) {
        var level=(ServerLevel)master.level();
        long now=level.getGameTime();
        var job=master.data().getCompound(KEY);
        long until=job.getLong("until");
        boolean stone=SawStations.stone(master);
        if (stone && job.getInt("paid_heads")<=0) return false;
        if (SawStations.mill(master) && (!PanelControl.modular(master)
                || PanelControl.jobs(master,com.cybersicilian.exile_core.multiblock.panel.MachinePanels.upgrades(master).stats().jobs())<=1)) {
            job.putLong("until",now);
            master.setChanged();
            return false;
        }
        if (now>=until || now<job.getLong("start")) return false;
        var view=RackGrid.view(level,master.controllerPos());
        for (int priority=3;priority>=0;priority--) {
            int count=view.count(priority+1);
            int left=Math.min(count,job.getInt("left"+priority));
            if (left<=0) continue;
            int cursor=Math.floorMod(job.getInt("cursor"+priority),count);
            while (left>0 && budget>0) {
                var row=view.worker(priority,cursor);
                cursor=(cursor+1)%count;
                left--;
                budget--;
                if (row==null || !row.online()) continue;
                var at=RackGrid.pos(row.face().at());
                var side=RackGrid.side(row.face());
                if (!level.hasChunkAt(at) || !level.shouldTickBlocksAt(at)
                        || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                        || part.isRemoved() || !part.fitted()) continue;
                var rack=part.rack();
                var tool=row.tool().value();
                if (!rack.enabled(side) || rack.module(side)!=tool || !rack.ready(side,job.getLong("start"))
                        || RackFit.check(level,master.controllerPos(),at,side,tool)!=RackTree.Fault.NONE) continue;
                if (SawStations.mill(master)) {
                    var status=SawStations.inspect(master,level,row);
                    if (status!=com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.READY) {
                        RackGrid.report(level,row.face(),status);
                        continue;
                    }
                }
                var pass=stroke.run(rack.channel(side),row);
                RackGrid.report(level,row.face(),pass.status());
                if (pass.units()>0) {
                    rack.stroke(side,until,pass.units());
                    if (stone) {
                        job.putInt("paid_heads",job.getInt("paid_heads")-1);
                        if (job.getInt("paid_heads")==0) break;
                    }
                }
            }
            job.putInt("cursor"+priority,cursor);
            job.putInt("left"+priority,left);
            master.setChanged();
            if (stone && job.getInt("paid_heads")==0) return false;
            if (left>0) return true;
        }
        return false;
    }
}
