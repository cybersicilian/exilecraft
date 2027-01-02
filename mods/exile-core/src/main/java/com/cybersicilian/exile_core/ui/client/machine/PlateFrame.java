package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.client.renderer.LightTexture;

/** The carcass, sight glass and engraved state strip. A passer-by reads these without a panel request. */
final class PlateFrame {
    static final int W=528,H=384;
    // Keep square drawing units on a full-height face, including the engraved labels.
    static final int TALL=round(W*PanelWall.SINGLE_HALF_HEIGHT/MachinePlates.HALF_W);
    static int height(PanelShape shape) { return PanelWall.single(shape)?TALL:H; }
    static final Area ENGINE=new Area(130,60,256,241);
    static final Area UPPER=new Area(12,60,118,120), LOWER=new Area(12,180,118,121);
    static final Area HANDLE=new Area(388,60,128,241);
    static final Area STROKE=new Area(258,180,128,121);
    private PlateFrame() {}

    static void cabinet(WorldInk ink,Era era,Kind state,double share,boolean near) {
        CabinetCase.mount(ink,era);
        if(ink.console()) {
            ConsoleFace.rail(ink,era,state,share);
            return;
        }
        int height=ink.height();
        var die=ink.stock;
        int rim=die.rim(),face=die.face(),bright=die.accent();
        double z=12*ink.finish.relief();
        ink.slab(-4,-4,W+8,height+8,0,1,rim,0x33271e);
        for(int i=0;i<=1;i++) {
            int y=i*(height-9),x=i*(W-9);
            ink.slab(-3,y-1,W+6,11,1,z,rim,face);
            ink.slab(x-1,10,11,height-20,1,z,rim,face);
            ink.solid(-3,y-1,W+6,2,z+.5,shade(bright,i==0?1:.66),ink.print);
            ink.solid(x-1,10,2,height-20,z+.5,shade(bright,i==0?1:.66),ink.print);
        }
        if (!near) {
            lamp(ink,264,60,state,2.15);
            progress(ink,32,325+ink.extra(),464,24,share,state);
            return;
        }
        if (ink.close) {
            if (ink.shell.fasteners()) for(int y:new int[]{5,height-5}) for(int x:new int[]{6,W-6}) {
                corner(ink,x,y,z);
            }
            grain(ink,era,z,face,bright);
        }
        ink.slab(11,11,W-22,41,1,4,rim,0x33261c);
        if (ink.extra()!=0) ink.push(0,ink.extra(),1,1);
        footer(ink,era,state,share,rim,face,bright);
        if (ink.extra()!=0) ink.pop();
    }

    private static void footer(WorldInk ink,Era era,Kind state,double share,int rim,int face,int bright) {
        ink.slab(11,304,W-22,H-315,1,3,rim,0x241b15);
        if (ink.close) {
            // A fixed, replaceable enamel strip with an inset legend, pilot lamp and scale.
            ink.mould.shoe(12,305,504,66,3,6.1,rim,bright);
            int extend=ink.extra()>0?14:0;
            ink.mould.shoe(66,306.4,444,46.5+extend,6,9.3,0x251b15,face);
            ink.mould.band(68,308.2,440,43+extend,3.5,9.34,.8,9.43,rim);
            if (ink.shell.fasteners()) for(int x:new int[]{75,501}) {
                ink.plane(9.51);
                ink.die(InstrumentSprite.SCREW,x-4,325.5+extend*.5,8,8);
            }
            ink.mould.shoe(15,308,48,59,6,8.5,face,bright);
            ink.mould.band(16,309,46,57,4,8.52,1.5,9.45,rim);
            if (extend==0) {
                ink.mould.band(70,353.6,433,14.1,3.7,6.2,1.5,8,bright);
                ink.mould.band(71.5,355.1,430,11.1,2.4,8,1.2,6.4,rim);
            }
        }
        lamp(ink,39,336,state,.93);
        if (ink.extra()>0) return;
        progress(ink,76,356,421,9,share,state);
        if (era==Era.STAR) projection(ink,state,share);
    }

    /** A pair of overlapping straps wraps the end of each rail. Stop at
     * the edge of the keybed so even the first key has its full travel. */
    private static void corner(WorldInk ink,int x,int y,double rail) {
        int cast=CabinetSeam.iron(ink),trim=CabinetSeam.alloy(ink);
        double crown=min(21,max(rail,7.5+ink.shell.lip()*.49)+3.4);
        double left=x<W/2?-5:W-42,top=y<ink.height()/2?-5:ink.height()-43;
        ink.mould.shoe(left,y<ink.height()/2?-3:ink.height()-10,47,13,1,crown-1,cast,trim);
        ink.mould.shoe(x<W/2?-2:W-11,top,13,48,1,crown,cast,trim);
        ink.mould.hex(x,y,8,rail,8,crown+.32,cast);
        ink.mould.hex(x,y,8,crown+.32,6.8,crown+1,trim);
        ink.mould.hex(x,y,6.8,crown+1,0,crown+1,cast);
        ink.plane(crown+1.06);
        ink.die(InstrumentSprite.SCREW,x-6.8,y-6.8,13.6,13.6);
    }

    private static void grain(WorldInk ink,Era era,double z,int face,int edge) {
        // Brushed metal, oiled wood and polished brass catch different widths of reflected sky.
        double center=W*(.52-ink.eyeX*.56);
        double specular=ink.finish.polish();
        for(int i=0;i<32;i++) {
            double x=14+i*(W-28)/32.;
            double spot=exp(-pow((x-center)/(era==Era.HEARTH?118:53),2));
            for(int y:new int[]{1,ink.height()-8}) {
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
        for(int j=0;j<5;j++) for(int i=0;i<5;i++) if ((rows[j]&(1<<i))!=0)
            ink.solid(x+em*(i-2.5),y+em*(j-2.5),em+.03,em+.03,depth,0xff000000|rgb,LightTexture.FULL_BRIGHT);
    }
    static void progress(WorldInk ink,double x,double y,double width,double h,double fraction,Kind state) {
        double filled=clamp(fraction,0,1)*width;
        int signal=state==Kind.WORKING?ink.finish.light():MachineKit.colour(state);
        ink.solid(x,y,width,h,6.5,shade(ink.stock.rim(),.64),ink.light);
        if (filled>0) {
            ink.solid(x,y,filled,h,6.7,shade(signal,1.06),ink.print);
            ink.solid(x,y,filled,h*.22,6.9,shade(signal,1.41),ink.print);
            ink.solid(x,y+h*.79,filled,h*.21,6.9,shade(signal,.62),ink.print);
        }
        for (int i=1;i<20;i++) {
            double length=i%5==0?h:i%2==0?h*.58:h*.3;
            ink.solid(x+width*i/20,y,.95,length,7,0xff382816,ink.light);
        }
        double pos=x+filled;
        ink.mould.shoe(pos-2.9,y-1.8,5.8,h+3.6,7.1,10.6,ink.stock.face(),ink.stock.accent());
        ink.solid(pos-.86,y-.5,1.72,h+1,10.7,0xffffe7a6,LightTexture.FULL_BRIGHT);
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
        engine(ink,spec,box,turn,moving,loaded,output,fault,spec.firebox() && moving);
    }

    static void engine(WorldInk ink,InstrumentBook.Rig spec,Area box,double turn,
                       boolean moving,boolean loaded,boolean output,boolean fault,boolean heating) {
        engine(ink,spec,box,turn,moving,loaded,output,fault,heating,null);
    }

    static void engine(WorldInk ink,InstrumentBook.Rig spec,Area box,double turn,boolean moving,
                       boolean loaded,boolean output,boolean fault,boolean heating,FaceGlass glass) {
        if(PressWindow.draw(ink,spec,box,turn,heating && !fault))return;
        DriveHousing.draw(ink,spec,box,turn,moving,loaded,output,fault,heating,glass);
    }

    /** Clear the lamp above and the progress strip below, even with three gauges. */
    static Area distantGauge(int count,int index) {
        int size=min(196,(W-32)/count-8);
        return new Area((W-count*(size+8))/2+4+index*(size+8),210-size/2,size,size);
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
