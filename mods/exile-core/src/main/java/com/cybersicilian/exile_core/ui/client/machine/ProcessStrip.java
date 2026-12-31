package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.duration;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Flow and batch are distinct. A preview is never clickable as real stock. */
final class ProcessStrip {
    private record Well(MachinePanel.Buffer buffer, ItemStack sample, Cell action, Component name, String count) {}
    private record Term(ItemStack stack, Component label, Component hint, String join, int width) {}
    private final MachinePanel panel;
    private final InstrumentMotion motion;
    private final Runnable inspect;
    private final List<Well> in, out;
    private final List<Term> terms=new ArrayList<>();
    private final Area inlet, outlet, rail, formula;
    private final Selection cursor;
    private final List<Hit> targets=new ArrayList<>();
    private int span;
    static final class Selection {
        int in, out, page;
    }

    ProcessStrip(MachinePanel panel,CabinetInput input,Font font,Runnable inspect,Selection selection) {
        this.panel=panel;
        this.motion=input.motion;
        this.inspect=inspect;
        cursor=selection;
        inlet=motion.layout.get("flow.in").area();
        outlet=motion.layout.get("flow.out").area();
        rail=motion.layout.get("progress").area();
        formula=motion.layout.get("recipe").area();
        var rows = new MachineRows(font,390,panel,input.send);
        in=wells(rows,MachinePanels.IN,panel.flow().in());
        out=wells(rows,MachinePanels.OUT,panel.flow().out());
        cursor.in=min(cursor.in,max(0,in.size()-1));
        cursor.out=min(cursor.out,max(0,out.size()-1));
        var batch=panel.recipe().batch();
        var desc=tr("progress",Math.round(panel.flow().progress()*100)).copy();
        if (batch!=null) {
            addTerms(font,batch.costs(),true);
            addTerms(font,batch.products(),false);
            if (batch.ticks()>0) {
                var t=duration(batch.ticks()).copy();
                if(batch.limit()>1) t.append(" ").append(tr("batch.jobs",batch.limit()));
                var explanation=tr("batch.period",duration(batch.ticks())).copy();
                if(batch.limit()>1) explanation.append(" · ").append(tr("batch.limit",batch.limit()));
                add(font,ItemStack.EMPTY,t,explanation,"/");
                desc.append(" · ").append(tr("batch.time",duration(Math.round(batch.ticks()*(1-panel.flow().progress())))));
            }
        }
        targets.add(new Hit(rail,cell(rail,desc,tr("hardware.inspector"),inspect),null,-1));
    }

    private List<Well> wells(MachineRows rows,String side,List<MachinePanel.Buffer> all) {
        List<Well> result=new ArrayList<>();
        for(int i=0;i<all.size();i++) {
            var b=all.get(i);
            var c=rows.buffer(b,side,i,94);
            var sample=rows.sample(side,i,b);
            var item=b.stack().isEmpty()?sample:b.stack();
            var name=item.isEmpty()?tr("side."+side):item.getHoverName();
            var quantity=b.quantity().isEmpty()?number(b.stack().getCount()):quantity(b.quantity());
            result.add(new Well(b,sample,c.withItem(item),name,quantity));
        }
        return result;
    }

    private void addTerms(Font font,List<MachinePanel.Quantity> all,boolean cost) {
        boolean first=true;
        for(var q:all) {
            String value=q.figure().getString();
            var text=q.figure().copy();
            if (value.startsWith("×")) text=Component.literal(value.substring(1)).append(" ").append(q.name());
            else if (q.channel().equals("tank") || value.endsWith("mB"))
                text.append(" ").append(q.name().getString().equals(tr("reading.argon").getString())?tr("hardware.argon"):q.name());
            String join=first?cost?"":"→":"+";
            add(font,q.icon(),text,tr(cost?"batch.cost":"batch.yield",q.name(),q.figure()),join);
            first=false;
        }
    }

    private void add(Font font,ItemStack stack,Component text,Component info,String join) {
        int width=min(107,font.width(text))+(stack.isEmpty()?0:14)+(join.isEmpty()?0:13)+6;
        terms.add(new Term(stack,text,info,join,width));
        span+=width;
    }

    boolean scroll(double x,double y,int by) {
        if (inlet.has(x,y) && in.size()>1) { cursor.in=floorMod(cursor.in+by,in.size());return true; }
        if (outlet.has(x,y) && out.size()>1) { cursor.out=floorMod(cursor.out+by,out.size());return true; }
        return false;
    }

    void draw(CabinetInk ink,List<Hit> hits) {
        ink.die(STRIP,11,145);
        progress(ink);
        well(ink,true,hits);
        well(ink,false,hits);
        recipe(ink,hits);
        hits.addAll(targets);
    }

    /** An unambiguous well uses the very same transfer as Work. A bank of several
     * different stacks cannot safely identify a slot from an aggregate lamp. */
    void wallStock(List<Hit> hits,boolean input,Area box) {
        var entries=input?in:out;
        if (entries.size()==1) hits.add(new Hit(box,entries.getFirst().action(),null,-1));
        else if (!entries.isEmpty()) hits.add(new Hit(box,cell(box,tr(input?"side.in":"side.out"),
                tr("hardware.inspector"),inspect),null,-1));
    }

    private void well(CabinetInk ink,boolean input,List<Hit> hits) {
        var a=input?inlet:outlet;
        var entries=input?in:out;
        int active=input?cursor.in:cursor.out;
        ink.die(STOCK,a);
        if (entries.isEmpty()) {
            var ports=panel.ports().stream().filter(p->input?switch(p.link()){
                case ITEM_IN,POWER_IN,FLUID_IN,FUEL -> true; default -> false;
            }:switch(p.link()){
                case ITEM_OUT,POWER_OUT,FLUID_OUT,CHUTE -> true; default -> false;
            }).toList();
            ink.die(ports.isEmpty()?EMPTY:SPROCKET,a.x()+13,a.y()+10,22,22);
            ink.text(tr(input?"side.in":"side.out"),a.x()+69,a.y()+14,38,8,LETTER);
            var name=ports.isEmpty()?tr("hardware.none"):tr("hardware.portCount",ports.size());
            ink.text(name,a.x()+69,a.y()+30,39,7,MUTE);
            hits.add(new Hit(a,cell(a,name,tr("hardware.inspector"),inspect),null,-1));
            return;
        }
        var well=entries.get(active);
        var b=well.buffer();
        boolean ghost=b.stack().isEmpty();
        var stack=ghost?well.sample():b.stack();
        double scale=1+(input?.08*motion.seat():0);
        if (!stack.isEmpty()) {
            if (ghost) ink.item(stack,a.x()+24,a.cy(),30.5*scale,false,true);
            else ink.stock(stack,a.x()+24,a.cy(),30.5*scale);
        }
        else ink.die(EMPTY,a.x()+12,a.y()+9,23,23);
        if (b.locked()) ink.die(LOCK,a.x()+4,a.y()+4,10,11);
        ink.pair(well.name(),a.x()+69,a.y()+14.6,40,17.6,ghost?MUTE:CREAM);
        ink.text(well.count(),a.x()+69,a.y()+30.8,39,8,CREAM);
        if (b.fill()>0) ink.tile(a.x()+50,a.y()+24.2,37*min(1,b.fill()),.84,0xff000000|b.tint());
        if (entries.size()>1) {
            var next=new Area(a.x()+4,a.y()+4,21,11);
            ink.die(TAG,next);
            ink.text((active+1)+"/"+entries.size(),next.cx(),next.cy(),15,6.4,CREAM);
            var more=cell(next,tr("hardware.stack",active+1,entries.size()),tr("hardware.cycle"),() -> scroll(a.cx(),a.cy(),1));
            hits.add(new Hit(next,more,null,-1));
        }
        var link=input?MachinePanel.Link.ITEM_IN:MachinePanel.Link.ITEM_OUT;
        var pos=panel.ports().stream().filter(p->p.link()==link).findFirst().map(MachinePanel.Port::at).orElse(null);
        hits.add(new Hit(a,well.action().pointing(pos),null,-1));
    }

    private void progress(CabinetInk ink) {
        var batch=panel.recipe().batch();
        boolean thermal=motion.rig.firebox();
        double share=motion.progress();
        int pct=share>=1?100:min(99,(int)floor(share*100+1e-5));
        var readout=Component.literal(pct+"%");
        boolean noProgress=batch==null && share<=0 && panel.flow().out().isEmpty();
        if (noProgress) readout=InstrumentMotion.status(panel).copy();
        else if (batch!=null && batch.ticks()>0 && share<1)
            readout.append("    ").append(duration(max(1,(int)ceil((1-share)*batch.ticks()-1e-4))));
        else if (!InstrumentMotion.running(panel)) readout.append("   ").append(InstrumentMotion.status(panel));
        ink.push(rail.x(),rail.y(),rail.w()/310.,rail.h()/39.);
        if (thermal) {
            ink.die(PIPE,-5,9,47,23);
            ink.die(PIPE,110,9,31,23);
            ink.die(PIPE,269,9,46,23);
            MachineDrive.firebox(ink,31,-1,87,42,motion);
            ink.die(BATTERY,128,13,145,20);
            for(int i=0;i<24;i++) {
                double x=134.6+i*5.52;
                ink.die((i+1)<=share*24?CELL:LINE,x,18.5,5.5,8.5);
            }
            ink.die(LINEAR,161,.2,79,14.8);
            ink.text(readout,200.5,7.2,64,8.5,CREAM);
            ink.die(CURSOR,128.6+share*132.5,12.4,12,18.7);
        } else {
            ink.die(SCALE_BEAM,31.5,11.8);
            ink.die(CURSOR,39.5+share*219,11,12,19);
            ink.text(readout,155,7,164,8.9,CREAM);
        }
        ink.pop();
    }

    private void recipe(CabinetInk ink,List<Hit> hits) {
        var a=formula;
        if (terms.isEmpty()) {
            ink.die(BRIEF,a);
            var q=panel.recipe().queue();
            Component desc=q.isEmpty()?panel.state().why():q.getFirst().getHoverName();
            if (desc.getString().isEmpty()) desc=panel.name();
            if (!q.isEmpty()) ink.item(q.getFirst(),a.x()+17,a.cy(),11,false,false);
            ink.text(desc,a.cx(),a.cy(),a.w()-50,7.5,CREAM);
            hits.add(new Hit(a,cell(a,desc,tr("hardware.inspector"),inspect),null,-1));
            return;
        }
        int w=clamp(span+22,min(193,a.w()),a.w());
        int left=a.x()+(a.w()-w)/2;
        ink.die(BRIEF,left,a.y(),w,a.h());
        double s=min(1.,(w-17.)/max(1,span));
        double x=a.cx()-span*s*.5;
        for(var term:terms) {
            double start=x;
            if(!term.join().isEmpty()){
                ink.text(term.join(),x+6*s,a.cy(),11*s,8.5,LETTER);x+=13*s;
            }
            if(!term.stack().isEmpty()){
                ink.item(term.stack(),x+7*s,a.cy(),12*s,false,false);x+=14*s;
            }
            double end=start+term.width()*s;
            ink.text(term.label(),(x+end)*.5,a.cy(),max(1,end-x-3*s),7.8,CREAM);
            var b=new Area((int)start,a.y(),max(1,(int)end-(int)start),a.h());
            var c=cell(b,term.hint(),tr("hardware.inspector"),inspect).withItem(term.stack());
            hits.add(new Hit(b,c,null,-1));
            x=end;
        }
    }
}
