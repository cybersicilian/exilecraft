package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.number;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.MeterSample.figure;
import static java.lang.Math.*;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Quantity;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import com.cybersicilian.exile_core.multiblock.panel.PortLimit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Interpret quantities, limits and measured rates without changing the face or the command.
 * Only additional estimates use Precision. Exact control values, job costs and warnings stay visible. */
final class InspectionNotes {
    private final InstrumentMotion motion;
    private final Map<String,Optional<Component>> cache=new HashMap<>();
    private final Map<String,Optional<Component>> labels=new HashMap<>();
    private MachinePanel panel;
    private PanelKnowledge reader;

    InspectionNotes(InstrumentMotion motion) { this.motion=motion; }

    void observe(MachinePanel panel) {
        var mc=Minecraft.getInstance();
        observe(panel,mc!=null && mc.player!=null?PanelKnowledge.viewer(mc.player.getUUID()):PanelKnowledge.NOVICE);
    }
    void observe(MachinePanel next,PanelKnowledge profile) {
        if (next==panel && reader==profile) return;
        if (panel==null || panel.era()!=next.era() || reader!=profile) labels.clear();
        panel=next;
        reader=profile;
        cache.clear();
    }

    /** Compute once per viewer, rig and era even if the readings change. */
    Component name(String key,Component action) {
        var part=labels.computeIfAbsent(key,k->Optional.ofNullable(FittingNames.lookup(motion.book.studies(),
                k,panel.era(),motion.rig.id(),reader))).orElse(null);
        return FittingNames.join(action,part);
    }
    Component forDevice(String key) {
        return cache.computeIfAbsent(key,k->Optional.ofNullable(explain(k))).orElse(null);
    }
    Component with(Component base,String key) {
        var extra=forDevice(key);
        if (extra==null) return base;
        return base==null?extra:base.copy().append("\n").append(extra);
    }
    private Component explain(String key) {
        for (var rule:motion.book.studies().rules()) {
            if (!rule.applies(key,panel.era(),motion.rig.id(),reader)) continue;
            var line=read(rule.detail());
            if (line!=null) return line;
        }
        return null;
    }

    private Point point(String id) { return panel.signals().get(id); }
    private static Component info(String label,Object... args) { return tr("study."+label,args); }
    private static Component value(Point p,double n) {
        return MachineUnits.value(p,n,3);
    }
    private String estimate(double v) {
        if (reader.unrestricted() || Figures.exact(reader.level("precision"))) return figure(v,2);
        int digits=Figures.kept(reader.level("precision"));
        if (abs(v)<.001) return figure(v,5);
        double step=pow(10,floor(log10(abs(v)))+1-digits);
        return figure(round(v/step)*step,4);
    }
    private static boolean hasCost(Point p) { return p!=null && p.threshold()>0; }

    private Component read(StudyBook.Detail detail) {
        var charge=point("charge");
        var balance=point("balance");
        var batch=panel.recipe().batch();
        return switch(detail) {
            case LOSS -> {
                // A falling buffer also measures use. Only an explicit loss meter measures losses.
                var loss=point("loss");
                yield loss!=null && loss.value()>=0?info("loss",value(loss,loss.value())):null;
            }
            case DRAIN -> {
                if (balance==null || balance.value()>=0 || charge==null || charge.value()<=0
                        || !InstrumentMotion.running(panel)) yield null;
                yield duration("drain",charge.value()/(-20*balance.value()));
            }
            case FLOW -> {
                var tank=point("tank");
                var rate=point("flow");
                if (tank==null || rate==null || rate.value()==0 || tank.capacity()<=0) yield null;
                double left=rate.value()>0?tank.capacity()-tank.value():tank.value();
                yield duration(rate.value()>0?"fill":"empty",left/(20*abs(rate.value())));
            }
            case RESERVE -> {
                if (!hasCost(charge)) yield null;
                yield charge.value()<charge.threshold()
                        ?info("short",value(charge,charge.threshold()-charge.value()))
                        :info("reserve",number((long)floor(charge.value()/charge.threshold())),value(charge,charge.threshold()));
            }
            case SHORTFALL -> {
                var tank=point("tank");
                var missing=hasCost(charge) && charge.value()<charge.threshold()?charge:
                        hasCost(tank) && tank.value()<tank.threshold()?tank:null;
                yield missing==null?null:info("short",value(missing,missing.threshold()-missing.value()));
            }
            case LIMITS -> {
                var low=point("adjust.low");
                var high=point("adjust.high");
                yield low==null || high==null?null:info("limits",figure(low.value(),1),figure(high.value(),1));
            }
            case CEILING -> {
                var cap=point("adjust.throttle");
                if (cap==null || PortLimit.THROTTLE.uncapped((int)cap.value()) || !hasCost(charge)) yield null;
                double gap=charge.threshold()-charge.value();
                yield cap.value()==0?info("closed"):gap<=0?null:info("best",PhysicalUnits.duration((long)ceil(gap/cap.value())));
            }
            case TREATMENT -> {
                var heat=point("heat");
                var min=point("heat.min");
                var max=point("heat.max");
                if (heat==null || min==null || max==null || min.value()>max.value()
                        || !heat.unit().equals(min.unit()) || !heat.unit().equals(max.unit())) yield null;
                String condition=heat.value()<min.value()?"raise":heat.value()>max.value()?"cool":"within";
                yield info(condition,value(min,min.value()),value(max,max.value()));
            }
            case OPERATING_RANGE -> {
                var heat=point("heat");
                if (heat==null || heat.threshold()==0) yield null;
                yield info("target",value(heat,heat.threshold()),value(heat,abs(heat.value()-heat.threshold())));
            }
            case QUALITY, STABILITY -> {
                String type=detail==StudyBook.Detail.QUALITY?"quality":"stability";
                var p=point(type);
                yield p==null?null:info(type,value(p,p.value()));
            }
            case REACTION -> {
                var stage=point("stage");
                if (stage!=null && stage.capacity()>0)
                    yield info("stage",figure(stage.value(),0),figure(stage.capacity(),0));
                yield cycle(true);
            }
            case CYCLE -> cycle(false);
            case PRODUCTS, COMPOSITION -> batch==null?null:product(batch.costs(),batch.products(),
                    detail==StudyBook.Detail.COMPOSITION);
            case SERVICE -> {
                var tool=point("wear");
                yield tool!=null && tool.capacity()>0 ? info("wear",figure(tool.value(),1),
                        figure(100*tool.value()/tool.capacity(),1)):null;
            }
            case BOTTLENECK -> {
                var outlet=point("outlet");
                if (outlet!=null && outlet.value()==2) yield info("blocked");
                if (outlet!=null && outlet.value()==1) yield info("eject");
                var power=point("gate.signal");
                if (power!=null && power.value()==0) yield info("signal");
                yield supply(true,false);
            }
            case BATCHES -> supply(false,false);
            case SUPPLY -> supply(true,false);
            case RUNTIME -> supply(false,true);
            case THROUGHPUT -> {
                var history=panel.record();
                int end=history.size()-1;
                if (end<=0) yield null;
                // The rightmost bucket is the current, incomplete minute.
                long sum=0;
                int count=min(3,end);
                for(int i=end-count;i<end;i++) sum+=history.get(i);
                yield sum>0?info("throughput",number(sum),count):null;
            }
        };
    }

    private Component cycle(boolean reaction) {
        var time=point("cycle");
        if (time==null || time.capacity()<=0 || time.value()>time.capacity()) return null;
        double left=time.capacity()-time.value();
        if (!InstrumentMotion.running(panel)) return info("remaining",PhysicalUnits.duration(round(left)));
        return duration(reaction?"reaction":"cycle",left/20);
    }

    private Component duration(String key,double seconds) {
        if (!Double.isFinite(seconds) || seconds<.05 || seconds>3_600_000) return null;
        return info(key,estimate(seconds));
    }

    private static Component product(List<Quantity> costs,List<Quantity> yields,boolean composition) {
        if (yields.size()!=1 || costs.isEmpty()) return null;
        var result=yields.getFirst();
        var input=costs.getFirst();
        if (!result.channel().equals("items") || result.amount()<=0 || result.icon().isEmpty()
                || !input.channel().equals("items") || input.icon().isEmpty() || input.amount()<=0) return null;
        if (composition) return info("ore",number(input.amount()),input.icon().getHoverName());
        return info("yield",number(result.amount()),result.icon().getHoverName(),number(input.amount()),
                input.icon().getHoverName());
    }

    private Component supply(boolean limiting,boolean time) {
        var batch=panel.recipe().batch();
        if (batch==null || batch.costs().isEmpty()) return null;
        int index=-1;
        long count=Long.MAX_VALUE;
        for(int i=0;i<batch.costs().size();i++) {
            var q=batch.costs().get(i);
            var amount=point("supply."+i);
            // Capacity in a tank is different from the requirement for one batch.
            if (!hasCost(amount) || q.amount()<=0 || amount.threshold()!=q.amount()
                    || amount.value()<0 || q.channel().isBlank()) return null;
            for (int j=0;j<i;j++) {
                var other=batch.costs().get(j);
                if (q.channel().equals(other.channel()) && (!q.channel().equals("items")
                        || net.minecraft.world.item.ItemStack.isSameItemSameComponents(q.icon(),other.icon()))) return null;
            }
            var n=(long)floor(amount.value()/amount.threshold());
            if (n<count) { count=n;index=i; }
        }
        if (index<0) return null;
        if (time) {
            if (count<1 || batch.ticks()<=0 || batch.limit()>1 || !InstrumentMotion.running(panel)) return null;
            return duration("stock_time",count*(double)batch.ticks()/20);
        }
        if (!limiting) return info("batches",number(count));
        var q=batch.costs().get(index);
        var name=q.channel().equals("items") && !q.icon().isEmpty()?q.icon().getHoverName():q.name();
        return info("limiting",name,number(count));
    }

    /** Match the host's unlocalized unit and type, not a translated title. */
    Component gauge(Component basic,MachinePanel.Gauge gauge) {
        String key=FittingNames.type(gauge);
        if (key.equals("condition") || key.equals("indicator") || key.equals("fuel")) key="work";
        return with(basic,key);
    }

    /** A reserve is a job threshold. The charge instrument owns the total.
     * Keep the reading and units used by the machine's own scale. */
    static Component legend(MeterSample sample) {
        if(sample.dial().face()!=InstrumentRack.Face.POWER_RESERVE || sample.warning())
            return sample.caption();
        return tr("dial.minimum",value(sample.point(),sample.requirement()));
    }
}
