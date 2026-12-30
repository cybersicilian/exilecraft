package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

/** The carcass, sight glass and engraved state strip. A passer-by reads these without a panel request. */
final class PlateFrame {
    static final int W=528,H=384;
    static final Area ENGINE=new Area(130,60,256,241);
    static final Area UPPER=new Area(12,60,118,120), LOWER=new Area(12,180,118,121);
    static final Area HANDLE=new Area(388,60,128,241);
    static final Area STROKE=new Area(258,180,128,121);
    private PlateFrame() {}

    static void cabinet(WorldInk ink,Era era,Kind state,double share,boolean near) {
        var die=ink.stock;
        int rim=die.rim(),face=die.face(),bright=die.accent();
        double z=12*ink.finish.relief();
        ink.slab(-4,-4,W+8,H+8,0,1,rim,0x33271e);
        for(int i=0;i<=1;i++) {
            int y=i*(H-9),x=i*(W-9);
            ink.slab(-3,y-1,W+6,11,1,z,rim,face);
            ink.slab(x-1,10,11,H-20,1,z,rim,face);
            ink.solid(-3,y-1,W+6,2,z+.5,shade(bright,i==0?1:.66),ink.print);
            ink.solid(x-1,10,2,H-20,z+.5,shade(bright,i==0?1:.66),ink.print);
        }
        if (!near) {
            lamp(ink,264,60,state,2.15);
            progress(ink,32,325,464,24,share,state);
            return;
        }
        if (ink.close) {
            for(int y:new int[]{5,H-5}) for(int x:new int[]{6,W-6}) {
                ink.plane(z+.6);
                ink.die(InstrumentSprite.SCREW,x-7,y-7,14,14);
            }
            grain(ink,era,z,face,bright);
        }
        ink.slab(11,11,W-22,41,1,4,rim,0x33261c);
        ink.slab(11,304,W-22,H-315,1,3,rim,0x241b15);
        ink.solid(13,305,W-26,1.6,4,0xff000000|bright,ink.print);
        lamp(ink,39,336,state,.93);
        progress(ink,76,356,421,9,share,state);
        if (era==Era.STAR) projection(ink,state,share);
    }

    private static void grain(WorldInk ink,Era era,double z,int face,int edge) {
        // Brushed metal, oiled wood and polished brass catch different widths of reflected sky.
        double center=W*(.52-ink.eyeX*.56);
        double specular=ink.finish.polish();
        for(int i=0;i<32;i++) {
            double x=14+i*(W-28)/32.;
            double spot=exp(-pow((x-center)/(era==Era.HEARTH?118:53),2));
            for(int y:new int[]{1,H-8}) {
                ink.solid(x,y,(W-28)/32.,7,z+.26,shade(face,.84+1.4*specular*spot),ink.print);
                if (era==Era.HEARTH) {
                    ink.solid(x,y+2+sin(.82*i+y),15.7,1.1,z+.39,shade(face,.61),ink.light);
                    ink.solid(x,y+4.6+cos(.43*i+y),15.7,.8,z+.39,shade(edge,.64),ink.light);
                } else if (era==Era.FOUNDRY) {
                    ink.solid(x,y+1+(11*i%5),14,1,z+.46,shade(edge,.58+spot*.8),ink.print);
                } else if (era==Era.STAR) {
                    ink.solid(x,y+3.2,15.7,1.2,z+.46,shade(ink.finish.light(),1.1),LightTexture.FULL_BRIGHT);
                    if (i%6==0) ink.solid(x,y+1.5,4.2,4.1,z+.6,shade(edge,.87),ink.print);
                }
            }
        }
    }

    static void lamp(WorldInk ink,double x,double y,Kind kind,double factor) {
        int rgb=MachineKit.colour(kind);
        var symbol=MachineKit.symbol(kind);
        double r=17*factor;
        ink.plane(11);
        ink.pivot(x,y,45);
        ink.slab(x-r,y-r,r*2,r*2,3,11,Dusk.EDGE,ink.stock.accent());
        ink.solid(x-r+2,y-r+2,2*r-4,2*r-4,12,0xff000000|rgb,LightTexture.FULL_BRIGHT);
        ink.pop();
        ink.plane(12.8);
        if (kind!=Kind.IDLE) ink.shade(InstrumentSprite.HALO,x-r*2,y-r*2,r*4,r*4,rgb,ink.finish.glow());
        glyph(ink,x,y,4.25*factor,0x211610,symbol.rows(),14);
    }
    static void glyph(WorldInk ink,double x,double y,double em,int rgb,int[] rows,double depth) {
        for(int j=0;j<5;j++) for(int i=0;i<5;i++) if ((rows[j]&(16>>i))!=0)
            ink.solid(x+em*(i-2.5),y+em*(j-2.5),em+.03,em+.03,depth,0xff000000|rgb,LightTexture.FULL_BRIGHT);
    }
    static void progress(WorldInk ink,double x,double y,double width,double h,double fraction,Kind state) {
        double filled=clamp(fraction,0,1)*width;
        ink.solid(x,y,width,h,5,0xff655441,ink.light);
        ink.solid(x,y,filled,h,6,shade(state==Kind.WORKING?ink.finish.light():MachineKit.colour(state),1.15),ink.print);
        for (int i=1;i<10;i++) ink.solid(x+width*i/10,y,1.3,h,6.6,0xff332721,ink.light);
        ink.solid(x+filled-1.5,y-2,3.1,h+4,8,0xffffe7a6,LightTexture.FULL_BRIGHT);
    }

    /** The three planes carry the live state and completion, with a translucent volume between. */
    private static void projection(WorldInk ink,Kind state,double fraction) {
        double strength=ink.finish.projection();
        if (strength==0 || !ink.close) return;
        int tint=state==Kind.WORKING?ink.finish.light():MachineKit.colour(state);
        for (int i=0;i<3;i++) {
            int depth=15+i*14;
            ink.solid(74,353,425,14,depth,alpha(.076*strength,tint),LightTexture.FULL_BRIGHT);
            ink.solid(76,356,421*clamp(fraction,0,1),8,depth+.6,alpha(.42*strength,tint),LightTexture.FULL_BRIGHT);
        }
        glyph(ink,39,336,4.25,tint,MachineKit.symbol(state).rows(),38);
    }

    static void engine(WorldInk ink,InstrumentBook.Rig spec,Area box,double turn,
                       boolean moving,boolean loaded,boolean output,boolean fault) {
        ink.slab(box.x(),box.y(),box.w(),box.h(),1,2,ink.stock.rim(),0x160f0a);
        ink.plane(3);
        if (spec.firebox() && moving)
            ink.shade(InstrumentSprite.HALO,box.x(),box.y(),box.w(),box.h(),ink.finish.light(),ink.finish.glow());
        double scale=min((box.w()-8.)/160,(box.h()-6.)/112);
        ink.heat(moving,turn);
        ink.push(box.cx()-80*scale,box.cy()-56*scale,scale,scale);
        MachineDrive.mechanism(ink,spec,turn,moving,loaded,output,fault);
        ink.pop();
        if (ink.close) ink.pane(box.x()+4,box.y()+3,box.w()-8,box.h()-6,max(13,ink.depth()+1));
        ink.heat(false,turn);
    }

    static void gauge(WorldInk ink,Area box,MachinePanel.Gauge gauge,double share) {
        ink.recess(box);
        ink.die(RackSprite.FASCIA,box.x(),box.y(),box.w(),box.h());
        double r=min(box.w()*.405,box.h()*.37);
        double x=box.cx(),y=box.cy()-4;
        ink.die(InstrumentSprite.DIAL,x-r,y-r,2*r,2*r);
        double angle=154+232*clamp(share,0,1)-180;
        ink.pivot(x,y,angle);
        ink.die(InstrumentSprite.POINTER,x-.849*r,y-.065*r,.94*r,.13*r);
        ink.pop();
        ink.die(InstrumentSprite.HUB,x-.13*r,y-.13*r,r*.26,r*.26);
        ink.pane(x-r*.78,y-r*.71,r*1.56,r*1.45,ink.depth()+.8);
        ink.plane(ink.depth()+1);
        Component reading=Component.literal(gauge.figure());
        if (!gauge.unit().isBlank()) reading=reading.copy().append(" ").append(Component.translatable(gauge.unit()));
        ink.text(reading,x,box.bottom()-11,box.w()-8,13,CREAM);
    }

    static void lever(WorldInk ink,MachinePlates.Lever lever,double position,boolean small) {
        boolean held=lever==MachinePlates.Lever.HOLD;
        if (small) ink.push(219,142,.52,.52);
        double x=448,y=H*.5;
        ink.plane(2);
        ink.die(InstrumentSprite.SLIDE,x-42,y-87,84,174);
        ink.mounted(RackSprite.LEVER,x-50,y-65+position*96,100,34,14);
        ink.text(tr("setting.run."+(held?1:0)),x,y+105,102,16,CREAM);
        if (small) ink.pop();
    }
}
