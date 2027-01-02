package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.food.husbandry.PenWork;
import com.cybersicilian.exile_core.food.husbandry.PenWork.Action;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** A pen pass contains no animal identifiers or predicted actions. Keep
 * the living actors, gate and troughs under their native renderers. */
final class PenPass implements WorkRig {
    private final ActivityState state;
    private final boolean parlour;
    private final List<Action> actions;
    private final PassCargo cargo;
    private final boolean destination;
    private final boolean allowed;
    private final boolean retry;

    PenPass(ActivityState a) {
        state=a;
        parlour=a.route.kind()==PhysicalRoute.Kind.MILKING_PARLOUR;
        var q=a.sample;
        var dest=WorkRig.address(q,"destination");
        destination=dest!=null && PhysicalRoute.cell(dest).equals(a.route.at(parlour?"rack":"crate"));
        actions=PenWork.actions(q);
        boolean known=actions.size()==q.getLongArray("stations").length && !q.getBoolean("omitted");
        // A Stop may bank the next round. The already paid one ends on
        // its original deadline, including when followed by another Start.
        boolean on=!"held".equals(a.status);
        allowed=known && on && !actions.isEmpty();
        retry=known && on && actions.isEmpty() && destination
                && (a.status.equals("blocked") || a.status.equals("delivered"));
        cargo=new PassCargo(q,this::inside);
    }

    private boolean inside(BlockPos at) {
        if (at.getY()!=0) return false;
        int x=at.getX(),z=at.getZ();
        return parlour?x>=1 && x<=5 && z>=-2 && z<=-1:x>=-3 && x<=-1 && z>=-3 && z<=-1;
    }

    @Override public boolean replaces(String model) {
        String name=state.route.model();
        return parlour ? model.equals(name+"_pails") || model.equals(name+"_meter") || model.equals(name+"_fodder")
                :model.equals(name+"_carcasses");
    }

    private boolean unsettled(PassCargo.Load load,double scan) {
        // Several actions can share a cell. Do not dispatch it until the
        // last confirmed action there, with no attribution to a guessed animal.
        if (scan<0) return false;
        int i=index(load.at());
        return i>=0 && scan<i+.54;
    }

    private int index(BlockPos at) {
        for (int i=actions.size()-1;i>=0;i--)
            if (actions.get(i).at().equals(at) && !actions.get(i).tool().equals("creep")) return i;
        return -1;
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        double t=state.phase(f.tick,f.partial);
        double scan=t>=0 && allowed?min(actions.size()-.000001,t*actions.size()):-1;
        int i=scan<0?-1:(int)scan;
        Action act=i<0?null:actions.get(i);
        double u=act==null?(retry && t>=0?t:0):scan-i;
        var paid=new PassCargo.Rack(5);
        var reserved=new PassCargo.Rack(5);
        var returned=new PassCargo.Rack(3);
        if (destination && (i>=0 || retry && t>=0)) {
            for (var leg:cargo.paid(f)) {
                if (leg.flow()!=PassCargo.Flow.DELIVERED) continue;
                if (retry || index(leg.at())==i) paid.add(leg.goods());
            }
        }
        for (var job:cargo.waiting) {
            if (unsettled(job,scan)) continue;
            if (job.flow()==PassCargo.Flow.RETURN) returned.add(job.goods());
            else reserved.add(job.goods());
        }
        boolean release=act==null && retry && !paid.empty();
        if (act!=null && act.tool().equals("creep")) {
            if (parlour && !act.at().equals(act.toward())) gate(f,u,act);
            act=null;
        } else if (act!=null && !inside(act.at())) act=null;
        return parlour?MilkingRail.draw(f,act,u,release,paid,reserved,returned):
                SortingTable.draw(f,act,u,release,paid,reserved);
    }

    private static void gate(WorkshopFrame f,double t,Action action) {
        // The actual gate stays interactive. A sliding catch marks an
        // observed crossing and its direction without moving a second entity.
        int sign=Integer.signum(action.toward().getZ()-action.at().getZ());
        if (sign==0) return;
        var rail=f.at("gate").add(0,9,0);
        f.m.rod(f.m.shaft,rail.add(0,0,-5),rail.add(0,0,5),.24);
        f.m.box(f.m.edge,rail.add(0,0,(ease(t)-.5)*9*sign),1.7,.87,1.2);
    }
}
