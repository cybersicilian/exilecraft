package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Operating;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

/** Independently fitted meters keep their own comparator. A spare automatic
 * position shows that output as a set of fifteen relay windows. The annunciator
 * is used when both stock contacts and timing already have their own cases. */
final class DisplayRelay {
    private DisplayRelay() {}

    static void tap(WorldInk ink,DisplayMotion d,boolean compact,boolean distant) {
        int level=d.view.analog(), frame=iron(ink), trim=alloy(ink);
        double y=compact?127:167;
        if(!distant) {
            CaseFittings.well(ink,48,y-86,432,172,18,33,12,frame,shade(trim,.68));
            for(int i=0;i<2;i++) {
                double x=i==0?70:450;
                ink.mould.shoe(x,y-59,8,118,3,13,frame,trim);
                for(int j=0;j<2;j++)stud(ink,x+4,y-48+j*96,6.3,trim);
            }
        }
        // A tall mark at each group of five remains legible without colour.
        for(int i=0;i<15;i++) {
            boolean on=i<level;
            int x=85+i*24;
            double h=on?76:26;
            ink.solid(x,y-43,20,86,3.03,0xff1f130d,ink.light);
            int light=on?LightTexture.FULL_BRIGHT:ink.light;
            ink.solid(x+2,y+38-h,16,h,4.1,on?0xffd84a27:0xff633730,light);
            ink.solid(x+5,y+38-h,4,h,4.2,on?0xffffbd5a:0xff8a5141,light);
            ink.solid(x+2,y+38-h,16,5,4.3,on?0xffffe69d:0xffac7553,light);
            if(!distant && (i%5==4 || i==0)) ink.solid(x+7,y-58,6,12,4.4,shade(trim,1.3),ink.print);
        }
        if(distant)return;
        if(ink.close) {
            ink.pane(84,y-45,360,90,6.4);
            for(int x:new int[]{127,401}) {
                int offset=x<264?42:-42;
                DisplayCircuit.path(ink,1,trim,6,false,x,-36,x,17,x+offset,59,x+offset,y-45);
            }
        }
        double label=y+110;
        ink.mould.shoe(169,label-27,190,54,3,13,frame,trim);
        ink.solid(224,label-18,3,36,13.5,shade(frame,.42),ink.light);
        ink.solid(227,label-18,1.4,36,13.5,shade(trim,1.48),ink.print);
        glyph(ink,198,label,5.5,0xffbb74,DisplayButtons.symbol(d.view.page()),14);
        ink.plane(14.5);
        ink.text(level+" / 15",291,label,108,32,CREAM);
    }

    static void state(WorldInk ink,DisplayMotion d,boolean compact) {
        int frame=iron(ink),trim=alloy(ink);
        var op=d.view.link().reading().operation();
        double y=compact?108:147;
        double elevation=CaseFittings.tablet(ink);
        CaseFittings.well(ink,62,y-91,404,compact?232:264,22,39,13,frame,shade(trim,.83));
        for(int sign:new int[]{-1,1}) {
            int x=264+sign*145;
            ink.mould.shoe(x-26,y-42,52,101,2.7,9,shade(frame,.53),shade(frame,1.06));
            for(int i=0;i<5;i++) {
                double top=y-31+17*i;
                ink.solid(x-18,top,36,10,9.05,0xff15100b,ink.light);
                ink.solid(x-18,top,36,2,9.2,shade(trim,.94),ink.print);
            }
        }
        int light=op==Operating.HOLD?trim:MachineKit.colour(d.kind);
        var m=ink.mould;
        m.ring(264,y,89,89,2,.87,15,shade(frame,1.2));
        m.ring(264,y,78,78,15,.94,17,trim);
        m.ring(264,y,74,74,17,.92,5,shade(frame,.32));
        m.ring(264,y,69,69,4.9,.05,5.7,shade(light,.47));
        DisplayButtons.pilot(ink,d,264,y,2.48);
        if(ink.close)ink.pane(214,y-50,100,100,16);
        double label=y+(compact?104:123);
        m.shoe(108,label-26,312,52,4.1,elevation,shade(frame,.62),trim);
        ink.plane(elevation+.45);
        ink.text(Component.translatable("exile_core.display.state."+op.id()),264,label,286,34,CREAM);
    }

    /** A return conductor under the seats without a moving ruler. It mates
     * with the ordinary vertical feeds on the same physical coordinates. */
    static void bridge(WorldInk ink,DisplayMotion d) {
        var run=d.view.run();
        double a=run.start()?35:-ConsoleOutline.X,b=run.end()?493:528+ConsoleOutline.X;
        int trim=alloy(ink),hue=DisplayButtons.colour(d.view.link().tuned());
        ink.slab(a,401,b-a,28,1,4,shade(trim,.34),shade(trim,.76));
        ink.solid(a,403,b-a,2,4.12,shade(trim,1.35),ink.print);
        ink.solid(a,407,b-a,17,4.3,0xff21140f,ink.light);
        ink.solid(a,410,b-a,8,4.6,shade(hue,.75),ink.light);
        ink.solid(a,410,b-a,2,4.7,shade(hue,1.52),ink.print);
        if(!ink.close)return;
        for(int x:new int[]{48,476}) {
            ink.mould.shoe(x-15,397,30,37,2,9.5,shade(trim,.58),trim);
            stud(ink,x,415,8.5,trim);
        }
    }
}
