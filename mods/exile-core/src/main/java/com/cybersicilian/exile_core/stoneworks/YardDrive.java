package com.cybersicilian.exile_core.stoneworks;

import static com.cybersicilian.exile_core.stoneworks.StoneYard.*;
import com.cybersicilian.exile.rules.multiblock.form.DrivenStroke;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.server.level.ServerLevel;

/** Drive work is physical, never extrapolated across an unload. A sample of rotation
 * pays a fraction of a cut. The server quotes the actual stock again at the end. */
final class YardDrive {
    private YardDrive() {}
    private static final String ANGLE="yard_turn", HEADS="yard_heads", LOAD="yard_load";
    private static final String STRESS_RATE="yard_stress", RPM="yard_rpm";

    private static DrivenStroke last(FormedMachine m) {
        return new DrivenStroke(m.data().getLong(ANGLE),m.data().getInt(HEADS));
    }

    static float progress(FormedMachine m) { return last(m).fraction(); }

    static void engage(FormedMachine m,ServerLevel level,int demand) {
        int heads=last(m).couple(demand);
        float rate=heads==0 ? 0 : (float)(heads*STRESS*MachinePanels.upgrades(m).stats().draw());
        m.data().putInt(LOAD,heads);
        m.data().putFloat(STRESS_RATE,rate);
        m.layout().cellsOf(DRIVE).stream().findFirst().map(m::worldPos)
                .ifPresent(pos->FormedStress.set(level,pos,rate));
    }

    static void tick(FormedMachine m,ServerLevel level) {
        long now=level.getGameTime();
        var d=m.data();
        boolean sample=Math.floorMod(now+m.controllerPos().asLong(),CHECK_TICKS)==0;
        if (sample) {
            engage(m,level,demand(m,level));
        }
        int heads=d.getInt(LOAD);
        if (heads<=0) return;
        if (!MachineSettings.running(m)) {
            engage(m,level,0);
            return;
        }
        var drive=m.layout().cellsOf(DRIVE).stream().findFirst().map(m::worldPos).orElse(null);
        if (drive==null || !level.isLoaded(drive)) return;
        // The unsaved Create network load can disappear on shutdown. Couple before measuring.
        if (d.getFloat(STRESS_RATE)<=0 || FormedStress.at(level,drive,drive)!=d.getFloat(STRESS_RATE)) {
            engage(m,level,demand(m,level));
            return;
        }
        float rpm=speed(m);
        if (!Float.isFinite(rpm) || rpm<MIN_RPM) return;
        int period=d.getInt(PERIOD);
        if (sample || rpm!=d.getFloat(RPM) || period<=0) {
            period=cutTicks(rpm,MachinePanels.upgrades(m).stats());
            d.putFloat(RPM,rpm);
            d.putInt(PERIOD,period);
        }
        var turn=last(m).powered(heads,period);
        if (turn.heads()>1) {
            double joules=(double)rpm*d.getFloat(STRESS_RATE)/heads
                    *com.cybersicilian.exile.rules.units.EnergyUnits.WATTS_PER_SU/20.0;
            d.putDouble("saw_progress_j",d.getDouble("saw_progress_j")+joules);
        } else d.remove("saw_progress_j");
        d.putLong(NEXT,now+Math.max(0,Math.round((1-turn.fraction())*period)));
        if (!turn.complete()) {
            d.putLong(ANGLE,turn.angle());
            d.putInt(HEADS,turn.heads());
            // Persist the fraction without broadcasting the complete formed structure every tick.
            var chunk=level.getChunkSource().getChunkNow(m.controllerPos().getX()>>4,m.controllerPos().getZ()>>4);
            if (chunk!=null) chunk.setUnsaved(true);
            return;
        }
        d.putDouble("saw_stroke_j",d.getDouble("saw_progress_j"));
        d.remove("saw_progress_j");
        d.remove(ANGLE);
        d.remove(HEADS);
        int paid=Math.min(turn.heads(),demand(m,level));
        if (paid>0) {
            if (OrderBook.enabled(m)) OrderBook.run(m,paid);
            else {
                cut(m,level,rpm,paid);
                com.cybersicilian.exile_core.multiblock.form.SawStations.schedule(m,paid);
            }
        }
        com.cybersicilian.exile_core.multiblock.form.SawStations.advance(m);
        engage(m,level,demand(m,level));
        m.changed();
    }
}
