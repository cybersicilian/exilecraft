package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.soil.gantry.GantryPass;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The baked bridge moves on both existing rails. The pickup works on the
 * far side of its beam. The two baskets separate accepted and refused goods. */
final class CropBridge implements WorkRig {
    private static final double LEAVE=.12, TURN=.76, HOME=.85;
    private final ActivityState a;
    private final List<GantryPass.Target> visits;
    private final Map<BlockPos,Integer> order;
    private final Vec3 dock;
    private final PassCargo cargo;
    private final boolean advance,receiver,retry;
    private final float speed;

    CropBridge(ActivityState state) {
        a=state;
        var r=a.route;
        dock=r.at("bridge_pickup");
        var data=a.sample;
        speed=data.getFloat("rpm");
        var drive=WorkRig.address(data,"drive");
        var bin=WorkRig.address(data,"bin");
        receiver=bin!=null && r.at("crate").equals(PhysicalRoute.cell(bin));
        boolean powered=Float.isFinite(speed) && speed!=0 && drive!=null
                && r.at("drive").equals(PhysicalRoute.cell(drive));
        visits=GantryPass.targets(data);
        var index=new LinkedHashMap<BlockPos,Integer>();
        boolean valid=!data.getBoolean("omitted") && visits.size()==data.getLongArray("targets").length
                && visits.size()<=r.limit("rows")*r.limit("columns");
        for (int i=0;i<visits.size() && valid;i++) {
            var step=visits.get(i);
            valid=WorkRig.inside(r,step.at()) && step.row()<r.limit("rows")
                    && index.putIfAbsent(step.at(),i)==null && switch(step.tool()) {
                case "cut","sow","replant","pick","fruit" -> true;
                default -> false;
            };
        }
        order=Map.copyOf(index);
        advance=valid && powered && receiver && !visits.isEmpty()
                && (a.status.equals("worked") || a.status.equals("blocked"));
        retry=valid && powered && receiver && visits.isEmpty()
                && (a.status.equals("delivered") || a.status.equals("blocked"));
        cargo=new PassCargo(data,p -> WorkRig.inside(r,p));
    }

    @Override public boolean replaces(String model) {
        return model.equals(a.route.model()+"_traveller");
    }

    private record Stroke(double z,int index,double part,double reel) {}

    private Stroke strokeAt(double t) {
        if (!advance || t<LEAVE || t>=HOME) return new Stroke(dock.z,-1,0,0);
        double n=visits.size();
        if (t>=TURN) {
            double end=PhysicalRoute.cell(visits.getLast().at()).z;
            double gap=(end-dock.z)*(1-during(t,TURN,HOME));
            return new Stroke(dock.z+gap,-1,0,gap);
        }
        double scan=n*(t-LEAVE)/(TURN-LEAVE);
        int i=min(visits.size()-1,(int)scan);
        var target=PhysicalRoute.cell(visits.get(i).at());
        double last=i==0?dock.z:PhysicalRoute.cell(visits.get(i-1).at()).z;
        double hold=last==target.z?0:.29;
        double z=last==target.z?last:last+(target.z-last)*during(scan-i,0,hold);
        double part=unit((scan-i-hold)/(1-hold));
        return new Stroke(z,i,part,z-dock.z);
    }

    @Override public float slide(String model,long tick,float partial) {
        if (!model.equals(a.route.model()+"_carriage")) return Float.NaN;
        return (float)(strokeAt(a.phase(tick,partial)).z-dock.z);
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        double t=a.phase(f.tick,f.partial);
        var stroke=strokeAt(t);
        boolean work=advance && t>=0;
        List<PassCargo.Load> paid=work || retry && t>=0 ?cargo.paid(f):List.of();
        boolean deliver=false,supply=false;
        var transit=new PassCargo.Rack(6);
        var reserve=new PassCargo.Rack(6);
        var grip=new PassCargo.Rack(4);
        for (var load:paid) {
            int at=order.getOrDefault(load.at(),-1);
            boolean out=load.flow()==PassCargo.Flow.DELIVERED;
            if (at<0 && !(retry && out)) continue;
            deliver|=out;
            supply|=!out;
            if (retry) transit.add(load.goods());
            else locate(stroke,at,out,load,transit,grip,t);
        }
        for (var load:cargo.waiting) {
            int at=order.getOrDefault(load.at(),-1);
            if (work && at>=0) locate(stroke,at,true,load,reserve,grip,t);
            else reserve.add(load.goods());
        }

        Vec3 seat=new Vec3(dock.x,dock.y,stroke.z);
        boolean unloading=deliver && (retry || t>=HOME);
        double u=retry?t:unit((t-HOME)/(1-HOME));
        double path=unloading?stroke(u,0,.58,.75,1):
                supply && t<LEAVE?1-during(t,0,LEAVE):0;
        var receiverSeat=path==0?seat:f.on("return_path",path);
        var rig=new CropTool(f,seat);
        var head=stroke.index<0?null:visits.get(stroke.index);
        double sign=signum(speed);
        rig.drive(stroke.reel,receiverSeat,sign);
        rig.basket(seat,reserve,1,0);
        rig.basket(receiverSeat,transit,-1,unloading?during(u,.58,.75):0);
        rig.pickup(head,stroke.part,grip);
        // The winch winds and unwinds by actual travel to a named row.
        // A retry can only run the receiving carriage.
        double wind=sign*toDegrees(stroke.reel/3.25);
        return CarrierPose.turned(f.reduced?0:wind);
    }

    private static void locate(Stroke s,int i,boolean out,PassCargo.Load load,
                               PassCargo.Rack rack,PassCargo.Rack grip,double t) {
        boolean before=t<LEAVE || t<TURN && s.index<i;
        boolean after=t>=TURN || s.index>i;
        if (before || after) {
            if (out==after) rack.add(load.goods());
        } else if (out==(s.part>=.52)) {
            if (s.part>=.975 || s.part<.025) rack.add(load.goods());
            else grip.add(load.goods());
        }
    }
}
