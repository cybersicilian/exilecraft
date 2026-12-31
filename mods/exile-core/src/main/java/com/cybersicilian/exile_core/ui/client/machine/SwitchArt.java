package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.SwitchJoints.*;
import static java.lang.Math.*;

import net.minecraft.network.chat.Component;

/** Switches share a hand response with the rotary and sliding mechanisms. Lamps always show the read-back. */
final class SwitchArt {
    private SwitchArt() {}

    static double seat(SwitchMotion h,int i) {
        var t=h.binding.spec().travel();
        return clamp(t.initial()+h.value(i)*t.reach(),0,1);
    }
    static void draw(InstrumentCanvas ink,SwitchMotion h,int axis,int requested) {
        var b=h.binding;
        double q=h.push(),v=seat(h,0);
        boolean on=b.main().value()==0;
        double test=(on?1:-1)*q*.075;
        switch(b.spec().shape()) {
            case RUN_HOLD -> {
                double ax=GRIP_X;
                double y=10+40*clamp(v+test,-.016,1.016);
                ink.mounted(SLIDE,ax-16.5,2.5,33,55,3.5);
                if(ink instanceof WorldInk world && world.close) PanelHardware.guides(world,ax);
                ink.mounted(ARM,ax-4.6,min(30,y)-1,9.2,abs(y-30)+3.2,y<30?10:6,y<30?6:10);
                ink.mounted(CROWN,ax-6.5,23.5,13,13,8.5);
                if(ink instanceof WorldInk world && world.metal!=null)
                    PanelHardware.handle(world,ax,y,14-q);
                else ink.mounted(LEVER,ax-GRIP_HALF,y-8,2*GRIP_HALF,16,14-q);
                // Fixed lamp sockets on the right of the entire swept and projected envelope.
                ink.elevation(3);
                int run=on?0xff96f32d:0xff827459,hold=on?0xff827459:0xffffb71c;
                for (int i=0;i<2;i++) {
                    double cy=14.5+i*31;
                    ink.mounted(COLD,SYMBOL_X-7.75,cy-7.75,15.5,15.5,5.5);
                    if (i==(on?0:1)) ink.die(InstrumentSprite.HALO,SYMBOL_X-10,cy-10,20,20);
                    if (i==0) for (int k=0;k<7;k++) ink.tile(SYMBOL_X-3+k,cy-4+k*.6,1,8-k*1.2,run);
                    else for (int k=0;k<2;k++) ink.tile(SYMBOL_X-3+k*3.9,cy-3.3,2.1,6.6,hold);
                }
            }
            case TOGGLE -> {
                ink.mounted(MICA,4,5,92,50,2.5);
                ink.mounted(PORCELAIN,THROW_X-18,14,36,33,6);
                ink.elevation(3);
                // The two incisions occupy the strip between the mica screws.
                // Their outer edge stays inside x=21 throughout the handle sweep.
                ink.tile(14.3,14.3,3.4,10.1,0xff170e0a);
                ink.tile(14.9,14.8,2.2,8.7,0xffffdf9e);
                ink.tile(11.3,36,9.4,10.1,0xff180f0b);
                ink.tile(12,36.5,8,8.7,0xffffdf9e);
                ink.tile(13.8,38.2,4.4,5.2,0xff231812);
                ink.pivot(THROW_X,30,-28-124*b.spec().togglePosition(v+test));
                ink.mounted(THROW,THROW_X-THROW_R,30-THROW_LENGTH,THROW_R*2,THROW_LENGTH+2.2,13.4-q,6.7);
                ink.pop();
                ink.elevation(3.2);
                lamp(ink,82,30,7.42,b.main().value()==b.spec().onIndex());
            }
            case KNIFE_SWITCH -> MountedSwitches.disconnect(ink,h.tilt(),on);
            case REVERSER -> MountedSwitches.direction(ink,h.tilt(),q,on);
            case START -> MountedSwitches.startButton(ink,q,!b.enabled());
            case STOP -> MountedSwitches.stopButton(ink,q,!b.enabled());
            case RESET -> MountedSwitches.reset(ink,h.lid()>.8?q:0,h.lid(),b.enabled());
            case JOG,MODE_BANK -> bank(ink,h);
            case KEY_SWITCH -> MountedSwitches.keyed(ink,h.tilt(),h.swing());
            case ROCKER -> {
                ink.die(ROCKER,25.5,0);
                double tilt=clamp(v+test,0,1);
                ink.die(PADDLE,36,5.2,28,20+7*tilt);
                ink.pivot(50,43,180);
                ink.die(PADDLE,36,32,28,26-7*tilt);
                ink.pop();
                ink.rule(50,13,50,21,1.87,0xffffe4b6);
                ink.text("O",50,42,8,8,CREAM);
                double y=on?7.97:54.6;
                ink.die(InstrumentSprite.HALO,37,y-8,26,16);
                ink.tile(41,y-1,18,2,0xffffb31c);
                ink.tile(42,y-.5,16,.84,0xffffed9a);
            }
            case PULL_CORD -> MountedSwitches.cord(ink,q,!b.enabled());
            default -> RegulatorArt.draw(ink,h,axis,requested);
        }
    }

    private static void bank(InstrumentCanvas ink,SwitchMotion h) {
        var b=h.binding;
        boolean jog=b.spec().shape()==Shape.JOG;
        int count=jog?2:b.main().max()+1;
        double roof=jog?10:2.4;
        ink.mounted(KEYBED,4,roof,92,55-roof,4);
        if (!jog) {
            ink.elevation(4.2);
            ink.tile(14,7.6,72,4.2,0xff130e0a);
            ink.tile(14,7.5,72,.64,0xffe2b275);
        }
        double dx=74./count;
        // Abbreviate the entire bank together. Mixing an index with a literal value
        // can give two different buttons the same caption, e.g. Automatic and 1.
        boolean ordinal=false;
        if(!jog && b.spec().legend(0,count)==null) {
            ordinal=!b.spec().legends().isEmpty();
            for(int i=0;!ordinal && i<count;i++)
                ordinal=ink.font.width(b.main().format().apply(i))>(dx-5)*1.6;
        }
        for (int i=0;i<count;i++) {
            double x=13+dx*(i+.5);
            boolean chose=!jog && b.main().value()==i;
            double key=(!jog?max(0,1-abs(i-seat(h,0)*(count-1))):0);
            double d=3.5*(i==h.active()?h.push():0)+key*3;
            double y=16+d;
            ink.mounted(chose?KEY_DOWN:KEY,x-dx*.5+.4,y,dx-.8,51-y,12-d);
            int color=chose?CREAM:0x321a0b;
            if (jog) {
                ink.tile(x-5,y+14,10,2.2,0xff301509);
                if (i==1) ink.tile(x-1.11,y+10,2.22,10,0xff301509);
            } else {
                var mark=b.spec().legend(i,count);
                Component text=mark!=null?Component.literal(mark.mark()):
                        ordinal?Component.literal(Integer.toString(i+1)):b.main().format().apply(i);
                boolean compact=ink instanceof CabinetInk gui && gui.compact();
                ink.lettering(text,x,y+14,dx-(compact?4:5),compact?14:9.4,color,false);
            }
        }
        if (!jog) {
            ink.elevation(4.4);
            // The lamp belongs to a fixed socket, not a sliding cursor between two keys.
            for (int i=0;i<count;i++) lamp(ink,13+dx*(i+.5),9.7,4.6,b.main().value()==i);
        }
    }
}
