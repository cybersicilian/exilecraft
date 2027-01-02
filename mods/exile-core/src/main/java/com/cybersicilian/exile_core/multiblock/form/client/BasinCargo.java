package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Sink;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.View;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import com.cybersicilian.exile_core.power.mill.MillstoneBasin;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;

/** One held sample follows the grind around the exposed half of the trough.
 * Work advances with paid shaft travel in either direction. The signed bearing
 * independently determines when a roller or scraper covers that sample. */
final class BasinCargo {
    private BasinCargo() {}

    static boolean applies(FormedMasterBlockEntity m) {
        return MillstoneBasin.ID.equals(m.definition()) || MillstoneBasin.WIDE.equals(m.definition());
    }

    static void draw(FormedMasterBlockEntity m,Route path,View view,float partial,float age,Sink sink) {
        if (!view.bed().empty()) {
            feed(path,view.bed(),MillstoneBasin.travel(m,partial),MillstoneBasin.degrees(m,partial),
                    MillstoneBasin.WIDE.equals(m.definition()),sink);
        }
        // Only already retained rolls may descend from the hood. A receipt
        // without stock (collected, exported or spilled) never recreates it.
        table(path,view,age,sink);
    }

    private static void feed(Route path,Goods held,float work,float angle,boolean wide,Sink sink) {
        Vec3 mouth=path.feed().at();
        float size=path.size();
        int queued=held.units()-1;
        if (queued>0) {
            float stack=Math.min(.18f,.045f+.022f*(float)Math.sqrt(queued));
            sink.seated(Stage.QUEUED,new Goods(held.sample(),queued),mouth.add(0,0,.15),size,stack,size,false);
        }
        var piece=new Goods(held.sample(),1);
        if (work<.1f) {
            float width=size*(1-ramp(work/.1f));
            if (width>.002f)
                sink.seated(Stage.FEED,piece,mouth.add(0,0,-.15),width,width*.47f,width,false);
            return;
        }
        // The throat and the sifter are enclosed through the retaining wall.
        // Appear on the stone side, travel along the worn band and tuck back in.
        Vec3 west=path.tool().at(), east=path.release().at();
        var hub=west.lerp(east,.5);
        double radius=(east.x-west.x)*8;
        double arc=Math.PI*(1+ramp((work-.21f)/.69f));
        float entry=ramp((work-.1f)/.11f), exit=ramp((work-.90f)/.10f);
        double lane=radius+4*(1-entry+exit);
        float width=size*entry*(1-exit)*(.97f-.31f*work);
        double height=Math.min(size*(.52-.31*work),clearance(lane,arc,Math.toRadians(angle),width*16,wide)/16);
        if (height<=.001 || width<=.002) return; // Hidden at the actual contact patch.
        Vec3 at=hub.add(lane*Math.cos(arc)/16,0,-lane*Math.sin(arc)/16);
        sink.seated(Stage.TOOL,piece,at,width,(float)height,width,false);
    }

    // In model pixels. The broadest possible corner determines tyre clearance.
    static double clearance(double lane,double arc,double spindle,double width,boolean wide) {
        double spacing=wide ? Math.PI/2 : Math.PI;
        double half=width*Math.sqrt(.5);
        double wheel=wide?12:10.5;
        double theta=Math.IEEEremainder(arc-spindle,spacing);
        double near=Math.max(0,lane*Math.abs(Math.sin(theta))-half);
        double head=wheel-Math.sqrt(Math.max(0,wheel*wheel-near*near))-.09;
        double rake=Math.IEEEremainder(arc-spindle-Math.PI/4,spacing);
        if (lane*Math.abs(Math.sin(rake))<half+.82) head=Math.min(head,.27);
        return Math.max(0,head);
    }

    private static float ramp(float t) {
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }

    private static void table(Route path,View view,float age,Sink sink) {
        int count=view.bin().size();
        if (count==0) return;
        int cols=Math.min(4,count), rows=Math.ceilDiv(count,cols);
        float pitch=10.9f/cols, step=4.18f/rows;
        float descent=ramp(age*Math.max(1,view.job().period()/16f));
        int index=0;
        for (var stack:view.bin()) {
            int fresh=0;
            if (descent<1 && "TABLE".equals(view.job().destination()))
                for (var roll:view.job().unshipped()) if (roll.matches(stack.sample()))
                    fresh=Math.min(stack.units(),roll.units());
            int old=stack.units()-fresh;
            double z=((index%cols)-(cols-1)*.5)*pitch;
            Vec3 base=path.bin().at().add(0,(index/cols)*step/16,z/16);
            float bottom=old>0 && fresh>0 ? step*.48f : 0;
            if (old>0) product(sink,Stage.BIN,stack,old,base,pitch,bottom>0?bottom:step,1);
            if (fresh>0)
                product(sink,Stage.RELEASE,stack,fresh,base.add(0,bottom/16,0),pitch,step-bottom,descent);
            index++;
        }
    }

    private static void product(Sink sink,Stage stage,Goods goods,int units,Vec3 base,
                                float column,float row,float down) {
        float width=Math.min(column-.18f,row-.10f)/16;
        float height=width*down;
        if (height<=.001f) return;
        var at=base.add(0,(row/16-width)*(1-down)+width-height*.5,0);
        // Present the face of the native item to the aperture under the copper
        // hood. Cancel the loose-item pitch only for non-block geometry.
        boolean block=goods.sample().getItem() instanceof BlockItem && goods.sample().getComponentsPatch().isEmpty();
        float scale=block?1:1/1.35f;
        sink.put(stage,new Goods(goods.sample(),units),at,width*scale,height*scale,.078f*scale,90,block?0:28,false);
    }
}
