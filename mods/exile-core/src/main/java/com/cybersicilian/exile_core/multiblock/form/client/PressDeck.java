package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Sink;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.ui.client.machine.PressTransfer;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;

/**
 * Each moving or resting lot owns a section of the slatted transfer deck.
 * When two shoes meet, their facing edges retract to the common contact line.
 * Goods partition the same top as their support. A take from a stack can be
 * in flight alongside the remaining pieces without painting those twice.
 */
final class PressDeck {
    private record Load(Stage stage,Goods goods,double heat) {}
    private static final class Tray {
        final Vec3 at;
        final ArrayList<Load> loads=new ArrayList<>();
        double left,right,rear,front;
        double heat;

        Tray(Vec3 at,double span) {
            this.at=at;
            left=at.x-span/2;
            right=at.x+span/2;
            rear=at.z-span/2;
            front=at.z+span/2;
        }

        void meet(Tray b,double span,double height) {
            double dx=Math.abs(at.x-b.at.x),dz=Math.abs(at.z-b.at.z);
            if (dx>=span || dz>=span || Math.abs(at.y-b.at.y)>=height) return;
            if (dx>dz) {
                var first=at.x<b.at.x?this:b;
                var last=first==b?this:b;
                double line=(at.x+b.at.x)/2;
                first.right=Math.min(first.right,line);
                last.left=Math.max(last.left,line);
            } else {
                var first=at.z<b.at.z?this:b;
                var last=first==b?this:b;
                double line=(at.z+b.at.z)/2;
                first.front=Math.min(first.front,line);
                last.rear=Math.max(last.rear,line);
            }
        }

        void draw(PressTransfer shoe,Sink sink) {
            double w=right-left,d=front-rear;
            var top=new Vec3((right+left)/2,at.y,(rear+front)/2);
            sink.support(shoe,top,w,d,heat);
            int kinds=loads.size(),nx=(int)Math.ceil(Math.sqrt(kinds)),nz=(kinds+nx-1)/nx;
            double rim=shoe.width()/shoe.span();
            for (int i=0;i<kinds;i++) {
                var load=loads.get(i);
                var goods=load.goods();
                int row=i/nx,columns=Math.min(nx,kinds-row*nx);
                double dx=w*rim/columns,dz=d*rim/nz;
                var base=top.add(dx*((i%nx+.5)-columns*.5),0,dz*(row+.5-nz*.5));
                int bars=kinds==1 && goods.units()>=2?2:1;
                for (int j=0;j<bars;j++) {
                    var place=base.add(0,0,dz*((j+.5)/bars-.5));
                    sink.seated(load.stage(),SawLine.share(goods,goods.units(),j,bars),place,
                            (float)(dx*.966),(float)shoe.height(),(float)(dz*.92/bars),load.heat()>.15);
                }
            }
        }
    }

    private final PressTransfer shoe;
    private final ArrayList<Tray> trays=new ArrayList<>(4);

    PressDeck(PressTransfer shoe) { this.shoe=shoe; }

    void add(Stage stage,Goods goods,Vec3 top,double heat) {
        if (goods.empty()) return;
        var load=new Load(stage,goods,heat);
        double span=shoe.span(),height=shoe.envelope();
        for (var tray:trays) {
            if (Math.abs(tray.at.x-top.x)>span*.012 || Math.abs(tray.at.z-top.z)>span*.012
                    || Math.abs(tray.at.y-top.y)>=height) continue;
            tray.loads.add(load);
            tray.heat=Math.max(heat,tray.heat);
            return;
        }
        var next=new Tray(top,span);
        next.loads.add(load);
        next.heat=heat;
        for (var tray:trays) tray.meet(next,span,height);
        trays.add(next);
    }

    void draw(Sink sink) {
        for (var tray:trays) tray.draw(shoe,sink);
    }
}
