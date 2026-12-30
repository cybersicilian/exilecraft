package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static java.lang.Math.*;

import net.minecraft.network.chat.Component;

/** Switches share a hand response with the rotary and sliding mechanisms. Lamps always show the read-back. */
final class SwitchArt {
    private SwitchArt() {}

    static double seat(SwitchMotion h,int i) {
        var t=h.binding.spec().travel();
        return t.initial()+h.value(i)*t.reach();
    }
    static void draw(CabinetInk ink,SwitchMotion h,int axis,int requested) {
        var b=h.binding;
        double q=h.push(),v=seat(h,0);
        boolean on=b.main().value()==0;
        double test=(on?1:-1)*q*.075;
        switch(b.spec().shape()) {
            case RUN_HOLD -> {
                ink.die(SLIDE,33.5,2.5);
                double y=10+40*clamp(v+test,-.016,1.016);
                ink.die(InstrumentSprite.ARM,45.4,min(30,y)-1,9.2,abs(y-30)+3.2);
                ink.die(CROWN,43.5,23.5,13,13);
                ink.die(LEVER,19.5,y-8);
                int run=on?0xff96f32d:0xff5a4c35,hold=on?0xff574733:0xffffb71c;
                for(int i=0;i<7;i++) ink.tile(72+i,17+i*.64,1,9-i*1.28,run);
                for(int i=0;i<2;i++) ink.tile(72+i*4.6,36,2.5,8,hold);
                ink.die(InstrumentSprite.HALO,66,on?12.4:30.6,18,18);
            }
            case TOGGLE -> {
                ink.die(MICA,9,5);
                ink.die(PORCELAIN,30,15.4);
                ink.pivot(48,30,-30-109*(v+test));
                ink.die(THROW,43.5,1);
                ink.pop();
                ink.text("I",21,17,7,7.4,CREAM); ink.text("O",21,42,8,7.3,CREAM);
                ink.rule(25,17,30,17,1,0xffedcf93);ink.rule(25,42,30,42,1,0xffedcf93);
                lamp(ink,77,30,7.7,on);
            }
            case KNIFE_SWITCH -> {
                ink.die(WHITE_BASE,7,4);
                ink.die(CONTACT,26.5,20);
                double y=8.5+21*clamp(v+test,0,1);
                ink.die(BUS,25.5,y,49,48-y);
                ink.die(EBONY,24,y-6.5);

                rotate(ink,BRACE,50,47,34,9.45,0);
                lamp(ink,50,54.4,4.5,on);
            }
            case REVERSER -> {
                ink.die(TRACK,8.5,35);
                double x=27.5+45*clamp(v+test,-.03,1.03);
                double lift=sin(clamp(v,0,1)*PI)*5+1.45*q;
                double t=toDegrees(atan2(50-x,34))*.28;
                arrow(ink,16.4,24,11,180,on?LIT:LETTER); arrow(ink,83.6,24,11,0,on?LETTER:LIT);
                ink.pivot(x,47,-t);
                ink.die(InstrumentSprite.ARM,x-3.53,10-lift,7.06,39);
                ink.die(BALL,x-10.4,2.4-lift*.43,20.8,20.8);
                ink.pop();
                ink.die(CROWN,x-4.5,42.5,9,9);
            }
            case START -> {
                ink.die(ENAMEL,18.5,0);
                double r=24.9-1.93*q;
                ink.die(START,50-r,29-r+q*2,r*2,r*2);
                if (!b.enabled()) ink.die(InstrumentSprite.HALO,21,1,58,58);
                lamp(ink,82,31,4.9,!b.enabled());
            }
            case STOP -> {
                ink.die(DANGER,13.5,8.4);
                ink.die(COLLAR,27,24);
                ink.die(STOP,26,1+8*q,48,42-2.5*q);
                lamp(ink,81,33,4.1,!b.enabled());
            }
            case RESET -> {
                ink.die(KEYBED,18,16,64,43);
                ink.die(RESET,33.5,21.6+q*2.9,33,31-q*2.9);
                double f=h.lid();
                ink.die(GUARD,21.5,13.7-f*12,57,45-f*31);
                lamp(ink,82,42,4.5,b.enabled());
            }
            case JOG,MODE_BANK -> bank(ink,h);
            case KEY_SWITCH -> {
                ink.die(KEYWAY,17.5,0);
                double theta=12+36*(v+test);
                ink.pivot(47,29.5,theta);
                ink.die(KEY_BIT,42,17.5);
                ink.pivot(68.2,32.6,-theta*.56+(h.value(0)-b.main().value())*14);
                ink.die(FOB,62.5,32.1,11.5,12.8);
                ink.pop();
                ink.pop();
            }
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
            case PULL_CORD -> {
                double drop=9*q;
                ink.die(HOOK,34.5,0,31,13);
                for(int i=0;i<4;i++) {
                    double w=i%2==0?6:4.1;
                    ink.die(LINK,50-w*.5,7.2+(4.45+drop/4)*i,w,9.8+drop/4);
                }
                ink.die(PULL,30,23+drop,40,28);
                arrow(ink,71,21,11,90,CREAM);
                lamp(ink,28,16,4.4,!b.enabled());
            }
            default -> RegulatorArt.draw(ink,h,axis,requested);
        }
    }

    private static void bank(CabinetInk ink,SwitchMotion h) {
        var b=h.binding;
        boolean jog=b.spec().shape()==Shape.JOG;
        int count=jog?2:b.main().max()+1;
        ink.die(KEYBED,4,11,92,46);
        double dx=74./count;
        for (int i=0;i<count;i++) {
            double x=13+dx*(i+.5);
            boolean chose=!jog && b.main().value()==i;
            double y=16+3.5*(i==h.active()?h.push():0)+(chose?3:0);
            ink.die(chose?KEY_DOWN:KEY,x-dx*.5+.4,y,dx-.8,53-y);
            int color=chose?CREAM:0x321a0b;
            if (jog) {
                ink.tile(x-5,y+14,10,2.2,0xff301509);
                if (i==1) ink.tile(x-1.11,y+10,2.22,10,0xff301509);
            } else {
                Component text=b.main().format().apply(i);
                if (ink.font.width(text)>(dx-5)*1.6) text=Component.literal(Integer.toString(i+1));
                ink.lettering(text,x,y+14,dx-5,9.4,color,false);
            }
        }
        if (!jog) lamp(ink,13+dx*(.5+seat(h,0)*(count-1)),9.45,6.3,true);
    }
}
