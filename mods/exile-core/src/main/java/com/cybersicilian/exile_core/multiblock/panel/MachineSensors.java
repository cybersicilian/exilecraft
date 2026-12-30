package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Buffer;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Gauge;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

/** Server-side adapters. No commands, translated prose, wall-clock estimates or inferred tank pressures. */
final class MachineSensors {
    private static final String KEY="exile_core.machine.dial.";
    private static final Pattern AMOUNT=Pattern.compile("([-+]?[0-9]{1,16}(?:\\.[0-9]{1,6})?)(?:/([0-9]{1,16}))?(%)?");
    private final Map<String,Point> points=new LinkedHashMap<>();
    private final MachinePanel panel;
    private int stored=-1;

    private MachineSensors(MachinePanel panel) { this.panel=panel; }

    static SignalTrace.Sample observe(MachineHost h, MachinePanel p) {
        var s=new MachineSensors(p);
        var level=h.level();
        for (var extra:h.instruments()) s.add(extra);
        if (h instanceof FormedHost formed) {
            var m=formed.machine();
            if (m instanceof FormedMasterBlockEntity master)
                for (var knob:master.governor().read(p.ports())) s.add(knob);
            var behaviour=MachinePanels.source(m).orElse(null);
            if (behaviour instanceof StockMachine stock) {
                var ports=stock.ports(m);
                var bed=ports.read().get();
                s.stored=bed.count();
                s.add(new Point("load",bed.count(),ports.capacity().getAsInt(),0,"",KEY+"inlet_load"));
                if (!ports.outlet().isEmpty()) {
                    var batch=p.recipe().batch();
                    if (batch!=null && !batch.products().isEmpty()
                            && batch.products().stream().allMatch(q->q.channel().equals("items") && !q.icon().isEmpty())) {
                        var products=batch.products().stream().map(q->q.icon().copyWithCount(q.amount())).toList();
                        s.gate("bed",bed.fits(products));
                    }
                }
            }
        }
        var signal=p.settings().stream().filter(a->a.id().equals(MachineSettings.REDSTONE.id())).findFirst();
        if (signal.isPresent()) {
            int strongest=0;
            for (var cell:h.signalCells()) {
                if (level.isLoaded(cell)) strongest=Math.max(strongest,level.getBestNeighborSignal(cell));
                if (strongest==15) break;
            }
            s.add(new Point("signal",strongest,15,0,"",KEY+"signal"));
            int policy=signal.get().chosen();
            s.gate("signal",policy==0 || (policy==1)==(strongest>0));
        }
        // Prefer a machine's actual working pressure. Environmental pressure is a different, explicitly labelled fallback.
        s.collect();
        var air=ExileServices.pollution();
        if (air!=PollutionAccess.NONE && h instanceof FormedHost && !s.points.containsKey("pressure")) {
            // PollutionAccess defines pressure in [0,1] and the threshold belongs to the configured indicator.
            double value=air.pressure(level,h.controllerPos(),0)*100;
            if (Double.isFinite(value)) s.add(new Point("pressure",value,100,0,KEY+"unit.percent",KEY+"air_pressure"));
        }
        return new SignalTrace.Sample(level.getGameTime(),level.getDayTime(),p.state(),s.signals());
    }

    static PanelSignals readings(MachinePanel p) {
        var s=new MachineSensors(p);
        s.collect();
        return s.signals();
    }

    private PanelSignals signals() { return new PanelSignals(List.copyOf(points.values()),List.of()); }

    private void add(Point p) {
        if (points.size()<PanelSignals.MAX_POINTS-2) points.putIfAbsent(p.key(),p);
    }

    private void gate(String key,boolean ready) {
        add(new Point("gate."+key,ready?1:0,1,1,"",KEY+key));
    }

    private void collect() {
        for (var setting:panel.settings()) {
            if (setting.id().equals("run")) gate("run",setting.chosen()==0);
            if (setting.id().equals("direction") && setting.options().size()==2)
                add(new Point("direction",setting.chosen()==0?1:-1,1,0,"",KEY+"direction"));
        }
        int i=0;
        for (var gauge:panel.gauges()) gauge(gauge,i++);
        int n=0;
        for (var slot:panel.flow().in()) {
            var stack=slot.stack();
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                int life=stack.getMaxDamage();
                if (life>0) add(new Point("wear",life-stack.getDamageValue(),life,0,"",stack.getDescriptionId()));
            }
            if (n++==0 && (slot.allows(Buffer.PUT) || !stack.isEmpty()) && Float.isFinite(slot.fill()))
                add(new Point("load",100*slot.fill(),100,0,KEY+"unit.percent",KEY+"inlet_load"));
        }
        var batch=panel.recipe().batch();
        if (batch!=null) {
            if (batch.ticks()>0 && Float.isFinite(panel.flow().progress()))
                add(new Point("cycle",Math.round(Math.clamp(panel.flow().progress(),0,1)*batch.ticks()),batch.ticks(),
                        0,KEY+"unit.ticks",KEY+"cycle"));
            for (int k=0;k<Math.min(batch.costs().size(),MachinePanelCodec.MAX);k++) cost(k,batch.costs().get(k));
        }
        if (Float.isFinite(panel.flow().progress()) && panel.flow()!=MachinePanel.Flow.NONE)
            add(new Point("progress",panel.flow().progress()*100,100,0,KEY+"unit.percent",KEY+"cycle"));
        if (!panel.record().isEmpty()) {
            long total=panel.record().stream().mapToLong(Integer::longValue).sum();
            add(new Point("output",total,0,0,"",KEY+"window"));
        }
        if (!panel.flow().out().isEmpty() || panel.ports().stream().anyMatch(p->p.link()==MachinePanel.Link.ITEM_OUT)) {
            String why=panel.state().why().getContents() instanceof TranslatableContents t?t.getKey():"";
            boolean blocked=panel.state().kind()==MachinePanel.Kind.BLOCKED
                    && (why.endsWith(".full") || why.endsWith(".chute") || why.endsWith(".output_full") || why.endsWith(".outlet_full")
                    || panel.ports().stream().anyMatch(p->p.at().equals(panel.state().at())
                    && (p.link()==MachinePanel.Link.ITEM_OUT || p.link()==MachinePanel.Link.CHUTE)));
            var eject=panel.settings().stream().filter(s->s.id().equals("eject")).findFirst();
            boolean closed=eject.isPresent() && eject.get().chosen()!=0;
            add(new Point("outlet",blocked?2:closed?1:0,2,0,"",KEY+"outlet"));
        }
    }

    private void cost(int index,MachinePanel.Quantity q) {
        if (q.amount()<=0 || q.channel().isEmpty()) return;
        if (q.channel().equals("items")) {
            long amount=0;
            for (var b:panel.flow().in()) if (ItemStack.isSameItemSameComponents(b.stack(),q.icon()))
                amount+=stored>=0?stored:b.stack().getCount();
            add(new Point("supply."+index,amount,q.amount(),q.amount(),"",KEY+"stock"));
        } else {
            var source=points.get(q.channel());
            if (source==null) return;
            var target=source.requiring(q.amount());
            points.put(q.channel(),target);
            add(target.named("supply."+index));
        }
    }

    /** Read the existing machine numeric contract. No parsing of localized names, time strings or descriptions. */
    private void gauge(Gauge g,int index) {
        var matcher=AMOUNT.matcher(g.figure());
        boolean numeric=matcher.matches();
        if (!Float.isFinite(g.share())) return;
        double value=numeric?Double.parseDouble(matcher.group(1)):100*g.share();
        boolean pct=!numeric || matcher.group(3)!=null;
        double cap=numeric && matcher.group(2)!=null?Double.parseDouble(matcher.group(2)):pct?100:0;
        String unit=pct?KEY+"unit.percent":g.unit();
        var p=new Point("gauge."+index,value,cap,0,unit,g.label());
        add(p);
        String suffix=g.unit().substring(g.unit().lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        String name=switch(suffix) {
            case "mb" -> "tank";
            case "fe" -> "charge";
            case "rpm" -> "speed";
            case "bar","psi","kpa" -> "pressure";
            case "celsius","temperature","kelvin","degrees" -> "heat";
            default -> g.kind()==Cue.Gauge.HEAT?"heat":g.kind()==Cue.Gauge.WEAR?"wear":"";
        };
        if (g.label().endsWith(".gauge.signal") && numeric && value>=0 && value<=15)
            add(new Point("signal",value,15,0,"",g.label()));
        if (!name.isEmpty() && (numeric || name.equals("heat") || name.equals("wear"))) {
            if (pct && !(name.equals("heat") || name.equals("wear"))) return;
            if (cap==0 && value>0 && g.share()>0 && g.share()<1 && (name.equals("charge") || name.equals("tank"))) {
                // The normalized fill drives only the animation if the host supplies no exact capacity.
                add(new Point(name+".fraction",g.share(),1,0,"",g.label()));
            }
            add(p.named(name));
        }
    }
}
