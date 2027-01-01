package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Material;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** Read-only backs of the controls. No panel snapshot, port list, recipe or player
 * knowledge is ever requested to render a neighbouring player's machine. */
final class PublicStation {
    private final List<ControlRack.Switch> fitted;
    private final Map<String,SwitchMotion> visible=new LinkedHashMap<>();
    private final PlateMotion motion;
    private final Material body;
    private Lever lever;
    private Knob knob;
    private int selected;
    private boolean manual;
    private Hardware hardware;
    private List<SwitchMotion> front=List.of();
    private FaceLayout work,tallWork;
    private int gaugeCount=-1,volumes;

    PublicStation(PlateMotion motion,Plate plate,Material body) {
        this.motion=motion;
        this.body=body;
        var book=motion.book;
        var rig=motion.rig;
        var style=book.craft().select(plate.era(),rig.id());
        var windows=book.windows().forRig(rig.id());
        fitted=book.controls().forRig(rig.id()).stream()
                .filter(s->windows.displays().station().contains(s.id()) || windows.front().handles().contains(s.id())
                        || !windows.front().present() && onWork(windows,s.id()))
                .map(s->style.fit(s,book.materials())).toList();
        update(plate,0,0);
    }

    private static boolean onWork(WindowBook.Plan plan,String id) {
        var key="control."+id;
        return id.equals("run") || id.equals("halt") || id.equals("drive")
                || plan.upper().contains(key) || plan.lower().contains(key)
                || plan.auxiliary().contains(key) || plan.end().contains(key);
    }

    private SwitchBinding publicState(ControlRack.Switch spec) {
        if(spec.bindings().size()!=1) return null;
        var key=spec.bindings().getFirst();
        int position,limit;
        if(key.equals("setting.run") && lever!=Lever.NONE) {
            position=lever==Lever.HOLD?1:0;
            limit=1;
        } else if(knob!=Knob.NONE && key.equals("setting."+knob.setting)) {
            position=selected;
            limit=knob.stops-1;
        } else if (key.equals("setting.feed") || key.equals("setting.eject")) {
            position=key.equals("setting.feed")?hardware.feed():hardware.eject();
            limit=1;
        } else if(key.equals("action.stroke") && manual) {
            position=0;
            limit=1;
        } else return null;
        if(limit<1 || position<0 || position>limit || spec.shape().binary() && limit!=1) return null;
        var axis=new SwitchBinding.Axis(key,position,limit,Component.empty(),v->Component.empty(),
                v->{throw new IllegalStateException("A public indicator cannot send a gesture");});
        return new SwitchBinding(spec,List.of(axis),!key.equals("action.stroke") && spec.target()!=position);
    }

    void update(Plate plate,double dt,double tick) {
        var g=plate.glance();
        int count=Math.min(MAX_GAUGES,plate.gauges().size());
        int mask=SightRail.mask(plate.gauges());
        if(gaugeCount!=count || volumes!=mask || lever!=plate.lever() || knob!=g.knob() || selected!=g.selector() || manual!=g.manual() || !g.hardware().equals(hardware)) {
            hardware=g.hardware();
            lever=plate.lever();
            knob=g.knob();
            selected=g.selector();
            manual=g.manual();
            for(var spec:fitted) {
                var b=publicState(spec);
                if (b==null) { visible.remove(spec.id()); continue; }
                var prior=visible.get(spec.id());
                if(prior!=null) prior.observe(b,(long)(tick*50),false);
                else visible.put(spec.id(),new SwitchMotion(b,motion.book.materials().getOrDefault(spec.travel().material(),body),
                        motion::progress,(p,e,c,n)->{}));
            }
            var plan=motion.book.windows().forRig(motion.rig.id());
            front=ConsoleStation.pick(plan.displays(),visible::get);
            work=WorkFace.resolve(plan,count,visible::containsKey,null,mask);
            tallWork=null;
            volumes=mask;
            gaugeCount=count;
        }
        for(var h:visible.values()) h.advance(dt,(long)(tick*50));
    }

    FaceLayout work() { return work; }
    FaceLayout work(int extra) {
        if (extra==0) return work;
        if (tallWork==null) tallWork=work.expand(extra);
        return tallWork;
    }
    List<SwitchMotion> controls() { return front; }

    SwitchMotion control(String id) { return visible.get(id); }
}
