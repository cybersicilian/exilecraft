package com.cybersicilian.exile_core.soil.reclaimer;

import static com.cybersicilian.exile_core.soil.reclaimer.Reclaimer.*;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.StrokeDrive;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Separate overhead drives. The laser supplies the compression heat.
 * Passive settling and the old press remain available on conventional builds. */
record ReclaimerDrives(StrokeDrive drum,StrokeDrive press) {
    static ReclaimerDrives at(FormedMachine m,int jobs) {
        return new ReclaimerDrives(new StrokeDrive("drum_turn",Bays.at(m,-1,1,-2),Direction.UP,1,4),
                new StrokeDrive("compression",Bays.at(m,1,1,-1),Direction.UP,Math.clamp(jobs,1,4),8));
    }
    static int width(FormedMachine m) {
        return Math.clamp(PanelControl.jobs(m,MachinePanels.upgrades(m).stats().jobs()),1,4);
    }
    static boolean due(FormedMachine m) {
        var port=items(m,m.level(),INLET);
        if (port==null) return false;
        var spec=ReclaimerSpec.of(m.definition());
        for (int i=0;i<port.getSlots();i++) {
            var stack=port.getStackInSlot(i);
            switch (spec.kind(stack)) {
                case SLUDGE -> { if (sludge(m)<spec.load()) return true; }
                case SEWAGE -> {
                    if (ReclaimerReserve.balance(m)+1>loadCap(m)) break;
                    var water=new FluidStack(spec.water(),spec.waterPerSewage());
                    var tank=water(m,m.level());
                    if (water.getAmount()==0 || tank!=null
                            && tank.fill(water.copy(),IFluidHandler.FluidAction.SIMULATE)>=water.getAmount()) return true;
                }
                case SCRAPS -> {
                    float value=ReclaimerSpec.solids(stack);
                    if (value>0 && Float.isFinite(value) && ReclaimerReserve.acceptsLot(m)
                            && ReclaimerReserve.balance(m)+value<=loadCap(m)) return true;
                }
                case NONE -> {}
            }
        }
        return false;
    }

    static void tick(FormedMachine m) {
        if (!PanelControl.modular(m)) return;
        var data=m.data();
        if (!MachineSettings.running(m)) { at(m,1).release(m); return; }
        if (m.level().getGameTime()%CHECK_TICKS==0 || !data.contains("press_load")) {
            data.putBoolean("drum_demand",due(m));
            var spec=ReclaimerSpec.of(m.definition());
            var p=spec.product(MachineSettings.get(m,ReclaimerPanel.PRESS_SETTING));
            var outlet=items(m,m.level(),OUTLET);
            boolean ready=com.cybersicilian.exile_core.multiblock.form.OrderBook.enabled(m)
                    ? com.cybersicilian.exile_core.multiblock.form.OrderBook.demand(m)>0
                    : p.present() && charge(m)>=PRESS_FE && ReclaimerReserve.balance(m)>=p.solids()
                    && sludge(m)>=p.sludge() && outlet!=null
                    && ItemHandlerHelper.insertItemStacked(outlet,new ItemStack(p.item()),true).isEmpty();
            data.putInt("press_load",ready?width(m):0);
        }
        int load=data.getInt("press_load");
        var pair=at(m,load);
        pair.drum.tick(m,data.getBoolean("drum_demand"));
        pair.press.tick(m,load>0);
    }
    void release(FormedMachine m) { drum.release(m); press.release(m); }

    static MachinePanel.State issue(FormedMachine m) {
        if (!PanelControl.modular(m) || !MachineSettings.running(m)) return null;
        var pair=at(m,width(m));
        if (m.data().getInt("press_load")>0 && !pair.press.ready(m))
            return PanelReadings.state(MachinePanel.Kind.STARVED,"reclaimer_press")
                    .pointing(pair.press.shaft(),new ItemStack(Items.PISTON));
        if (m.data().getBoolean("drum_demand") && !pair.drum.ready(m))
            return PanelReadings.state(MachinePanel.Kind.STARVED,"reclaimer_drum")
                    .pointing(pair.drum.shaft(),new ItemStack(Items.COMPOSTER));
        return null;
    }
}
