package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

/**
 * A motion source for all the linkages of one assembly. Inputs are observations, never commands.
 * A timed batch may bridge one normal ten-tick update. A measured drive follows received readings.
 * Event-only stations get one finite stroke for a recorded unit of work.
 */
final class InstrumentDrive {
    record Reading(boolean working, boolean pulseAllowed, double share, int ticks, double rpm, double cycle) {
        Reading(boolean working, boolean pulseAllowed, double share, int ticks, double rpm) {
            this(working,pulseAllowed,share,ticks,rpm,0);
        }
        Reading {
            cycle=Double.isFinite(cycle)?clamp(cycle,0,1):0;
            share=Double.isFinite(share)?clamp(share,0,1):0;
            rpm=Double.isFinite(rpm)?rpm:0;
        }
    }

    private static final long GRACE=150;
    private final long updateMs;
    private static final double EPS=1e-5;
    private final Rig rig;
    private final Travel slide;
    private Reading state;
    private long at, sample, strike;
    private double progress, from, target, phase;
    private boolean driven, pulsing;

    InstrumentDrive(Rig rig, Travel slide, Reading state, long now) {
        this(rig,slide,state,now,10);
    }

    /** Advance at most one source interval. Menus and public faces refresh at different rates. */
    InstrumentDrive(Rig rig, Travel slide, Reading state, long now, int updateTicks) {
        this.updateMs=50L*max(1,updateTicks);
        this.rig=rig;
        this.slide=slide;
        this.state=state;
        sample=at=now;
        target=from=progress=state.share;
        if (timed() || resting() || rig.clock()==Clock.READING) phase=progress*rig.speed();
        if (rig.clock()==Clock.INTERVAL) phase=state.cycle*rig.speed();
        driven=state.working && switch (rig.clock()) {
            case PULSE, READING -> false;
            case RPM, INTERVAL -> state.rpm!=0;
            default -> timed()?progress<1:rig.clock()!=Clock.BATCH;
        };
    }

    private boolean timed() {
        return (rig.clock()==Clock.AUTO || rig.clock()==Clock.BATCH) && state.ticks>0;
    }

    // Losing the last ingredient can also remove the recipe and its duration.
    // An idle drive still has a real, server-confirmed position in the flow.
    private boolean resting() {
        return !state.working && (rig.clock()==Clock.BATCH || rig.clock()==Clock.AUTO && state.share>0);
    }

    void accept(Reading next, long now, boolean output) {
        var old=state;
        state=next;
        boolean changed=abs(old.share-next.share)>EPS;
        boolean restart=!old.working || old.ticks!=next.ticks;
        if (output && next.pulseAllowed && (rig.clock()==Clock.PULSE
                || rig.clock()==Clock.AUTO && !next.working && next.ticks<=0)) {
            strike=now;
            pulsing=driven=true;
        }
        if (!next.pulseAllowed || next.working && rig.clock()!=Clock.PULSE) pulsing=false;
        if (!next.working || rig.clock()==Clock.PULSE) {
            driven=pulsing;
            // Latch the last reported position on stop. An expiring cooldown under Hold is not a stroke.
            if (old.working || old.ticks!=next.ticks) {
                progress=next.share;
                if (timed() || resting()) phase=progress*rig.speed();
            }
            return;
        }
        if (rig.clock()==Clock.READING) {
            if (!changed && !restart) return;
            sample=now;
            from=progress;
            target=next.share;
            // A sampling interval may straddle the end of a revolution.
            if (old.share>.65 && target<.35 && !restart) target++;
            driven=abs(target-from)>EPS;
        } else if (timed()) {
            if (changed || restart || output) sample=now;
            if (restart || next.share>=1 || old.share-next.share>EPS || output && !changed) progress=next.share;
            phase=progress*rig.speed();
            driven=next.share<1 && progress<.99989 && now-sample<=updateMs+GRACE;
        } else {
            if (rig.clock()==Clock.INTERVAL) phase=next.cycle*rig.speed();
            driven=switch(rig.clock()) {
                case BATCH -> false;
                case INTERVAL, RPM -> state.rpm!=0;
                default -> true;
            };
            progress=next.share;
        }
    }

    boolean advance(long now) {
        double dt=clamp(now-at,0L,125L)*.001;
        at=now;
        if (pulsing) {
            double t=clamp((now-strike)/(double)rig.period(),0,1);
            phase=t*rig.speed();
            pulsing=driven=t<1;
            return false;
        }
        if (!state.working || rig.clock()==Clock.PULSE) return false;
        double before=phase;
        if (timed()) {
            long age=now-sample;
            if (age>updateMs+GRACE) { driven=false; return false; }
            double ahead=clamp(age,0L,updateMs)/(50.*state.ticks);
            double goal=min(state.share>=1?1:.9999,state.share+ahead);
            progress+=(goal-progress)*(1-exp(-dt*30));
            phase=progress*rig.speed();
            driven=state.share<1 && progress<.99989;
        } else if (rig.clock()==Clock.READING) {
            double t=clamp((now-sample)/(double)slide.ms(),0,1);
            double f=slide.ease()==Easing.LINEAR?t:t*t*(3-2*t);
            double value=from+(target-from)*f;
            progress=value>1?value-1:value;
            phase=progress*rig.speed();
            driven=t<1 && abs(target-from)>EPS;
        } else if (driven) {
            double turnsPerSecond=switch(rig.clock()) {
                case RPM, INTERVAL -> state.rpm/60.;
                default -> 1000./rig.period();
            };
            phase+=dt*turnsPerSecond*rig.speed();
        }
        return driven && floor(phase)!=floor(before);
    }

    boolean moving() { return driven; }
    double phase() { return phase; }
    double progress() { return progress; }
}
