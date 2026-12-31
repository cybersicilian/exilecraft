package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** The port selector has no world or renderer dependency. A button addresses the real
 * endpoint, including distinct fittings on the same block. Only its reading may alias. */
final class MachineModel {
    record Key(Area box,int index) {}
    record Strip(Area select,@Nullable Area earlier,@Nullable Area later,List<Key> keys) {}
    private Port pin, hover;
    private double lastX,lastY;
    private boolean turning;
    private Hit compass;
    private final java.util.IdentityHashMap<Hit,Port> sockets=new java.util.IdentityHashMap<>();

    private boolean select(Port port) {
        pin=port;
        hover=null;
        turning=true;
        return true;
    }

    boolean cycle(MachinePanel panel,int by) {
        var ports=panel.ports();
        if(ports.isEmpty() || by==0)return false;
        int i=ports.indexOf(port(panel));
        return select(ports.get(floorMod(i+by,ports.size())));
    }

    /** The arrows turn the whole row. The wheel still has one detent per port. */
    private void bank(MachinePanel p,int size,int by) {
        var ports=p.ports();
        if(ports.size()<=size)return;
        int row=ports.indexOf(port(p))/size;
        int total=(ports.size()+size-1)/size;
        select(ports.get(floorMod(row+by,total)*size));
    }

    void resetPin() { pin=hover=null; turning=false; compass=null; sockets.clear(); }
    void leave() { hover=null; turning=false; }
    @Nullable Hit wheelFocus() { return turning?compass:null; }

    @Nullable Port port(MachinePanel p) {
        if(p.ports().isEmpty())return null;
        if(hover!=null && p.ports().contains(hover))return hover;
        if(pin!=null && p.ports().contains(pin))return pin;
        for(var point:p.ports())if(point.at().equals(p.state().at()))return point;
        return p.ports().getFirst();
    }

    /** Keep socket locations stable during hover. The last bank can have fewer keys.
     * A tiny inset still offers forward, reverse and locate on the main instrument. */
    private static int columns(Area b) { return min(3,max(1,(b.w()-8)/20)); }
    private static int rows(Area b,int size) { return size>3 && b.h()>=80?2:1; }

    static Strip strip(Area b,int size,int focus) {
        if(size<1 || b.w()<40 || b.h()<41)return new Strip(b,null,null,List.of());
        int rows=rows(b,size),cols=columns(b);
        int step=rows*cols;
        int first=clamp(focus,0,size-1)/step*step;
        int count=min(step,size-first), width=b.w()-8;
        int y=b.bottom()-4-rows*min(25,(b.h()-9)/(rows+1));
        int h=(b.bottom()-4-y)/rows;
        var keys=new ArrayList<Key>();
        for(int i=0;i<count;i++) {
            int j=i%cols,n=min(cols,count-i+j);
            int x0=b.x()+4+width*j/n, x1=b.x()+4+width*(j+1)/n;
            keys.add(new Key(new Area(x0,y+i/cols*h,x1-x0,h),first+i));
        }
        var dial=new Area(b.x()+4,b.y()+3,width,y-b.y()-4);
        if(size<=step || dial.w()<48 || dial.h()<20)
            return new Strip(dial,null,null,List.copyOf(keys));
        int w=min(22,dial.w()/4);
        return new Strip(new Area(dial.x()+w,dial.y(),dial.w()-2*w,dial.h()),
                new Area(dial.x(),dial.y(),w,dial.h()),new Area(dial.end()-w,dial.y(),w,dial.h()),List.copyOf(keys));
    }

    private Strip strip(Area b,MachinePanel p) {
        return strip(b,p.ports().size(),p.ports().isEmpty()?0:max(0,p.ports().indexOf(port(p))));
    }

    void add(Area box,MachinePanel panel,List<Hit> hits,double mx,double my,
             Consumer<Port> show,Runnable locate) {
        hover=null;
        sockets.clear();
        if(pin!=null && !panel.ports().contains(pin))resetPin();
        // Redrawing under a stationary pointer must not undo the previous
        // wheel selection. Moving onto a different socket resumes direct focus.
        if(Math.abs(lastX-mx)>.02 || Math.abs(lastY-my)>.02)turning=false;
        lastX=mx;lastY=my;
        var face=strip(box,panel);
        if(face.earlier()!=null) {
            int size=rows(box,panel.ports().size())*columns(box);
            step(hits,face.earlier(),panel,size,-1);
            step(hits,face.later(),panel,size,1);
        }
        for(var key:face.keys()) {
            var p=panel.ports().get(key.index());
            if(!turning && key.box().has(mx,my))hover=p;
            var hit=new Cell(key.box().w(),PortTable.name(p),details(panel,p,PortTable.help(p)),
                    ()->show.accept(p),()->cycle(panel,1),locate,CabinetInput.PRINTED);
            var socket=new Hit(key.box(),hit.pointing(p.at()),null,-1);
            sockets.put(socket,p);
            hits.add(socket);
        }
        var selected=port(panel);
        var title=selected==null?panel.name():PortTable.name(selected);
        var help=tr("hardware.modelHelp");
        var button=new Cell(face.select().w(),title,selected==null?tr("action.locate",panel.at().toShortString()):
                details(panel,selected,help),selected==null?locate:()->show.accept(selected),
                selected==null?null:()->cycle(panel,1),locate,CabinetInput.PRINTED);
        compass=new Hit(face.select(),button.pointing(selected==null?panel.at():selected.at()),null,-1);
        hits.add(compass);
    }

    /** Prompt, outline and click must agree after the wheel moves one detent.
     * A bank arrow remains usable in place. Movement returns control to the hand. */
    @Nullable Hit pointed(@Nullable Hit hit,double x,double y) {
        return turning && compass!=null && sockets.containsKey(hit) &&
                abs(x-lastX)<=.02 && abs(y-lastY)<=.02 ? compass : hit;
    }

    @Nullable Port indicated(MachinePanel panel,@Nullable Hit hit) {
        var direct=sockets.get(hit);
        if(direct!=null && panel.ports().contains(direct))return direct;
        return addressed(panel,hit==null?null:hit.cell().target());
    }

    private void step(List<Hit> hits,Area box,MachinePanel panel,int size,int by) {
        var button=new Cell(box.w(),tr(by<0?"dial.earlier":"dial.later"),null,
                ()->bank(panel,size,by),()->bank(panel,size,-by),null,CabinetInput.PRINTED);
        hits.add(new Hit(box,button,null,-1));
    }

    void draw(InstrumentCanvas ink,Area box,MachinePanel p,@Nullable BlockPos target) {
        PortPlate.draw(ink,box,p,strip(box,p),addressed(p,target));
    }

    void focus(InstrumentCanvas ink,Area box,MachinePanel p,@Nullable Hit hit) {
        PortPlate.draw(ink,box,p,strip(box,p),indicated(p,hit));
    }

    @Nullable private Port addressed(MachinePanel p,@Nullable BlockPos target) {
        var focus=port(p);
        if(target!=null && (focus==null || !focus.at().equals(target)))
            for(var port:p.ports())if(port.at().equals(target)){focus=port;break;}
        return focus;
    }


    static Component details(MachinePanel panel,MachinePanel.Port port,Component help) {
        int index=port.resourceIndex(panel.ports());
        if (index<0) return help;
        var result=Component.empty();
        int n=0;
        for (var c:panel.signals().contents()) {
            if (c.port()!=index || !c.matches(port.link())) continue;
            if (n++>0) result.append("\n");
            if (n>7) { result.append("…");break; }
            result.append(Integer.toString(c.slot()+1)).append(" · ");
            if (c.empty()) result.append(tr("empty"));
            else switch(c.kind()) {
                case FLUID -> result.append(PanelResource.fluidName(c.fluid()));
                case ITEM -> result.append(c.item().getHoverName());
                case ENERGY -> result.append(MachineUnits.energyName(c));
            }
            result.append(" · ").append(MachineUnits.contents(c));
        }
        return n==0?help:result.append("\n").append(help);
    }
}
