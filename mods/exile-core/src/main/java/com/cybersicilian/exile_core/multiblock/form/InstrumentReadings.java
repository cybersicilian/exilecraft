package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import static com.cybersicilian.exile.rules.wiring.SignalValue.*;

/** One sample per field per working machine. Read a physical store by its defined role,
 * never by adding up every hatch that happens to reach it. */
final class InstrumentReadings {
    private final FormedMasterBlockEntity master;
    private final FormedHost host;
    private com.cybersicilian.exile_core.multiblock.panel.PanelSignals points;
    private final Map<String,SignalValue> values=new HashMap<>();

    InstrumentReadings(FormedMasterBlockEntity master) {
        this.master=master;
        this.host=new FormedHost(master);
    }

    SignalValue read(String key) { return values.computeIfAbsent(key,this::measure); }

    private SignalValue measure(String key) {
        if (master.knownLayout().isEmpty()) return MISSING;
        if (key.equals("@charge") || key.equals("@capacity") || key.equals("@percent")) {
            var sample=FrameTelemetry.local(master);
            if (sample==null) return MISSING;
            var v=sample.charge();
            return switch(key) {
                case "@charge" -> of(v.joules(),"J");
                case "@capacity" -> of(v.capacity(),"J");
                default -> fixed(com.cybersicilian.exile.rules.wiring.SignalProgram.scale(v.joules(),100_000L,v.capacity()),"%");
            };
        }
        if (key.equals("@running") || key.equals("@blocked") || key.equals("@state") || key.equals("@hot")) {
            var state=host.state().kind();
            return switch(key) {
                case "@running" -> flag(state==MachinePanel.Kind.WORKING);
                case "@blocked" -> flag(state==MachinePanel.Kind.BLOCKED);
                case "@hot" -> flag(state==MachinePanel.Kind.HOT);
                default -> of(switch(state) {
                    case IDLE -> 0; case WORKING -> 1; case STARVED -> 2; case BLOCKED -> 3; case HOT -> 4;
                },"enum:machine");
            };
        }
        int split=key.indexOf('/');
        if (split>0) {
            String field=key.substring(1,split);
            var id=ResourceLocation.tryParse(key.substring(split+1));
            if (id==null) return error(Fault.INVALID);
            if (field.equals("stock")) field="output";
            var pos=target(field);
            if (pos==null) return MISSING;
            return switch(field) {
                case "input","output" -> items(pos,id);
                case "fluid","drain" -> fluids(pos,id);
                default -> MISSING;
            };
        }
        String field=key.substring(1);
        if (points==null) points=com.cybersicilian.exile_core.multiblock.panel.MachinePanels.instruments(host);
        var point=points.get(field);
        if (point!=null) {
            if (Math.abs(point.value())>Long.MAX_VALUE/(double)SCALE) return error(Fault.OVERFLOW);
            return fixed(Math.round(point.value()*SCALE),point.unit().isEmpty()?"reading:"+field:point.unit());
        }
        return MISSING;
    }

    private BlockPos target(String role) {
        var plan=FramePlans.fitted(master);
        if (plan==null || !plan.ports().containsKey(role)) return null;
        var cells=master.layout().cellsOf(plan.ports().get(role));
        if (cells.isEmpty()) return null;
        var pos=master.worldPos(cells.getFirst());
        return FormedParts.loadedMaster(master.level(),pos).orElse(null)==master?pos:null;
    }

    private SignalValue items(BlockPos pos,ResourceLocation id) {
        return countItems(FormedItemFaces.at(master.level(),pos),id);
    }

    static SignalValue countItems(net.neoforged.neoforge.items.IItemHandler slots,ResourceLocation id) {
        if (!BuiltInRegistries.ITEM.containsKey(id)) return error(Fault.INVALID);
        if (slots==null || slots.getSlots()==0) return MISSING;
        if (slots.getSlots()>PanelResource.MAX) return error(Fault.LIMIT);
        long amount=0;
        for (int i=0;i<slots.getSlots();i++) {
            var stack=slots.getStackInSlot(i);
            if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id)) amount+=stack.getCount();
        }
        return of(amount,"item:"+id);
    }

    private SignalValue fluids(BlockPos pos,ResourceLocation id) {
        return countFluids(FormedFluidFaces.at(master.level(),pos),id);
    }

    static SignalValue countFluids(net.neoforged.neoforge.fluids.capability.IFluidHandler tanks,ResourceLocation id) {
        if (!BuiltInRegistries.FLUID.containsKey(id)) return error(Fault.INVALID);
        if (tanks==null || tanks.getTanks()==0) return MISSING;
        if (tanks.getTanks()>PanelResource.MAX) return error(Fault.LIMIT);
        long amount=0;
        for (int i=0;i<tanks.getTanks();i++) {
            var stack=tanks.getFluidInTank(i);
            if (!stack.isEmpty() && BuiltInRegistries.FLUID.getKey(stack.getFluid()).equals(id)) amount+=stack.getAmount();
        }
        return of(amount,"mB:"+id);
    }
}
