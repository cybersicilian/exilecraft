package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Resolve the work face from the fittings available in this snapshot. The operator
 * and public views share the same ribs, spindle locations and apertures. A public
 * observer supplies public settings and gauge indices only, never a private meter. */
final class WorkFace {
    private final int gauges,volumes;
    private final List<SightRail> sights;
    private final Predicate<String> control;
    private final Predicate<String> meter;
    private final Set<String> selected=new HashSet<>();
    private final Set<String> controls=new HashSet<>();
    private final List<Pocket> parts=new ArrayList<>();

    private WorkFace(int gauges,Predicate<String> control,Predicate<String> meter,int volumes,List<SightRail> sights) {
        this.volumes=volumes;
        this.sights=sights;
        this.gauges=gauges;
        this.control=control;
        this.meter=meter;
    }

    static FaceLayout resolve(WindowBook.Plan plan,int gauges,Predicate<String> controls,Predicate<String> meters) {
        return resolve(plan,gauges,controls,meters,0);
    }

    static FaceLayout resolve(WindowBook.Plan plan,int gauges,Predicate<String> controls,Predicate<String> meters,int volumes) {
        if(plan.front().present())return plan.front();
        return new WorkFace(gauges,controls,meters,volumes,plan.displays().sights()).layout(plan);
    }

    private String select(String binding) {
        if(selected.contains(binding))return null;
        boolean available=binding.startsWith("gauge.")?binding.charAt(6)-'0'<gauges:
                binding.startsWith("control.")?control.test(binding.substring(8)):
                meter!=null && meter.test(binding.substring(6));
        if(!available)return null;
        selected.add(binding);
        return binding;
    }

    private String first(List<String> choices) {
        for(var key:choices) {
            var match=select(key);
            if(match!=null)return match;
        }
        return null;
    }

    private FaceLayout layout(WindowBook.Plan plan) {
        String run=select("control.run"),stop=select("control.halt"),drive=select("control.drive");
        // Reserve the end bank and the manual drive before fitting viewer-only
        // readings. A change of comprehension must not move a handle under the hand.
        String feed=drive==null?null:first(plan.auxiliary());
        if(run==null)run=first(plan.end());
        else if(stop==null)stop=first(plan.end());
        String upper=first(plan.upper()),lower=first(plan.lower());

        // Keep every public reading. Only replace the left bank if the declared
        // choices would lose a gauge, e.g. a host with three dials and two switches.
        var left=new ArrayList<String>(3);
        if(upper!=null)left.add(upper);
        if(lower!=null)left.add(lower);
        if(meter==null) {
            var required=new ArrayList<String>(3);
            for(int i=0;i<gauges;i++) {
                var key="gauge."+i;
                if(!key.equals(run) && !key.equals(stop) && !key.equals(feed))required.add(key);
            }
            if(!left.containsAll(required)) {
                for(var key:left)if(required.size()<2 && !required.contains(key))required.add(key);
                left=required;
            }
        }
        int start=left.isEmpty()?12:plan.begin();
        int edge=run==null && stop==null?516:plan.edge()-2;
        slot(new Area(start,60,edge-start,drive==null?241:plan.split()),"work");
        if(left.size()==1)slot(new Area(12,60,plan.left(),241),left.getFirst());
        if(left.size()==2) {
            slot(plan.first(),left.getFirst());
            slot(plan.second(),left.getLast());
        }
        if(left.size()==3)for(int i=0;i<3;i++)
            slot(new Area(12,60+80*i,plan.left(),i==2?81:80),left.get(i));
        if(drive!=null) {
            int y=60+plan.split(),h=301-y;
            // A missing auxiliary exposes the coupling beside the crank. Never
            // stretch the crank's gesture across the exposed section of the case.
            int x=edge-plan.drive();
            if(feed!=null)slot(new Area(start,y,x-start,h),feed);
            slot(new Area(x,y,edge-x,h),drive);
        }
        if(run!=null)slot(plan.run(stop!=null),run);
        if(stop!=null)slot(run!=null?plan.stop():plan.run(false),stop);
        return new FaceLayout(parts,controls);
    }

    private void slot(Area box,String binding) {
        Style style=binding.equals("work")?Style.APERTURE:
                binding.startsWith("control.")?Style.CONTROL:
                binding.startsWith("meter.")?Style.METER:Style.ROUND;
        if(style==Style.ROUND)for(var rail:sights) {
            if(binding.charAt(6)-'0'!=rail.index() || (volumes&(1<<rail.index()))==0)continue;
            parts.add(new Pocket(box,Style.GLASS,binding,rail.source(),true,"tank"));
            return;
        }
        if(style==Style.CONTROL)controls.add(binding.substring(8));
        parts.add(new Pocket(box,style,binding,"",true,""));
    }
}
