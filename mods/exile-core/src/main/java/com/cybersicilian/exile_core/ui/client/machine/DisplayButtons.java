package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.DisplayKeys.*;
import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Channel;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Operating;
import net.minecraft.network.chat.Component;

/** The crossbar carries actual local selector keys. Shape, depressed height and
 * a telltale stay readable without motion, hover, a colour code or a shader. */
final class DisplayButtons {
    static final int[] AUTO={14,17,31,17,17}, WORK={4,14,21,4,14}, CLOCK={14,21,29,17,14};
    static final int[] ONE={14,4,4,4,14}, TWO={10,10,10,10,10}, THREE={21,21,21,21,21};
    static final int[] STOCK={31,21,31,17,31}, PAUSE={10,10,10,10,10};
    private DisplayButtons() {}
    static int[] symbol(Page page) {
        return switch(page){
            case AUTO -> AUTO;
            case STATUS -> WORK;
            case FIRST -> ONE;
            case SECOND -> TWO;
            case THIRD -> THREE;
            case CYCLE -> CLOCK;
            case STOCK -> STOCK;
        };
    }
    static int[] mark(Channel channel) {
        return switch(channel){
            case AUTO -> AUTO;
            case RED -> new int[]{4,4,14,14,31};
            case BLUE -> new int[]{14,17,17,17,14};
            case GREEN -> new int[]{31,17,17,17,31};
            case YELLOW -> new int[]{4,4,31,4,4};
        };
    }

    static int colour(Channel channel) {
        return switch (channel) {
            case RED -> 0xffed6946;
            case BLUE -> 0xff66b8f2;
            case GREEN -> 0xffa9d469;
            case YELLOW -> 0xffffd355;
            case AUTO -> 0xffccb791;
        };
    }

    static void header(WorldInk ink,DisplayMotion d) {
        var link=d.view.link();
        int tint=colour(link.tuned()), trim=alloy(ink);
        var pads=d.wires;
        int left=pads.isEmpty()?14:pads.size()==1?126:pads.size()*50+31;
        boolean first=d.view.index()==0;
        boolean title=first && link.reading()!=null && !link.reading().title().isEmpty();
        double a=ink.carries(LEFT)?-ConsoleOutline.X:35;
        double b=ink.carries(RIGHT)?W+ConsoleOutline.X:W-35;
        // The top conductor runs through every selector, terminating at its actual socket.
        if(!title) pipe(ink,a,b,tint);
        else {
            if (a<0) pipe(ink,a,22,tint);
            if (b>W) pipe(ink,488,b,tint);
            int width=489-left;
            ink.mould.shoe(left,-58,width,51,1.8,6.8,shade(iron(ink),.59),trim);
            ink.plane(10);
            ink.text(Component.translatable(link.reading().title()),left+width*.5,-32,width-16,29,CREAM);
        }
        if(pads.size()==1) {
            var key=pads.getFirst();
            var displayed=link.tuned();
            // A single socket stays at the cable entry. Its shape identifies
            // the conductor independently of hue. The brass pointer tracks AUTO.
            double x=key.x(),y=key.y(),z=17-d.press(true)*5;
            boss(ink,x,y,30,z,tint,true);
            glyph(ink,x,y,4.5,0x221612,mark(displayed),z+.44);
            if(d.view.tuning().channel()==Channel.AUTO) {
                ink.slab(x+25,y-5,14,10,9,13,iron(ink),trim);
                ink.solid(x+30,y-4,6,8,13.2,0xffffeb9b,ink.print);
            }
        } else for(var k:pads) {
            boolean active=k.value()==d.view.tuning().channel();
            button(ink,k.x(),k.y(),41,42,colour(k.value()),mark(k.value()),active,active?d.press(true):0);
        }
        if(!title && b<=W) terminal(ink,480,trim);
        if(pads.isEmpty() && a>=0) terminal(ink,48,trim);
    }

    private static void pipe(WorldInk ink,double a,double b,int tint) {
        if(b<=a)return;
        int brass=alloy(ink);
        ink.slab(a,-47,b-a,29,1.1,4,shade(brass,.39),shade(brass,.66));
        ink.slab(a,-44,b-a,22,4,7.1,shade(brass,.6),shade(brass,.99));
        ink.solid(a,-43,b-a,3,7.2,shade(brass,1.59),ink.print);
        ink.solid(a,-37,b-a,9,7.4,shade(tint,.74),ink.light);
        ink.solid(a,-36,b-a,2,7.5,shade(tint,1.52),ink.print);
    }
    private static void terminal(WorldInk ink,double x,int trim) {
        ink.mould.shoe(x-17,-57,34,48,4.8,13,shade(iron(ink),.59),trim);
        stud(ink,x,-33,9.5,trim);
    }

    static void keys(WorldInk ink,DisplayMotion d) {
        int brass=alloy(ink), cast=iron(ink);
        if(d.pages.isEmpty())return;
        double a=d.pages.getFirst().x()-44,b=d.pages.getLast().x()+44;
        ink.mould.shoe(a-9,PAGE_Y-37,b-a+18,74,1.3,6.2,shade(cast,.66),shade(brass,.91));
        ink.mould.band(a-5,PAGE_Y-33,b-a+10,66,12,6.5,2.2,7.5,brass);
        for(var k:d.pages) {
            boolean engaged=d.view.tuning().page()==k.value() ||
                    k.value()==Page.AUTO && d.view.tuning().page()==Page.STATUS;
            double r=min(32,k.width()*.425),x=k.x(),y=k.y();
            int enamel=engaged?0xe2ae4b:0x322923;
            double z=KEY_DEPTH+(engaged?-1:4.5)-(engaged?4*d.press(false):0);
            boss(ink,x,y,r,z,enamel,engaged);
            int pigment=engaged?0x332312:0xf0dcac;
            if(k.value().index()<0) icon(ink,k.value(),x,y,r,pigment,z+.66);
            else glyph(ink,x,y,r*.193,pigment,stamp(d,k.value()),z+.66);
            if(engaged) {
                ink.solid(x-7,y+r-2,14,3.2,z+.25,ink.finish.light(),ink.print);
                ink.solid(x-5,y+r-1.8,10,1.2,z+.38,0xfffdf5ce,ink.print);
            }
        }
        if(d.pages.size()<5) {
            for(double x:new double[]{a+3,b-3}) stud(ink,x,PAGE_Y,6,brass);
        }
    }

    private static final int[] FLASH={12,6,31,12,6},DROP={4,4,14,31,14},
            HEAT={4,4,4,14,14},ROTOR={17,10,4,10,17},WEAR={17,21,21,14,4};

    private static int[] stamp(DisplayMotion d, Page p) {
        int index=p.index();
        if(index<0 || index>=d.plate.gauges().size())return symbol(p);
        var type=FittingNames.type(d.plate.gauges().get(index));
        int[] glyph=switch(type) {
            case "charge" -> FLASH;
            case "tank" -> DROP;
            case "heat" -> HEAT;
            case "speed" -> ROTOR;
            case "wear" -> WEAR;
            case "cycle" -> CLOCK;
            default -> null;
        };
        if(glyph==null)return symbol(p);
        // Two independent reservoirs remain distinguishable by index.
        for(int i=0;i<d.plate.gauges().size();i++)
            if(i!=index && type.equals(FittingNames.type(d.plate.gauges().get(i)))) return symbol(p);
        return glyph;
    }

    private static void icon(WorldInk ink,Page p,double x,double y,double r,int colour,double z) {
        if(p==Page.CYCLE || p==Page.STOCK || p==Page.AUTO) {
            double q=r*.46;
            ink.plane(z);
            if(p==Page.STOCK) {
                ink.box(x-q,y-q*.74,2*q,q*1.56,2.5,0xff000000|colour);
                ink.rule(x-q,y-q*.23,x+q,y-q*.23,2.5,0xff000000|colour);
                ink.rule(x,y-q*.74,x,y+q*.07,3.1,0xff000000|colour);
            }else if(p==Page.CYCLE) {
                ink.mould.ring(x,y+1,q,q,z,.81,z+.05,colour);
                ink.rule(x,y+1,x,y-q*.57,2.6,0xff000000|colour);
                ink.rule(x,y+1,x+q*.54,y+q*.32,2.6,0xff000000|colour);
                ink.solid(x-4,y-q-2,8,2.6,z+.3,colour|0xff000000,ink.print);
            }else {
                // A return arrow over the row of automatically assigned instruments.
                ink.rule(x-q*.78,y-q*.28,x+q*.76,y-q*.28,3.4,0xff000000|colour);
                ink.rule(x+q*.76,y-q*.28,x+q*.76,y+q*.65,3.4,0xff000000|colour);
                ink.rule(x+q*.76,y+q*.65,x-q*.5,y+q*.65,3.4,0xff000000|colour);
                ink.rule(x-q*.78,y-q*.28,x-q*.28,y-q*.79,3.2,0xff000000|colour);
                ink.rule(x-q*.78,y-q*.28,x-q*.28,y+q*.20,3.2,0xff000000|colour);
            }
        } else glyph(ink,x,y,r*.174,colour,symbol(p),z);
    }

    private static void boss(WorldInk ink,double x,double y,double r,double z,int glaze,boolean active) {
        int brass=alloy(ink);
        var m=ink.mould;
        m.ring(x,y,r+3,r+3,2,.91,8.1,shade(iron(ink),.44));
        m.ring(x,y,r,r,8.1,.88,10.2,shade(brass,1.17));
        m.ring(x,y,r*.89,r*.89,10.2,.82,7.9,0x1b130d);
        m.ring(x,y,r*.775,r*.775,7.85,.98,z-2,shade(brass,.64));
        m.ring(x,y,r*.76,r*.76,z-2,.92,z,shade(brass,1.4));
        m.ring(x,y,r*.70,r*.70,z,.028,z+.06,glaze);
        ink.solid(x-2,y-2,4,4,z+.13,glaze|0xff000000,ink.print);
        for(int i=-2;i<=2;i++){
            double o=r*i*.15, h=sqrt(r*r*.37-o*o);
            ink.solid(x+o-r*.08,y-h,r*.16,r*.075,z+.18,
                    WorldInk.alpha(active?.60:.43,0xfff5c3),ink.print);
        }
    }

    private static void button(WorldInk ink,double x,double y,double w,double h,int tint,int[] shape,
                               boolean active,double press) {
        double z=KEY_DEPTH+(active?-2:2)-press*4;
        boss(ink,x,y,min(w,h)*.55,z,tint,active);
        glyph(ink,x,y,3.62,0x211912,shape,z+.47);
    }

    static void pilot(WorldInk ink,DisplayMotion d,double x,double y,double factor) {
        if(d.view.link().reading().operation()!=Operating.HOLD) lamp(ink,x,y,d.kind,factor);
        else {
            int trim=alloy(ink);
            ink.mould.shoe(x-20*factor,y-19*factor,40*factor,38*factor,2,12,shade(trim,.7),trim);
            glyph(ink,x,y,4.8*factor,0x241a10,PAUSE,13);
        }
    }
}
