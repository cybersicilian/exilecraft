package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** The operator already has per-port stacks. For passers-by only a tank present
 * on the synchronized body may be read, never a recipe or an arbitrary tag.
 * Do not pair a current level with a previous fluid while snapshots cross. */
final class FaceGlass {
    record Sight(MediumSurface medium,TransferWave wave,int direction) {}
    private final Map<SupplyTap,Sight> samples=new HashMap<>();
    private final Map<SupplyTap,MediumBook.Selection> look=new LinkedHashMap<>();
    private final Map<FaceLayout.Pocket,FaceRegister> counters=new HashMap<>();
    FaceRegister counter(FaceLayout.Pocket p) { return counters.computeIfAbsent(p,k->new FaceRegister()); }
    private MachinePanel previous;
    private Plate last;
    private long tick=Long.MIN_VALUE;

    private long frame;

    FaceGlass(InstrumentBook book,InstrumentBook.Rig rig,MachinePanel.Era era,int tile) {
        for(var tap:SupplyTap.installed(rig,book.windows().forRig(rig.id()),tile)) {
            var group=tap.family();
            look.put(tap,book.media().select(era,rig.id(),group,group,tap.source()));
        }
    }

    boolean installed() { return !look.isEmpty(); }
    Sight get(FaceLayout.Pocket p) { return get(SupplyTap.of(p)); }
    Sight get(SupplyTap key) { return samples.get(key); }
    void frame(long millis) { frame=millis; }

    void collect(SupplyTap p,MachinePanel.Gauge gauge,MediumBook.Selection style,
                 PanelResource value,long now) {
        if(!matches(value,gauge) || !p.accepts(p.source(),value) || !p.accepts(style.source(),value)) {
            samples.remove(p);
            return;
        }
        var old=samples.get(p);
        TransferWave wave=TransferWave.STILL;
        int direction=0;
        if(old!=null) {
            var before=old.medium().sample();
            if(before.sameChannel(value) && before.amount()==value.amount())return;
            if(before.sameChannel(value))direction=Integer.compare(value.amount(),before.amount());
            wave=old.wave().observe(before,value,now,old.medium().pace());
        }
        samples.put(p,new Sight(MediumSurface.resolve(style,value,true),wave,direction));
    }

    void observe(MachinePanel panel,long now) {
        if(previous==panel || !installed())return;
        previous=panel;
        for(var entry:look.entrySet()) {
            var tap=entry.getKey();
            var style=entry.getValue();
            if(tap.index()>=panel.gauges().size()) { samples.remove(tap);continue; }
            collect(tap,panel.gauges().get(tap.index()),style,panel.signals().content(style.source()),now);
        }
    }

    static boolean matches(PanelResource s,MachinePanel.Gauge g) {
        return PublicVessels.matches(s,g);
    }

    void observe(FormedMasterBlockEntity master,Plate plate,long now) {
        if(master==null) {
            samples.clear();
            last=null;
            return;
        }
        if(last==plate && tick==now)return;
        last=plate;
        tick=now;
        for(var entry:look.entrySet()) {
            var tap=entry.getKey();
            if(tap.index()>=plate.gauges().size()) { samples.remove(tap);continue; }
            var gauge=plate.gauges().get(tap.index());
            var style=entry.getValue();
            collect(tap,gauge,style,PublicVessels.sample(master,style.source(),gauge),now*50L);
        }
    }

    /** Fit inside the VIAL die's side stays (6–14 of 20) and caps (11–43 of 53).
     * The parent pose has already been applied. A missing sample leaves clear glass. */
    void vial(InstrumentCanvas ink,InstrumentPose pose,SupplyTap tap) {
        var sight=get(tap);
        double x=pose.x()+pose.w()*.30,y=pose.y()+pose.h()*11/53;
        double width=pose.w()*.40,height=pose.h()*32/53;
        if(sight==null) {
            ink.tile(x+width*.22,y+height*.46,width*.56,.82,0xffadad9f);
            return;
        }
        var medium=sight.medium();
        if(!medium.present()) {
            ink.tile(x,y+height-.79,width,.79,0xffdfc794);
            return;
        }
        double sx=width/36,sy=height/44;
        ink.push(x-17.5*sx,y-9*sy,sx,sy);
        MediumArt.surface(ink,medium,sight.wave().turn(frame,medium.pace()),sight.wave().impulse(frame));
        ink.pop();
    }
}
