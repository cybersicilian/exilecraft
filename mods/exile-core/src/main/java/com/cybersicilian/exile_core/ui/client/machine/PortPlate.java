package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** One engraved direction indicator and a row of individually operable port keys.
 * The dial is north-up. A second stamp indicates ports on another storey. */
final class PortPlate {
    private PortPlate() {}
    private static final int BRASS=0xffe4ba6d, AMBER=0xffffae39, TEAL=0xff67e7da, RED=0xfff7754d;

    static void draw(InstrumentCanvas ink,Area box,MachinePanel panel,MachineModel.Strip strip,@Nullable Port focus) {
        boolean world=ink instanceof WorldInk;
        if(ink instanceof WorldInk w) w.plane(5.1);
        else ink.die(MODEL,box);
        var dial=strip.select();
        var pos=focus==null?panel.at():focus.at();
        boolean alarm=focus!=null && warning(panel,focus);
        if(world) ink.elevation(6);
        if(strip.earlier()!=null) {
            step(ink,strip.earlier(),true);
            step(ink,strip.later(),false);
        }
        boolean split=dial.w()>=56 && dial.h()>=30;
        double x=dial.x()+dial.w()*(split?.315:.5);
        double length=min(dial.h()*.94,dial.w()*(split?.58:.95));
        if(focus==null || pos.equals(panel.at())) {
            double key=min(51,min(dial.w(),dial.h())*.94);
            locate(ink,dial.cx(),dial.cy(),key);
            if(alarm) ink.text("!",dial.cx()+key*.36,dial.cy()-key*.27,key*.21,key*.32,RED);
        }
        else {
            compass(ink,x,dial.cy(),length,pos.subtract(panel.at()),alarm);
            if(split) locate(ink,dial.x()+dial.w()*.795,dial.cy(),min(dial.h()*.74,dial.w()*.36));
        }
        for(var key:strip.keys()) {
            var port=panel.ports().get(key.index());
            terminal(ink,key.box(),panel,port,port.equals(focus),warning(panel,port));
        }
    }

    private static boolean warning(MachinePanel p,Port port) {
        return switch(port.access()) {
            case OBSTRUCTED, UNPAIRED, UNLOADED -> true;
            default -> p.state().at()!=null && p.state().at().equals(port.at()) && PlateMotion.fault(p.state().kind());
        };
    }

    private static void step(InstrumentCanvas ink, Area a, boolean back) {
        double w=min(21,min(a.w(),a.h()));
        ink.die(KEY_BASE,a.cx()-w*.5,a.cy()-w*.5,w,w);
        ink.elevation(6.2);
        RackPlate.arrow(ink,a.cx(),a.cy(),w*.54,back?180:0,BRASS);
        ink.elevation(0);
    }

    /** The service face uses the same north-up locator as the small inventory bank.
     * Its button and direction are independent of the material in the line. */
    static void jack(InstrumentCanvas ink,MachinePanel panel,Port port) {
        var offset=port.at().subtract(panel.at());
        boolean central=offset.equals(BlockPos.ZERO);
        boolean fluid=port.link()==MachinePanel.Link.FLUID_IN || port.link()==MachinePanel.Link.FLUID_OUT ||
                port.link()==MachinePanel.Link.FLUID;
        ink.die(fluid?PIPE:WIRE,3,22,94,16);
        if(central)locate(ink,50,30,54);
        else {
            compass(ink,27,30,48,offset,warning(panel,port));
            locate(ink,75,30,41);
        }
    }

    private static void locate(InstrumentCanvas ink,double cx,double cy,double w) {
        ink.die(KEY_BASE,cx-w*.5,cy-w*.5,w,w);
        ink.elevation(8);
        ink.die(LOCATOR,cx-w*.42,cy-w*.43,w*.84,w*.84);
        ink.elevation(0);
    }

    private static void compass(InstrumentCanvas ink,double x,double y,double w,BlockPos offset,
                                boolean alarm) {
        double radius=w*.5;
        ink.die(DIAL,x-radius,y-radius,w,w);
        ink.elevation(4.5);
        int dx=offset.getX(), dy=offset.getY(), dz=offset.getZ();
        if(dx==0 && dz==0) {
            int sign=dy>0?-1:1;
            RackPlate.arrow(ink,x,y+sign*w*.138,w*.36,90*sign,alarm?RED:TEAL);
            if(w>17) ink.text((dy>0?"+":"")+dy,x,y-sign*w*.14,w*.54,w*.21,CREAM);
            ink.elevation(0);
            return;
        }
        if(w>26) ink.tile(x-.031*w,y-radius*.88,w*.062,w*.146,CREAM);
        var a=atan2(dz,dx);
        ink.pivot(x,y,toDegrees(a));
        double u=x+w*.392;
        ink.rule(x-w*.12,y+1,u,y+1,w*.071,0x940e0804);
        ink.rule(x-w*.12,y,u,y,w*.056,alarm?RED:TEAL);
        ink.rule(u-w*.11,y-w*.084,u,y,w*.043,alarm?RED:TEAL);
        ink.rule(u-w*.11,y+w*.084,u,y,w*.043,alarm?RED:TEAL);
        ink.pop();
        ink.die(HUB,x-radius*.19,y-radius*.19,w*.19,w*.19);
        if(dy!=0) {
            // Keep the height stamp off the needle on either bearing.
            double y0=y+(dz>0?-.24:.24)*w,x0=x+(dx>0?-.12:.12)*w;
            ink.tile(x0-w*.19,y0-w*.09,w*.38,w*.18,0xff231811);
            ink.text((dy>0?"+":"")+dy,x0,y0,w*.36,w*.157,alarm?RED:BRASS);
        }
        ink.elevation(0);
    }

    private static void terminal(InstrumentCanvas ink,Area a,MachinePanel panel,Port port,boolean selected,boolean alarm) {
        double width=min(33,a.w()-1), h=min(25,a.h()-1), x=a.cx(), y=a.cy();
        double size=min(width*.56,h*.65);
        ink.die(selected?CHOSEN:TILE,x-width*.5,y-h*.5,width,h);
        ink.elevation(selected?6.2:3.8);
        ink.item(new ItemStack(MachineKit.icon(port.link())),x-size*.13,y,size,false,false);
        int sign=switch(port.link()) {
            case ITEM_IN,FLUID_IN,POWER_IN -> 1;
            case ITEM_OUT,FLUID_OUT,POWER_OUT -> -1;
            default -> 0;
        };
        int tone=alarm?RED:selected?TEAL:BRASS;
        double centre=x+width*.308;
        if(sign!=0) {
            ink.pivot(centre,y,90*sign);
            RackPlate.arrow(ink,centre,y,min(size*.45,width*.24),0,tone);
            ink.pop();
        } else ink.tile(centre-1.4,y-1.4,2.8,2.8,tone);
        if(alarm) ink.text("!",x-width*.33,y,width*.18,h*.52,RED);
        else {
            // Draw a level only for an unambiguous public slot. Separate
            // addresses never borrow amounts from a same-looking stack.
            int index=port.resourceIndex(panel.ports());
            if(index>=0) {
                var sample=single(panel,port,index);
                if(sample!=null && sample.capacity()>0) {
                    double f=clamp(sample.amount()/(double)sample.capacity(),0,1);
                    ink.tile(x-width*.36,y+h*.346,width*.72,1.5,0xff201913);
                    if(f>0) ink.tile(x-width*.36,y+h*.346,width*.72*f,1.2,tone);
                }
            }
        }
        ink.elevation(0);
    }

    @Nullable private static PanelResource single(MachinePanel panel,Port port,int index) {
        PanelResource sample=null;
        for(var r:panel.signals().contents()) if(r.port()==index && r.matches(port.link())) {
            if(sample!=null)return null;
            sample=r;
        }
        return sample;
    }
}
