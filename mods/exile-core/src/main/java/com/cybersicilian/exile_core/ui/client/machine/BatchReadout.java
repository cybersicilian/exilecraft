package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import net.minecraft.network.chat.Component;

/** The current operation stays visible while a control owns the inspection strip.
 * A selected recipe, queued order or stack left in the outlet need not be running. */
final class BatchReadout {
    static final int HEIGHT=70;
    private BatchReadout() {}

    static int percent(double share) {
        return bounded(share)>=1?100:min(99,(int)floor(bounded(share)*100+1e-5));
    }

    static int remaining(int ticks,double share) {
        return ticks<=0 || share>=1?0:max(1,(int)ceil((1-bounded(share))*ticks-1e-4));
    }

    static MachinePanel.Quantity product(MachinePanel.Batch batch,boolean running) {
        if (!running || batch==null || batch.products().isEmpty()) return null;
        return batch.products().getFirst();
    }

    static Component label(MachinePanel.Quantity output,Component fallback) {
        if (output==null) return fallback;
        return output.figure().copy().append(" ").append(output.name());
    }

    static void draw(WorldInk ink,int top,MachinePanel panel,double progress) {
        var batch=panel.recipe().batch();
        boolean running=InstrumentMotion.running(panel);
        var output=product(batch,running);
        var reason=panel.state().why();
        var text=running && !reason.getString().isBlank()?reason:InstrumentMotion.status(panel);
        int ticks=running && batch!=null?batch.ticks():0;
        double share=bounded(progress);
        boolean measured=share>0 || running && batch!=null;
        draw(ink,top,panel.state().kind(),label(output,text),output,share,measured,remaining(ticks,share));
    }

    /** A public plate carries state and stroke only. Never retain a private batch after aim changes. */
    static void glance(WorldInk ink,Kind kind,double progress) {
        ink.mould.shoe(12,56,504,HEIGHT-3,1.4,5,0x1b1814,ink.stock.accent());
        boolean measured=progress>0;
        PlateFrame.progress(ink,28,76,measured?378:472,26,bounded(progress),kind);
        if (measured) {
            ink.plane(10);
            ink.text(Component.literal(percent(progress)+"%"),461,89,82,29,CREAM);
        }
    }

    private static void draw(WorldInk ink,int top,Kind kind,Component name,MachinePanel.Quantity output,
                             double share,boolean measured,int left) {
        int rim=ink.stock.rim(),trim=ink.stock.accent();
        ink.push(0,top,1,1);
        ink.mould.shoe(12,1,504,HEIGHT-3,1.4,5,0x1b1814,trim);
        ink.mould.band(15,4,498,HEIGHT-9,4,5.1,1.6,6,rim);
        boolean icon=output!=null && !output.icon().isEmpty() && ink.close;
        if (icon) {
            ink.mould.shoe(21,8,54,52,5.2,7,0x30291f,rim);
            ink.plane(9);
            ink.item(output.icon(),48,34,44,false,false);
        }
        int start=icon?85:28,end=measured?410:500;
        ink.plane(10);
        ink.text(name,(start+end)*.5,measured?22:34,end-start,ink.em(23,28),CREAM);
        if (measured) {
            ink.solid(420,10,1.5,48,7,trim,ink.print);
            ink.text(Component.literal(percent(share)+"%"),466,left>0?23:34,78,ink.em(27,31),LETTER);
            if (left>0) ink.text(MachineRows.duration(left),466,49,78,16,CREAM);
            PlateFrame.progress(ink,start,42,end-start,14,share,kind);
        }
        ink.pop();
    }
}
