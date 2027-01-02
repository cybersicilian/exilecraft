package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** A hook belongs to a paid sheet, even after the capacity it was hung on
 * has gone. Drying and pressing are independent clocks. Only the accepted
 * insertion event authorizes a press, and only actual bowls travel back. */
final class LatexRack {
    private LatexRack() {}
    record Batch(int first,int sheets,long started,long due) {
        double age(long now,float partial) {
            return due<=started || now<started?0:unit((now-started+partial)/(due-started));
        }
    }
    static List<Batch> read(CompoundTag data) {
        int total=data.getInt("hanging");
        if (total<=0) return List.of();
        var groups=data.getList("drying_batches",Tag.TAG_COMPOUND);
        if (groups.size()>1024) return List.of();
        int first=total;
        for (int i=0;i<groups.size();i++) {
            int n=groups.getCompound(i).getInt("sheets");
            if (n<1 || n>=first) return List.of();
            first-=n;
        }
        var list=new ArrayList<Batch>(groups.size()+1);
        for(int i=-1;i<groups.size();i++) {
            var entry=i<0?data:groups.getCompound(i);
            int n=i<0?first:entry.getInt("sheets");
            long start=entry.getLong("started"),end=entry.getLong("dry_at");
            if (end<=start || start<0) return List.of();
            list.add(new Batch(i<0?0:first,n,start,end));
            if (i>=0) first+=n;
        }
        return List.copyOf(list);
    }

    static float valve(ProductionMotion.Work v,long now,float partial,float step) {
        for (var e:ActivityPulse.read(v.data(),now))
            if (e.type().equals("latex_hang") && e.count()>0 && e.value()>0)
                return (float)(step*stroke(e.fraction(now,partial),0,.12,.34,.46));
        return 0;
    }

    static CarrierPose draw(WorkshopFrame f) {
        var state=f.activity.sample;
        int limit=state.getInt("rack_slots");
        int total=f.view.data().getInt("hanging");
        var id=ResourceLocation.tryParse(state.getString("sheet"));
        if (id==null || limit<0 || total<0) return CarrierPose.PARKED;
        var sheet=BuiltInRegistries.ITEM.getOptional(id);
        if (sheet.isEmpty()) return CarrierPose.PARKED;
        var hang=f.latest("latex_hang");
        var press=f.latest("latex_press");
        for (var e:f.events) {
            switch (e.type()) {
                case "latex_hang" -> mix(f,e);
                case "side","bowl_return","bowl_drop" -> returnBowls(f,e);
                default -> { }
            }
        }
        int planes=(int)f.limit("planes");
        // Aggregate only below a visible pixel or at a distance. The live
        // sheet count, not the shrunken rack limit, determines coverage.
        int visible=min(max(total,limit),planes*(f.s.detail?42:12));
        if (visible>0) {
            int columns=(visible+planes-1)/planes;
            double pitch=(f.at("rack_last").x-f.at("rack_first").x)/columns;
            int active=min(visible,total);
            int group=0;
            var stock=f.activity.sheets;
            var item=new ItemStack(sheet.get());
            var finish=WorkStock.chip(item,f.s.light);
            for (int i=0;i<visible;i++) {
                int rail=i%planes;
                double x=f.at("rack_last").x-(i/planes+.5)*pitch;
                var hook=new Vec3(x,f.limit("hook_y"),f.at("rack_first").z+rail*f.limit("depth_step"));
                if (f.s.detail || i<active) f.m.box(f.m.edge,hook.add(0,-.27,0),min(.44,pitch*.45),.54,.59);
                if (i>=active || stock.isEmpty()) continue;
                int ordinal=(int)((long)i*total/active);
                while(group+1<stock.size() && ordinal>=stock.get(group+1).first()) group++;
                var batch=stock.get(group);
                if (batch.started()>f.tick) continue;
                double dry=batch.age(f.tick,f.partial);
                double lowered=1;
                if (hang!=null && hang.slot()>=0 && ordinal>=hang.slot() && batch.started()==hang.start()) {
                    double u=hang.fraction(f.tick,f.partial);
                    lowered=f.reduced?1:lower(u,i,active);
                    if (lowered<=0) continue;
                }
                sheet(f,hook,finish,pitch*.89,dry,lowered);
            }
        }
        indicate(f,state);
        if (press==null || press.item()==null || !press.item().equals(id)
                || press.count()<1 || press.value()<0 || press.to()==null) return CarrierPose.PARKED;
        return press(f,press);
    }

    private static double lower(double t,int i,int active) {
        double start=.49+.19*i/max(active,1);
        return during(t,start,.97);
    }

    private static void sheet(WorkshopFrame f,Vec3 hook,@Nullable BodyMesh.Finish raw,
                              double width,double dry,double level) {
        var finish=raw==null?f.m.brace:raw;
        double thickness=f.limit("sheet_depth");
        double wet=1-dry;
        double length=(f.limit("hook_y")-f.at("rack_last").y-.54)*level;
        double sag=min(length*.07,1.25)*wet;
        var film=finish.dim(.69+.31*dry);
        int panels=f.s.detail && width>1.2?3:1;
        for (int i=0;i<panels;i++) {
            double x=width*((i+.5)/panels-.5);
            double height=length-(i==1 || panels==1?0:sag);
            var p=hook.add(x,-.54-height*.5,0);
            f.m.box(film,p,width/panels,height,thickness*.79);
            if (wet>.12 && f.s.detail)
                f.m.box(f.m.brace.tint(0xffc1dcdb),p.add(0,height*.2,thickness*.42),
                        width/panels*.8,min(height,.14+.32*wet),thickness*.045);
        }
    }

    private static void mix(WorkshopFrame f,ActivityPulse e) {
        if (e.count()<1 || e.item()==null || e.slot()<0 || e.value()<0 || e.value()>Integer.MAX_VALUE) return;
        double u=e.fraction(f.tick,f.partial);
        var item=e.sample();
        if (item.isEmpty()) return;
        var lip=f.at("work");
        var surface=new Vec3(8,11,8);
        if (u<.41 && !f.paired(e,true)) {
            var p=u<.23?f.at("inlet").lerp(lip,during(u,0,.23)):lip.lerp(surface.add(0,1.2,0),during(u,.23,.41));
            f.place(new Goods(item,e.count()),p,2.4,2.4,2.4,0,86*during(u,.18,.36),false);
        }
        if (u<.39 && e.value()>0) {
            var water=new FluidStack(Fluids.WATER,(int)e.value());
            var nozzle=f.on("water",during(u,0,.24));
            var p=u<.24?nozzle:lip.lerp(surface,during(u,.24,.39));
            f.liquid(water,p,.66,1.31,.66);
        }
        double turn=TAU*3*during(u,.24,.64);
        var axle=new Vec3(14.72,18.4,8);
        f.s.wheel(f.m.edge,axle,X,Y,1.23,6.8,turn,0);
        if (u>.28 && u<.72) {
            double reach=during(u,.28,.5)*(1-during(u,.51,.72));
            f.m.rod(f.m.brace,surface,axle,reach*.34);
            f.m.rod(f.m.brace,axle,f.at("rack_first").add(0,0,5),reach*.27);
        }
    }

    private static void returnBowls(WorkshopFrame f,ActivityPulse e) {
        if (e.count()<1 || e.from()==null || e.to()==null || f.paired(e,false)) return;
        double t=e.fraction(f.tick,f.partial);
        if (t<.375) return;
        var stack=e.sample();
        if (stack.isEmpty()) return;
        var path=f.route.run(e.type());
        int n=min(f.s.detail?5:1,e.count());
        var lot=new Goods(stack,e.count());
        for(int i=0;i<n;i++) {
            double travel=during(t,.375+.16*i/n,.83+.17*i/n);
            if (travel>=1 || travel<=0) continue;
            double size=1.78;
            f.article(WorkshopFrame.group(lot,i,n),path.at(travel).add(0,0,(i-(n-1)*.5)*size),size*.9);
        }
    }

    private static CarrierPose press(WorkshopFrame f,ActivityPulse e) {
        double t=e.fraction(f.tick,f.partial);
        if (f.reduced) t=t<.34?.16:t<.71?.56:.9;
        double signed=f.limit("travel_y"),bottom=f.limit("deck_top");
        double close=stroke(t,.315,.49,.594,.721);
        double finalHeight=.42+min(1.25,e.count()*.16);
        double lift=signed+finalHeight;
        double by=lift*close;
        double material=max(finalHeight,min(2.52,-signed+by));
        if (t>.49) material=finalHeight;
        var packet=new Goods(e.sample(),e.count());
        double reach=during(t,.0,.305);
        var p=t<.315?f.on("dry",reach):f.on("discharge",during(t,.727,.96));
        // Fold the edge that has already left its hook on the rack side
        // of the press, then open it out over the bed. Keep the near edge
        // beyond x=46 throughout, including with every hanging slot full.
        double rail=f.at("rack_last").x;
        double horizontal=during(reach,.12,.56);
        double length=min(9.6,max(.32,2*(p.x-rail-.04)));
        double cx=max(p.x,rail+.04+length*.5);
        double high=11*(1-horizontal)+material*horizontal;
        double depth=f.limit("sheet_depth")+(f.limit("packet_depth")-f.limit("sheet_depth"))*horizontal;
        if (t<.96 && !f.paired(e,false)) {
            // A bottom edge follows the die bed and the discharge rollers.
            double y=clamp(p.y,bottom,f.limit("hook_y")-.34-high);
            var centre=new Vec3(cx,y+high*.5,p.z);
            var chip=WorkStock.chip(packet.sample(),f.s.light);
            // A generated inventory sprite is a thin plane. The sheet must
            // retain the pack thickness up to physical contact with the die.
            if (chip!=null) f.m.box(chip,centre,length,high,depth);
            else f.place(packet,centre,length,high,depth,0,0,false);
            if (t<.315) {
                // The handoff ends at the throat. Keep the travelling guide
                // outside the platen (x >= 50), even while the press is up.
                double x=min(cx,48.94);
                var node=new Vec3(x,y+high+.16,p.z);
                f.m.rod(f.m.frame,new Vec3(x,f.limit("hook_y"),node.z),node,.12);
                f.m.box(f.m.edge,node,min(1.16,length),.32,min(2.84,depth));
                if (cx>48.94) {
                    var shoe=new Vec3(cx-length*.5-.145,y+high*.5,p.z);
                    f.m.box(f.m.shaft,shoe,.29,high,depth*.8);
                    f.m.rod(f.m.edge,node,shoe.add(0,high*.5+.11,0),.085);
                }
            } else if (t>.727) {
                // The roller touches the top. End its travel at the last
                // supported station rather than penetrating the output deck.
                var roller=new Vec3(cx,y+high+.48,p.z-depth*.35);
                f.m.rod(f.m.shaft,roller.add(-4.71,0,0),roller.add(4.71,0,0),.48);
                f.s.wheel(f.m.edge,roller.add(4.78,0,0),Y,Z,.48,.15,
                        -(p.z-f.at("release").z)/.48,0);
            }
        }
        return CarrierPose.turned(by);
    }

    private static void indicate(WorkshopFrame f,CompoundTag state) {
        var p=f.at("power").add(0,8,0);
        if (f.activity.status.equals("no_power") || f.activity.status.equals("held"))
            f.m.box(f.m.edge,p.add(0,.42,0),4,.83,1.12);
        // The occupied receiver is a kept barrel. Its own contents and
        // the dry sheets waiting on their hooks indicate a blocked press.
    }
}
