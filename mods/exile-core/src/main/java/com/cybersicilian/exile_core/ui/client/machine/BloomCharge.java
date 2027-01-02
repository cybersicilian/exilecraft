package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The shaft and the tap share one kept hearth. A successful withdrawal
 * moves out. Heat or an inventory quote alone cannot tap the hearth. */
final class BloomCharge {
    private BloomCharge() {}

    static CarrierPose draw(WorkshopFrame f,BlastFurnaceBlockEntity h) {
        var state=f.activity.sample;
        int height=(int)f.limit("levels");
        int capacity=max(1,state.getInt("capacity"));
        int count=0;
        var charge=h.chargeView();
        for(var stack:charge) count+=stack.getCount();
        boolean current=state.getInt("count")==count;
        boolean closed=state.getBoolean("held") || f.activity.status.equals("broken");
        boolean blast=!closed && state.getBoolean("lit");
        double celsius=state.getDouble("celsius");
        double glow=Double.isFinite(celsius)?unit((celsius-BlastRules.AMBIENT)/(BlastRules.PEAK-BlastRules.AMBIENT)):0;
        // A banked charge can still be hot. Measure its position directly.
        double sink=unit(h.visibleProgress());
        var incoming=f.latest("bloom_load");
        int heldBack=current?loading(f,incoming,charge):0;
        int units=count-heldBack;
        double pitch=f.limit("pitch");
        double filled=height*unit(units/(double)capacity);
        double descent=min(filled,sink*height/capacity)*pitch;
        double floor=f.at("work").y-pitch*.5-descent;
        ore(f,charge,heldBack,heldBack>0?incoming.slot():-1,units,filled,floor,glow);
        var fuel=f.latest("bloom_fuel");
        boolean coke=admitted(f,fuel);
        if (heldBack>0) {
            var lot=new Goods(charge.get(incoming.slot()),heldBack);
            load(f,lot,incoming,height,false,floor+filled*pitch);
        }
        if (coke && (height>=6 || heldBack==0) && !f.paired(fuel,true)) {
            var stack=fuel.sample();
            if (!stack.isEmpty()) load(f,new Goods(stack,fuel.count()),fuel,height,true,floor+filled*pitch);
        }
        if (height>=4) gate(f,height,incoming,heldBack>0,coke?fuel:null);
        double displacement=bellows(f,height,blast,closed);
        tap(f,h,glow);
        var port=f.at("tap").add(-4.6,3,8.4);
        f.s.meter(port,port.add(0,3.8,0),glow,f.m.frame,glow>.2?BodyMesh.light(0xfffd9546):f.m.edge,.85);
        f.m.box(f.m.shaft,port.add(2.24,blast?2.53:.89,0),2.8,.8,.36);
        return CarrierPose.turned(displacement);
    }

    private static boolean admitted(WorkshopFrame f,@Nullable ActivityPulse e) {
        return e!=null && e.count()>0 && e.item()!=null && ThermalMotion.matches(e,f.activity,true);
    }

    private static int loading(WorkshopFrame f,@Nullable ActivityPulse e,List<ItemStack> charges) {
        if (!admitted(f,e) || e.slot()<0 || e.slot()>=charges.size() || f.reduced) return 0;
        var s=charges.get(e.slot());
        if (!BuiltInRegistries.ITEM.getKey(s.getItem()).equals(e.item()) || e.count()>s.getCount()) return 0;
        // A fitted transfer already carries the occupied portion of this slot.
        return f.paired(e,true) || e.fraction(f.tick,f.partial)<.81?e.count():0;
    }

    private static void ore(WorkshopFrame f,List<ItemStack> stock,int skip,int slot,
                            int units,double filled,double base,double glow) {
        if (units<=0) return;
        var axis=f.at("work");
        double pitch=f.limit("pitch");
        int segment=0;
        // Partition by quantity, respecting component-distinct stacks. Limit
        // draw cost by switching to one real representative per occupied layer.
        int maximum=f.s.detail?24:8;
        if (stock.size()>maximum) {
            int layers=max(1,(int)ceil(filled));
            int i=0,prior=0;
            for(int k=0;k<layers;k++) {
                int first=k*units/layers;
                int n=(k+1)*units/layers-first;
                while(i<stock.size()) {
                    int amount=stock.get(i).getCount()-(i==slot?skip:0);
                    if (prior+amount>first) break;
                    prior+=amount;
                    i++;
                }
                if (i>=stock.size() || n<1) continue;
                layer(f,stock.get(i),stock.get(i).getCount()-(i==slot?skip:0),axis,base+filled*pitch*k/layers,
                        filled*pitch/layers,k,glow);
            }
            return;
        }
        int first=0;
        for (int i=0;i<stock.size();i++) {
            var stack=stock.get(i);
            int n=stack.getCount()-(i==slot?skip:0);
            if (n<=0) continue;
            double h=filled*pitch*n/units;
            int parts=max(1,min(n,(int)ceil(h/pitch)));
            for(int k=0;k<parts;k++) {
                int size=(k+1)*n/parts-k*n/parts;
                layer(f,stack,size,axis,base+filled*pitch*first/units+h*k/parts,h/parts,segment++,glow);
            }
            first+=n;
        }
    }

    private static void layer(WorkshopFrame f,ItemStack stack,int n,Vec3 axis,double base,
                              double depth,int index,double heat) {
        if (n<=0 || depth<.006) return;
        var p=new Vec3(axis.x,base+depth*.5,axis.z);
        var mat=WorkStock.chip(stack,f.s.light);
        if (mat==null) f.place(new Goods(stack,n),p,10.5,depth,10.5,0,0,false);
        else {
            var finish=mat.dim(1-.25*min(1,index*.2));
            if (heat>.38 && index<2) finish=finish.tint(heat>.83?0xffffab78:0xffde9974);
            if (f.s.detail) {
                for(int side:new int[]{-1,1}) {
                    var half=p.add(side*2.82,0,0);
                    f.m.box(finish,half,5.55,depth*.98,11.07);
                    f.m.box(finish.dim(.82),half.add(0,depth*.45,side*1.71),4.73,depth*.11,4.9);
                }
            } else f.m.box(finish,p,11,depth*.987,11);
        }
    }

    private static void load(WorkshopFrame f,Goods g,ActivityPulse e,int height,boolean coke,double top) {
        if (f.reduced || f.paired(e,true)) return;
        double t=e.fraction(f.tick,f.partial);
        if (t>=.81) return;
        var lip=f.at("inlet").add(height>=6?(coke?3.25:-3.25):0,0,0);
        double launch=height>=5?.50:.16;
        double drop=during(t,launch,.81);
        double edge=height>=6?2.22:2.4;
        var p=lip.add(0,height>=5?edge-2.68:0,0).lerp(new Vec3(lip.x,top+edge,lip.z),drop*drop);
        if (height>=5) {
            double x=lip.x+(coke?1:-1)*(height>=6?27:33);
            var seat=new Vec3(x,lip.y,lip.z);
            double dy=lip.y-f.at("work").y-23;
            var low=seat.add(0,-dy,0);
            var loaded=low.lerp(seat,during(t,0,.32));
            var tilt=during(t,.32,.45);
            if (t<launch) p=loaded.lerp(lip,tilt);
        }
        double diameter=height>=6?4.44:4.8;
        if (height>=5 && t<launch) p=p.add(0,diameter*.5-2.68,0);
        f.place(g,p,diameter,diameter,diameter,0,0,false);
    }

    private static void gate(WorkshopFrame f,int height,@Nullable ActivityPulse ore,boolean arriving,
                             @Nullable ActivityPulse fuel) {
        var top=f.at("inlet");
        int divisions=height>=6?2:1;
        for(int i=0;i<divisions;i++) {
            boolean coke=divisions==1?!arriving:i==1;
            int side=divisions==1?-1:(coke?1:-1);
            var event=coke?fuel:(arriving?ore:null);
            double t=f.reduced || event==null?0:event.fraction(f.tick,f.partial);
            double gate=height>=5?stroke(t,.31,.44,.765,.93):stroke(t,0,.15,.73,.91);
            double width=divisions==2?6.4:13.1;
            var lip=top.add(divisions==1?0:side*3.25,0,0);
            var hinge=lip.add(0,-6,-6.5);
            double tilt=gate*PI*.49;
            var door=Z.scale(cos(tilt)).add(Y.scale(sin(tilt)));
            f.s.block(f.m.frame,hinge.add(door.scale(6.45)),X.scale(width*.5),door.cross(X).scale(.21),door.scale(6.45));
            f.m.rod(f.m.edge,hinge.add(-width*.5,0,0),hinge.add(width*.5,0,0),.42);
            if (height<5) continue;
            // Lift and counterweight share the same rope travel. Both stay
            // on the outside of the shaft and return after the tip.
            var high=lip.add(side*(height>=6?27:33),0,0);
            double dy=high.y-f.at("work").y-23;
            var low=high.add(0,-dy,0);
            double lift=stroke(t,0,.32,.75,1);
            double extend=stroke(t,.32,.45,.56,.745);
            var seat=low.lerp(high,lift).lerp(lip,extend);
            var carriage=low.lerp(high,lift);
            var rim=seat.add(0,-2.85,0);
            double reach=height>=8?6.1:5.65;
            // The bucket opens from the middle before the charge falls.
            // Twin cheeks carry the pins and keep the centre unobstructed.
            double mouth=stroke(t,.45,.50,.565,.737);
            double split=mouth*PI*.49;
            for(int sign:new int[]{-1,1}) {
                var pin=rim.add(0,0,sign*reach*.5);
                var blade=Z.scale(-sign*cos(split)).add(Y.scale(-sin(split)));
                var axis=blade.cross(X);
                f.s.block(f.m.frame,pin.add(blade.scale(reach*.25)),X.scale(reach*.5),
                        axis.scale(.17),blade.scale(reach*.25));
                f.m.rod(f.m.shaft,carriage.add(0,-2.85,sign*reach*.5),pin,.18);
            }
            for(int sign:new int[]{-1,1}) {
                f.m.box(f.m.brace,rim.add(0,.83,sign*(reach/2-.12)),reach,1.65,.24);
                f.m.rod(f.m.frame,low.add(0,-3.1,sign*3.42),high.add(0,3.8,sign*3.42),height>=8?.28:.17);
            }
            var crown=high.add(0,3.62,0);
            f.s.wheel(f.m.edge,crown,X,Y,1.67,1.07,dy*lift/1.67,0);
            var weight=high.add(side*2.7,-dy*lift,0);
            f.m.rod(f.m.shaft,crown.add(1.45*side,0,0),weight,.09);
            f.m.rod(f.m.shaft,crown.add(-1.45*side,0,0),carriage.add(0,-2.85,3.15),.09);
            f.m.box(f.m.edge,weight,.77,4,.85);
        }
    }

    private static double bellows(WorkshopFrame f,int height,boolean blowing,boolean closed) {
        var pump=f.latest("bloom_pump");
        double q=0;
        if (!closed && !f.reduced && pump!=null && pump.count()>0 && ThermalMotion.matches(pump,f.activity,false))
            q=pump.fraction(f.tick,f.partial);
        double stroke=f.limit("travel_y")*stroke(q,0,.4,.47,1);
        int arms=height>=7?2:1;
        for (int i=0;i<arms;i++) {
            int sign=i==0?-1:1;
            var end=f.at(i==0?"left":"right").add(26*sign,5.49+stroke,0);
            var bearing=end.add(0,8.2-stroke,0);
            var eccentric=bearing.add(radial(X,Y,TAU*q).scale(1.42));
            if (height>=7) {
                f.s.wheel(f.m.frame,bearing,X,Y,2.4,.62,TAU*q,0);
                f.m.rod(f.m.edge,eccentric,end,.28);
                f.m.rod(f.m.frame,bearing.add(0,0,-7.18),end.add(0,-13.4-stroke,-7.18),.3);
                f.m.rod(f.m.shaft,bearing,bearing.add(0,0,-7.18),.32);
            }
            var vent=f.at(i==0?"left":"right").add(sign*1.4,2,8.4);
            f.m.box(f.m.edge,vent.add(0,blowing?1:0,0),1.64,.86,.52);
        }
        return stroke;
    }

    private static void tap(WorkshopFrame f,BlastFurnaceBlockEntity hearth,double heat) {
        var base=f.at("release");
        var bin=f.at("bin");
        var h=hearth.handler();
        int slots=h.getSlots()-1;
        int groups=min(8,max(0,slots));
        double pitch=9.6/max(1,groups);
        for(int i=0;i<groups;i++) {
            var metal=h.getStackInSlot(i+1);
            if (metal.isEmpty()) continue;
            var p=base.add(pitch*(i+.5-groups*.5),-.57,.39);
            double height=min(1.55,.34+metal.getCount()*.055);
            f.place(new Goods(metal,metal.getCount()),p.add(0,height*.5,0),pitch*.94,height,.72,0,0,heat>.83);
        }
        var out=f.latest("bloom_out");
        var invalid=f.latest("bloom_return");
        if (invalid!=null && ThermalMotion.matches(invalid,f.activity,false) && !invalid.sample().isEmpty()
                && !f.paired(invalid,false) && !f.reduced)
            f.s.item(invalid.sample(),base.add(-4,0,3*invalid.fraction(f.tick,f.partial)),2.8f,false);
        if (out==null || !ThermalMotion.matches(out,f.activity,false) || f.paired(out,false)
                || out.item()==null || out.count()<1 || f.reduced) return;
        double t=out.fraction(f.tick,f.partial);
        var slide=base.lerp(bin,during(t,.07,.93));
        var end=bin.add(0,-1.54,0);
        var start=base.add(0,-1.54,0);
        f.m.rod(f.m.shaft,start,end,.22);
        f.m.box(f.m.edge,slide.add(0,-1.37,0),3.29,.26,3.19);
        var stack=out.sample();
        if (!stack.isEmpty())
            f.place(new Goods(stack,out.count()),slide,2.86,2.48,2.88,0,0,heat>.83);
    }
}
