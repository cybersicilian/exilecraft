package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.number;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentRack.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Fit the dial to the observation, retaining the actual figure and unit independently of needle travel. */
record MeterSample(Dial dial,MachinePanel panel,Point point,double low,double high,double target,double limit,
                   Component title,Component caption,Component help,List<Point> flags) {
    private static final String KEY="exile_core.machine.dial.";
    static MeterSample get(Dial d,MachinePanel p) {
        var signals=p.signals();
        Point r=signals.get(d.source());
        List<Point> flags=d.face()==Face.INTERLOCKS?group(signals,"gate."):d.face()==Face.BATCH_SUPPLY?
                group(signals,"supply."):List.of();
        double threshold=Double.isFinite(d.threshold())?d.threshold():r==null?0:r.threshold();
        boolean supported=switch(d.face()) {
            case HISTORY -> !p.record().isEmpty();
            case FAULT_LOG -> !signals.changes().isEmpty();
            case PORT_FINDER -> !p.ports().isEmpty();
            case INTERLOCKS -> !flags.isEmpty();
            case BATCH_SUPPLY -> !flags.isEmpty() && p.recipe().batch()!=null;
            case CYCLE_STAGE -> p.recipe().batch()!=null || !p.jobs().isEmpty()
                    || !p.flow().in().isEmpty() && !p.flow().out().isEmpty();
            case POWER_RESERVE -> r!=null && threshold>0;
            case FLOW -> r!=null || d.source().equals("flow") && signals.get("tank")!=null;
            case BALANCE -> r!=null || d.source().equals("balance") && signals.get("charge")!=null;
            default -> r!=null;
        };
        if (!supported) return null;
        double amount=r==null?0:r.value(),capacity=r==null?0:r.capacity();
        double top=d.ceiling(capacity,max(abs(amount),abs(threshold)));
        double floor=d.floor(top);
        double mark=threshold!=0 || Double.isFinite(d.threshold())?bounded((threshold-floor)/(top-floor)):Double.NaN;
        double position=bounded((amount-floor)/(top-floor));
        var fraction=signals.get(d.source()+".fraction");
        if (fraction!=null && capacity==0 && !Double.isFinite(d.max())) position=bounded(fraction.value());
        switch(d.face()) {
            case FLOW -> position=clamp(amount/top,-1,1);
            case DIRECTION -> position=signum(amount);
            case HISTORY -> {
                top=max(1,p.record().stream().mapToInt(Integer::intValue).max().orElse(1));
                position=p.record().getLast()/top;
            }
            case FAULT_LOG -> position=signals.changes().getLast().tick();
            case CYCLE_STAGE -> position=bounded(p.flow().progress());
            case OUTLET -> position=amount==0?0:1;
            case INTERLOCKS,BATCH_SUPPLY -> position=ready(flags)/(double)flags.size();
            default -> {}
        }
        Component title=Component.translatable(d.title());
        if (r!=null && d.title().equals(KEY+d.face().id()) && (r.label().equals(KEY+"air_pressure")
                || d.face()==Face.HEAT && !r.label().isEmpty() && r.unit().isEmpty())) title=Component.translatable(r.label());
        var caption=switch(d.face()) {
            case FLOW,BALANCE -> r==null?tr("dial.wait"):format(r,d.decimals(),false,true);
            case POWER_RESERVE -> amount<threshold?tr("dial.short",MachineUnits.number(r,threshold-amount,d.decimals()),unit(r))
                    :tr("dial.enough",MachineUnits.number(r,amount,d.decimals()),unit(r));
            case SIGNAL,TANK,LOAD,CHARGE,WEAR -> format(r,d.decimals(),!r.unit().endsWith(".percent"),false);
            case CYCLE -> format(r,d.decimals(),true,false);
            case HISTORY -> tr("dial.window_minutes",p.record().size());
            case OUTPUT -> d.source().equals("output")?tr("dial.window_minutes",p.record().size()):unit(r);
            case BATCH_SUPPLY -> tr("dial.stock_count",ready(flags),flags.size());
            case INTERLOCKS -> tr("dial.clear_count",ready(flags),flags.size());
            case CYCLE_STAGE -> InstrumentMotion.status(p);
            case DIRECTION -> {
                var dir=InstrumentMotion.setting(p,"direction");
                yield dir!=null?dir.options().get(dir.chosen()):tr(amount<0?"dial.reverse":"dial.forward");
            }
            case FAULT_LOG -> p.signals().changes().size()==1?tr("dial.current"):tr("dial.since_open",p.signals().changes().size()-1);
            case PORT_FINDER -> tr("dial.connections",p.ports().size());
            case OUTLET -> tr("dial.outlet."+(int)amount);
            default -> format(r,d.decimals(),false,false);
        };
        var info=Component.empty();
        if (r!=null) {
            if (!r.label().isEmpty()) info.append(Component.translatable(r.label())).append(" · ");
            info.append(format(r,8,true,false));
            if (threshold>0) info.append(" · ").append(tr("dial.mark",MachineUnits.number(r,threshold,8),unit(r)));
        } else if (d.face()==Face.CYCLE_STAGE) info.append(p.state().why());
        else if (d.face()==Face.HISTORY) info.append(new PanelMeters(p).summary());
        else info.append(tr("dial.help."+d.face().id()));
        return new MeterSample(d,p,r,floor,top,position,mark,title,caption,info,flags);
    }

    double physical(double amount) {
        return dial.travel().initial()+amount*dial.travel().reach();
    }
    double requirement() {
        return Double.isFinite(dial.threshold())?dial.threshold():point==null?0:point.threshold();
    }

    boolean warning() {
        return switch(dial.face()) {
            // The pointer may be on the stop before the real supply reaches
            // a requirement beyond the tank or buffer capacity.
            case POWER_RESERVE -> amount()<requirement();
            case INTERLOCKS,BATCH_SUPPLY -> target<1;
            case OUTLET -> point.value()!=0;
            case FAULT_LOG,CYCLE_STAGE -> InstrumentMotion.fault(panel);
            case PRESSURE,HEAT,SPEED -> Double.isFinite(limit) && target>=limit;
            default -> Double.isFinite(limit) && target<limit;
        };
    }
    double amount() { return point==null?0:point.value(); }
    private static long ready(List<Point> points) {
        return points.stream().filter(p->p.value()>=p.threshold()).count();
    }
    private static List<Point> group(PanelSignals source,String prefix) {
        return source.points().stream().filter(p->p.key().startsWith(prefix)).toList();
    }
    static Component unit(Point p) { return MachineUnits.unit(p); }
    private static Component format(Point p,int places,boolean both,boolean sign) {
        String text=(p.value()>0 && sign?"+":"")+MachineUnits.number(p,p.value(),places);
        if (both && p.capacity()>0) text+=" / "+MachineUnits.number(p,p.capacity(),places);
        return p.unit().isEmpty()?Component.literal(text):tr("dial.value",text,unit(p));
    }
    static String figure(double value,int places) {
        if (value==rint(value) && abs(value)<9e18) return number((long)value);
        return BigDecimal.valueOf(value).setScale(places,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    String legend(double t) {
        if (point!=null && point.capacity()==0 && panel.signals().get(point.key()+".fraction")!=null
                && !Double.isFinite(dial.max())) return round(t*100)+"%";
        double value=low+t*(high-low);
        int places=max(1,dial.decimals());
        return point==null?figure(value,places):MachineUnits.number(point,value,places);
    }
}
