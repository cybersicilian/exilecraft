package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PortLimit;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Restrictions on external transport only. Vanilla defaults preserve the native handler. Never grant a new side. */
public final class PortGovernor implements LivePorts.Limits {
    private static final String KEY="exile_core.machine.dial.";
    private static final String TAG="instrument_limits";
    private static final String LATCH="feed_latched";
    private final FormedMasterBlockEntity host;
    private final TransferWindow feed=new TransferWindow(), liquid=new TransferWindow(), energy=new TransferWindow();

    PortGovernor(FormedMasterBlockEntity host) { this.host=host; }

    // Only direct endpoints we wrap. No kept station, adjacent network, output-only tank or ignition beam.
    private EnumSet<PortLimit> eligible(List<MachinePanel.Port> ports) {
        var out=EnumSet.noneOf(PortLimit.class);
        boolean stock=FormBehaviours.of(host.definition()).orElse(null) instanceof StockMachine;
        for (var p:ports) {
            if (p.access()!=MachinePanel.Access.DIRECT) continue;
            if (p.link()==Link.ITEM_IN && !out.contains(PortLimit.FEED) && FormedItemFaces.at(host.level(),p.at())!=null) {
                out.add(PortLimit.FEED);
                if (stock) { out.add(PortLimit.LOW); out.add(PortLimit.HIGH); }
            }
            if (p.link()==Link.ITEM_OUT && !out.contains(PortLimit.DRAW) && FormedItemFaces.at(host.level(),p.at())!=null)
                out.add(PortLimit.DRAW);
            if (p.link()==Link.FLUID_IN && !out.contains(PortLimit.VALVE)) {
                var tank=FormedFluidFaces.at(host.level(),p.at());
                if (tank!=null && tank.getTanks()>0) {
                    out.add(PortLimit.VALVE);
                    if (tank.getTanks()==1) out.add(PortLimit.FLUID);
                }
            }
            if (p.link()==Link.POWER_IN && !out.contains(PortLimit.THROTTLE)) {
                var wire=FormedEnergyFaces.at(host.level(),p.at());
                if (wire!=null && wire.getMaxEnergyStored()>0) { out.add(PortLimit.POWER); out.add(PortLimit.THROTTLE); }
            }
        }
        return out;
    }

    public List<PanelSignals.Point> read(List<MachinePanel.Port> ports) {
        var result=new ArrayList<PanelSignals.Point>();
        var tag=host.data().getCompound(TAG);
        for (var k:eligible(ports))
            result.add(new PanelSignals.Point("adjust."+k.id,k.read(tag),k.max,k.max,KEY+"unit."+k.unit,KEY+"adjust."+k.id));
        return result;
    }

    /** Called after watch, distance, dimension, life, spectator and claim checks. */
    public void set(List<MachinePanel.Port> ports,String id,int value) {
        var available=eligible(ports);
        if (available.isEmpty()) return;
        var tag=host.data().getCompound(TAG);
        if (id.equals("reset") && value==0) {
            if (!host.data().contains(TAG)) return;
            host.data().remove(TAG);
        } else {
            var key=available.stream().filter(k->k.id.equals(id)).findFirst().orElse(null);
            if (key==null || value<0 || value>key.max || value==key.read(tag)) return;
            if (key==PortLimit.LOW && value>PortLimit.HIGH.read(tag)) return;
            if (key==PortLimit.LOW || key==PortLimit.HIGH) tag.remove(LATCH);
            if (key==PortLimit.HIGH && PortLimit.LOW.read(tag)>value) tag.putInt(PortLimit.LOW.id,value);
            tag.putInt(key.id,value);
            host.data().put(TAG,tag);
        }
        host.invalidateFaces();
        host.changed();
    }

    private int value(PortLimit key) { return key.read(host.data().getCompound(TAG)); }
    private long now() { return host.level().getGameTime(); }

    @Override public int insertion(IItemHandler h,int slot) {
        if (!host.data().contains(TAG)) return Integer.MAX_VALUE;
        int allowed=feed.remaining(now(),value(PortLimit.FEED),PortLimit.FEED.max);
        if (h.getSlots()==1) {
            int low=value(PortLimit.LOW), high=value(PortLimit.HIGH);
            if (low<100 || high<100)
                allowed=Math.min(allowed,TransferWindow.admission(host.data().getCompound(TAG).getBoolean(LATCH),
                        low,high,h.getSlotLimit(slot),h.getStackInSlot(slot).getCount()));
        }
        return allowed;
    }

    @Override public void inserted(IItemHandler h,int slot,int count) {
        feed.commit(now(),count);
        if (count>0 && h.getSlots()==1 && value(PortLimit.LOW)<value(PortLimit.HIGH)) {
            // Keep hysteresis across chunk reloads. A simulation must never unlatch a closed inlet.
            boolean full=TransferWindow.room(value(PortLimit.HIGH),h.getSlotLimit(slot),h.getStackInSlot(slot).getCount())==0;
            var tag=host.data().getCompound(TAG);
            if (tag.getBoolean(LATCH)!=full) {
                tag.putBoolean(LATCH,full);
                host.setChanged();
            }
        }
    }

    @Override public int extraction() {
        int n=value(PortLimit.DRAW);
        return n==PortLimit.DRAW.max?Integer.MAX_VALUE:n;
    }

    @Override public int fluid(IFluidHandler h) {
        if (!host.data().contains(TAG)) return Integer.MAX_VALUE;
        int n=liquid.remaining(now(),value(PortLimit.VALVE),PortLimit.VALVE.max);
        if (value(PortLimit.FLUID)==100 || h.getTanks()!=1) return n;
        return Math.min(n,TransferWindow.room(value(PortLimit.FLUID),h.getTankCapacity(0),h.getFluidInTank(0).getAmount()));
    }
    @Override public void filled(int n) { liquid.commit(now(),n); }

    @Override public int power(IEnergyStorage h) {
        if (!host.data().contains(TAG)) return Integer.MAX_VALUE;
        int n=energy.remaining(now(),value(PortLimit.THROTTLE),PortLimit.THROTTLE.max);
        if (value(PortLimit.POWER)==100) return n;
        return Math.min(n,TransferWindow.room(value(PortLimit.POWER),h.getMaxEnergyStored(),h.getEnergyStored()));
    }
    @Override public void charged(int n) { energy.commit(now(),n); }
}
