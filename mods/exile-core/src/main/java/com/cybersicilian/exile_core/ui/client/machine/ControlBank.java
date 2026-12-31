package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The front panel's hand-operated bank. A missing setting has no handle or click target. */
final class ControlBank {
    private final MachinePanel panel;
    private final InstrumentMotion motion;
    private final CabinetInput input;
    private final PanelMeters meters;
    private final LongSupplier time;
    private final List<Hit> permanent = new ArrayList<>(), work = new ArrayList<>();
    private final boolean clocks, hand;
    private final Hit locator,aperture;
    private final List<Area> gauges = new ArrayList<>();

    ControlBank(MachinePanel panel, CabinetInput input, LongSupplier time, Runnable locate, Runnable detail) {
        this.panel=panel;
        this.motion=input.motion;
        this.input=input;
        this.time=time;
        this.meters=new PanelMeters(panel);
        hand=InstrumentMotion.crank(panel);
        clocks=!hand && meters.count()>=2 && motion.rig.face()==Face.METERS;
        var finder=motion.layout.get("action.locate");
        locator=new Hit(finder.area(),cell(finder.area(),tr("hardware.locate"),tr("action.show"),locate),finder,-1);
        for (var part:motion.layout.parts()) {
            var a=part.area();
            switch(part.kind()) {
                case LEVER, SELECTOR, TOGGLE -> switches(part);
                case BUTTON -> work.add(locator);
                case CHART -> {
                    int n=panel.record().size();
                    int l=a.x()+a.w()*21/186,span=a.w()*150/186;
                    for(int i=0;i<n;i++) {
                        int x=l+span*i/n;
                        var step=new Area(x,a.y()+a.h()*13/68,max(1,l+span*(i+1)/n-x),a.h()*39/68);
                        work.add(new Hit(step,cell(step,meters.sample(i),motion.notes.with(meters.summary(),"history"),null),null,-1));
                    }
                    work.add(new Hit(a,cell(a,meters.chartName(),motion.notes.with(meters.summary(),"history"),null),null,-1));
                }
                case CRANK -> {
                    if (hand) {
                        var costs=panel.recipe().batch()==null?List.<MachinePanel.Quantity>of():panel.recipe().batch().costs();
                        var name=tr("hardware.crank").copy();
                        var item=ItemStack.EMPTY;
                        if (!costs.isEmpty()) {
                            var cost=costs.getFirst();
                            name.append(" · ").append(cost.figure()).append(" ").append(cost.name());
                            item=cost.icon();
                        }
                        var turn=cell(a,name,motion.notes.with(tr("hardware.stroke"),"crank"),() -> input.send.accept(
                                new MachinePanels.Act(panel.at(),MachinePanels.CRANK,MachinePanels.IN,0)));
                        work.add(new Hit(a,turn.withItem(item),part,-1));
                    }
                }
                default -> {}
            }
        }
        var v=motion.layout.get("drive").area();
        int n=hand?0:min(2,meters.count());
        for(int i=0;i<n;i++) {
            var part=motion.layout.get("gauge."+i);
            var a=clocks?part.area():new Area(v.end()-61,v.y()+(n==1?28:i*55+2),54,53);
            gauges.add(a);
            var f=meters.plate(i);
            var gauge=panel.gauges().get(i);
            var label=Component.translatable(gauge.label()).append(" · ").append(f.figure());
            var hint=meters.count()>2 ? tr("hardware.more",meters.count()) : tr("hardware.dial");
            work.add(new Hit(a,cell(a,label,motion.notes.gauge(hint,gauge),detail).withItem(new ItemStack(gauge.icon())),null,-1));
        }
        if (!clocks) {
            var label=panel.state().why().getString().isBlank()?panel.name():panel.state().why();
            aperture=new Hit(v,cell(v,label,motion.notes.with(tr("hardware.inspector"),"work"),detail),null,-1);
            work.add(aperture);
        } else aperture=null;
    }

    private void switches(Part part) {
        var setting=InstrumentMotion.setting(panel,part.key());
        if (setting==null) return;
        var a=part.area();
        int n=setting.options().size();
        switch(part.kind()) {
            case LEVER -> {
                if (n!=2) return;
                int labels=a.w()*27/83;
                for(int i=0;i<2;i++) {
                    int y=a.y()+i*a.h()/2;
                    permanent.add(input.choice(panel,part,setting,i,new Area(a.x(),y,labels,a.y()+(i+1)*a.h()/2-y),time));
                }
                permanent.add(input.choice(panel,part,setting,-1,new Area(a.x()+labels,a.y(),a.w()-labels,a.h()),time));
            }
            case SELECTOR -> {
                int knob=a.w()*39/83;
                permanent.add(input.choice(panel,part,setting,-1,new Area(a.x(),a.y(),knob,a.h()),time));
                for(int i=0;i<n;i++) {
                    int y=a.y()+i*a.h()/n;
                    permanent.add(input.choice(panel,part,setting,i,new Area(a.x()+knob,y,a.w()-knob,a.y()+(i+1)*a.h()/n-y),time));
                }
            }
            case TOGGLE -> {
                if (n==2) work.add(input.choice(panel,part,setting,-1,a,time));
            }
            default -> {}
        }
    }

    /** Keep the original target and detail route. A foreground gauge or
     * crank always wins, even when it overlaps the work window. */
    Hit identify(Hit hit,double x,double y) {
        if(hit==null || hit!=aperture)return hit;
        var key=DriveInspection.of(motion,panel).bank(MachineDrive.view(motion,panel),hand,x,y);
        var label=motion.notes.name(key,null);
        if(label==null)return hit;
        var why=panel.state().why();
        if(!why.getString().isBlank())label=FittingNames.join(why,label);
        var a=hit.area();
        return new Hit(a,cell(a,label,hit.cell().hint(),hit.cell().click()),null,-1);
    }

    void draw(CabinetInk ink,boolean main,List<Hit> hits) {
        ink.die(BANK,11,27);
        if (main) {
            ink.die(BRIDGE,104,27);
            ink.die(RACK,324,27);
            if (!clocks) MachineDrive.draw(ink,motion,panel);
            for(int i=0;i<gauges.size();i++)
                meters.dial(ink,motion,motion.layout.get("gauge."+i),i,gauges.get(i),!clocks);
        }
        for (var part:motion.layout.parts()) {
            var s=part.bind().startsWith("setting.")?InstrumentMotion.setting(panel,part.key()):null;
            switch(part.kind()) {
                case LEVER -> lever(ink,part,s);
                case SELECTOR -> selector(ink,part,s);
                case TOGGLE -> { if(main) toggle(ink,part,s); }
                case BUTTON -> { if(main) button(ink,part,part.area()); }
                case CHART -> { if(main) meters.chart(ink,motion,part.area()); }
                default -> {}
            }
        }
        hits.addAll(permanent);
        if (main) hits.addAll(work);
    }

    private void lever(CabinetInk ink,Part part,MachinePanel.Setting s) {
        var a=part.area();
        ink.push(a.x(),a.y(),a.w()/83.,a.h()/74.);
        if (s==null || s.options().size()!=2) {
            ink.die(BOOK,6,11,71,51);
            ink.die(InstrumentMotion.running(panel)?READY:InstrumentMotion.fault(panel)?FAULT:OFF,30,13,24,24);
            ink.pair(tr("state."+panel.state().kind().id()),41.5,46,53,17,CREAM);
        } else {
            double held=motion.value(part);
            double shift=motion.pressure(part)*motion.resistance(part)*3;
            double y=clamp(held*part.travel().reach()+shift,0,50);
            ink.die(SLIDE,36,1);
            ink.rule(31,15,31,61,.85,0xffedcb8a);
            for(int i=0;i<3;i++) ink.rule(27.4,15+i*23,31,15+i*23,.87,0xffedcb8a);
            ink.text(s.options().getFirst(),15.2,15,18.9,8.2,s.chosen()==0?CREAM:LETTER);
            ink.text(s.options().getLast(),15,61,19.2,8.2,s.chosen()==1?CREAM:LETTER);
            double center=y+10;
            ink.die(ARM,50.5,min(36,center),9.4,max(3,abs(36-center)+3));
            ink.die(HUB,49.2,30.2,12,12);
            ink.mounted(RackSprite.LEVER,30.3,y+2.3,49.4,16.6,12);
        }
        ink.pop();
    }

    private void selector(CabinetInk ink,Part part,MachinePanel.Setting s) {
        var a=part.area();
        ink.push(a.x(),a.y(),a.w()/83.,a.h()/35.);
        if (s==null) {
            ink.die(BRIEF,3,9,77,17);
            ink.text(tr("hardware.direct"),41.5,17,60,7.5,LETTER);
        } else {
            int n=s.options().size();
            double angle=part.travel().initial()+motion.value(part)*part.travel().reach()+motion.pressure(part)*4;
            ink.mounted(RackSprite.KNOB,6,1,34,34,10);
            ink.pivot(23,17.3,angle);ink.die(NEEDLE_MARK,6,1,34,34);ink.pop();
            for(int i=0;i<n;i++) {
                double y=(i+.5)*35/n;
                ink.die(CLIP,38.2,y-3,10,6);
                var label=s.id().equals("redstone") && n==3?tr("hardware.mode."+i):s.options().get(i);
                ink.text(label,65,y,26.8,min(7.8,30./n),i==s.chosen()?CREAM:LETTER);
            }
        }
        ink.pop();
    }

    private void toggle(CabinetInk ink,Part part,MachinePanel.Setting s) {
        var a=part.area();
        ink.push(a.x(),a.y(),a.w()/53.,a.h()/37.);
        if (s==null || s.options().size()!=2) {
            var side=part.key().equals("feed")?panel.flow().in():panel.flow().out();
            ink.die(TAG,1,9,51,17);
            ink.text(side.isEmpty()?tr("hardware.sealed"):tr("hardware.manual"),26.5,17,41,7,MUTE);
        } else {
            double x=13.7,y=18.8;
            ink.die(RackSprite.PORCELAIN,x-15,y-8.7,30,25);
            double angle=motion.value(part)*180;
            ink.pivot(x,y,angle);
            ink.die(RackSprite.THROW,x-4.2,y-part.travel().reach()-3.9+motion.pressure(part)*1.7,8.4,22);
            ink.pop();
            ink.text(s.label(),39,10,24.5,8.25,CREAM);
            ink.die(s.chosen()==0?SIGNAL:DARK,31.5,16.2,15.5,15.5);
        }
        ink.pop();
    }

    void locator(CabinetInk ink,Area box,List<Hit> hits) {
        var a=new Area((int)box.cx()-34,(int)box.cy()-18,68,37);
        button(ink,locator.part(),a);
        hits.add(new Hit(box,locator.cell(),locator.part(),-1));
    }

    private void button(CabinetInk ink,Part part,Area a) {
        ink.push(a.x(),a.y(),a.w()/68.,a.h()/37.);
        double d=motion.pressure(part)*part.travel().reach();
        ink.die(KEY_BASE,2,.36);
        ink.die(LOCATOR,5.3+d*.5,2.35+d,29-d,29-d);
        ink.text(tr("hardware.locate"),51.8,17,28.2,8.45,CREAM);
        ink.pop();
    }
}
