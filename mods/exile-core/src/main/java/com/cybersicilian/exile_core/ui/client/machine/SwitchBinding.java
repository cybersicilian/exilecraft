package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Switch;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.PortLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;

/** Resolve an actuator against the current snapshot. No fallback actions and no client authority. */
record SwitchBinding(Switch spec,List<Axis> axes,boolean enabled) {
    record Axis(String key,int value,int max,Component label,IntFunction<Component> format,
                IntFunction<MachinePanels.Act> command) {
        boolean numeric() { return key.startsWith("adjust."); }
        boolean moment() { return key.startsWith("action."); }
        Component reading() { return format.apply(value); }
    }

    static SwitchBinding resolve(Switch spec,MachinePanel panel) {
        var result=new ArrayList<Axis>();
        for (var key:spec.bindings()) {
            Axis a=axis(panel,key);
            if (a==null || spec.shape().binary() && a.max!=1 || spec.shape()==Shape.MODE_BANK && a.max>5
                    || spec.shape()==Shape.THUMBWHEELS && a.max>99999) return null;
            result.add(a);
        }
        var main=result.getFirst();
        boolean enabled=switch(spec.shape()) {
            case START,STOP,PULL_CORD -> spec.target()!=main.value;
            case RESET -> main.value!=0;
            case CRANK,PLUNGER,WINDER -> {
                var run=InstrumentMotion.setting(panel,"run");
                var signal=panel.signals().get("gate.signal");
                var clearance=panel.signals().get("gate.clearance");
                yield (run==null || run.chosen()==0) && (signal==null || signal.value()>0)
                        && (clearance==null || clearance.value()>0) && panel.flow().progress()>=1;
            }
            default -> true;
        };
        return new SwitchBinding(spec,List.copyOf(result),enabled);
    }

    private static Axis axis(MachinePanel p,String key) {
        if (key.startsWith("setting.")) {
            var s=InstrumentMotion.setting(p,key.substring(8));
            if (s==null || s.chosen()<0 || s.chosen()>=s.options().size()) return null;
            return new Axis(key,s.chosen(),s.options().size()-1,s.label(),s.options()::get,
                    n->new MachinePanels.Act(p.at(),MachinePanels.SETTING,s.id(),n));
        }
        if (key.startsWith("adjust.")) {
            var point=p.signals().get(key);
            var cap=PortLimit.byId(key.substring(7)).orElse(null);
            if (point==null || cap==null || point.capacity()!=cap.max || point.value()<0 || point.value()>cap.max
                    || point.value()!=(int)point.value()) return null;
            return new Axis(key,(int)point.value(),cap.max,Component.translatable(point.label()),
                    n->cap.uncapped(n)?tr("switch.unlimited"):tr("dial.value",CabinetInk.number(n),Component.translatable(point.unit())),
                    n->new MachinePanels.Act(p.at(),MachinePanels.ADJUST,cap.id,n));
        }
        if (key.startsWith("lock.")) {
            var split=key.split("\\.");
            int i=Integer.parseInt(split[2]);
            var buffers=split[1].equals("in")?p.flow().in():p.flow().out();
            if (i>=buffers.size() || !buffers.get(i).allows(MachinePanel.Buffer.LOCK)) return null;
            var b=buffers.get(i);
            return new Axis(key,b.locked()?1:0,1,b.hover(),n->tr("switch.lock."+n),
                    n->new MachinePanels.Act(p.at(),MachinePanels.LOCK,split[1],i));
        }
        if (key.equals("action.stroke") && InstrumentMotion.crank(p))
            return new Axis(key,0,1,tr("switch.stroke"),n->InstrumentMotion.status(p),
                    n->new MachinePanels.Act(p.at(),MachinePanels.CRANK,MachinePanels.IN,0));
        if (key.equals("action.reset")) {
            boolean present=false,tuned=false;
            for (var point:p.signals().points()) if (point.key().startsWith("adjust.")) {
                present=true;
                if (point.value()!=point.capacity()) tuned=true;
            }
            if (present) return new Axis(key,tuned?1:0,1,tr("switch.restore"),n->tr("switch.defaults."+n),
                    n->new MachinePanels.Act(p.at(),MachinePanels.ADJUST,"reset",0));
        }
        return null;
    }

    Component title() { return Component.translatable(spec.title()); }
    Axis main() { return axes.getFirst(); }
    int limit(int axis,int requested) {
        var a=axes.get(axis);
        // The server lowers the low watermark with the high one if necessary.
        if (spec.shape()==Shape.LIMITS && axis==0) return clamp(requested,0,axes.get(1).value);
        return clamp(requested,0,a.max);
    }
    int step(int i,int steps) {
        var a=axes.get(i);
        if (a.moment()) return 0;
        if (spec.target()>=0) return spec.target();
        return a.numeric()?limit(i,a.value+steps):floorMod(a.value+steps,a.max+1);
    }

    // Explicit stops may be nonlinear. A smaller set of numeric stops interpolates between adjacent marks.
    double position(int index,int value) {
        var a=axes.get(index);
        var stops=spec.travel().detents();
        double share=value/(double)a.max;
        if (stops.isEmpty()) return share;
        double point=share*(stops.size()-1);
        int j=min((int)point,stops.size()-2);
        return stops.get(j)+(stops.get(j+1)-stops.get(j))*(point-j);
    }
    int closest(int index,double position) {
        int lo=0,hi=axes.get(index).max;
        while (lo<hi) {
            int middle=(lo+hi)>>>1;
            if (position>(position(index,middle)+position(index,middle+1))*.5) lo=middle+1;
            else hi=middle;
        }
        return limit(index,lo);
    }
}
