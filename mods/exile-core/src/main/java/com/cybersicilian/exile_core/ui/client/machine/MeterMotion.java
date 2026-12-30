package com.cybersicilian.exile_core.ui.client.machine;

import java.util.Map;
import java.util.HashMap;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.smooth;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.world.item.ItemStack;

/** Frame sampling for the pen, roller, spring, shutter and flywheel. One snapshot can drive many dials. */
final class MeterMotion {
    final InstrumentMotion drive;
    private final InstrumentResponse spring;
    private long changedAt,receivedAt,flowAt;
    private double time,rotation;
    private double previousReading,cutStart;
    MeterSample sample;
    private final MediumBook.Selection selection;
    MediumSurface medium;
    private Map<String,MediumSurface> samples=Map.of();
    private long disturbed;
    private double energy;

    MeterMotion(InstrumentMotion drive,MeterSample first,long now) {
        this.drive=drive;
        this.sample=first;
        selection=drive.book.media().select(first.panel().era(),drive.rig.id(),first.dial().face().id(),
                first.dial().id(),first.dial().source());
        medium=MediumSurface.resolve(selection,first.panel(),true);
        collect(first);
        var part=first.dial().part();
        spring=new InstrumentResponse(part,drive.material(part),first.target());
        previousReading=first.amount();
        changedAt=flowAt=now-60000;
        receivedAt=now;
    }

    void accept(MeterSample next,long now,boolean audible) {
        var old=sample;
        if (old.panel().signals().contents()!=next.panel().signals().contents()) collect(next);
        boolean changed=abs(next.target()-old.target())>1e-6 || old.amount()!=next.amount()
                || old.warning()!=next.warning() || !old.flags().equals(next.flags());
        var contents=next.panel().signals().content(selection.source());
        var previous=medium.sample();
        boolean replaced=previous==null?contents!=null:contents==null || !previous.sameChannel(contents);
        if (replaced || previous!=null && previous.amount()!=contents.amount()) {
            medium=MediumSurface.resolve(selection,next.panel(),true);
            if (replaced) {
                rotation=0;
                energy=0;
                spring.x=spring.start=spring.target=next.target();
                spring.velocity=0;
            } else {
                disturbed=now;
                energy=bounded(.44+abs(contents.amount()-previous.amount())*24./max(1,contents.capacity()));
            }
        }
        boolean transfer=outflow(old.panel(),next.panel());
        if (transfer) flowAt=now;
        if (changed) {
            previousReading=old.amount();
            cutStart=rotation;
            changedAt=now;
            spring.to(next.target());
        }
        receivedAt=now;
        sample=next;
        if (!audible) return;
        boolean sound=switch(next.dial().face()) {
            case CYCLE -> drive.moving() && next.target()<old.target();
            case OUTPUT -> next.amount()>old.amount();
            case HISTORY -> !next.panel().record().equals(old.panel().record());
            case CYCLE_STAGE -> next.panel().state().kind()!=old.panel().state().kind();
            case OUTLET -> changed || transfer;
            case FAULT_LOG -> !next.panel().signals().changes().equals(old.panel().signals().changes());
            case PORT_FINDER -> !next.panel().ports().equals(old.panel().ports());
            case FLOW,BALANCE -> old.point()!=null && next.point()!=null && signum(old.amount())!=signum(next.amount());
            case LOAD,CHARGE,TANK,SPEED -> old.warning()!=next.warning()
                    || (int)(old.target()*next.dial().segments())!=(int)(next.target()*next.dial().segments());
            case WEAR -> next.amount()!=old.amount() || next.point().capacity()!=old.point().capacity();
            case PRESSURE,HEAT,POWER_RESERVE -> next.warning() && !old.warning();
            default -> changed;
        };
        if (sound) drive.sound(next.dial(),now);
    }

    private static boolean outflow(MachinePanel old,MachinePanel next) {
        var a=old.flow().out();
        var b=next.flow().out();
        if (a.size()!=b.size()) return true;
        for(int i=0;i<a.size();i++) {
            if (!ItemStack.matches(a.get(i).stack(),b.get(i).stack()) || a.get(i).fill()!=b.get(i).fill()) return true;
        }
        return false;
    }

    void advance(double dt,long now) {
        spring.advance(dt);
        double scaled=dt*sample.dial().speed()*medium.style().speed();
        switch(sample.dial().face()) {
            case FLOW -> {
                // A rate belongs to an observed interval. Do not spin indefinitely after a lost update.
                if (now-receivedAt<700 && sample.amount()!=0) rotation+=scaled*spring.x;
            }
            case TANK -> {
                if (medium.present() && impulse()>.001) rotation+=dt*sample.dial().speed()*medium.pace();
            }
            case OUTLET -> {
                if (!sample.warning() && now-flowAt<600) rotation+=scaled*1.43;
            }
            case WEAR -> {
                // The machine can be running between cuts. Only a real wear delta advances this ratchet.
                if (previousReading>sample.amount()) {
                    double duration=sample.dial().travel().ms()/sample.dial().speed();
                    rotation=cutStart+.5*smooth((now-changedAt)/duration);
                }
            }
            case DIRECTION -> {
                var rpm=sample.panel().signals().get("speed");
                if (drive.moving()) rotation+=scaled*signum(sample.amount())*(rpm==null?1:abs(rpm.value())/60.);
            }
            default -> {
                if (drive.moving()) rotation+=scaled;
            }
        }
        time=now;
    }
    double impulse() { return energy*exp(-max(0,time-disturbed)/520.); }
    double turn() { return rotation-floor(rotation); }
    double travel() { return sample.physical(spring.x); }
    double direct() { return sample.physical(sample.target()); }
    double age() { return smooth((time-changedAt)/(double)sample.dial().travel().ms()); }
    double pulse() { return sample.warning()?.54+.42*sin(time*.0051*sample.dial().speed()):0; }
    double last() { return previousReading; }
    double measure() { return bounded(travel()); }

    /** Diagnostic trays may refer to several channels. Resolve their client extensions once
     * per snapshot. A selected port never borrows another port's sample. */
    private void collect(MeterSample reading) {
        var face=reading.dial().face();
        if (face!=InstrumentRack.Face.PORT_FINDER && face!=InstrumentRack.Face.BATCH_SUPPLY) return;
        var values=new HashMap<String,MediumSurface>();
        for (var c:reading.panel().signals().contents()) {
            if (face==InstrumentRack.Face.PORT_FINDER && c.port()<0) continue;
            values.put(c.key(),MediumSurface.resolve(selection,c,true));
        }
        samples=Map.copyOf(values);
    }
    MediumSurface glass(String name) {
        var channel=sample.panel().signals().content(name);
        return channel==null?null:samples.get(channel.key());
    }
}
