package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** The intake and scraper are exposed. Inside each sealed vessel a sight or
 * actuator indicates the metered step. No solid crosses a closed bulkhead. */
final class ReagentDrive implements WorkRig {
    private final PhysicalRoute.Kind kind;
    private final Job job;
    private final Goods sample,companion;
    private final FluidStack product;
    private final int capacity;
    private final float fill;
    private final String layer;
    private final boolean charged;

    ReagentDrive(FormedMasterBlockEntity m,ActivityState state) {
        kind=state.route.kind();
        boolean plant=kind==PhysicalRoute.Kind.CATALYTIC_PLANT;
        String key=plant?"carrier":kind==PhysicalRoute.Kind.DISSOLVING_PLANT?"acid":"gas";
        layer=state.route.model()+"_"+key;
        job=Job.read(state.data,m.getLevel().registryAccess());
        boolean outputs=!job.outputs().isEmpty();
        boolean fluids=!job.products().isEmpty();
        charged=job.destination().equals("TABLE") && !job.inputs().isEmpty()
                && job.reagents().size()==1 && !job.reagents().getFirst().isEmpty()
                && (outputs!=fluids) && (plant || outputs);
        sample=plant?kept(m,"sample"):Goods.EMPTY;
        companion=plant?kept(m,"catalyst"):Goods.EMPTY;
        product=plant?Tank.held(m,"product"):FluidStack.EMPTY;
        capacity=state.sample.getInt(key+"_capacity");
        fill=capacity>0?(float)unit(Tank.held(m,key).getAmount()/(double)capacity):0;
    }

    private static Goods kept(FormedMasterBlockEntity m,String key) {
        var item=ItemStack.parseOptional(m.getLevel().registryAccess(),m.data().getCompound(key));
        return item.isEmpty()?Goods.EMPTY:new Goods(item,item.getCount());
    }

    static void check(PhysicalRoute r) {
        var feed=r.run("feed").path();
        var out=r.run("discharge").path();
        InstrumentBook.check(r.limit("parcel_half")==1.5 && r.limit("shoe_height")==.375
                && feed.size()==2 && feed.getFirst().equals(r.at("inlet"))
                && feed.getLast().equals(r.at("work")) && r.at("work").equals(r.at("inlet").add(0,0,-10))
                && r.at("work").y==r.limit("feed_top")+1.5 && out.size()==2
                && out.getFirst().equals(r.at("release")) && out.getLast().equals(r.at("bin"))
                && r.at("bin").z>r.at("release").z && r.at("release").y==r.limit("deck_top")+1.5
                && r.at("release").x==r.at("bin").x && r.at("release").y==r.at("bin").y,
                "Invalid feeder or discharge shoe");
    }

    @Override public float level(String model,float prior) {
        return capacity>0 && model.equals(layer)?fill:prior;
    }

    @Override public boolean replaces(String model) {
        // The old permanent crystal would show a product in an empty column.
        return model.endsWith("_crystal") || model.endsWith("_glow");
    }

    @Override public float slide(String model,long now,float partial) {
        double t=charged?job.phase(now,partial):1;
        if (model.endsWith("_meter")) return (float)(8*stroke(t,.13,.28,.34,.45));
        if (model.endsWith("_plunger")) return (float)(5*stroke(t,.23,.44,.56,.72));
        return Float.NaN;
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        boolean paid=charged && f.current && f.job.start()==job.start() && f.job.period()==job.period();
        double t=f.phase;
        ProductRail.feed(f,paid,t);
        if (kind==PhysicalRoute.Kind.CATALYTIC_PLANT) {
            cradle(f,sample,f.at("sample"));
            cradle(f,companion,f.at("companion"));
            vessel(f,paid?t:1);
        }
        // The first visible crystal grows on the supported output shoe.
        // An early handoff leaves no replacement piece on the moving tool.
        boolean column=kind==PhysicalRoute.Kind.DISSOLVING_PLANT;
        ProductRail.draw(f,"discharge",g->true,paid,during(t,column?.58:.64,.80),during(t,.785,.96));
        if (!paid) return CarrierPose.PARKED;
        var reagent=job.reagents().getFirst();
        double charge=stroke(t,.11,.27,.49,.64);
        double turn=during(t,.11,.84);
        switch (kind) {
            case GAS_WASH_PLANT -> {
                // The admission valve precedes pressure at the upper plunger.
                dose(f,reagent,"wash",t,.11,.47);
                var seat=f.at("upper");
                double stroke=stroke(t,.23,.44,.56,.72);
                var collar=seat.add(0,3+5*stroke,0);
                f.m.post(f.m.shaft,seat,seat.y,collar.y,.46);
                f.s.ring(f.m.edge,collar,X,Z,1.22,.24,.56);
                if (charge>0) f.m.box(BodyMesh.light(0xb0aad9e9),
                        f.at("lower").add(0,8*stroke,0),2.6,.28*charge,2.6);
            }
            case DISSOLVING_PLANT -> {
                dose(f,reagent,"acid",t,.07,.30);
                // Rising liquid is confined to the tube. The crystallizer
                // strip indicates phase, not a second output inventory.
                var low=f.at("lower");
                var high=f.at("upper");
                double stage=during(t,.37,.64);
                double presence=stroke(t,.33,.45,.59,.72);
                if (presence>.001) {
                    var centre=low.lerp(high,stage);
                    f.m.box(BodyMesh.light(0xc4aeeadb),centre,1.35,presence*2.6,1.35);
                }
            }
            case CATALYTIC_PLANT -> {
                dose(f,reagent,"carrier",t,.14,.60);
                var centre=f.at("meter");
                double metered=during(t,.1,.45);
                f.s.wheel(f.m.edge,centre,X,Z,1.72,.42,f.reduced?0:TAU*metered,8);
                f.m.post(f.m.shaft,centre,centre.y,f.at("pivot").y,.37);
            }
            default -> throw new IllegalStateException("Unknown vessel");
        }
        double rotations=column?3:kind==PhysicalRoute.Kind.GAS_WASH_PLANT?1:2;
        return CarrierPose.turned(f.reduced?0:360*rotations*turn);
    }

    /** Visibility through a sight follows flow through the actual tube.
     * Only the measured input can appear, including modded fluids. */
    private static void dose(WorkshopFrame f,FluidStack reagent,String path,double t,double start,double end) {
        if (t<=start || t>=end) return;
        double u=during(t,start,end);
        double size=.44+.57*unit(reagent.getAmount()/500.);
        for (int i=0;i<(f.s.detail && !f.reduced?3:1);i++) {
            double d=u*1.18-i*.09;
            if (d<=0 || d>=1) continue;
            var point=f.on(path,d);
            f.liquid(reagent,point,size,size,size);
        }
    }

    private static void cradle(WorkshopFrame f,Goods stock,Vec3 seat) {
        var foot=seat.add(0,-1.5,0);
        f.m.box(f.m.frame,foot.add(0,-.25,0),4.8,.5,4.8);
        for (int d:new int[]{-1,1}) f.m.box(f.m.edge,foot.add(d*1.84,.6,0),.6,1.2,3);
        if (!stock.empty()) f.article(stock,seat,3);
    }

    /** The independent product sight is calibrated to the fixed 16 B outlet.
     * Early drains reduce only what is still represented by the actual tank. */
    private void vessel(WorkshopFrame f,double t) {
        if (product.isEmpty()) return;
        int incoming=0;
        for (var fluid:job.undrained()) if (FluidStack.isSameFluidSameComponents(product,fluid))
            incoming+=min(product.getAmount()-incoming,fluid.getAmount());
        double laid=product.getAmount()-incoming*(1-during(t,.63,.84));
        var centre=f.at("outlet").add(0,1,0);
        double level=5*unit(laid/16000);
        f.m.box(f.m.frame,centre.add(0,-.25,0),4,.5,4);
        f.liquid(product,centre.add(0,level*.5,0),3.3,level,3.3);
    }
}
