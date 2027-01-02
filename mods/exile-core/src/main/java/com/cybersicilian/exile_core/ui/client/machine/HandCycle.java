package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile.rules.units.RotaryDrive;
import net.minecraft.nbt.Tag;

/** The authoritative turn and the recovery of an already committed job are
 * separate. A frozen partial turn can move a shaft, never make a product. */
record HandCycle(double time,double shaft,boolean paid,boolean effect,boolean quiet) {
    private static final WorkStroke RAMP=WorkStroke.SCREEN;
    static HandCycle observe(PhysicalRoute route, ProductionMotion.Work view,long now,float partial,boolean quiet) {
        var data=view.data();
        var job=view.job();
        int rev=RotaryDrive.REVOLUTION;
        int n=data.getInt("shaft_rpm_ticks");
        double held=n>0 && n<rev?n/(double)rev:0;
        boolean treatment=route.run("treatment")!=null;
        boolean matched=treatment?job.destination().equals("EFFECT") && job.outputs().isEmpty():
                !job.outputs().isEmpty() && switch (job.destination()) {
                    case "PLAYER","TABLE","CHUTE" -> true;
                    default -> false;
                };
        if (!matched || !Float.isFinite(partial) || job.start()<0 || !data.contains("stroke_ready",Tag.TAG_LONG)
                || job.period()<1 || job.period()>72000 || job.period()!=data.getInt("stroke_period")
                || data.getLong("stroke_ready")-job.period()!=job.start()
                || job.inputs().size()!=(view.stock().free()?0:1))
            return new HandCycle(0,held,false,false,quiet);
        double t=job.phase(now,clamp(partial,0f,1f));
        if (!(t>=0 && t<1)) return new HandCycle(0,held,false,false,quiet);
        // A reduced-motion view still distinguishes stock, work, and delivery.
        if (quiet) t=t<.24?.16:t<.65?.52:.92;
        double credit=view.stock().assisted();
        double driven=credit+(1-credit)*RAMP.progress(t,.025,.95);
        return new HandCycle(t,driven,true,treatment,quiet);
    }

    double feed() { return during(time,.015,.27); }
    double press() { return stroke(time,.31,.48,.58,.735); }
    double work() { return during(time,.27,.64); }
    double release() { return RAMP.progress(time,.74,.985); }
    double turns() { return RAMP.progress(time,.14,.85); }
    double shake(int count) {
        double turns=RAMP.progress(time,.265,.65);
        return .5-.5*cos(TAU*count*turns);
    }
    double blow() {
        return stroke(time,.27,.345,.36,.415)*.82+
                stroke(time,.42,.49,.502,.55)*.93+stroke(time,.555,.615,.64,.73);
    }
    /** Slides are signed in pixels. Spinners are degrees at the authored pivot. */
    double carrier(PhysicalRoute route) {
        return switch (route.kind()) {
            case QUARTZ_SPLITTER -> route.limit("travel_y")*(1-press());
            case DESCENT_RIG -> route.limit("travel_y")*(1-press())+.32*shake(4)*press();
            case VOID_ANCHOR -> route.limit("travel_y")*press();
            case SOUL_WINNOWER -> route.limit("screen_travel")*shake(3);
            case STARFIRE_TEMPER -> route.limit("travel_y")*(1-blow());
            case STORM_GROUND -> route.limit("travel_y")*(1-stroke(time,.26,.37,.61,.72));
            case GLAZING_LEHR -> 720*RAMP.progress(time,.47,.95);
            case BALLAST_BREAKER,PULP_BEATER -> 1080*turns();
            case CHARGE_RETORT,EMBER_CHIMNEY -> -720*turns();
            case SOUL_CONDENSER -> 1080*RAMP.progress(time,.265,.88);
            case HORIZON_SCOPE,RELAY_STRIPPER -> -360*RAMP.progress(time,.29,.63);
            case PEARL_RECOVERY,CINDER_BATH -> 360*turns();
            case PRISM_VEIL -> 90*stroke(time,.275,.515,.76,.94);
            case ESCAPEMENT_MILL -> 720*escapement();
            default -> 0;
        };
    }
    /** Eight independently seated teeth, with positive dwell at the pawl. */
    double escapement() {
        double tooth=8*RAMP.progress(time,.16,.82);
        return (floor(tooth)+during(tooth%1,.08,.73))/8;
    }
    double follower(PhysicalRoute route,String model) {
        if (!paid) return 0;
        return switch (route.kind()) {
            case BALLAST_BREAKER -> stroke(time,.02,.245,.275,.39);
            case QUARTZ_SPLITTER -> stroke(time,.02,.24,.265,.305);
            case PULP_BEATER -> stroke(time,.42,.56,.625,.72);
            case SOUL_WINNOWER -> shake(3);
            case RELAY_STRIPPER -> stroke(time,.22,.315,.62,.735);
            case CINDER_BATH,EMBER_CHIMNEY -> stroke(time,.53,.675,.835,.96);
            case CHARGE_RETORT,VACUUM_FREEZER -> stroke(time,.255,.35,.64,.728);
            case PEARL_RECOVERY -> stroke(time,.68,.79,.94,1);
            case SOUL_CONDENSER -> stroke(time,.44,.68,.72,.84);
            case HORIZON_SCOPE -> stroke(time,.47,.625,.78,.92);
            case DESCENT_RIG -> press();
            case VOID_ANCHOR -> model.endsWith("_clasp")?stroke(time,.235,.3,.72,.80):stroke(time,.45,.51,.62,.695);
            case STORM_GROUND -> stroke(time,.28,.39,.60,.71);
            case PRISM_VEIL -> model.endsWith("_analyser")?carrier(route)/360:stroke(time,.4,.62,.765,.90);
            case ESCAPEMENT_MILL -> model.endsWith("_minute")?escapement():shake(4);
            default -> 0;
        };
    }
}
