package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Gauge;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Lever;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import java.util.function.Consumer;

/** A passive plate follows only the small readings already synchronized by the server.
 * No GUI, menu, work search or network request is needed to walk past a row of running mechanisms. */
final class PlateMotion {
    final Rig rig;
    final InstrumentBook book;
    final int tileIndex;
    private final Material body;
    private final Layout layout;
    private final InstrumentResponse[] needles=new InstrumentResponse[MachinePlates.MAX_GAUGES];
    private final Gauge[] readings=new Gauge[MachinePlates.MAX_GAUGES];
    private final PanelMeters.Faceplate[] scales=new PanelMeters.Faceplate[MachinePlates.MAX_GAUGES];
    private final InstrumentResponse lever,progress;
    private Kind state;
    private Lever run;
    private int selector;
    private double at,started;
    private int stroke;
    private boolean wasMoving;
    private double turn;
    private double corrected;

    PlateMotion(InstrumentBook book,Rig rig,Plate plate,double now) {
        this(book,rig,plate,now,0);
    }

    PlateMotion(InstrumentBook book,Rig rig,Plate plate,double now,int tileIndex) {
        this.tileIndex=tileIndex;
        this.book=book;
        this.rig=rig;
        layout=book.layouts().get(rig.layout());
        body=InstrumentMotion.material(book,rig,plate.era());
        state=plate.glance().state();
        run=plate.lever();
        selector=plate.glance().selector();
        stroke=plate.glance().stroke();
        lever=response(layout.byBinding().getOrDefault("setting.run",layout.get("progress")),run==Lever.HOLD?1:0);
        progress=response(layout.get("progress"),stroke/255.);
        at=started=now;
        turn=progress.x*rig.speed();
    }

    private InstrumentResponse response(Part part,double value) {
        return new InstrumentResponse(part,book.materials().getOrDefault(part.travel().material(),body),value);
    }

    // The third public reading shares the second instrument's calibrated travel.
    static Part gaugePart(Layout layout,int i) { return layout.get(i==0?"gauge.0":"gauge.1"); }

    PanelMeters.Faceplate scale(int i,Gauge gauge) {
        if (!gauge.equals(readings[i])) {
            readings[i]=gauge;
            scales[i]=PanelMeters.faceplate(gauge,0);
        }
        return scales[i];
    }

    private Part part(int i) { return gaugePart(layout,i); }
    Travel travel(int i) { return part(i).travel(); }
    double needle(int i) { return bounded(needles[i].x); }
    double progress() { return bounded(progress.x); }
    double lever() { return bounded(lever.x); }
    double phase() { return turn; }

    /** Game ticks, including the partial tick. Never advance from the operating system's wall clock. */
    boolean update(Plate plate,Kind kind,boolean moving,double now,Consumer<Clip> play) {
        double dt=clamp((now-at)/20.,0,.125);
        var sample=plate.glance();
        moving&=plate.lever()!=Lever.HOLD && !fault(kind);
        if (now>at && now-at<5) {
            Event event=state!=kind && fault(kind)?Event.WARNING:run!=plate.lever()?Event.SNAP:
                    sample.selector()!=selector?Event.CLICK:moving && !wasMoving?Event.START:null;
            if (event!=null) play.accept(body.sounds().get(event));
        }
        if (moving && !wasMoving) started=now;
        for (int i=0;i<min(needles.length,plate.gauges().size());i++) {
            double v=bounded(plate.gauges().get(i).share());
            if (needles[i]==null) needles[i]=response(part(i),v);
            needles[i].to(v);
            needles[i].advance(dt);
        }
        state=kind;
        run=plate.lever();
        selector=sample.selector();
        lever.to(run==Lever.HOLD?1:0);
        lever.advance(dt);
        if (sample.stroke()<stroke && moving) progress.x=progress.target=sample.stroke()/255.;
        if (moving && rig.clock()==Clock.BATCH && sample.stroke()!=stroke)
            corrected=IEEEremainder(sample.stroke()/255.*rig.speed()-turn,1);
        // A scheduled check can expire under Hold without a single item moving.
        // Catch up on a real restart only. Do not run the strip while the drive is at rest.
        if (moving) {
            stroke=sample.stroke();
            progress.to(stroke/255.);
            progress.advance(dt);
        }
        wasMoving=moving;
        at=now;
        if (!moving) return false;
        int i=rig.source();
        var gauge=i>=0 && i<min(needles.length,plate.gauges().size())?plate.gauges().get(i):null;
        switch (rig.clock()) {
            case RPM, INTERVAL -> {
                double rpm=InstrumentMotion.rpm(rig.clock(),gauge,selector>0);
                if (rpm==0) return false;
                turn+=dt*rpm*rig.speed()/60.;
            }
            case READING -> {
                if (gauge==null) return false;
                turn=needle(i)*rig.speed();
            }
            case PULSE -> {
                double age=(now-started)*50/rig.period();
                turn=clamp(age,0,1)*rig.speed();
                return age<1;
            }
            case BATCH -> {
                // Between packets a confirmed running assembly follows its configured gearing.
                // The completion strip continues to show only the last measured fraction.
                double gear=dt*1000./rig.period()*rig.speed();
                double adjustment=clamp(corrected,-gear*.7,gear);
                turn+=gear+adjustment;
                corrected-=adjustment;
            }
            default -> turn+=dt*1000./rig.period()*rig.speed();
        }
        return true;
    }

    static boolean fault(Kind k) { return k==Kind.HOT || k==Kind.BLOCKED || k==Kind.STARVED; }
}
