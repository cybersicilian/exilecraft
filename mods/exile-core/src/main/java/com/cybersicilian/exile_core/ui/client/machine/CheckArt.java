package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile.rules.ProcessJob;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Diagnostics share the panel's registered costs, native item art, model and timestamped observations. */
final class CheckArt {
    private CheckArt() {}
    private static final int BROWN=0x34190b;

    static int count(MeterSample s) {
        return switch(s.dial().face()) {
            case BATCH_SUPPLY,INTERLOCKS -> s.flags().size();
            case FAULT_LOG -> s.panel().signals().changes().size();
            case CYCLE_STAGE -> s.panel().jobs().isEmpty()?0:s.panel().jobs().getFirst().chips().size();
            default -> 0;
        };
    }
    static Component describe(MeterSample s,int offset) {
        var text=Component.empty();
        int n=count(s);
        for(int j=offset;j<min(n,offset+3);j++) {
            if (j>offset) text.append("\n");
            switch(s.dial().face()) {
                case BATCH_SUPPLY -> {
                    var point=s.flags().get(j);
                    var quantity=cost(s.panel(),point);
                    if (quantity!=null) {
                        text.append(quantity.name()).append(" · ");
                        var c=s.panel().signals().content(quantity.channel());
                        if (c!=null && !c.empty() && c.kind()==PanelResource.Kind.FLUID)
                            text.append(PanelResource.fluidName(c.fluid())).append(" · ");
                    }
                    text.append(amount(point)).append(" ").append(MeterSample.unit(point));
                }
                case INTERLOCKS -> {
                    var f=s.flags().get(j);
                    text.append(Component.translatable(f.label())).append(" · ")
                            .append(tr(f.value()>=f.threshold()?"dial.ready":"dial.not_ready"));
                }
                case FAULT_LOG -> {
                    var event=s.panel().signals().changes().get(n-1-j);
                    text.append(stamp(event)).append(" · ").append(tr("state."+event.kind().id())).append(" · ").append(event.reason());
                }
                case CYCLE_STAGE -> {
                    var chip=s.panel().jobs().getFirst().chips().get(j);
                    text.append(chip.icon().getHoverName()).append(" ").append(chip.figure()).append(" ").append(chip.why());
                }
                default -> {}
            }
        }
        if (n>3) text.append("\n").append(tr("dial.paging",1+offset/3,ceilDiv(n,3)));
        if (s.dial().face()==InstrumentRack.Face.FAULT_LOG) text.append("\n").append(tr("dial.help.fault_log"));
        return n>0?text:s.help();
    }

    static void draw(InstrumentCanvas ink,MeterMotion m,int offset) {
        var s=m.sample;
        switch(s.dial().face()) {
            case BATCH_SUPPLY -> supply(ink,m,offset);
            case OUTLET -> conveyor(ink,m);
            case CYCLE_STAGE -> stages(ink,m,offset);
            case POWER_RESERVE -> reserve(ink,m);
            case INTERLOCKS -> interlocks(ink,m,offset);
            case DIRECTION -> direction(ink,m);
            case WEAR -> wear(ink,m);
            case FAULT_LOG -> tape(ink,m,offset);
            case PORT_FINDER -> {} // Real batched block model, projected outside the 2D transform.
            default -> throw new IllegalArgumentException("Not a diagnostic face");
        }
    }

    private static String amount(PanelSignals.Point point) {
        return MachineUnits.number(point,point.value(),2)+"/"+MachineUnits.number(point,point.threshold(),2);
    }
    private static MachinePanel.Quantity cost(MachinePanel panel,PanelSignals.Point point) {
        int id=Integer.parseInt(point.key().substring(7));
        var batch=panel.recipe().batch();
        return batch!=null && id<batch.costs().size()?batch.costs().get(id):null;
    }
    private static void supply(InstrumentCanvas ink,MeterMotion m,int offset) {
        var s=m.sample;
        int n=min(3,s.flags().size()-offset);
        for(int i=0;i<n;i++) {
            double x=50+(i-(n-1)*.5)*32.5;
            var flag=s.flags().get(i+offset);
            var q=cost(s.panel(),flag);
            boolean low=flag.value()<flag.threshold();
            double drop=3.5*(1-m.age());
            if (low) {
                ink.shade(InstrumentSprite.HALO,x-21,0,42,44,0xff3006,.5+.5*m.pulse());
                ink.tint(BULKHEAD,x-15.25,6.6,30.5,34,0xff471f,1);
            } else ink.die(BULKHEAD,x-15.25,6.6,30.5,34);
            if (q!=null) {
                var glass=m.glass(q.channel());
                if (glass!=null && glass.known() && glass.sample().kind()!=PanelResource.Kind.ITEM)
                    MediumArt.window(ink,glass,x,23.8,17,25);
                else ink.item(q.icon(),x,23.8-drop,21,false,flag.value()==0);
            }
            if (low) {
                ink.die(CROSS,x+6,2,11,11);
            }
            if (ink.font.width(amount(flag))<=40) {
                ink.die(NUMBER,x-15.5,42.4,31,12);
                ink.text(amount(flag),x,48.5,26.7,6.3,low?0xffc38a:CREAM);
            } else {
                ink.die(NUMBER,x-16,41,32,17.3);
                ink.text(MachineUnits.number(flag,flag.value(),2),x,46.23,26.6,5.62,low?0xffc38a:CREAM);
                ink.text("/"+MachineUnits.number(flag,flag.threshold(),2),x,52.9,26.6,5.44,CREAM);
            }
        }
    }
    private static void conveyor(InstrumentCanvas ink,MeterMotion m) {
        var p=m.sample.panel();
        boolean shut=m.sample.warning();
        ink.die(BELT,3,29,92,27);
        for(int j=0;j<7;j++) rotate(ink,GEAR,14+j*11.7,41.7,10.5,10.5,360*m.turn());
        var out=p.flow().out();
        for(int j=0;j<min(out.size(),3);j++) {
            var stack=out.get(j).stack();
            if(stack.isEmpty()) continue;
            double x=60-21*j+sin(PI*2*m.turn())*1.1;
            ink.item(stack,x,23,21,false,false);
        }
        double raised=14*(1-m.measure());
        ink.die(STOPPER,74,7-raised*.39,21,46-raised*.61);
        if (shut) ink.shade(InstrumentSprite.HALO,70,0,29,26,0xff4324,m.pulse());
        ink.die(shut?CROSS:CHECK,77.65,5.1,13.7,13.7);
    }
    private static void stages(InstrumentCanvas ink,MeterMotion m,int offset) {
        var p=m.sample.panel();
        ink.die(PIPE_TEE,8,3);
        var batch=p.recipe().batch();
        List<MachinePanel.Chip> chips=p.jobs().isEmpty()?List.of():p.jobs().getFirst().chips();
        for(int j=0;j<3;j++) {
            int x=18+j*32;
            ItemStack item=ItemStack.EMPTY;
            boolean live=false,fault=false,ghost=false;
            if(!chips.isEmpty()) {
                if (offset+j>=chips.size()) continue;
                var c=chips.get(offset+j);
                live=c.status()==ProcessJob.Status.RUNNING;
                fault=c.status()==ProcessJob.Status.STOPPED;
                item=c.icon();
            } else if (j==0) {
                item=first(p.flow().in());
                if (item.isEmpty() && batch!=null && !batch.costs().isEmpty()) {
                    item=batch.costs().getFirst().icon();
                    ghost=true;
                }
                fault=p.state().kind()==MachinePanel.Kind.STARVED;
            } else if(j==1) {
                live=m.drive.moving();
                fault=p.state().kind()==MachinePanel.Kind.HOT;
            } else {
                item=first(p.flow().out());
                if (item.isEmpty() && batch!=null && !batch.products().isEmpty()) {
                    item=batch.products().getFirst().icon();
                    ghost=true;
                }
                fault=p.state().kind()==MachinePanel.Kind.BLOCKED;
            }
            if(live || fault) ink.shade(InstrumentSprite.HALO,x-25,6,50,50,fault?0xff411e:0xffbd39,.9);
            ink.die(RING,x-16.9,13,33.8,33.8);
            if(!item.isEmpty()) ink.item(item,x,30,18.7,false,ghost);
            else if(j==1 && m.drive.rig.firebox()) {
                ink.die(InstrumentSprite.CHAMBER,x-11.3,19,22.6,22);
                if(live) ink.die(InstrumentSprite.FIRE,x-8.2,24+sin(PI*6*m.turn()),16.4,11);
            } else if (j==1) rotate(ink,GEAR,x,30,21,21,m.turn()*360);
            if (j==1 && live && chips.isEmpty() && batch!=null) {
                double progress=bounded(m.drive.progress());
                var from=first(p.flow().in());
                if (!from.isEmpty() && progress<.48)
                    ink.item(from,x-6+12*progress,30,14*(1-progress),false,false);
                if (progress>.55 && !batch.products().isEmpty())
                    ink.item(batch.products().getFirst().icon(),x+6*(progress-.55),30,16*progress,false,true);
            }
            if(fault) ink.die(CROSS,x+6,11,11,11);
            else lamp(ink,x,12.3,3.63,live);
        }
        ink.die(RAIL,14,49,72,9);
        double d=65*bounded(m.drive.progress());
        if (d>0) {
            ink.tile(17.5,52.3,d,2.6,0xffec8c16);
            ink.tile(17.5,52.5,d,.74,0xfffff0a6);
        }
    }
    private static void reserve(InstrumentCanvas ink,MeterMotion m) {
        ink.die(RESERVOIR,1.5,13);
        double d=79*m.measure();
        if (d>0) {
            ink.tile(10.5,21,d,10,0xff000000|m.sample.dial().accent());
            ink.tile(10.5,21.5,d,2.2,0x85fff4ca);
            ink.tile(10.5,29,d,2,0x77290f07);
            ink.tile(10.5,23,d,.82,0xfffce8a5);
            for(int j=0;j<11;j++) {
                double x=(j*.3287+m.turn())%1*d;
                ink.die(SPRITE,9.56+x,24+sin(j*27+2*PI*m.turn())*1.61,2.34,2.34);
            }
        }
        for(int i=0;i<=16;i++) ink.tile(10+i*79./16,11+(i%4==0?0:3),.78,i%4==0?6:3,0xffffcf83);
        ink.die(MARKER,6.1+79*bounded(m.sample.physical(m.sample.limit())),6.2,8.8,10.1);
    }
    private static void interlocks(InstrumentCanvas ink,MeterMotion m,int offset) {
        var flags=m.sample.flags();
        int n=min(3,flags.size()-offset);
        for(int j=0;j<n;j++) {
            double y=30+(j-(n-1)*.5)*18.5;
            var flag=flags.get(offset+j);
            boolean ok=flag.value()>=flag.threshold();
            ink.die(HOSE,11,y-4,24,8);
            ink.die(TICKET,25,y-7.8,71,15.6);
            var name=Component.translatable(flag.label());
            ink.lettering(name,59.4,y,55,7.6,BROWN,false);
            if (!ok) ink.shade(InstrumentSprite.HALO,1,y-14,28,28,0xff240a,.55+m.pulse()*.37);
            ink.die(ok?CHECK:CROSS,5,y-8.45,16.9,16.9);
        }
    }
    private static void direction(InstrumentCanvas ink,MeterMotion m) {
        ink.die(HOSE,0,19);
        rotate(ink,GEAR,31,30,48,48,360*m.turn());
        rotate(ink,GEAR,72,30,39,39,11.25-360*m.turn());
        double d=signum(m.sample.amount());
        arc(ink,31,30,14,-90-49*d,98*d,CREAM);
        arc(ink,72,30,11,-90+49*d,-98*d,CREAM);
    }
    private static void wear(InstrumentCanvas ink,MeterMotion m) {
        ink.die(HOSE,1,19,74,22);
        if (m.medium.present() && !m.medium.sample().item().isEmpty()) {
            ink.pivot(38,30,14*sin(PI*m.age()));
            ink.item(m.medium.sample().item(),38,30,43,false,false);
            ink.pop();
        } else rotate(ink,SAW,38,30,58,58,m.turn()*360);
        double flash=1-m.age();
        if (flash>0) ink.shade(InstrumentSprite.HALO,14,6,48,48,m.sample.dial().accent(),flash*.75);
        ink.die(BULKHEAD,72,2,23,56);
        int count=m.sample.dial().segments();
        double dh=46./count;
        for(int j=0;j<count;j++) {
            double y=53-dh*(j+1);
            boolean lit=j+.5<m.measure()*count;
            ink.tile(76,y,15,max(.75,dh-.75),lit?0xff000000|m.sample.dial().accent():0xff412a18);
            ink.tile(76,y,15,.5,lit?0xfffff1cc:0xff715036);
        }
    }
    private static String stamp(PanelSignals.Change event) {
        long time=floorMod(event.dayTime()+6000,24000);
        return String.format(Locale.ROOT,"%02d:%02d",time/1000,time%1000*60/1000);
    }
    private static void tape(InstrumentCanvas ink,MeterMotion m,int offset) {
        ink.die(TAPE,1,3);
        var changes=m.sample.panel().signals().changes();
        double shift=offset==0?(1-m.age())*11:0;
        ink.clip(new Area(15,10,70,38));
        for(int j=0;j<4;j++) {
            int k=changes.size()-1-offset-j;
            if (k<0) break;
            var change=changes.get(k);
            var text=change.reason().getString().isBlank()?tr("state."+change.kind().id()):change.reason();
            double y=38-j*11+shift;
            ink.lettering(Component.literal(stamp(change)),27.9,y,20.9,6.57,BROWN,false);
            ink.lettering(text,59.55,y,40.2,6.54,BROWN,false);
        }
        ink.unclip();
        ink.pivot(81,38,90); ink.die(MARKER,77.8,35.1,6.4,5.8); ink.pop();
    }

    private static ItemStack first(List<MachinePanel.Buffer> slots) {
        for (var b:slots) if (!b.stack().isEmpty()) return b.stack();
        return ItemStack.EMPTY;
    }
}
