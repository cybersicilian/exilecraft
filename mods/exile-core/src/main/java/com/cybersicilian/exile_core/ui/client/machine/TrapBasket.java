package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;

/** Fish in a weir are real accepted stacks. An open release, a failed roll
 * or a clock with no pair of addresses cannot create a catch. */
final class TrapBasket {
    private TrapBasket() {}

    static double lift(ActivityPulse take,long now,float partial) {
        return stroke(take.fraction(now,partial),0,.39,.63,1);
    }

    static CarrierPose draw(WorkshopFrame f) {
        var take=f.latest("weir_lift");
        var bag=f.activity.store;
        boolean lifted=take!=null && BlockPos.ZERO.equals(take.from()) && take.count()>0;
        double rise=lifted?lift(take,f.tick,f.partial)*f.limit("travel_y"):0;
        var catchEvent=f.latest("weir_catch");
        int caught=lifted?-1:identified(f,catchEvent);
        for (int i=0;i<bag.size();i++) {
            var g=bag.get(i);
            var place=seat(f,i,rise);
            if (i!=caught) {
                f.place(g,place,2.74,2.42,2.42,0,0,false);
                continue;
            }
            int moving=min(g.units(),catchEvent.count());
            var rest=WorkshopFrame.part(g,g.units()-moving);
            boolean shared=!rest.empty();
            if (shared) f.place(rest,place,2.74,2.42,2.42,0,0,false);
            var target=shared?place.add(0,2.42,0):place;
            var tip=f.at("work");
            var lip=f.at("inlet");
            double t=catchEvent.fraction(f.tick,f.partial);
            // The kept water can be in any of ten cells. Show only the
            // exposed mouth, then the fall, once the issued fish reaches it.
            double distance=PhysicalRoute.cell(catchEvent.from()).distanceTo(lip);
            double hide=.29*distance/(16+distance);
            double q=during(t,hide,.48);
            double drop=during(t,.48,.96);
            var head=lip.lerp(tip,q);
            var over=new Vec3(target.x,8.28,target.z);
            var under=new Vec3(tip.x,8.28,tip.z);
            var p=drop<.53?head.lerp(under,drop/.53):
                    drop<.72?under.lerp(over,(drop-.53)/.19):over.lerp(target,(drop-.72)/.28);
            if (t>=hide) {
                var lot=WorkshopFrame.part(g,moving);
                f.place(lot,p,2.74,2.42,2.42,0,0,false);
                double open=stroke(t,hide,.34,.42,.6);
                if (open>0) {
                    var hinge=lip.add(-1.54,-1.51,0);
                    var other=hinge.add(0,2.99*cos(open*1.43),-2.99*sin(open*1.43));
                    f.m.rod(f.m.shaft,hinge,other,.106);
                }
            }
        }
        if (lifted && !f.paired(take,false) && !f.reduced) {
            // A hand lift has no published player address. Keep the removed
            // portion in the basket until it goes over the rim.
            double t=take.fraction(f.tick,f.partial);
            var fish=take.sample();
            if (!fish.isEmpty() && t<.63) {
                var base=f.at("bin").add(0,rise,0);
                if (!bag.isEmpty()) base=base.add(0,2.42,0);
                var p=base.add(0,7*during(t,.34,.625),0);
                f.place(new Goods(fish,take.count()),p,2.69,2.42,2.42,0,0,false);
            }
        }
        return CarrierPose.turned(rise);
    }

    private static Vec3 seat(WorkshopFrame f,int i,double rise) {
        return new Vec3(5+3*(i%3),f.limit("deck_top")+rise+1.21,4.84+3.14*(i/3));
    }

    private static int identified(WorkshopFrame f,ActivityPulse e) {
        if (f.reduced || e==null || !BlockPos.ZERO.equals(e.to()) || e.from()==null || e.item()==null
                || e.count()<1 || f.paired(e,false)) return -1;
        int chosen=-1,i=0;
        for (var g:f.activity.store) {
            if (g.units()>=e.count() && BuiltInRegistries.ITEM.getKey(g.sample().getItem()).equals(e.item())) {
                if (chosen>=0) return -1; // Ambiguous equal stocks stay in their real slots.
                chosen=i;
            }
            i++;
        }
        return chosen;
    }
}
