package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.world.phys.Vec3;

/** A folding set of fingers lifts the occupied cells into a travelling
 * pallet. The west press only descends once the east drive has withdrawn. */
final class AssemblyBoard extends TableMotion {
    AssemblyBoard(ActivityState a,Job job) {
        super(a,job,StationKind.GRAND_ASSEMBLY_TABLE);
    }

    @Override public boolean replaces(String model) { return model.endsWith("_lamp"); }

    private double claw(double t) {
        return a.route.limit("claw_limit")*stroke(t,0,.14,.41,.51);
    }

    @Override public float slide(String model,long tick,float partial) {
        return model.endsWith("_claw")?(float)-claw(phase(tick,partial)):Float.NaN;
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        transfers(f);
        double t=phase(f.tick,f.partial);
        if (waiting || collecting(f) || t>=0) {
            var mark=waiting?f.m.edge:BodyMesh.light(made?0xffa8eecc:0xffe89970);
            f.m.box(mark,f.at("arm").add(-.59,8,0),4,1.7,4);
        }
        if (t<0) return CarrierPose.PARKED;
        double dist=-f.limit("travel_y")*stroke(t,.52,.63,.69,.78);
        double approach=during(t,0,.105);
        double pack=during(t,.09,.23);
        double across=during(t,.23,.412);
        double engage=during(t,.412,.49);
        var work=f.at("work");
        var track=centre.lerp(work,across);
        double dock=f.limit("press_top");
        double top=f.limit("deck_top")+2.46+approach*.12;
        top+=(dock-top)*engage;
        var seat=new Vec3(track.x,top,track.z);
        if (t<.68) {
            double pitch=f.limit("pitch")*(1-.50*pack);
            double w=min(f.limit("piece_width"),pitch*.81);
            double h=t>=.63?1:2-max(0,dist-f.limit("contact_stroke"));
            double foot=.29*(1-engage);
            for (var pick:picks) {
                var offset=pick.centre().subtract(centre).scale(pitch/f.limit("pitch"));
                var point=seat.add(offset);
                if (foot>.001) {
                    f.m.box(f.m.brace,point.add(0,-foot*.5,0),w+.14,foot,w+.14);
                    f.m.rod(f.m.shaft,seat.add(0,-foot*.54,0),point.add(0,-foot*.54,0),foot*.22);
                }
                // One parcel per occupied well. The physical packet reaches
                // the die at stroke 4 and remains compacted after stroke 5.
                double thick=h*(.68+.32*pack);
                int n=pick.lots().size();
                int acrossLots=(int)ceil(sqrt(n));
                double step=w/acrossLots;
                for (int i=0;i<n;i++) {
                    var footAt=point.add((i%acrossLots+.5)*step-w*.5,0,(i/acrossLots+.5)*step-w*.5);
                    f.place(pick.lots().get(i),footAt.add(0,thick*.5,0),step,thick,step,0,0,false);
                }
            }
            if (t<=.51) deploy(f,t,seat,pitch);
        }
        if (t>=.68 && t<1 && made) release(f,t);
        return CarrierPose.turned(-dist);
    }

    private void deploy(WorkshopFrame f,double t,Vec3 seat,double pitch) {
        var drive=f.at("arm").add(-4.15,-4.99-claw(t),2.72);
        var end=seat.add(pitch*3.42,-.16,0);
        // Lift the knuckle on the press side first. A diagonal return
        // passes through the next batch on the west edge of the table.
        var lift=new Vec3(end.x,17.2,end.z);
        var grip=end.lerp(lift,during(t,.42,.454)).lerp(drive,during(t,.454,.51));
        double reach=max(0,drive.x-grip.x);
        if (reach<=.01) return;
        // Span the reloaded grid above its highest 2 px parcel. A short
        // knuckle at each end takes up the difference in deck heights.
        var high=new Vec3(drive.x,max(16.94,drive.y),drive.z);
        var nose=new Vec3(grip.x,high.y,grip.z);
        f.m.rod(f.m.brace,drive,high,.31);
        f.m.rod(f.m.shaft,high,nose,.29);
        f.m.rod(f.m.edge,nose,grip,.226);
        double open=1-during(t,.412,.49);
        f.m.rod(f.m.shaft,seat.add(0,-.16*open,0),new Vec3(end.x,seat.y-.16*open,end.z),.105*open);
    }

    private void release(WorkshopFrame f,double t) {
        double raise=during(t,.78,.852);
        double slide=during(t,.852,.974);
        var tip=f.at("release");
        var start=new Vec3(tip.x,f.limit("press_top"),tip.z);
        var lip=f.at("bin").add(0,1.5,0);
        var p=start.lerp(tip,raise).lerp(lip,slide);
        double depth=.34*raise;
        if (depth>.001) {
            var foot=p.add(0,-depth*.5,0);
            f.m.box(f.m.shaft,foot,3.06,depth,3.06);
            if (slide==0) f.m.post(f.m.brace,foot,start.y,p.y-depth,.71);
            else f.m.rod(f.m.brace,tip.add(0,-.17,0),foot,.142*slide);
        }
        if (!output.empty()) {
            // The recipient's location is private. Stop on the handoff
            // shelf. A worktop output is drawn by its own display only.
            output.draw(f,p,2.84,2.84,(1+raise*.86)*(1-during(t,.96,1)));
        }
    }
}
